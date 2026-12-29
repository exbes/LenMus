package com.lenmus.player.data

import com.lenmus.player.tr

/** User-selectable appearance and playback preferences, persisted in DataStore. */
enum class AppThemeMode(private val russian: String) {
    SYSTEM("Как в системе"),
    LIGHT("Светлая"),
    DARK("Тёмная");
    val label: String get() = tr(russian)


    companion object {
        fun fromName(raw: String?): AppThemeMode = entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class AppMotion(private val russian: String) {
    SYSTEM("Как в системе"),
    FULL("Всегда включены"),
    REDUCED("Минимум движения");
    val label: String get() = tr(russian)


    companion object {
        fun fromName(raw: String?): AppMotion = entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class AppCoverStyle(private val russian: String) {
    ROUNDED("Скруглённые"),
    SOFT("Мягкие"),
    CIRCLE("Круглые");
    val label: String get() = tr(russian)


    companion object {
        fun fromName(raw: String?): AppCoverStyle = entries.firstOrNull { it.name == raw } ?: ROUNDED
    }
}

enum class AppListDensity(private val russian: String) {
    STANDARD("Обычная"),
    COMPACT("Компактная");
    val label: String get() = tr(russian)


    companion object {
        fun fromName(raw: String?): AppListDensity = entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

enum class Accent(private val russian: String, val rgb: Long) {
    BLUE("Синий", 0xff4f84ff), MINT("Мята", 0xff92ccbb), LILAC("Сирень", 0xffbcafdb),
    ROSE("Роза", 0xffdcaab6), AMBER("Янтарь", 0xffe6c393), ICE("Лёд", 0xffadcee6),
    MONO("Монохром", 0xffc7c9cf);
    val label: String get() = tr(russian)
}

enum class Frost(private val russian: String, val strength: Float) {
    OFF("Выкл.", 0f), SOFT("Лёгкое", .15f), DEEP("Выраженное", .27f);
    val label: String get() = tr(russian)
}

data class AppearanceSettings(
    val accent: Accent = Accent.ICE,
    val frost: Frost = Frost.SOFT,
    val mixAudio: Boolean = false,
    val compactHome: Boolean = false,
    val notifyNew: Boolean = false,
    val suggest: Boolean = false,
    val gapless: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val amoledBlack: Boolean = true,
    val deepGray: Boolean = false,
    val miniStyle: MiniStyle = MiniStyle.RING,
    val visibleTabs: List<String> = emptyList(),
    val tabStyle: TabStyle = TabStyle.TEXT,
    val playerArt: PlayerArt = PlayerArt.COVER,
    val coverColors: Boolean = false,
    val playerPhoto: String? = null,
    val showHearts: Boolean = false,
    val showLetters: Boolean = false,
    val miniRepeat: Boolean = true,
    val motion: AppMotion = AppMotion.SYSTEM,
    val coverStyle: AppCoverStyle = AppCoverStyle.ROUNDED,
    val listDensity: AppListDensity = AppListDensity.STANDARD,
    val startTab: String = "PLAYLISTS",
    val crossfade: Int = 0,
    val resumeQueue: Boolean = true,
)

data class SavedQueueState(
    val trackIds: List<Long> = emptyList(),
    val index: Int = 0,
    val positionMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
)

enum class MiniStyle(private val russian: String) { RING("Кольцо"), LINE("Полоса"), WAVE("Волна");
    val label: String get() = tr(russian)
}
enum class TabStyle(private val russian: String) { PILLS("Капсулы"), TEXT("Подчёркивание");
    val label: String get() = tr(russian)
}

enum class PlayerArt(private val russian: String) {
    COVER("Обложка"), WAVEFORM("Визуализатор");
    val label: String get() = tr(russian)
}
