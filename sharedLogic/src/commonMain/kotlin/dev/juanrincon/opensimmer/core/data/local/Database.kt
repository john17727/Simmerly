package dev.juanrincon.opensimmer.core.data.local

import dev.juanrincon.opensimmer.cookbooks.data.local.CookbookDao
import dev.juanrincon.opensimmer.cookbooks.data.local.CookbookEntity
import dev.juanrincon.opensimmer.recipes.data.local.query.RecipeQueryDao
import dev.juanrincon.opensimmer.recipes.data.local.query.RecipeQueryMetaEntity
import dev.juanrincon.opensimmer.recipes.data.local.query.RecipeQueryResultEntity
import androidx.room3.AutoMigration
import androidx.room3.ColumnTypeConverters
import androidx.room3.DeleteColumn
import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.migration.AutoMigrationSpec
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.juanrincon.opensimmer.mealplan.data.local.MealPlanEntryDao
import dev.juanrincon.opensimmer.mealplan.data.local.MealPlanEntryEntity
import dev.juanrincon.opensimmer.offline.data.local.OfflineExclusionEntity
import dev.juanrincon.opensimmer.offline.data.local.OfflineRecipeDao
import dev.juanrincon.opensimmer.offline.data.local.OfflineRecipeEntity
import dev.juanrincon.opensimmer.recipes.data.local.metadata.RecipeRemoteKey
import dev.juanrincon.opensimmer.recipes.data.local.metadata.RecipeRemoteKeyDao
import dev.juanrincon.opensimmer.recipes.data.local.recent.RecentSearchQueryDao
import dev.juanrincon.opensimmer.recipes.data.local.recent.RecentSearchQueryEntity
import dev.juanrincon.opensimmer.recipes.data.local.recent.RecentlyViewedDao
import dev.juanrincon.opensimmer.recipes.data.local.recent.RecentlyViewedEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.CategoryDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.CommentDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.FoodDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.IngredientDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.InstructionDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.InstructionIngredientDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.NoteDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.RecipeDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.RecipeTagDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.RecipeToolDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.TagDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.ToolDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.UnitDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.UserDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.UserRecipePreferenceDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.CategoryEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.CommentEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.FoodEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.IngredientEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.InstructionEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.NoteEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.RecipeEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.TagEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.ToolEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UnitEntity
import dev.juanrincon.opensimmer.recipes.imports.data.local.RecipeImportDao
import dev.juanrincon.opensimmer.recipes.imports.data.local.RecipeImportEntity
import dev.juanrincon.opensimmer.profile.data.local.AccountDao
import dev.juanrincon.opensimmer.profile.data.local.AccountEntity
import dev.juanrincon.opensimmer.profile.data.local.ApiTokenEntity
import dev.juanrincon.opensimmer.profile.data.local.GroupSettingsDao
import dev.juanrincon.opensimmer.server.data.local.ServerDetailsDao
import dev.juanrincon.opensimmer.server.data.local.ServerDetailsEntity
import dev.juanrincon.opensimmer.profile.data.local.GroupSettingsEntity
import dev.juanrincon.opensimmer.profile.data.local.HouseholdDao
import dev.juanrincon.opensimmer.profile.data.local.HouseholdEntity
import dev.juanrincon.opensimmer.profile.data.local.HouseholdMemberDao
import dev.juanrincon.opensimmer.profile.data.local.HouseholdMemberEntity
import dev.juanrincon.opensimmer.profile.data.local.ProfileSnapshotDao
import dev.juanrincon.opensimmer.profile.data.local.ProfileSnapshotEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UserEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UserRecipePreferenceEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.InstructionIngredientCrossRef
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeCategoryCrossRef
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeTagCrossRef
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeToolCrossRef
import dev.juanrincon.opensimmer.shoppinglists.data.local.ShoppingListDao
import dev.juanrincon.opensimmer.shoppinglists.data.local.ShoppingListEntity
import dev.juanrincon.opensimmer.shoppinglists.data.local.ShoppingListItemEntity
import dev.juanrincon.opensimmer.shoppinglists.data.local.ShoppingListRecipeEntity
import dev.juanrincon.opensimmer.timeline.data.local.TimelineEventDao
import dev.juanrincon.opensimmer.timeline.data.local.TimelineEventEntity
import dev.juanrincon.opensimmer.recipes.edit.data.local.RecipeDraftDao
import dev.juanrincon.opensimmer.recipes.edit.data.local.RecipeDraftEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

@Database(
    entities = [
        RecipeEntity::class,
        CategoryEntity::class,
        CommentEntity::class,
        FoodEntity::class,
        IngredientEntity::class,
        InstructionEntity::class,
        NoteEntity::class,
        TagEntity::class,
        ToolEntity::class,
        UnitEntity::class,
        UserEntity::class,
        RecipeCategoryCrossRef::class,
        RecipeTagCrossRef::class,
        RecipeToolCrossRef::class,
        InstructionIngredientCrossRef::class,
        RecipeRemoteKey::class,
        RecentlyViewedEntity::class,
        RecentSearchQueryEntity::class,
        UserRecipePreferenceEntity::class,
        CacheMetadataEntity::class,
        ShoppingListEntity::class,
        ShoppingListItemEntity::class,
        ShoppingListRecipeEntity::class,
        TimelineEventEntity::class,
        MealPlanEntryEntity::class,
        ProfileSnapshotEntity::class,
        AccountEntity::class,
        ApiTokenEntity::class,
        OfflineRecipeEntity::class,
        OfflineExclusionEntity::class,
        HouseholdEntity::class,
        HouseholdMemberEntity::class,
        GroupSettingsEntity::class,
        ServerDetailsEntity::class,
        RecipeQueryResultEntity::class,
        RecipeQueryMetaEntity::class,
        CookbookEntity::class,
        RecipeDraftEntity::class,
        RecipeImportEntity::class,
    ],
    version = 24,
    // Older versions still fall back to a destructive migration (see getRoomDatabase).
    autoMigrations = [
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8, spec = RemoteKeyCreatedAtDeleted::class),
        AutoMigration(from = 8, to = 9, spec = RecipeCookTimeDeleted::class),
        AutoMigration(from = 9, to = 10),
        AutoMigration(from = 10, to = 11),
        AutoMigration(from = 11, to = 12),
        AutoMigration(from = 12, to = 13),
        AutoMigration(from = 13, to = 14),
        AutoMigration(from = 14, to = 15),
        AutoMigration(from = 15, to = 16),
        AutoMigration(from = 16, to = 17),
        AutoMigration(from = 17, to = 18),
        AutoMigration(from = 18, to = 19),
        AutoMigration(from = 19, to = 20),
        AutoMigration(from = 20, to = 21),
        AutoMigration(from = 21, to = 22),
        AutoMigration(from = 22, to = 23),
        AutoMigration(from = 23, to = 24),
    ],
)
@ColumnTypeConverters(Converters::class)
@ConstructedBy(OpenSimmerDatabaseConstructor::class)
internal abstract class OpenSimmerDatabase : RoomDatabase() {
    abstract fun recipeDao(): RecipeDao

    abstract fun recipeDraftDao(): RecipeDraftDao

    abstract fun recipeImportDao(): RecipeImportDao

    abstract fun ingredientDao(): IngredientDao

    abstract fun unitDao(): UnitDao

    abstract fun foodDao(): FoodDao

    abstract fun instructionDao(): InstructionDao

    abstract fun toolDao(): ToolDao

    abstract fun tagDao(): TagDao

    abstract fun recipeToolDao(): RecipeToolDao

    abstract fun recipeTagDao(): RecipeTagDao

    abstract fun instructionIngredientDao(): InstructionIngredientDao

    abstract fun noteDao(): NoteDao

    abstract fun recipeRemoteKeyDao(): RecipeRemoteKeyDao

    abstract fun commentDao(): CommentDao

    abstract fun userDao(): UserDao

    abstract fun categoryDao(): CategoryDao

    abstract fun userRecipePreferenceDao(): UserRecipePreferenceDao

    abstract fun recentlyViewedDao(): RecentlyViewedDao

    abstract fun recentSearchQueryDao(): RecentSearchQueryDao

    abstract fun cacheMetadataDao(): CacheMetadataDao

    abstract fun profileSnapshotDao(): ProfileSnapshotDao

    abstract fun accountDao(): AccountDao

    abstract fun shoppingListDao(): ShoppingListDao

    abstract fun timelineEventDao(): TimelineEventDao

    abstract fun mealPlanEntryDao(): MealPlanEntryDao

    abstract fun offlineRecipeDao(): OfflineRecipeDao

    abstract fun householdDao(): HouseholdDao

    abstract fun householdMemberDao(): HouseholdMemberDao

    abstract fun groupSettingsDao(): GroupSettingsDao

    abstract fun serverDetailsDao(): ServerDetailsDao

    abstract fun recipeQueryDao(): RecipeQueryDao

    abstract fun cookbookDao(): CookbookDao
}

@Suppress("KotlinNoActualForExpect")
internal expect object OpenSimmerDatabaseConstructor : RoomDatabaseConstructor<OpenSimmerDatabase> {
    override fun initialize(): OpenSimmerDatabase
}

internal fun getRoomDatabase(
    builder: RoomDatabase.Builder<OpenSimmerDatabase>
): OpenSimmerDatabase {
    return builder
        .fallbackToDestructiveMigration(true)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
}

/** 7 -> 8: the cursor row's `createdAt` was written but never read, so the column is dropped. */
@DeleteColumn(tableName = "recipe_remote_keys", columnName = "createdAt")
internal class RemoteKeyCreatedAtDeleted : AutoMigrationSpec

/** 8 -> 9: Mealie 3.31 dropped `cookTime` from the recipe API (values moved to `performTime`). */
@DeleteColumn(tableName = "recipes", columnName = "cook_time")
internal class RecipeCookTimeDeleted : AutoMigrationSpec
