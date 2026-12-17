package com.example.draevx.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MinecraftInstanceEntity::class,
        InstalledVersionEntity::class,
        InstalledModEntity::class,
        GuiProfileEntity::class,
        DownloadedArtworkEntity::class,
        DownloadTaskEntity::class,
        JavaRuntimeEntity::class,
        TouchControlLayoutEntity::class,
        CharacterModelEntity::class,
        MicrosoftAccountEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class DraevxDatabase : RoomDatabase() {
    abstract fun instanceDao(): InstanceDao
    abstract fun installedVersionDao(): InstalledVersionDao
    abstract fun installedModDao(): InstalledModDao
    abstract fun guiProfileDao(): GuiProfileDao
    abstract fun artworkDao(): ArtworkDao
    abstract fun downloadTaskDao(): DownloadTaskDao
    abstract fun javaRuntimeDao(): JavaRuntimeDao
    abstract fun touchControlDao(): TouchControlDao
    abstract fun characterModelDao(): CharacterModelDao
    abstract fun microsoftAccountDao(): MicrosoftAccountDao

    companion object {
        @Volatile
        private var INSTANCE: DraevxDatabase? = null

        /**
         * Non-destructive migration from v1 to v2: preserves all existing Minecraft instances,
         * mods, versions, worlds, themes, wallpapers, and accounts while adding icon identity,
         * custom directory/resolution/environment fields, and installation status tracking.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE minecraft_instances ADD COLUMN iconType TEXT NOT NULL DEFAULT 'MINECRAFT'")
                db.execSQL("ALTER TABLE minecraft_instances ADD COLUMN iconKey TEXT NOT NULL DEFAULT 'grass_block'")
                db.execSQL("ALTER TABLE minecraft_instances ADD COLUMN customIconPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE minecraft_instances ADD COLUMN iconCropScale REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE minecraft_instances ADD COLUMN iconCropOffsetX REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE minecraft_instances ADD COLUMN iconCropOffsetY REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE minecraft_instances ADD COLUMN customGameDir TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE minecraft_instances ADD COLUMN customResolutionWidth INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE minecraft_instances ADD COLUMN customResolutionHeight INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE minecraft_instances ADD COLUMN envVariables TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE minecraft_instances ADD COLUMN installStatus TEXT NOT NULL DEFAULT 'READY'")
                db.execSQL("ALTER TABLE minecraft_instances ADD COLUMN installError TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): DraevxDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DraevxDatabase::class.java,
                    "draevx_neural_core.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
