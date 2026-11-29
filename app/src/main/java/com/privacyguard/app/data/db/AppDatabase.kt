package com.privacyguard.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Stored in the app's private, sandboxed data directory (protected by Android file-based
 * encryption). Excluded from cloud backup and device transfer by data_extraction_rules.xml.
 */
@Database(
    entities = [
        FirewallRule::class, FirewallLogEntry::class, AuditRecord::class,
        PermissionSnapshot::class, PermissionChange::class, AppEvent::class, AppListEntry::class, AlertEntry::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun firewallDao(): FirewallDao
    abstract fun monitorDao(): MonitorDao
    abstract fun appListDao(): AppListDao
    abstract fun alertDao(): AlertDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "privacy_guard.db")
                // Pre-release app: schema v1 was only on test builds, so a clean rebuild is acceptable.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .also { instance = it }
        }
    }
}
