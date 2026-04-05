package com.rakkibento.pos.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rakkibento.pos.data.local.dao.*
import com.rakkibento.pos.data.local.entities.*

val MIGRATION_28_29 = object : Migration(28, 29) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE users ADD COLUMN salt TEXT")
    }
}

@Database(
    entities = [
        UserEntity::class, 
        UserSessionEntity::class, 
        AuditLogEntity::class,
        MenuItemEntity::class, 
        IngredientEntity::class, 
        MenuRecipeEntity::class,
        SaleEntity::class, 
        SaleItemEntity::class, 
        SaleItemCustomizationEntity::class,
        InventoryMovementEntity::class, 
        SettingEntity::class, 
        DailyReportEntity::class
    ],
    version = 29,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun menuItemDao(): MenuItemDao
    abstract fun userSessionDao(): UserSessionDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun ingredientDao(): IngredientDao
    abstract fun menuRecipeDao(): MenuRecipeDao
    abstract fun saleDao(): SaleDao
    abstract fun saleItemDao(): SaleItemDao
    abstract fun saleItemCustomizationDao(): SaleItemCustomizationDao
    abstract fun inventoryMovementDao(): InventoryMovementDao
    abstract fun settingDao(): SettingDao
    abstract fun dailyReportDao(): DailyReportDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rakki_bento_db"
                )
                .addMigrations(MIGRATION_28_29)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

