package com.lenmus.player.data

import com.lenmus.player.data.db.SmartPlaylist
import com.lenmus.player.data.db.SmartRule
import com.lenmus.player.data.db.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartPlaylistEvaluatorTest {
    private val day = 24L * 60L * 60L * 1000L
    private val now = 1_800_000_000_000L

    private fun track(
        id: Long,
        title: String = "Track $id",
        artist: String? = null,
        album: String? = null,
        genre: String? = null,
        year: Int? = null,
        folder: String = "",
        durationSec: Long = 180L,
        favorite: Boolean = false,
        playCount: Int = 0,
        lastPlayedAt: Long? = null,
        addedAt: Long = now - 60L * day,
    ): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        genre = genre,
        year = year,
        folderPath = folder,
        durationMs = durationSec * 1000L,
        favorite = favorite,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
        addedAt = addedAt,
    )

    private fun rule(
        position: Int = 0,
        field: SmartField,
        op: SmartOp,
        value: String = "",
    ) = SmartRule(
        id = 0,
        playlistId = 1,
        field = field.name,
        op = op.name,
        value = value,
        position = position,
    )

    private val library = listOf(
        track(1, "Alpha", artist = "Rock Band", genre = "Rock", year = 2001, favorite = true, playCount = 5, lastPlayedAt = now - 2 * day, addedAt = now - 5 * day),
        track(2, "Beta", artist = "Rock Band", genre = "Hard Rock", year = 2010, playCount = 2, lastPlayedAt = now - 40 * day, addedAt = now - 100 * day),
        track(3, "Gamma", artist = "Jazz Trio", genre = "Jazz", year = 1995, favorite = true, playCount = 0, addedAt = now - 2 * day),
        track(4, "Delta", artist = "Synth Act", genre = "Synthwave", year = 2024, folder = "Music/Live", durationSec = 300, playCount = 9, lastPlayedAt = now - 1 * day, addedAt = now - 30 * day),
        track(5, "Epsilon", artist = null, genre = null, year = null, folder = "Music/Rock/Live", durationSec = 90, addedAt = now - 60 * day),
    )

    @Test
    fun matchAllCombinesEveryCondition() {
        val playlist = SmartPlaylist(id = 1, name = "Rock 2000+", matchAll = true, sortBy = "plays")
        val rules = listOf(
            rule(0, SmartField.GENRE, SmartOp.CONTAINS, "rock"),
            rule(1, SmartField.YEAR, SmartOp.GTE, "2000"),
            rule(2, SmartField.PLAY_COUNT, SmartOp.GTE, "2"),
        )

        val result = SmartPlaylistEvaluator.evaluate(library, playlist, rules, now)

        assertEquals(listOf(1L, 2L), result.map { it.id })
    }

    @Test
    fun matchAnyUsesAtLeastOneCondition() {
        val playlist = SmartPlaylist(id = 1, name = "Jazz or loved", matchAll = false)
        val rules = listOf(
            rule(0, SmartField.GENRE, SmartOp.EQUALS, "jazz"),
            rule(1, SmartField.FAVORITE, SmartOp.IS_TRUE),
        )

        val result = SmartPlaylistEvaluator.evaluate(library, playlist, rules, now)

        // Sorted by title: Alpha, Gamma.
        assertEquals(listOf(1L, 3L), result.map { it.id })
    }

    @Test
    fun supportsTextExclusionsFolderAndDuration() {
        val playlist = SmartPlaylist(id = 1, name = "Long not Jazz", matchAll = true)
        val rules = listOf(
            rule(0, SmartField.FOLDER, SmartOp.CONTAINS, "music"),
            rule(1, SmartField.GENRE, SmartOp.NOT_CONTAINS, "jazz"),
            rule(2, SmartField.DURATION, SmartOp.GTE, "240"),
        )

        val result = SmartPlaylistEvaluator.evaluate(library, playlist, rules, now)

        assertEquals(listOf(4L), result.map { it.id })
    }

    @Test
    fun dateRulesDistinguishNeverPlayedAndRecency() {
        val recentlyPlayed = SmartPlaylist(id = 1, name = "New", matchAll = true)
        assertEquals(
            listOf(1L, 4L),
            SmartPlaylistEvaluator.evaluate(
                library,
                recentlyPlayed,
                listOf(rule(0, SmartField.LAST_PLAYED, SmartOp.WITHIN_DAYS, "7")),
                now,
            ).map { it.id },
        )

        val forgotten = SmartPlaylist(id = 2, name = "Forgotten", matchAll = true)
        assertEquals(
            listOf(2L),
            SmartPlaylistEvaluator.evaluate(
                library,
                forgotten,
                listOf(rule(0, SmartField.LAST_PLAYED, SmartOp.MORE_THAN_DAYS_AGO, "30")),
                now,
            ).map { it.id },
        )

        val never = SmartPlaylistEvaluator.evaluate(
            library,
            SmartPlaylist(id = 3, name = "Never"),
            listOf(rule(0, SmartField.LAST_PLAYED, SmartOp.NEVER_PLAYED)),
            now,
        ).map { it.id }
        // Default sorting is by title: Epsilon, then Gamma.
        assertEquals(listOf(5L, 3L), never)
    }

    @Test
    fun addedWithinDaysUsesAddedAt() {
        val playlist = SmartPlaylist(id = 1, name = "Fresh", matchAll = true, sortBy = "added")
        val rules = listOf(rule(0, SmartField.DATE_ADDED, SmartOp.WITHIN_DAYS, "6"))

        val result = SmartPlaylistEvaluator.evaluate(library, playlist, rules, now)

        assertEquals(listOf(3L, 1L), result.map { it.id })
    }

    @Test
    fun blankOrUnknownRulesAreIgnoredAndEmptyRuleSetReturnsNothing() {
        val playlist = SmartPlaylist(id = 1, name = "Broken", matchAll = true)
        assertTrue(
            SmartPlaylistEvaluator.evaluate(
                library,
                playlist,
                listOf(rule(0, SmartField.ARTIST, SmartOp.CONTAINS, "   ")),
                now,
            ).isEmpty(),
        )
        val unknown = SmartRule(playlistId = 1, field = "NOPE", op = "EQUALS", value = "x")
        assertTrue(SmartPlaylistEvaluator.evaluate(library, playlist, listOf(unknown), now).isEmpty())
        assertTrue(SmartPlaylistEvaluator.evaluate(library, playlist, emptyList(), now).isEmpty())
    }

    @Test
    fun sortingAndLimitAreApplied() {
        val playlist = SmartPlaylist(id = 1, name = "Top", sortBy = "plays", limit = 2)
        val rules = listOf(rule(0, SmartField.PLAY_COUNT, SmartOp.GTE, "0"))

        val result = SmartPlaylistEvaluator.evaluate(library, playlist, rules, now)

        assertEquals(listOf(4L, 1L), result.map { it.id })
    }

    @Test
    fun builtInMixesUseLocalStatistics() {
        val favorites = BuiltInMixes.evaluate(MixKind.FAVORITES, library, now)
        assertEquals(listOf(1L, 3L), favorites.map { it.id })

        val mostPlayed = BuiltInMixes.evaluate(MixKind.MOST_PLAYED, library, now)
        assertEquals(listOf(4L, 1L, 2L), mostPlayed.map { it.id })

        val forgotten = BuiltInMixes.evaluate(MixKind.FORGOTTEN, library, now)
        assertEquals(listOf(2L), forgotten.map { it.id })

        val recentlyAdded = BuiltInMixes.evaluate(MixKind.RECENTLY_ADDED, library, now)
        assertEquals(listOf(3L, 1L, 4L, 5L, 2L), recentlyAdded.map { it.id })

        assertFalse(recentlyAdded.size > 50)
    }
}
