package com.lenmus.player.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        Track::class,
        Playlist::class,
        PlaylistTrack::class,
        SmartPlaylist::class,
        SmartRule::class,
        ExcludedFolder::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class LenMusDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun smartPlaylistDao(): SmartPlaylistDao
    abstract fun excludedFolderDao(): ExcludedFolderDao

    companion object {
        fun build(context: Context): LenMusDatabase =
            Room.databaseBuilder(context.applicationContext, LenMusDatabase::class.java, "lenmus.db")
                .build()
    }
}
