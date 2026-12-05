package com.example.util

/**
 * Search query for each interest label in the profile target language.
 * The 18 interest labels are the exact English labels from
 * PremiumOnboardingScreen ALL_INTERESTS. Phase 2 passes the profile
 * target language ISO code (e.g. "ru") so Wikipedia is searched with
 * the translated term instead of the raw English label.
 * Plain data table only: no network, no Android dependencies.
 */
object InterestQueries {
    private val QUERIES: Map<String, Map<String, String>> = mapOf(
        "Sports" to mapOf(
            "es" to "Deportes",
            "fr" to "Sports",
            "de" to "Sport",
            "it" to "Sport",
            "pt" to "Esportes",
            "ru" to "Спорт",
            "ar" to "الرياضة",
            "ja" to "スポーツ"
        ),
        "History" to mapOf(
            "es" to "Historia",
            "fr" to "Histoire",
            "de" to "Geschichte",
            "it" to "Storia",
            "pt" to "História",
            "ru" to "История",
            "ar" to "التاريخ",
            "ja" to "歴史"
        ),
        "Science" to mapOf(
            "es" to "Ciencia",
            "fr" to "Science",
            "de" to "Wissenschaft",
            "it" to "Scienza",
            "pt" to "Ciência",
            "ru" to "Наука",
            "ar" to "العلوم",
            "ja" to "科学"
        ),
        "Astronomy" to mapOf(
            "es" to "Astronomía",
            "fr" to "Astronomie",
            "de" to "Astronomie",
            "it" to "Astronomia",
            "pt" to "Astronomia",
            "ru" to "Астрономия",
            "ar" to "علم الفلك",
            "ja" to "天文学"
        ),
        "Technology" to mapOf(
            "es" to "Tecnología",
            "fr" to "Technologie",
            "de" to "Technologie",
            "it" to "Tecnologia",
            "pt" to "Tecnologia",
            "ru" to "Технологии",
            "ar" to "التكنولوجيا",
            "ja" to "テクノロジー"
        ),
        "Nature" to mapOf(
            "es" to "Naturaleza",
            "fr" to "Nature",
            "de" to "Natur",
            "it" to "Natura",
            "pt" to "Natureza",
            "ru" to "Природа",
            "ar" to "الطبيعة",
            "ja" to "自然"
        ),
        "Art" to mapOf(
            "es" to "Arte",
            "fr" to "Art",
            "de" to "Kunst",
            "it" to "Arte",
            "pt" to "Arte",
            "ru" to "Искусство",
            "ar" to "الفن",
            "ja" to "芸術"
        ),
        "Travel" to mapOf(
            "es" to "Viajes",
            "fr" to "Voyage",
            "de" to "Reisen",
            "it" to "Viaggi",
            "pt" to "Viagens",
            "ru" to "Путешествия",
            "ar" to "السفر",
            "ja" to "旅行"
        ),
        "Food" to mapOf(
            "es" to "Comida",
            "fr" to "Cuisine",
            "de" to "Essen",
            "it" to "Cibo",
            "pt" to "Comida",
            "ru" to "Еда",
            "ar" to "الطعام",
            "ja" to "食べ物"
        ),
        "Health" to mapOf(
            "es" to "Salud",
            "fr" to "Santé",
            "de" to "Gesundheit",
            "it" to "Salute",
            "pt" to "Saúde",
            "ru" to "Здоровье",
            "ar" to "الصحة",
            "ja" to "健康"
        ),
        "Music" to mapOf(
            "es" to "Música",
            "fr" to "Musique",
            "de" to "Musik",
            "it" to "Musica",
            "pt" to "Música",
            "ru" to "Музыка",
            "ar" to "الموسيقى",
            "ja" to "音楽"
        ),
        "Movies" to mapOf(
            "es" to "Películas",
            "fr" to "Cinéma",
            "de" to "Filme",
            "it" to "Film",
            "pt" to "Filmes",
            "ru" to "Фильмы",
            "ar" to "الأفلام",
            "ja" to "映画"
        ),
        "Space" to mapOf(
            "es" to "Espacio",
            "fr" to "Espace",
            "de" to "Weltraum",
            "it" to "Spazio",
            "pt" to "Espaço",
            "ru" to "Космос",
            "ar" to "الفضاء",
            "ja" to "宇宙"
        ),
        "Animals" to mapOf(
            "es" to "Animales",
            "fr" to "Animaux",
            "de" to "Tiere",
            "it" to "Animali",
            "pt" to "Animais",
            "ru" to "Животные",
            "ar" to "الحيوانات",
            "ja" to "動物"
        ),
        "Books" to mapOf(
            "es" to "Libros",
            "fr" to "Livres",
            "de" to "Bücher",
            "it" to "Libri",
            "pt" to "Livros",
            "ru" to "Книги",
            "ar" to "الكتب",
            "ja" to "本"
        ),
        "Economy" to mapOf(
            "es" to "Economía",
            "fr" to "Économie",
            "de" to "Wirtschaft",
            "it" to "Economia",
            "pt" to "Economia",
            "ru" to "Экономика",
            "ar" to "الاقتصاد",
            "ja" to "経済"
        ),
        "Culture" to mapOf(
            "es" to "Cultura",
            "fr" to "Culture",
            "de" to "Kultur",
            "it" to "Cultura",
            "pt" to "Cultura",
            "ru" to "Культура",
            "ar" to "الثقافة",
            "ja" to "文化"
        ),
        "Cars" to mapOf(
            "es" to "Autos",
            "fr" to "Voitures",
            "de" to "Autos",
            "it" to "Auto",
            "pt" to "Carros",
            "ru" to "Автомобили",
            "ar" to "السيارات",
            "ja" to "車"
        )
    )

    /**
     * Search query for [interest] in language [langIso] (e.g. "ru").
     * Falls back to the English label when the language is not in the
     * table or the interest is unknown.
     */
    fun queryFor(interest: String, langIso: String): String {
        return QUERIES[interest]?.get(langIso.lowercase()) ?: interest
    }
}
