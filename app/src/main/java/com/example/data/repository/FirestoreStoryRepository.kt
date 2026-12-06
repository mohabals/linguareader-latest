package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.model.FirestoreStory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class FirestoreStoryRepository(private val context: Context) {
    private val TAG = "FirestoreStoryRepo"

    private val db: FirebaseFirestore? by lazy {
        try {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize configured Firestore", e)
            null
        }
    }

    // Lab: when BuildConfig.IS_LAB_BUILD is true, Firebase is OFF. Never
    // call FirebaseAuth/Firestore in the lab; isSignedIn() returns false so
    // every method falls back to the local curated catalog. The lab must
    // never read or write the production Firestore.
    private fun isSignedIn(): Boolean {
        if (BuildConfig.IS_LAB_BUILD) return false
        return try {
            FirebaseAuth.getInstance().currentUser != null
        } catch (e: Exception) {
            false
        }
    }

    private val lastSnapshots = mutableMapOf<String, DocumentSnapshot>()
    private val lastOffsetMap = mutableMapOf<String, Int>()

    fun clearPaginationCache() {
        lastSnapshots.clear()
        lastOffsetMap.clear()
    }

    private val curatedFallbackCatalog: List<FirestoreStory> by lazy {
        generateCuratedFallbackCatalog()
    }

    private fun DocumentSnapshot.toSafeFirestoreStory(): FirestoreStory? {
        return try {
            val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
            val obj = toObject(
                FirestoreStory::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return null
            obj.copy(
                storyId = id,
                readingTimeMinutes = (data["readingTimeMinutes"] as? Number)?.toInt() ?: obj.readingTimeMinutes,
                wordCount = (data["wordCount"] as? Number)?.toInt() ?: obj.wordCount,
                trendingScore = (data["trendingScore"] as? Number)?.toDouble() ?: obj.trendingScore,
                readCount = (data["readCount"] as? Number)?.toLong() ?: obj.readCount
            )
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getLatestStories(
        limit: Long = 10,
        resetPage: Boolean = false
    ): List<FirestoreStory> = withContext(Dispatchers.IO) {
        val cacheKey = "latest"
        if (resetPage) {
            lastSnapshots.remove(cacheKey)
            lastOffsetMap.remove(cacheKey)
        }

        val firestoreDb = db
        if (firestoreDb != null && isSignedIn()) {
            try {
                var query = firestoreDb.collection("stories")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(limit)

                val lastSnapshot = lastSnapshots[cacheKey]
                if (lastSnapshot != null && !resetPage) {
                    query = query.startAfter(lastSnapshot)
                }

                val snapshot = query.get().await()
                if (!snapshot.isEmpty) {
                    val list = snapshot.documents.mapNotNull { it.toSafeFirestoreStory() }
                    lastSnapshots[cacheKey] = snapshot.documents.last()
                    if (list.isNotEmpty()) return@withContext list
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Falling back to built-in curated catalog: ${e.message}")
            }
        }

        val offset = if (resetPage) 0 else (lastOffsetMap[cacheKey] ?: 0)
        val listResult = curatedFallbackCatalog.sortedByDescending { it.createdAt }
            .drop(offset)
            .take(limit.toInt())
        if (listResult.isNotEmpty()) {
            lastOffsetMap[cacheKey] = offset + listResult.size
        }
        listResult
    }

    suspend fun getFeaturedStories(limit: Int = 3): List<FirestoreStory> = withContext(Dispatchers.IO) {
        val firestoreDb = db
        if (firestoreDb != null && isSignedIn()) {
            try {
                val snapshot = firestoreDb.collection("stories")
                    .whereEqualTo("featured", true)
                    .limit(limit.toLong())
                    .get()
                    .await()
                if (!snapshot.isEmpty) {
                    val list = snapshot.documents.mapNotNull { it.toSafeFirestoreStory() }
                    if (list.isNotEmpty()) return@withContext list
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Featured fallback: ${e.message}")
            }
        }
        curatedFallbackCatalog.filter { it.featured }.take(limit)
    }

    suspend fun getStoriesByCategory(
        category: String,
        limit: Long = 10,
        resetPage: Boolean = false
    ): List<FirestoreStory> = withContext(Dispatchers.IO) {
        val cacheKey = "cat_$category"
        if (resetPage) {
            lastSnapshots.remove(cacheKey)
            lastOffsetMap.remove(cacheKey)
        }

        val firestoreDb = db
        if (firestoreDb != null && isSignedIn()) {
            try {
                var query = firestoreDb.collection("stories")
                    .whereEqualTo("category", category)
                    .limit(limit)
                val lastSnapshot = lastSnapshots[cacheKey]
                if (lastSnapshot != null && !resetPage) {
                    query = query.startAfter(lastSnapshot)
                }
                val snapshot = query.get().await()
                if (!snapshot.isEmpty) {
                    val list = snapshot.documents.mapNotNull { it.toSafeFirestoreStory() }
                    lastSnapshots[cacheKey] = snapshot.documents.last()
                    if (list.isNotEmpty()) return@withContext list
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Category fallback: ${e.message}")
            }
        }

        val offset = if (resetPage) 0 else (lastOffsetMap[cacheKey] ?: 0)
        val listResult = curatedFallbackCatalog
            .filter { it.category.equals(category, ignoreCase = true) }
            .sortedByDescending { it.createdAt }
            .drop(offset)
            .take(limit.toInt())
        if (listResult.isNotEmpty()) {
            lastOffsetMap[cacheKey] = offset + listResult.size
        }
        listResult
    }

    suspend fun getStoriesByLanguage(
        language: String,
        limit: Long = 10,
        resetPage: Boolean = false
    ): List<FirestoreStory> = withContext(Dispatchers.IO) {
        val cacheKey = "lang_$language"
        if (resetPage) {
            lastSnapshots.remove(cacheKey)
            lastOffsetMap.remove(cacheKey)
        }

        val firestoreDb = db
        if (firestoreDb != null && isSignedIn()) {
            try {
                var query = firestoreDb.collection("stories")
                    .whereEqualTo("language", language)
                    .limit(limit)
                val lastSnapshot = lastSnapshots[cacheKey]
                if (lastSnapshot != null && !resetPage) {
                    query = query.startAfter(lastSnapshot)
                }
                val snapshot = query.get().await()
                if (!snapshot.isEmpty) {
                    val list = snapshot.documents.mapNotNull { it.toSafeFirestoreStory() }
                    lastSnapshots[cacheKey] = snapshot.documents.last()
                    if (list.isNotEmpty()) return@withContext list
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Language fallback: ${e.message}")
            }
        }

        val offset = if (resetPage) 0 else (lastOffsetMap[cacheKey] ?: 0)
        val listResult = curatedFallbackCatalog
            .filter {
                it.language.equals(language, ignoreCase = true) ||
                    it.tags.any { tag -> tag.equals(language, ignoreCase = true) }
            }
            .sortedByDescending { it.createdAt }
            .drop(offset)
            .take(limit.toInt())
        if (listResult.isNotEmpty()) {
            lastOffsetMap[cacheKey] = offset + listResult.size
        }
        listResult
    }

    suspend fun searchStories(
        keyword: String,
        limit: Long = 10,
        resetPage: Boolean = false
    ): List<FirestoreStory> = withContext(Dispatchers.IO) {
        val cacheKey = "search_$keyword"
        if (resetPage) {
            lastSnapshots.remove(cacheKey)
            lastOffsetMap.remove(cacheKey)
        }

        val queryWord = keyword.lowercase().trim()
        if (queryWord.isEmpty()) return@withContext getLatestStories(limit, resetPage)

        val offset = if (resetPage) 0 else (lastOffsetMap[cacheKey] ?: 0)
        val listResult = curatedFallbackCatalog
            .filter {
                it.title.lowercase().contains(queryWord) ||
                    it.description.lowercase().contains(queryWord) ||
                    it.category.lowercase().contains(queryWord) ||
                    it.language.lowercase().contains(queryWord) ||
                    it.tags.any { tag -> tag.lowercase().contains(queryWord) }
            }
            .sortedByDescending { it.createdAt }
            .drop(offset)
            .take(limit.toInt())
        if (listResult.isNotEmpty()) {
            lastOffsetMap[cacheKey] = offset + listResult.size
        }
        listResult
    }

    suspend fun getTrendingStories(limit: Int = 5): List<FirestoreStory> = withContext(Dispatchers.IO) {
        val firestoreDb = db
        if (firestoreDb != null && isSignedIn()) {
            try {
                val snapshot = firestoreDb.collection("stories")
                    .orderBy("trendingScore", Query.Direction.DESCENDING)
                    .limit(limit.toLong())
                    .get()
                    .await()
                if (!snapshot.isEmpty) {
                    val list = snapshot.documents.mapNotNull { it.toSafeFirestoreStory() }
                    if (list.isNotEmpty()) return@withContext list
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Trending fallback: ${e.message}")
            }
        }
        curatedFallbackCatalog.sortedByDescending { it.trendingScore }.take(limit)
    }

    suspend fun getRecommendedStories(
        targetLang: String,
        difficulty: String,
        limit: Int = 5
    ): List<FirestoreStory> = withContext(Dispatchers.IO) {
        val firestoreDb = db
        if (firestoreDb != null && isSignedIn()) {
            try {
                val snapshot = firestoreDb.collection("stories")
                    .whereEqualTo("language", targetLang)
                    .whereEqualTo("difficulty", difficulty)
                    .limit(limit.toLong())
                    .get()
                    .await()
                if (!snapshot.isEmpty) {
                    val list = snapshot.documents.mapNotNull { it.toSafeFirestoreStory() }
                    if (list.isNotEmpty()) return@withContext list
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Recommended fallback: ${e.message}")
            }
        }
        curatedFallbackCatalog
            .filter {
                it.language.equals(targetLang, ignoreCase = true) &&
                    it.difficulty.equals(difficulty, ignoreCase = true)
            }
            .take(limit)
            .ifEmpty {
                curatedFallbackCatalog.filter { it.language.equals(targetLang, ignoreCase = true) }
                    .take(limit)
            }
            .ifEmpty { curatedFallbackCatalog.take(limit) }
    }

    private fun generateCuratedFallbackCatalog(): List<FirestoreStory> {
        val categories = listOf("Daily Life", "Adventure", "History", "Mystery", "Science Fiction", "Technology")
        val languages = listOf("Spanish", "Russian", "Italian", "German", "French", "Japanese", "English")
        val difficulties = listOf("Beginner", "Elementary", "Intermediate", "Advanced")

        val contentVault = mapOf(
            "Spanish" to """
                Ayer fui al mercado principal de la ciudad. | Yesterday I went to the city's main market.
                Compré deliciosas manzanas rojas y plátanos frescos. | I bought delicious red apples and fresh bananas.
                El vendedor era un hombre muy amable del pueblo. | The seller was a very friendly village man.
                Hablamos sobre el clima cálido de esta semana. | We talked about the warm weather this week.
                Luego, tomé un café capuchino en la esquina. | Then, I had a cappuccino at the corner cafe.
                La vida en esta ciudad vieja es pacífica y hermosa. | Life in this old city is peaceful and beautiful.
            """.trimIndent(),
            "Russian" to """
                Сегодня прекрасный солнечный день в Санкт-Петербурге. | Today is a beautiful sunny day in St. Petersburg.
                Я решил прогуляться вдоль реки Невы. | I decided to take a walk along the Neva river.
                Множество кораблей плыли по спокойной воде. | Many ships sailed along the calm water.
                В воздухе чувствовался свежий морской бриз. | A fresh sea breeze could be felt in the air.
                В кафе у моста я заказал горячие блины со сметаной. | At a cafe near the bridge I ordered hot blinis with sour cream.
            """.trimIndent(),
            "Italian" to """
                Roma è una delle città più affascinanti del mondo intero. | Rome is one of the most fascinating cities in the whole world.
                Camminando per le strade antiche, si respira la vera storia. | Walking through ancient streets, you breathe in real history.
                Ho preso un delizioso gelato alla vaniglia e pistacchio. | I had a delicious vanilla and pistachio gelato.
                La gente del posto si riunisce sempre nelle grandi piazze. | Local people always gather in the grand squares.
            """.trimIndent(),
            "German" to """
                Der Schwarzwald ist bekannt für seine dichten, grünen Tannenwälder. | The Black Forest is known for its dense green pine forests.
                Ein schmaler Pfad führte uns tief in die unberührte Natur. | A narrow path led us deep into untouched nature.
                Man konnte das leise Rauschen eines Bergbachs in der Ferne hören. | One could hear the soft rushing of a mountain stream in the distance.
                Die Luft war kühl, klar und roch frisch nach Harz. | The air was cool, clear, and smelled fresh of pine resin.
            """.trimIndent(),
            "French" to """
                Le matin, j'aime acheter un croissant chaud à la boulangerie. | In the morning, I like to buy a warm croissant at the bakery.
                Le parfum du pain qui sort du four est merveilleux. | The scent of bread coming out of the oven is wonderful.
                Je marche le long de la Seine pour aller travailler. | I walk along the Seine to go to work.
                Les Parisiens boivent leur espresso en terrasse. | Parisians drink their espresso on the terrace.
            """.trimIndent(),
            "Japanese" to """
                京都の古い通りをゆっくりと歩くのが大好きです。 | I love walking slowly through the old streets of Kyoto.
                春には美しい桜の花が咲き誇ります。 | In spring, beautiful cherry blossoms bloom magnificently.
                茶室で温かいお抹茶と和菓子をいただきました。 | I enjoyed warm matcha and traditional sweets at a tea house.
                本当に心が穏やかになる一日でした。 | It was truly a day that calms the heart.
            """.trimIndent(),
            "English" to """
                A light rain began to fall over the hills of Yorkshire. | Una ligera lluvia comenzó a caer sobre las colinas de Yorkshire.
                The old brick cottage looked cozy by the fireside. | La vieja cabaña de ladrillo lucía acogedora junto al fuego.
                We brewed a fresh pot of herbal chamomile tea. | Preparamos una tetera fresca de té de manzanilla.
                Sitting by the window, the world outside looked silent and calm. | Sentados junto a la ventana, el mundo exterior parecía silencioso y calmo.
            """.trimIndent(),
            "Arabic" to """
                كان يا ما كان في قديم الزمان مدينة تنبض بالحياة والألوان في الأندلس. | Once upon a time, there was a city pulsing with life and colors in Andalusia.
                تفوح من أزقتها القديمة رائحة الياسمين والقهوة العربية الأصيلة. | The scent of jasmine and authentic Arabic coffee wafted through its ancient alleys.
                كان المسافرون يجتمعون تحت ظل الأشجار العالية ليتبادلوا الحكايات. | Travelers would gather under the shade of tall trees to share tales.
                العلم نور والجهل ظلام، وتجربة الشعوب تنير العقول الخالدة. | Knowledge is light and ignorance is darkness, and the experience of peoples enlightens timeless minds.
                تلك هي أسرار القصور العريقة وقاعات اللآلئ في الحمراء. | That is the secrets of ancient palaces and pearl halls in Alhambra.
            """.trimIndent()
        )

        val storyPool = mutableListOf<FirestoreStory>()
        storyPool.add(
            FirestoreStory(
                storyId = "featured_editorial_1",
                title = "Secrets of the Alhambra",
                description = "Uncover the hidden whispering gardens and architectural marvels of Moorish Granada.",
                content = contentVault["Arabic"] ?: "",
                language = "Arabic",
                category = "History",
                difficulty = "Intermediate",
                tags = listOf("history", "alhambra", "granada", "gardens", "travel", "arabic"),
                coverImageUrl = "https://images.unsplash.com/photo-1596436889106-be35e843f974?w=800&auto=format&fit=crop",
                readingTimeMinutes = 8,
                wordCount = 120,
                createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 2,
                updatedAt = System.currentTimeMillis(),
                published = true,
                featured = true,
                trendingScore = 0.98,
                readCount = 4200
            )
        )
        storyPool.add(
            FirestoreStory(
                storyId = "featured_editorial_2",
                title = "Silent Waters of the Neva",
                description = "A poetic journey through the historic canals of Petersburg during the White Nights.",
                content = contentVault["Russian"] ?: "",
                language = "Russian",
                category = "Daily Life",
                difficulty = "Beginner",
                tags = listOf("russian", "neva", "petersburg", "poetry", "nature"),
                coverImageUrl = "https://images.unsplash.com/photo-1548834925-e40f9fc53cc9?w=800&auto=format&fit=crop",
                readingTimeMinutes = 6,
                wordCount = 100,
                createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 5,
                updatedAt = System.currentTimeMillis(),
                published = true,
                featured = true,
                trendingScore = 0.94,
                readCount = 1800
            )
        )

        val titles = listOf(
            "The Mountain Shelter", "Forgotten Clocktower", "Evening Coffee Ritual",
            "Midnight Express Train", "Voyage to Andromeda", "Shadows of Rome",
            "The Secret Bakery", "Legend of the Samurai", "The Whispering Fir Trees",
            "Rainy Day in Toulouse", "Neon Tokyo Trails", "Galactic Pioneers",
            "Tale of Two Cities", "Lost in Granada", "Enchanted Library",
            "Gothic Cathedral Echoes", "A Quiet Meadow Journey", "Cyberpunk Cipher Notes"
        )
        val descList = listOf(
            "A serene journey high into Alpine winds and warm woodsmoke.",
            "Time stands still inside a mechanical clocktower built a century ago.",
            "How morning coffee rituals connect neighborhoods across sunlit cafes.",
            "A mysterious passenger boards an overnight train under quiet station lamps.",
            "An exploration crew detects harmonic signals from a distant star system.",
            "Wandering through sunlit marble archways near the Roman Forum.",
            "Crisp baguettes and warm croissants in a quiet village bakery.",
            "An old scroll preserves lessons on calm discipline and focus.",
            "Walking beneath towering fir trees through peaceful German valleys.",
            "Raindrops tapping softly on limestone rooftops in southern France.",
            "Lantern reflections shimmer across wet cobblestone streets in Kyoto.",
            "Charting orbital anomalies beside Saturn's icy rings.",
            "Parallel lives cross paths on historic cobblestone boulevards.",
            "Vibrant ceramics and guitar chords drifting from Andalusian courtyards.",
            "Leather-bound editions preserve forgotten bilingual manuscripts.",
            "Choir harmonies echo beneath soaring stained-glass arches.",
            "Resting beside emerald meadows as afternoon clouds drift by.",
            "An engineer traces encrypted packets across city fiber networks."
        )
        val covers = listOf(
            "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1509198397868-475647b2a1e5?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1501339847302-ac426a4a7cbb?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1474487548417-781cb71495f3?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1451187580459-43490279c0fa?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1552832230-c0197dd311b5?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1509440159596-0249088772ff?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1524413840807-0c3cb6fa808d?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1441974231531-c6227db76b6e?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1511216113906-8f57bb83e776?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1503899036084-c55cdd92da26?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1506703719100-a0f3a48c0f86?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1448375240586-882707db888b?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1539650116574-8efeb43e2750?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1521587760476-6c12a4b040da?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1547483238-f400e65ccd56?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1500382017468-9049fed747ef?w=500&auto=format&fit=crop",
            "https://images.unsplash.com/photo-1526374965328-7f61d4dc18c5?w=500&auto=format&fit=crop"
        )

        for (i in titles.indices) {
            val cat = categories[i % categories.size]
            val lang = languages[i % languages.size]
            val diff = difficulties[i % difficulties.size]
            storyPool.add(
                FirestoreStory(
                    storyId = "simulated_story_${i + 1}",
                    title = titles[i],
                    description = descList[i],
                    content = contentVault[lang] ?: "Hello World | Hola Mundo\nThis is a calm story. | Esta es una historia tranquila.",
                    language = lang,
                    category = cat,
                    difficulty = diff,
                    tags = listOf(cat.lowercase(), lang.lowercase(), "reading", "vocabulary"),
                    coverImageUrl = covers[i % covers.size],
                    readingTimeMinutes = 3 + (i * 2) % 10,
                    wordCount = 80 + i * 20,
                    createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 24 * (i + 1),
                    updatedAt = System.currentTimeMillis(),
                    published = true,
                    featured = false,
                    trendingScore = 0.2 + (i * 0.04),
                    readCount = 100L + (i * 120)
                )
            )
        }
        return storyPool
    }
}
