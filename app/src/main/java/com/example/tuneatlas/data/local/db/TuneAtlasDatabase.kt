package com.example.tuneatlas.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackEntity::class,
        ArtistEntity::class,
        AlbumEntity::class,
        DuplicateGroupEntity::class,
        ReviewSuggestionEntity::class,
        HistorySnapshotEntity::class,
        SafFolderEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TuneAtlasDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun artistDao(): ArtistDao
    abstract fun albumDao(): AlbumDao
    abstract fun duplicateDao(): DuplicateDao
    abstract fun reviewDao(): ReviewDao
    abstract fun historyDao(): HistoryDao
    abstract fun safFolderDao(): SafFolderDao
    abstract fun playlistDao(): PlaylistDao

    companion object {
        @Volatile
        private var INSTANCE: TuneAtlasDatabase? = null

        fun getInstance(context: Context): TuneAtlasDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TuneAtlasDatabase::class.java,
                    "tuneatlas_library.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
