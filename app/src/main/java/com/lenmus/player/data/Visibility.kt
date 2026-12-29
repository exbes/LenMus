package com.lenmus.player.data

import com.lenmus.player.data.db.Track

data class Visibility(val hidden: Set<Long> = emptySet(), val voices: Boolean = false, val online: Boolean = true) {
    fun excludes(track: Track) = track.id in hidden || (!voices && isVoice(track))
}

fun isVoice(track: Track): Boolean {
    val path = (track.folderPath + "/" + track.path).lowercase()
    return path.contains("whatsapp voice notes") || path.contains("whatsapp business voice notes") ||
        (track.fileName.startsWith("PTT-", true) && (path.contains("whatsapp") || track.fileName.endsWith(".opus", true)))
}

fun mergeOrder(old: List<Long>, visible: Set<Long>, edited: List<Long>): List<Long> = buildList {
    val next = edited.distinct().iterator()
    for (id in old) {
        if (id !in visible) add(id) else if (next.hasNext()) add(next.next())
    }
    while (next.hasNext()) add(next.next())
}.distinct()
