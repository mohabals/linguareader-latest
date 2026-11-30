package com.example.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.io.Serializable
import java.util.UUID

fun newCloudId(prefix: String): String =
    "${prefix}_${UUID.randomUUID().toString().replace("-", "")}"

@Entity(tableName = "story_groups")
data class StoryGroup(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val cloudId: String = newCloudId("grp")
) : Serializable

@Entity(
    tableName = "stories",
    foreignKeys = [
        ForeignKey(
            entity = StoryGroup::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["groupId"]), Index(value = ["cloudId"])]
)
data class Story(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val groupId: Int,
    val title: String,
    val lastReadIndex: Int = 0,
    val language: String = "Spanish",
    val translationLanguage: String = "",
    val cloudId: String = newCloudId("story")
) : Serializable

@Entity(
    tableName = "sentences",
    foreignKeys = [
        ForeignKey(
            entity = Story::class,
            parentColumns = ["id"],
            childColumns = ["storyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["storyId"]), Index(value = ["cloudId"])]
)
data class SentenceCard(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val storyId: Int,
    val originalText: String,
    val translatedText: String,
    val isSaved: Boolean = false,
    val orderIndex: Int = 0,
    val cloudId: String = newCloudId("sent")
) : Serializable
