package com.rakkibento.pos.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.rakkibento.pos.data.local.dao.*
import com.rakkibento.pos.data.local.entities.*

@Database(
    entities = [
        UserEntity::class, 
        UserSessionEntity::class, 
        ActivityLogEntity::class,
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
    version = 9, // Updated for UserEntity.last_synced
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun menuItemDao(): MenuItemDao
    abstract fun userSessionDao(): UserSessionDao
    abstract fun activityLogDao(): ActivityLogDao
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
                //.fallbackToDestructiveMigration() // Destroys and recreates the DB on schema change
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
