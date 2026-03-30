package com.example.service.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.service.dao.PlaylistDao
import com.example.service.model.Playlist

@Database(entities = [Playlist::class], version = 2)
abstract class AppDatabase(): RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao

    companion object {
        @Volatile
        private var instance : AppDatabase ?= null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE playlist ADD COLUMN size INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE playlist ADD COLUMN dateModified INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "MusicAppDatabase"
                ).fallbackToDestructiveMigration().addMigrations(MIGRATION_1_2).addCallback(roomCallback(context)).build().also {
                    instance = it
                }
        }

        private fun roomCallback(context: Context) = object: RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                Thread {
                    val defaultPlaylist = Playlist()
                    defaultPlaylist.id = -1
                    defaultPlaylist.title = "My favourite"
                    defaultPlaylist.size = 0L
                    defaultPlaylist.dateModified = System.currentTimeMillis()
                    getInstance(context).playlistDao().insertPlaylist(defaultPlaylist)
                }.start()
            }
        }
    }
}