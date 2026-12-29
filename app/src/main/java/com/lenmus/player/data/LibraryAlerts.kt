package com.lenmus.player.data

import com.lenmus.player.tr

import android.app.*
import android.content.Context
import android.content.Intent
import com.lenmus.player.MainActivity
import com.lenmus.player.R
import com.lenmus.player.data.db.Track

internal fun Context.libraryAlerts(prefs: AppearanceSettings, added: Int, tracks: List<Track>) {
    if (!prefs.notifyNew && !prefs.suggest) return
    val notifications = getSystemService(NotificationManager::class.java)
    if (!notifications.areNotificationsEnabled()) return
    fun send(id: Int, title: String, text: String): Boolean {
        val key = "music_$id"
        notifications.createNotificationChannel(NotificationChannel(key, title, NotificationManager.IMPORTANCE_LOW))
        val click = PendingIntent.getActivity(this, id, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return runCatching {
            notifications.notify(id, Notification.Builder(this, key).setContentTitle(title).setContentText(text)
                .setSmallIcon(R.drawable.ic_launcher_monochrome).setContentIntent(click).setAutoCancel(true).build())
        }.isSuccess
    }
    if (prefs.notifyNew && added > 0) send(131, tr("Новая музыка"), tr("Добавлено песен: $added", "New songs: $added"))
    if (!prefs.suggest || tracks.isEmpty()) return
    val log = getSharedPreferences("listening", Context.MODE_PRIVATE)
    val now = System.currentTimeMillis()
    if (now - log.getLong("lastPick", 0) < 86400000L) return
    val artists = tracks.filter { it.favorite }.mapNotNull { it.artist }.toSet()
    val pick = tracks.filter { it.artist in artists && !it.favorite }.ifEmpty { tracks }
        .sortedBy { it.lastPlayedAt ?: 0L }.take(8).random()
    if (send(132, tr("Из вашей библиотеки"), "${pick.title} · ${pick.displayArtist}"))
        log.edit().putLong("lastPick", now).apply()
}
