package com.example.data

object DefaultReciters {
    private val ALL_114_SURAHS: List<Long> = (1L..114L).toList()

    val seededReciters: List<Reciter> = listOf(
        Reciter(
            id = "reciter_alafasy",
            name = "Mishary Rashid Alafasy",
            arabicName = "مشاري راشد العفاسي",
            country = "Kuwait",
            bio = "Imam of the Grand Mosque in Kuwait, celebrated worldwide for serene, melodious Murattal recitation.",
            serverBaseUrl = "https://server8.mp3quran.net/afs/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 0L,
            published = true
        ),
        Reciter(
            id = "reciter_yasser",
            name = "Yasser Al-Dosari",
            arabicName = "ياسر الدوسري",
            country = "Saudi Arabia",
            bio = "Imam of Masjid al-Haram in Makkah, renowned for deeply moving tonal control and emotional clarity.",
            serverBaseUrl = "https://server11.mp3quran.net/yasser/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 1L,
            published = true
        ),
        Reciter(
            id = "reciter_maher",
            name = "Maher Al-Muaiqly",
            arabicName = "ماهر المعيقلي",
            country = "Saudi Arabia",
            bio = "Imam of Masjid al-Haram in Makkah, known for tranquil, steady pacing ideal for contemplation and focus.",
            serverBaseUrl = "https://server12.mp3quran.net/maher/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 2L,
            published = true
        ),
        Reciter(
            id = "reciter_qatami",
            name = "Nasser Al-Qatami",
            arabicName = "ناصر القطامي",
            country = "Saudi Arabia",
            bio = "Distinguished Qari from Riyadh with resonant, heartfelt recitation across the full Mushaf.",
            serverBaseUrl = "https://server6.mp3quran.net/qtm/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 3L,
            published = true
        ),
        Reciter(
            id = "reciter_ghamdi",
            name = "Saad Al-Ghamdi",
            arabicName = "سعد الغامدي",
            country = "Saudi Arabia",
            bio = "Former Imam of Masjid an-Nabawi in Madinah, beloved for crystal-clear Tajweed and measured cadence.",
            serverBaseUrl = "https://server7.mp3quran.net/s_gmd/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 4L,
            published = true
        ),
        Reciter(
            id = "reciter_abkar",
            name = "Idris Abkar",
            arabicName = "إدريس أبكر",
            country = "Saudi Arabia",
            bio = "Imam of Sheikh Zayed Grand Mosque, known for soul-stirring Night Prayer recitations.",
            serverBaseUrl = "https://server6.mp3quran.net/abkr/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 5L,
            published = true
        ),
        Reciter(
            id = "reciter_kurdi",
            name = "Raad Mohammad Al-Kurdi",
            arabicName = "رعد محمد الكردي",
            country = "Iraq",
            bio = "Contemporary Kurdish Qari admired for expressive Maqamat and soothing midnight recitations.",
            serverBaseUrl = "https://server6.mp3quran.net/kurdi/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 6L,
            published = true
        ),
        Reciter(
            id = "reciter_sudais",
            name = "Abdul Rahman Al-Sudais",
            arabicName = "عبد الرحمن السديس",
            country = "Saudi Arabia",
            bio = "Chief Imam of the Grand Mosque in Makkah with an iconic voice heard across generations.",
            serverBaseUrl = "https://server11.mp3quran.net/sds/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 7L,
            published = true
        ),
        Reciter(
            id = "reciter_shuraim",
            name = "Saud Al-Shuraim",
            arabicName = "سعود الشريم",
            country = "Saudi Arabia",
            bio = "Long-serving Imam of Masjid al-Haram known for crisp articulation and classic Hijazi style.",
            serverBaseUrl = "https://server7.mp3quran.net/shur/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 8L,
            published = true
        ),
        Reciter(
            id = "reciter_ajmi",
            name = "Ahmed Al-Ajmi",
            arabicName = "أحمد العجمي",
            country = "Saudi Arabia",
            bio = "Renowned Qari from Khobar with warm timbre and meditative recitation.",
            serverBaseUrl = "https://server10.mp3quran.net/ajm/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 9L,
            published = true
        ),
        Reciter(
            id = "reciter_abbad",
            name = "Fares Abbad",
            arabicName = "فارس عباد",
            country = "Yemen",
            bio = "Yemeni reciter famed for deep, gentle vocal resonance and precision in Tajweed.",
            serverBaseUrl = "https://server8.mp3quran.net/frs_a/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 10L,
            published = true
        ),
        Reciter(
            id = "reciter_basit",
            name = "Abdul Basit Abdul Samad",
            arabicName = "عبد الباسط عبد الصمد",
            country = "Egypt",
            bio = "Legendary Egyptian master of Tajweed whose timeless Murattal and Mujawwad recordings inspire millions.",
            serverBaseUrl = "https://server7.mp3quran.net/basit/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 11L,
            published = true
        ),
        Reciter(
            id = "reciter_balushi",
            name = "Hazza Al-Balushi",
            arabicName = "هزاع البلوشي",
            country = "Oman",
            bio = "Omani reciter whose delicate, tranquil voice brings calm to late-night study and reflection.",
            serverBaseUrl = "https://server11.mp3quran.net/hazza/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 12L,
            published = true
        ),
        Reciter(
            id = "reciter_salimi",
            name = "Mansour Al-Salimi",
            arabicName = "منصور السالمي",
            country = "Saudi Arabia",
            bio = "Beloved reciter and speaker whose gentle, reflective tone touches hearts across the globe.",
            serverBaseUrl = "https://cdn.mp3quran.net/audio/mansour-salimi/r1/",
            availableSurahs = ALL_114_SURAHS,
            orderIndex = 13L,
            published = true
        )
    )

    val seededStories: List<StoryEpisode> = listOf(
        StoryEpisode(
            id = "story_musa_patience",
            title = "Prophet Musa (AS) & The Sanctuary of Trust",
            speaker = "Sakinah Reflections",
            category = "Prophet Stories",
            mediaType = "AUDIO",
            mediaUrl = "https://server8.mp3quran.net/afs/028.mp3",
            description = "A contemplative journey through the patience of Musa (AS) at Madyan and the timeless lesson of trusting Allah when the path ahead seems unseen.",
            durationLabel = "18 min",
            published = true
        ),
        StoryEpisode(
            id = "story_yusuf_mercy",
            title = "Surah Yusuf: Light After Long Waiting",
            speaker = "Dr. Tariq Al-Mansoor",
            category = "Prophet Stories",
            mediaType = "VIDEO",
            mediaUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
            description = "Exploring the emotional arc of Prophet Yusuf (AS) and Yaqub (AS), and how beautiful patience (Sabr Jamil) transforms grief into clarity.",
            durationLabel = "12 min",
            published = true
        ),
        StoryEpisode(
            id = "story_night_sakinah",
            title = "Cultivating Sakinah in a Restless World",
            speaker = "Ustadha Amina Kareem",
            category = "Reflections",
            mediaType = "AUDIO",
            mediaUrl = "https://server11.mp3quran.net/hazza/093.mp3",
            description = "Practical prophetic habits for quiet mornings, mindful dhikr, and establishing stillness inside the heart.",
            durationLabel = "9 min",
            published = true
        )
    )

    val seededStorySeries: List<StorySeries> = listOf(
        StorySeries(
            id = "series_yunus",
            title = "Yunus (A.S.)",
            seriesType = "Story",
            narrator = "Sakinah Reflections",
            coverUrl = null,
            description = "Journey through the timeless story of Prophet Yunus (A.S.), from the bustling city of Nineveh to the depths of the ocean, and discover how sincere turning back to Allah opens doors of mercy even in the darkest nights.",
            defaultBackgroundUrl = null,
            published = true
        ),
        StorySeries(
            id = "series_musa_journey",
            title = "Musa (A.S.) & Patience",
            seriesType = "Story",
            narrator = "Dr. Tariq Al-Mansoor",
            coverUrl = null,
            description = "A multi-chapter reflection on the early trials of Prophet Musa (A.S.), his sanctuary in Madyan, and the quiet strength of unwavering trust in Allah.",
            defaultBackgroundUrl = null,
            published = true
        ),
        StorySeries(
            id = "series_sakinah_podcast",
            title = "Midnight Sakinah Podcast",
            seriesType = "Podcast",
            narrator = "Ustadha Amina Kareem",
            coverUrl = null,
            description = "Calm evening conversations on prophetic serenity, mindful dhikr, overcoming anxiety, and anchoring the heart in daily Quranic contemplation.",
            defaultBackgroundUrl = null,
            published = true
        )
    )

    val seededSeriesEpisodes: List<SeriesEpisode> = listOf(
        SeriesEpisode(
            id = "ep_yunus_1",
            seriesId = "series_yunus",
            episodeNumber = 1L,
            title = "Episode 1",
            coverUrl = null,
            audioUrl = "https://server8.mp3quran.net/afs/010.mp3",
            durationLabel = "7 min",
            orderIndex = 0L,
            published = true
        ),
        SeriesEpisode(
            id = "ep_yunus_2",
            seriesId = "series_yunus",
            episodeNumber = 2L,
            title = "Episode 2",
            coverUrl = null,
            audioUrl = "https://server8.mp3quran.net/afs/021.mp3",
            durationLabel = "9 min",
            orderIndex = 1L,
            published = true
        ),
        SeriesEpisode(
            id = "ep_yunus_3",
            seriesId = "series_yunus",
            episodeNumber = 3L,
            title = "Episode 3",
            coverUrl = null,
            audioUrl = "https://server8.mp3quran.net/afs/037.mp3",
            durationLabel = "8 min",
            orderIndex = 2L,
            published = true
        ),
        SeriesEpisode(
            id = "ep_musa_1",
            seriesId = "series_musa_journey",
            episodeNumber = 1L,
            title = "Episode 1: The Sanctuary of Madyan",
            coverUrl = null,
            audioUrl = "https://server8.mp3quran.net/afs/028.mp3",
            durationLabel = "11 min",
            orderIndex = 0L,
            published = true
        ),
        SeriesEpisode(
            id = "ep_musa_2",
            seriesId = "series_musa_journey",
            episodeNumber = 2L,
            title = "Episode 2: The Call at Mount Tur",
            coverUrl = null,
            audioUrl = "https://server11.mp3quran.net/yasser/020.mp3",
            durationLabel = "14 min",
            orderIndex = 1L,
            published = true
        ),
        SeriesEpisode(
            id = "ep_podcast_1",
            seriesId = "series_sakinah_podcast",
            episodeNumber = 1L,
            title = "Episode 1: Cultivating Quiet Mornings",
            coverUrl = null,
            audioUrl = "https://server11.mp3quran.net/hazza/093.mp3",
            durationLabel = "6 min",
            orderIndex = 0L,
            published = true
        ),
        SeriesEpisode(
            id = "ep_podcast_2",
            seriesId = "series_sakinah_podcast",
            episodeNumber = 2L,
            title = "Episode 2: Stillness After Hardship",
            coverUrl = null,
            audioUrl = "https://server11.mp3quran.net/hazza/094.mp3",
            durationLabel = "5 min",
            orderIndex = 1L,
            published = true
        )
    )

    val seededBackgroundVideos: List<BackgroundVideo> = listOf(
        BackgroundVideo(
            id = "bg_preset_sanctuary",
            title = "Midnight Sanctuary Courtyard",
            videoUrl = "",
            presetKey = "SANCTUARY_NIGHT",
            published = true
        ),
        BackgroundVideo(
            id = "bg_preset_ocean",
            title = "Starlit Ocean Mist",
            videoUrl = "",
            presetKey = "OCEAN_MIST",
            published = true
        ),
        BackgroundVideo(
            id = "bg_preset_aurora",
            title = "Obsidian Aurora Flow",
            videoUrl = "",
            presetKey = "AURORA_FLOW",
            published = true
        )
    )

    fun resolvePlayableTracks(
        reciter: Reciter,
        manualSurahs: List<ManualSurah>
    ): List<PlayableSurahTrack> {
        val base = reciter.serverBaseUrl.trim().let {
            if (it.isNotEmpty() && !it.endsWith("/")) "$it/" else it
        }
        val tracks = mutableListOf<PlayableSurahTrack>()

        if (base.isNotEmpty()) {
            reciter.availableSurahs
                .map { it.toInt() }
                .filter { it in 1..114 }
                .distinct()
                .sorted()
                .forEach { num ->
                    val info = SurahCatalog.getByNumber(num)
                    val padded = num.toString().padStart(3, '0')
                    tracks.add(
                        PlayableSurahTrack(
                            trackId = "${reciter.id}_srv_$num",
                            reciterId = reciter.id,
                            reciterName = reciter.name,
                            reciterArabicName = reciter.arabicName,
                            surahInfo = info,
                            audioUrl = "$base$padded.mp3",
                            isManualUpload = false
                        )
                    )
                }
        }

        val publishedManuals = manualSurahs
            .filter { it.reciterId == reciter.id && it.published && it.surahNumber in 1L..114L }
            .sortedBy { it.surahNumber }

        publishedManuals.forEach { manual ->
            val info = SurahCatalog.getByNumber(manual.surahNumber.toInt())
            tracks.add(
                PlayableSurahTrack(
                    trackId = "manual_${manual.id}",
                    reciterId = reciter.id,
                    reciterName = reciter.name,
                    reciterArabicName = reciter.arabicName,
                    surahInfo = info,
                    audioUrl = manual.audioUrl,
                    isManualUpload = true,
                    customTitle = manual.title,
                    durationLabel = manual.durationLabel
                )
            )
        }

        return tracks.sortedWith(compareBy({ it.surahInfo.number }, { it.isManualUpload }))
    }

    fun countDistinctAvailableSurahs(
        reciter: Reciter,
        manualSurahs: List<ManualSurah>
    ): Int {
        val serverNums = if (reciter.serverBaseUrl.isNotBlank()) {
            reciter.availableSurahs.map { it.toInt() }.filter { it in 1..114 }
        } else {
            emptyList()
        }
        val manualNums = manualSurahs
            .filter { it.reciterId == reciter.id && it.published }
            .map { it.surahNumber.toInt() }
            .filter { it in 1..114 }
        return (serverNums + manualNums).distinct().size
    }
}
