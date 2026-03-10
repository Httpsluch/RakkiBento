package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.MenuRecipeEntity
import com.rakkibento.pos.data.local.entities.IngredientEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MenuRecipeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(recipe: MenuRecipeEntity)

    @Query("""
        SELECT ingredients.* FROM ingredients 
        INNER JOIN menu_recipes ON ingredients.firebase_id = menu_recipes.ingredient_id 
        WHERE menu_recipes.item_id = :itemId
    """)
    suspend fun getIngredientsForItem(itemId: String): List<IngredientEntity>

    @Delete
    suspend fun deleteRecipe(recipe: MenuRecipeEntity)

    @Query("SELECT * FROM menu_recipes WHERE item_id = :itemId")
    suspend fun getRecipesForItem(itemId: String): List<MenuRecipeEntity>

    @Query("SELECT * FROM menu_recipes")
    fun getAllRecipes(): Flow<List<MenuRecipeEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM menu_recipes WHERE firebase_id = :firebaseId)")
    suspend fun isRecipeIdTaken(firebaseId: String): Boolean
}
