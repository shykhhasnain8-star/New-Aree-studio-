package com.example.data

/**
 * Default Aree presets.
 * Note: No pre-existing Fajr/Zuhr/Asr messages existed in the imported repository,
 * so clean respectful prayer reminders and playful, caring, affectionate Areesha-inspired
 * defaults are provided for the user to freely edit and customize.
 */
object DefaultPresets {
    fun presets(): List<MessagePresetCategory> = listOf(
        MessagePresetCategory(
            id = "preset_fajr",
            name = "Fajr (Respectful)",
            respectful = true,
            messages = listOf(
                "Assalamu Alaikum — it is time for Fajr. May your morning be blessed with barakah and peace.",
                "Fajr has begun. Rise gently for prayer and begin the day with Allah's remembrance.",
                "Time for Fajr prayer. Two serene rak'ahs before sunrise bring light to the whole day."
            )
        ),
        MessagePresetCategory(
            id = "preset_zuhr",
            name = "Zuhr (Respectful)",
            respectful = true,
            messages = listOf(
                "It is time for Zuhr. Pause your day for a calm moment of prayer and gratitude.",
                "Zuhr reminder — step away for a few minutes and reconnect your heart with Allah.",
                "Time for Zuhr salah. May ease and clarity fill the rest of your afternoon."
            )
        ),
        MessagePresetCategory(
            id = "preset_asr",
            name = "Asr (Respectful)",
            respectful = true,
            messages = listOf(
                "Assalamu Alaikum — Asr time is here. Take a gentle pause for prayer.",
                "Time for Asr salah. Keep your afternoon grounded in peace and remembrance.",
                "Asr reminder — do not rush past this blessed hour of prayer."
            )
        ),
        MessagePresetCategory(
            id = "preset_maghrib_isha",
            name = "Maghrib & Isha",
            respectful = true,
            messages = listOf(
                "Time to pause in gratitude as the day settles — pray calmly and make du'a.",
                "A peaceful reminder for prayer. End your evening with stillness and thankful du'a.",
                "May your prayer bring serenity, forgiveness, and warmth to your heart tonight."
            )
        ),
        MessagePresetCategory(
            id = "preset_wakeup",
            name = "Wake-up (Sweet & Teasing)",
            respectful = false,
            messages = listOf(
                "Uth jao janab, ab aur bahane nahi chalenge — the morning is waiting for u.",
                "Good morning sleepyhead! Don't make me send a second nakhra alarm.",
                "Rise and shine my heart — today already looks better with u awake."
            )
        ),
        MessagePresetCategory(
            id = "preset_sleep",
            name = "Sleep (Warm & Caring)",
            respectful = false,
            messages = listOf(
                "Bas phone side pe rakh do ab — goodnight, sleep peacefully my heart.",
                "Late night scrolling band karo! Sweet dreams, rest well for tomorrow.",
                "Wrap up your thoughts softly. Tomorrow is another gift — goodnight."
            )
        ),
        MessagePresetCategory(
            id = "preset_gym",
            name = "Gym & Routine",
            respectful = false,
            messages = listOf(
                "Gym time! Skip mat karna warna meri narazgi ready hai.",
                "Chalo chalo, discipline mode on! Proud of u already.",
                "Drink water, stay focused, and show up for yourself today."
            )
        ),
        MessagePresetCategory(
            id = "preset_study",
            name = "Madarsa & Hifz",
            respectful = true,
            messages = listOf(
                "Time for your lesson and revision. May Allah grant you beneficial knowledge and a strong memory.",
                "A calm heart remembers best — begin with Bismillah and revise steadily.",
                "Your Hifz hour is here. Every verse revised is light stored forever."
            )
        )
    )

    /**
     * Five daily Namaz entries are seeded disabled or editable so users explicitly configure
     * their own local prayer times without silently trusting invented calculations.
     */
    fun reminders(): List<ReminderItem> = listOf(
        ReminderItem(
            id = "rem_fajr",
            category = ReminderCategory.NAMAZ.name,
            title = "Fajr",
            description = "Set your local Fajr time manually",
            hour = 5,
            minute = 15,
            enabled = false,
            presetCategoryId = "preset_fajr"
        ),
        ReminderItem(
            id = "rem_zuhr",
            category = ReminderCategory.NAMAZ.name,
            title = "Zuhr",
            description = "Set your local Zuhr time manually",
            hour = 12,
            minute = 30,
            enabled = false,
            presetCategoryId = "preset_zuhr"
        ),
        ReminderItem(
            id = "rem_asr",
            category = ReminderCategory.NAMAZ.name,
            title = "Asr",
            description = "Set your local Asr time manually",
            hour = 16,
            minute = 0,
            enabled = false,
            presetCategoryId = "preset_asr"
        ),
        ReminderItem(
            id = "rem_maghrib",
            category = ReminderCategory.NAMAZ.name,
            title = "Maghrib",
            description = "Set your local Maghrib time manually",
            hour = 18,
            minute = 15,
            enabled = false,
            presetCategoryId = "preset_maghrib_isha"
        ),
        ReminderItem(
            id = "rem_isha",
            category = ReminderCategory.NAMAZ.name,
            title = "Isha",
            description = "Set your local Isha time manually",
            hour = 19,
            minute = 45,
            enabled = false,
            presetCategoryId = "preset_maghrib_isha"
        ),
        ReminderItem(
            id = "rem_wakeup",
            category = ReminderCategory.WAKEUP.name,
            title = "Morning Wake-up",
            description = "Start the day with warmth",
            hour = 6,
            minute = 30,
            enabled = false,
            presetCategoryId = "preset_wakeup"
        ),
        ReminderItem(
            id = "rem_gym",
            category = ReminderCategory.GYM.name,
            title = "Gym Session",
            description = "Strength & consistency",
            hour = 17,
            minute = 30,
            enabled = false,
            presetCategoryId = "preset_gym"
        ),
        ReminderItem(
            id = "rem_hifz",
            category = ReminderCategory.HIFZ.name,
            title = "Hifz Revision",
            description = "Calm daily revision",
            hour = 7,
            minute = 30,
            enabled = false,
            presetCategoryId = "preset_study"
        ),
        ReminderItem(
            id = "rem_sleep",
            category = ReminderCategory.SLEEP.name,
            title = "Rest & Sleep",
            description = "Wind down gently",
            hour = 22,
            minute = 30,
            enabled = false,
            presetCategoryId = "preset_sleep"
        )
    )

    fun albums(): List<GalleryAlbum> = listOf(
        GalleryAlbum(id = "default_memories", name = "Sweet Memories"),
        GalleryAlbum(id = "album_favorites", name = "Moments")
    )

    fun entries(): List<CollectionEntry> = listOf(
        CollectionEntry(
            id = "entry_welcome_shayari",
            kind = EntryKind.SHAYARI.name,
            title = "First Quiet Line",
            body = "Tumhari ek muskurahat ka asar kuch yun hota hai,\nKe saara thaka hua din phir se sukoon ban jata hai.",
            category = "Romance",
            favorite = true
        ),
        CollectionEntry(
            id = "entry_welcome_quote",
            kind = EntryKind.QUOTE.name,
            title = "Gentle Reminder",
            body = "Everything for u my heart — keep the small things sacred and the loud world gentle.",
            category = "Heart",
            author = "Aree",
            favorite = true
        )
    )
}
