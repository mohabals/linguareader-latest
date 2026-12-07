package com.example.data

import android.content.SharedPreferences
import com.example.model.Achievement
import com.example.model.ActivityLog
import com.example.model.MonthlyChallenge
import com.example.model.SentenceCard
import com.example.model.Story
import com.example.model.StoryGroup
import com.example.model.UserProgress
import org.json.JSONArray
import org.json.JSONObject

/**
 * JSON export/import of everything this app keeps on the device: the seven
 * Room tables plus the "reader_settings" SharedPreferences.
 *
 * Why it exists: the cloud mirror uploads the profile and story titles but
 * never sentences, saved words, activity logs or achievements, and nothing is
 * ever downloaded again. So a reinstall (which a signing-key change forces)
 * would lose all of it. This is the bridge: export before uninstalling,
 * import after.
 *
 * The format is versioned. Import refuses a file from a newer version rather
 * than guessing at fields it does not know.
 */
object BackupCodec {

    const val FORMAT_VERSION = 1
    const val APP_ID = "com.aistudio.storyreader.fklpwq"

    data class Payload(
        val groups: List<StoryGroup> = emptyList(),
        val stories: List<Story> = emptyList(),
        val sentences: List<SentenceCard> = emptyList(),
        val activityLogs: List<ActivityLog> = emptyList(),
        val progress: UserProgress? = null,
        val achievements: List<Achievement> = emptyList(),
        val challenges: List<MonthlyChallenge> = emptyList(),
        val settings: Map<String, Any?> = emptyMap(),
    )

    fun encode(payload: Payload, exportedAt: Long): String {
        val root = JSONObject()
        root.put("format", FORMAT_VERSION)
        root.put("app", APP_ID)
        root.put("exportedAt", exportedAt)

        val groups = JSONArray()
        payload.groups.forEach { g ->
            groups.put(
                JSONObject()
                    .put("id", g.id)
                    .put("name", g.name)
                    .put("cloudId", g.cloudId)
            )
        }
        root.put("groups", groups)

        val stories = JSONArray()
        payload.stories.forEach { s ->
            stories.put(
                JSONObject()
                    .put("id", s.id)
                    .put("groupId", s.groupId)
                    .put("title", s.title)
                    .put("lastReadIndex", s.lastReadIndex)
                    .put("language", s.language)
                    .put("translationLanguage", s.translationLanguage)
                    .put("cloudId", s.cloudId)
            )
        }
        root.put("stories", stories)

        val sentences = JSONArray()
        payload.sentences.forEach { s ->
            sentences.put(
                JSONObject()
                    .put("id", s.id)
                    .put("storyId", s.storyId)
                    .put("originalText", s.originalText)
                    .put("translatedText", s.translatedText)
                    .put("isSaved", s.isSaved)
                    .put("orderIndex", s.orderIndex)
                    .put("cloudId", s.cloudId)
            )
        }
        root.put("sentences", sentences)

        val logs = JSONArray()
        payload.activityLogs.forEach { l ->
            logs.put(
                JSONObject()
                    .put("date", l.date)
                    .put("sentencesRead", l.sentencesRead)
                    .put("cardsReviewed", l.cardsReviewed)
                    .put("minutesSpent", l.minutesSpent)
            )
        }
        root.put("activityLogs", logs)

        payload.progress?.let { p ->
            root.put(
                "progress",
                JSONObject()
                    .put("id", p.id)
                    .put("currentStreak", p.currentStreak)
                    .put("longestStreak", p.longestStreak)
                    .put("lastReadDate", p.lastReadDate)
                    .put("shieldsCount", p.shieldsCount)
                    .put("levelTitle", p.levelTitle)
                    .put("levelXP", p.levelXP)
                    .put("currentGoalSentences", p.currentGoalSentences)
                    .put("difficulty", p.difficulty)
                    .put("userName", p.userName)
                    .put("nativeLanguage", p.nativeLanguage)
                    .put("targetLanguage", p.targetLanguage)
            )
        }

        val achievements = JSONArray()
        payload.achievements.forEach { a ->
            achievements.put(
                JSONObject()
                    .put("id", a.id)
                    .put("title", a.title)
                    .put("description", a.description)
                    .put("category", a.category)
                    .put("requirement", a.requirement)
                    .put("unlocked", a.unlocked)
                    .put("unlockDate", a.unlockDate ?: JSONObject.NULL)
            )
        }
        root.put("achievements", achievements)

        val challenges = JSONArray()
        payload.challenges.forEach { c ->
            challenges.put(
                JSONObject()
                    .put("monthStr", c.monthStr)
                    .put("targetSentences", c.targetSentences)
                    .put("completed", c.completed)
            )
        }
        root.put("challenges", challenges)

        val settings = JSONObject()
        payload.settings.forEach { (key, value) ->
            when (value) {
                is Boolean -> settings.put(key, JSONObject().put("t", "bool").put("v", value))
                is Int -> settings.put(key, JSONObject().put("t", "int").put("v", value))
                is Long -> settings.put(key, JSONObject().put("t", "long").put("v", value))
                is Float -> settings.put(key, JSONObject().put("t", "float").put("v", value.toDouble()))
                is String -> settings.put(key, JSONObject().put("t", "string").put("v", value))
                is Set<*> -> {
                    val arr = JSONArray()
                    value.forEach { if (it != null) arr.put(it.toString()) }
                    settings.put(key, JSONObject().put("t", "stringset").put("v", arr))
                }
                else -> Unit
            }
        }
        root.put("settings", settings)

        return root.toString(2)
    }

    /** Thrown when the file is not one of our exports, or is from a newer app version. */
    class BadBackupException(message: String) : Exception(message)

    fun decode(json: String): Payload {
        val root = try {
            JSONObject(json)
        } catch (e: Exception) {
            throw BadBackupException("This file is not a Bilingual Reader backup.")
        }
        val format = root.optInt("format", 0)
        if (format <= 0) throw BadBackupException("This file is not a Bilingual Reader backup.")
        if (format > FORMAT_VERSION) {
            throw BadBackupException("This backup was written by a newer version of the app (format $format). Update the app and try again.")
        }

        val groups = root.optJSONArray("groups").objects().map { o ->
            StoryGroup(
                id = o.optInt("id", 0),
                name = o.optString("name", ""),
                cloudId = o.optString("cloudId", com.example.model.newCloudId("grp")),
            )
        }
        val stories = root.optJSONArray("stories").objects().map { o ->
            Story(
                id = o.optInt("id", 0),
                groupId = o.optInt("groupId", 0),
                title = o.optString("title", ""),
                lastReadIndex = o.optInt("lastReadIndex", 0),
                language = o.optString("language", "Spanish"),
                translationLanguage = o.optString("translationLanguage", ""),
                cloudId = o.optString("cloudId", com.example.model.newCloudId("story")),
            )
        }
        val sentences = root.optJSONArray("sentences").objects().map { o ->
            SentenceCard(
                id = o.optInt("id", 0),
                storyId = o.optInt("storyId", 0),
                originalText = o.optString("originalText", ""),
                translatedText = o.optString("translatedText", ""),
                isSaved = o.optBoolean("isSaved", false),
                orderIndex = o.optInt("orderIndex", 0),
                cloudId = o.optString("cloudId", com.example.model.newCloudId("sent")),
            )
        }
        val logs = root.optJSONArray("activityLogs").objects().map { o ->
            ActivityLog(
                date = o.optString("date", ""),
                sentencesRead = o.optInt("sentencesRead", 0),
                cardsReviewed = o.optInt("cardsReviewed", 0),
                minutesSpent = o.optInt("minutesSpent", 0),
            )
        }.filter { it.date.isNotEmpty() }
        val progress = root.optJSONObject("progress")?.let { p ->
            UserProgress(
                id = p.optInt("id", 1),
                currentStreak = p.optInt("currentStreak", 0),
                longestStreak = p.optInt("longestStreak", 0),
                lastReadDate = p.optString("lastReadDate", ""),
                shieldsCount = p.optInt("shieldsCount", 0),
                levelTitle = p.optString("levelTitle", "Reader"),
                levelXP = p.optInt("levelXP", 0),
                currentGoalSentences = p.optInt("currentGoalSentences", 10),
                difficulty = p.optString("difficulty", "Intermediate"),
                userName = p.optString("userName", ""),
                nativeLanguage = p.optString("nativeLanguage", ""),
                targetLanguage = p.optString("targetLanguage", ""),
            )
        }
        val achievements = root.optJSONArray("achievements").objects().map { o ->
            Achievement(
                id = o.optString("id", ""),
                title = o.optString("title", ""),
                description = o.optString("description", ""),
                category = o.optString("category", "reading"),
                requirement = o.optInt("requirement", 0),
                unlocked = o.optBoolean("unlocked", false),
                unlockDate = if (o.isNull("unlockDate")) null else o.optString("unlockDate"),
            )
        }.filter { it.id.isNotEmpty() }
        val challenges = root.optJSONArray("challenges").objects().map { o ->
            MonthlyChallenge(
                monthStr = o.optString("monthStr", ""),
                targetSentences = o.optInt("targetSentences", 300),
                completed = o.optBoolean("completed", false),
            )
        }.filter { it.monthStr.isNotEmpty() }

        val settings = LinkedHashMap<String, Any?>()
        root.optJSONObject("settings")?.let { s ->
            s.keys().forEach { key ->
                val entry = s.optJSONObject(key) ?: return@forEach
                when (entry.optString("t", "")) {
                    "bool" -> settings[key] = entry.optBoolean("v", false)
                    "int" -> settings[key] = entry.optInt("v", 0)
                    "long" -> settings[key] = entry.optLong("v", 0L)
                    "float" -> settings[key] = entry.optDouble("v", 0.0).toFloat()
                    "string" -> settings[key] = entry.optString("v", "")
                    "stringset" -> {
                        val arr = entry.optJSONArray("v")
                        val set = LinkedHashSet<String>()
                        if (arr != null) for (i in 0 until arr.length()) set.add(arr.optString(i, ""))
                        settings[key] = set
                    }
                }
            }
        }

        return Payload(groups, stories, sentences, logs, progress, achievements, challenges, settings)
    }

    /** Writes the exported settings back, replacing the current ones. */
    fun applySettings(prefs: SharedPreferences, settings: Map<String, Any?>) {
        if (settings.isEmpty()) return
        val editor = prefs.edit()
        settings.forEach { (key, value) ->
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is String -> editor.putString(key, value)
                is Set<*> -> editor.putStringSet(key, value.mapNotNull { it?.toString() }.toSet())
                else -> Unit
            }
        }
        editor.apply()
    }

    private fun JSONArray?.objects(): List<JSONObject> {
        if (this == null) return emptyList()
        val out = ArrayList<JSONObject>(length())
        for (i in 0 until length()) {
            optJSONObject(i)?.let { out.add(it) }
        }
        return out
    }
}
