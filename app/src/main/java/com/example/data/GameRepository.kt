package com.example.data

import com.example.model.GameCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GameRepository(private val dao: StrikeCamDao) {
    val progress: Flow<PlayerProgressEntity> =
        dao.observeProgress().map { it ?: PlayerProgressEntity() }

    val unlockedWeapons: Flow<Set<String>> =
        dao.observeUnlockedWeapons().map { list ->
            val starters = GameCatalog.weapons.filter { it.starterUnlocked }.map { it.id }
            (list + starters).toSet()
        }

    val unlockedSkins: Flow<Set<String>> =
        dao.observeUnlockedSkins().map { list ->
            (list + "default").toSet()
        }

    val claimedAchievements: Flow<Set<String>> =
        dao.observeClaimedAchievements().map { it.toSet() }

    val leaderboard: Flow<List<LeaderboardEntity>> = dao.observeLeaderboard()

    suspend fun ensureSeeded() {
        if (dao.getProgressOnce() == null) {
            dao.upsertProgress(PlayerProgressEntity())
        }
        GameCatalog.weapons.filter { it.starterUnlocked }.forEach {
            dao.unlockWeapon(UnlockedWeaponEntity(it.id))
        }
        dao.unlockSkin(UnlockedSkinEntity("default"))
        if (dao.leaderboardCount() == 0) {
            GameCatalog.starterLeaderboard.forEach { row ->
                dao.insertLeaderboardEntry(
                    LeaderboardEntity(
                        callsign = row.callsign,
                        score = row.score,
                        weaponName = row.weaponName,
                        isPlayer = false
                    )
                )
            }
        }
    }

    suspend fun updateProgress(transform: (PlayerProgressEntity) -> PlayerProgressEntity) {
        val current = dao.getProgressOnce() ?: PlayerProgressEntity()
        dao.upsertProgress(transform(current))
    }

    suspend fun unlockWeapon(weaponId: String) {
        dao.unlockWeapon(UnlockedWeaponEntity(weaponId))
    }

    suspend fun unlockSkin(skinId: String) {
        dao.unlockSkin(UnlockedSkinEntity(skinId))
    }

    suspend fun claimAchievement(achievementId: String) {
        dao.claimAchievement(ClaimedAchievementEntity(achievementId))
    }

    suspend fun recordScore(callsign: String, score: Int, weaponName: String) {
        if (score <= 0) return
        dao.insertLeaderboardEntry(
            LeaderboardEntity(
                callsign = callsign,
                score = score,
                weaponName = weaponName,
                isPlayer = true
            )
        )
    }

    suspend fun resetProgress() {
        dao.clearWeapons()
        dao.clearSkins()
        dao.clearAchievements()
        dao.clearPlayerScores()
        dao.upsertProgress(PlayerProgressEntity())
        GameCatalog.weapons.filter { it.starterUnlocked }.forEach {
            dao.unlockWeapon(UnlockedWeaponEntity(it.id))
        }
        dao.unlockSkin(UnlockedSkinEntity("default"))
    }
}
