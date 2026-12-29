package com.lenmus.player.data

import com.lenmus.player.tr

import com.lenmus.player.data.db.SmartPlaylist
import com.lenmus.player.data.db.SmartRule
import com.lenmus.player.data.db.Track

enum class SmartField(private val russian: String) {
    TITLE("Название"),
    ARTIST("Исполнитель"),
    ALBUM("Альбом"),
    GENRE("Жанр"),
    FOLDER("Папка"),
    YEAR("Год"),
    DURATION("Длительность, сек"),
    PLAY_COUNT("Прослушивания"),
    FAVORITE("Избранное"),
    LAST_PLAYED("Последнее прослушивание"),
    DATE_ADDED("Дата добавления");
    val label: String get() = tr(russian)


    val operators: List<SmartOp>
        get() = when (this) {
            TITLE, ARTIST, ALBUM, GENRE, FOLDER -> listOf(
                SmartOp.EQUALS,
                SmartOp.CONTAINS,
                SmartOp.NOT_CONTAINS,
                SmartOp.NOT_EQUALS,
            )
            YEAR, DURATION, PLAY_COUNT -> listOf(
                SmartOp.GTE,
                SmartOp.LTE,
                SmartOp.EQUALS,
            )
            FAVORITE -> listOf(SmartOp.IS_TRUE, SmartOp.IS_FALSE)
            LAST_PLAYED -> listOf(
                SmartOp.WITHIN_DAYS,
                SmartOp.MORE_THAN_DAYS_AGO,
                SmartOp.NEVER_PLAYED,
            )
            DATE_ADDED -> listOf(
                SmartOp.WITHIN_DAYS,
                SmartOp.MORE_THAN_DAYS_AGO,
            )
        }

    val isNumeric: Boolean
        get() = this == YEAR || this == DURATION || this == PLAY_COUNT

    val valueHint: String
        get() = when (this) {
            TITLE -> tr("Название трека")
            ARTIST -> tr("Исполнитель")
            ALBUM -> tr("Альбом")
            GENRE -> tr("Жанр")
            FOLDER -> tr("Часть пути к папке")
            YEAR -> tr("Например, 2020")
            DURATION -> tr("Например, 180")
            PLAY_COUNT -> tr("Например, 5")
            FAVORITE -> ""
            LAST_PLAYED -> tr("Количество дней")
            DATE_ADDED -> tr("Количество дней")
        }
}

enum class SmartOp(private val russian: String, val needsValue: Boolean = true) {
    EQUALS("равно"),
    NOT_EQUALS("не равно"),
    CONTAINS("содержит"),
    NOT_CONTAINS("не содержит"),
    GTE("не меньше"),
    LTE("не больше"),
    IS_TRUE("да", needsValue = false),
    IS_FALSE("нет", needsValue = false),
    WITHIN_DAYS("за последние N дней"),
    MORE_THAN_DAYS_AGO("более N дней назад"),
    NEVER_PLAYED("ни разу", needsValue = false);
    val label: String get() = tr(russian)
}

enum class SmartSort(val key: String, private val russian: String) {
    TITLE("title", "По названию"),
    ARTIST("artist", "По исполнителю"),
    PLAYS("plays", "Часто прослушиваемые"),
    RECENT("recent", "Недавно прослушанные"),
    ADDED("added", "Недавно добавленные"),
    DURATION("duration", "По длительности");
    val label: String get() = tr(russian)


    companion object {
        fun fromKey(key: String): SmartSort = entries.firstOrNull { it.key == key } ?: TITLE
    }
}

val SmartRule.fieldEnum: SmartField?
    get() = SmartField.entries.firstOrNull { it.name == field }

val SmartRule.opEnum: SmartOp?
    get() = SmartOp.entries.firstOrNull { it.name == op }

val SmartRule.needsValue: Boolean
    get() = opEnum?.needsValue ?: false

val SmartRule.isNumericValue: Boolean
    get() = fieldEnum?.isNumeric == true || opEnum == SmartOp.WITHIN_DAYS || opEnum == SmartOp.MORE_THAN_DAYS_AGO

fun SmartField.defaultOperator(): SmartOp = operators.first()

private const val DAY_MS = 24L * 60L * 60L * 1000L

object SmartPlaylistEvaluator {
    fun evaluate(
        tracks: List<Track>,
        smart: SmartPlaylist,
        rules: List<SmartRule>,
        now: Long = System.currentTimeMillis(),
    ): List<Track> {
        val activeRules = rules
            .sortedBy { it.position }
            .filter { rule ->
                val field = rule.fieldEnum ?: return@filter false
                val op = rule.opEnum ?: return@filter false
                op in field.operators && (!op.needsValue || rule.value.isNotBlank())
            }
        if (activeRules.isEmpty()) return emptyList()

        val filtered = tracks.filter { track ->
            if (smart.matchAll) {
                activeRules.all { matches(track, it, now) }
            } else {
                activeRules.any { matches(track, it, now) }
            }
        }

        val sorted = when (SmartSort.fromKey(smart.sortBy)) {
            SmartSort.TITLE -> filtered.sortedBy { it.title.lowercase() }
            SmartSort.ARTIST -> filtered.sortedWith(
                compareBy<Track> { it.displayArtist.lowercase() }
                    .thenBy { it.title.lowercase() },
            )
            SmartSort.PLAYS -> filtered.sortedWith(
                compareByDescending<Track> { it.playCount }.thenByDescending { it.lastPlayedAt ?: 0L },
            )
            SmartSort.RECENT -> filtered.sortedByDescending { it.lastPlayedAt ?: 0L }
            SmartSort.ADDED -> filtered.sortedByDescending { it.addedAt }
            SmartSort.DURATION -> filtered.sortedBy { it.durationMs }
        }
        return if (smart.limit > 0) sorted.take(smart.limit) else sorted
    }

    fun matches(track: Track, rule: SmartRule, now: Long = System.currentTimeMillis()): Boolean {
        val field = rule.fieldEnum ?: return false
        val op = rule.opEnum ?: return false
        if (op !in field.operators) return false
        if (op.needsValue && rule.value.isBlank()) return false
        val text = rule.value.trim()

        fun textMatch(actual: String): Boolean = when (op) {
            SmartOp.EQUALS -> actual.equals(text, ignoreCase = true)
            SmartOp.NOT_EQUALS -> !actual.equals(text, ignoreCase = true)
            SmartOp.CONTAINS -> actual.contains(text, ignoreCase = true)
            SmartOp.NOT_CONTAINS -> !actual.contains(text, ignoreCase = true)
            else -> false
        }

        fun numberMatch(actual: Long?): Boolean {
            if (actual == null) return false
            val expected = text.toLongOrNull() ?: return false
            return when (op) {
                SmartOp.GTE -> actual >= expected
                SmartOp.LTE -> actual <= expected
                SmartOp.EQUALS -> actual == expected
                else -> false
            }
        }

        return when (field) {
            SmartField.TITLE -> textMatch(track.title)
            SmartField.ARTIST -> textMatch(track.displayArtist)
            SmartField.ALBUM -> textMatch(track.displayAlbum)
            SmartField.GENRE -> textMatch(track.genre.orEmpty())
            SmartField.FOLDER -> textMatch(track.folderPath)
            SmartField.YEAR -> numberMatch(track.year?.toLong())
            SmartField.DURATION -> numberMatch(track.durationMs / 1000L)
            SmartField.PLAY_COUNT -> numberMatch(track.playCount.toLong())
            SmartField.FAVORITE -> when (op) {
                SmartOp.IS_TRUE -> track.favorite
                SmartOp.IS_FALSE -> !track.favorite
                else -> false
            }
            SmartField.LAST_PLAYED -> {
                val days = text.toLongOrNull()
                when (op) {
                    SmartOp.NEVER_PLAYED -> track.lastPlayedAt == null
                    SmartOp.WITHIN_DAYS -> days != null && track.lastPlayedAt != null &&
                        now - track.lastPlayedAt in 0..(days.coerceAtLeast(0) * DAY_MS)
                    SmartOp.MORE_THAN_DAYS_AGO -> days != null && track.lastPlayedAt != null &&
                        now - track.lastPlayedAt >= days.coerceAtLeast(0) * DAY_MS
                    else -> false
                }
            }
            SmartField.DATE_ADDED -> {
                val days = text.toLongOrNull() ?: return false
                when (op) {
                    SmartOp.WITHIN_DAYS -> now - track.addedAt <= days.coerceAtLeast(0) * DAY_MS
                    SmartOp.MORE_THAN_DAYS_AGO -> now - track.addedAt >= days.coerceAtLeast(0) * DAY_MS
                    else -> false
                }
            }
        }
    }
}

object BuiltInMixes {
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun evaluate(kind: MixKind, tracks: List<Track>, now: Long = System.currentTimeMillis()): List<Track> =
        when (kind) {
            MixKind.FAVORITES -> tracks
                .filter { it.favorite }
                .sortedBy { it.title.lowercase() }

            MixKind.MOST_PLAYED -> tracks
                .filter { it.playCount > 0 }
                .sortedWith(
                    compareByDescending<Track> { it.playCount }
                        .thenByDescending { it.lastPlayedAt ?: 0L }
                        .thenBy { it.title.lowercase() },
                )
                .take(50)

            MixKind.FORGOTTEN -> tracks
                .filter { it.lastPlayedAt != null && now - it.lastPlayedAt >= 30L * DAY_MS }
                .sortedBy { it.lastPlayedAt }
                .take(50)

            MixKind.HISTORY -> tracks.filter { it.lastPlayedAt != null }.sortedByDescending { it.lastPlayedAt }.take(100)
            MixKind.LYRICS -> emptyList() // Resolved from the repository's local index.
            MixKind.RECENTLY_ADDED -> tracks
                .sortedWith(
                    compareByDescending<Track> { it.addedAt }
                        .thenBy { it.title.lowercase() },
                )
                .take(50)
        }
}
