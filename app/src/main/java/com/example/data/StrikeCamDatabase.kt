package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "player_progress")
data class PlayerProgressEntity(
    @PrimaryKey val id: Int = 1,
    val callsign: String = "Operator_01",
    val coins: Int = 396,
    val equippedWeaponId: String = "m9_tac",
    val equippedSkinId: String = "default",
    val selectedEnvId: String = "range",
    val noAds: Boolean = false,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.85f,
    val hapticsEnabled: Boolean = true,
    val sensitivity: Float = 1.0f,
    val graphicsQuality: String = "HIGH",
    val totalShots: Int = 0,
    val totalHits: Int = 0,
    val scopeHits: Int = 0,
    val arSessions: Int = 0,
    val bestScore: Int = 0,
    val totalCoinsEarned: Int = 396,
    val dailyStreak: Int = 1,
    val lastDailyClaimEpochDay: Long = 0L,
    val lastGiftClaimMs: Long = 0L
)

@Entity(tableName = "unlocked_weapons")
data class UnlockedWeaponEntity(
    @PrimaryKey val weaponId: String
)

@Entity(tableName = "unlocked_skins")
data class UnlockedSkinEntity(
    @PrimaryKey val skinId: String
)

@Entity(tableName = "claimed_achievements")
data class ClaimedAchievementEntity(
    @PrimaryKey val achievementId: String
)

@Entity(tableName = "leaderboard_entries")
data class LeaderboardEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val callsign: String,
    val score: Int,
    val weaponName: String,
    val isPlayer: Boolean
)

@Dao
interface StrikeCamDao {
    @Query("SELECT * FROM player_progress WHERE id = 1")
    fun observeProgress(): Flow<PlayerProgressEntity?>

    @Query("SELECT * FROM player_progress WHERE id = 1")
    suspend fun getProgressOnce(): PlayerProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: PlayerProgressEntity)

    @Query("SELECT weaponId FROM unlocked_weapons")
    fun observeUnlockedWeapons(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun unlockWeapon(entity: UnlockedWeaponEntity)

    @Query("DELETE FROM unlocked_weapons")
    suspend fun clearWeapons()

    @Query("SELECT skinId FROM unlocked_skins")
    fun observeUnlockedSkins(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun unlockSkin(entity: UnlockedSkinEntity)

    @Query("DELETE FROM unlocked_skins")
    suspend fun clearSkins()

    @Query("SELECT achievementId FROM claimed_achievements")
    fun observeClaimedAchievements(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun claimAchievement(entity: ClaimedAchievementEntity)

    @Query("DELETE FROM claimed_achievements")
    suspend fun clearAchievements()

    @Query("SELECT * FROM leaderboard_entries ORDER BY score DESC LIMIT 12")
    fun observeLeaderboard(): Flow<List<LeaderboardEntity>>

    @Query("SELECT COUNT(*) FROM leaderboard_entries")
    suspend fun leaderboardCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeaderboardEntry(entry: LeaderboardEntity)

    @Query("DELETE FROM leaderboard_entries WHERE isPlayer = 1")
    suspend fun clearPlayerScores()
}

@Database(
    entities = [
        PlayerProgressEntity::class,
        UnlockedWeaponEntity::class,
        UnlockedSkinEntity::class,
        ClaimedAchievementEntity::class,
        LeaderboardEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class StrikeCamDatabase : RoomDatabase() {
    abstract fun dao(): StrikeCamDao

    companion object {
        @Volatile
        private var INSTANCE: StrikeCamDatabase? = null

        fun getInstance(context: Context): StrikeCamDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StrikeCamDatabase::class.java,
                    "strikecam_db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
