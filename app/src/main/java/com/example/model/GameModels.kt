package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.R

enum class AppScreen {
    LOADING,
    MAIN_MENU,
    HOME,
    SHOP,
    GAMEPLAY,
    AR_MODE
}

enum class HandAnimState {
    IDLE,   // HandIdle
    FIRE,   // HandFire
    RELOAD  // HandReload
}

enum class GameModal {
    NONE,
    LEADERBOARD,
    ACHIEVEMENTS,
    GIFTS,
    COIN_STORE,
    PROFILE,
    SETTINGS,
    PRIVACY,
    MORE_GAMES,
    BACKPACK
}

enum class WeaponCategory(val label: String) {
    ALL("ALL"),
    PISTOL("PISTOL"),
    KNIFE("KNIFE"),
    RIFLE("RIFLE"),
    GRENADE("GRENADE"),
    SPECIAL("LAUNCHER"),
    GLOVES("GLOVES"),
    SNIPER("SNIPER"),
    SHOTGUN("SHOTGUN")
}

enum class GameMode(val title: String, val subtitle: String, val coinBonus: Int) {
    STANDARD("FREE RANGE", "Endless 3D gun camera & range targets", 10),
    BLITZ("TARGET BLITZ", "Rapid pop-up targets for high coin combos", 25),
    SNIPER_DUEL("OPTICS TRIAL", "Precision long-range scope challenge", 35),
    NIGHT_OPS("CYBER OPS", "Low-light tactical pulse simulation", 40)
}

enum class GraphicsQuality(val label: String) {
    LOW("LOW"),
    MEDIUM("MEDIUM"),
    HIGH("HIGH")
}

enum class EnvironmentMap(
    val id: String,
    val title: String,
    val drawableRes: Int?,
    val tintColor: Color,
    val accentColor: Color
) {
    DESERT_RANGE(
        id = "range",
        title = "Desert Range",
        drawableRes = R.drawable.img_env_range_1798170915666,
        tintColor = Color(0x33F2A65A),
        accentColor = Color(0xFFFFB55A)
    ),
    HANGAR(
        id = "warehouse",
        title = "Tactical Hangar",
        drawableRes = R.drawable.img_env_warehouse_1798170916143,
        tintColor = Color(0x333F6A8A),
        accentColor = Color(0xFF7EC8E3)
    ),
    ARCTIC(
        id = "arctic",
        title = "Arctic Outpost",
        drawableRes = R.drawable.img_env_arctic_1798170917204,
        tintColor = Color(0x335382B8),
        accentColor = Color(0xFFB3E5FC)
    ),
    FOREST(
        id = "forest",
        title = "Pine Canyon",
        drawableRes = R.drawable.img_env_forest_1798170917187,
        tintColor = Color(0x33396B48),
        accentColor = Color(0xFF81C784)
    ),
    CYBER_STUDIO(
        id = "cyber",
        title = "Night Ops Lab",
        drawableRes = null,
        tintColor = Color(0xFF0A141F),
        accentColor = Color(0xFF2FD4F4)
    )
}

data class WeaponSpec(
    val id: String,
    val name: String,
    val category: WeaponCategory,
    val coinPrice: Int,
    val usdPrice: String,
    val starterUnlocked: Boolean,
    val power: Int,        // 1..100
    val fireRate: Int,     // 1..100
    val stability: Int,    // 1..100
    val magSize: Int,
    val reloadMs: Long,
    val fireDelayMs: Long,
    val isAutomatic: Boolean,
    val hasScope: Boolean,
    val scopeZoom: Float,
    val recoilKick: Float,
    val muzzleColor: Color,
    val description: String,
    val previewDrawableRes: Int? = null
)

enum class SkinId(
    val id: String,
    val displayName: String,
    val coinPrice: Int,
    val usdPrice: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val accentColor: Color,
    val metalness: Float,
    val patternType: String
) {
    DEFAULT(
        "default", "Default", 0, "FREE",
        Color(0xFF474E56), Color(0xFF262B30), Color(0xFF7C8894), 0.55f, "solid"
    ),
    FOREST(
        "forest", "Forest", 95, "COINS",
        Color(0xFF4E6B42), Color(0xFF2D3E25), Color(0xFF7A6845), 0.25f, "camo"
    ),
    FLAME(
        "flame", "Flame", 140, "COINS",
        Color(0xFFC9341B), Color(0xFF2B1210), Color(0xFFFFA726), 0.65f, "flame"
    ),
    SEA(
        "sea", "Sea", 140, "COINS",
        Color(0xFF1985A1), Color(0xFF0E3C54), Color(0xFF6FFFE9), 0.65f, "wave"
    ),
    GOLD(
        "gold", "Gold", 280, "COINS",
        Color(0xFFE0B13A), Color(0xFF6E5110), Color(0xFFFFE680), 0.95f, "metallic"
    ),
    EMERALD(
        "emerald", "Emerald", 260, "COINS",
        Color(0xFF18A964), Color(0xFF0B462B), Color(0xFF7BFFC1), 0.85f, "crystal"
    ),
    GRADIENT(
        "gradient", "Gradient", 220, "COINS",
        Color(0xFF4C6FFF), Color(0xFFB52FE0), Color(0xFFFF7E5F), 0.8f, "gradient"
    ),
    RAGE(
        "rage", "Rage", 240, "COINS",
        Color(0xFFB71C2B), Color(0xFF15161A), Color(0xFFFF4057), 0.7f, "hazard"
    ),
    SPACE(
        "space", "Space", 310, "COINS",
        Color(0xFF2E296B), Color(0xFF0F0D24), Color(0xFF9C7CFF), 0.8f, "space"
    ),
    ASIMOV(
        "asimov", "Asimov", 340, "COINS",
        Color(0xFFECEFF3), Color(0xFF21262D), Color(0xFFFF6D1F), 0.45f, "asimov"
    )
}

data class CoinPack(
    val id: String,
    val title: String,
    val coins: Int,
    val usdPrice: String,
    val badge: String? = null,
    val removesAds: Boolean = false
)

data class DailyRewardDef(
    val day: Int,
    val coins: Int,
    val label: String
)

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val target: Int,
    val rewardCoins: Int
)

data class LeaderboardRow(
    val rank: Int,
    val callsign: String,
    val score: Int,
    val weaponName: String,
    val isPlayer: Boolean = false
)

data class HudTarget(
    val id: Long,
    val normX: Float,    // 0.2f..0.8f
    val normY: Float,    // 0.22f..0.68f
    val sizeDp: Float,
    val hp: Int = 1,
    val isGold: Boolean = false,
    val spawnTimeMs: Long = System.currentTimeMillis(),
    val driftSpeed: Float = 0f,
    val driftPhase: Float = 0f
)

data class ShellCasing(
    val id: Long,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val rotation: Float,
    val vRot: Float,
    val alpha: Float,
    val age: Float
)

data class SmokePuff(
    val id: Long,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val alpha: Float
)

data class BulletProjectile(
    val id: Long,
    val dist: Float,
    val speed: Float,
    val alpha: Float,
    val age: Float
)

data class HitPopup(
    val id: Long,
    val text: String,
    val normX: Float,
    val normY: Float,
    val age: Float,
    val color: Color
)

enum class AttachmentId(
    val id: String,
    val displayName: String,
    val slot: String,
    val coinPrice: Int,
    val damageBonus: Int,
    val stabilityBonus: Int,
    val magBonus: Int,
    val recoilMult: Float,
    val adsBoost: Float
) {
    HOLO_SIGHT("holo_sight", "Holo Sight", "OPTIC", 80, 0, 8, 0, 0.94f, 1.15f),
    SUPPRESSOR("suppressor", "Tactical Suppressor", "MUZZLE", 110, 4, 10, 0, 0.84f, 1.0f),
    VERTICAL_GRIP("vertical_grip", "Vertical Foregrip", "UNDERBARREL", 95, 0, 14, 0, 0.78f, 1.05f),
    EXTENDED_MAG("extended_mag", "Extended Mag", "MAGAZINE", 120, 0, -2, 10, 1.04f, 0.98f),
    LASER_POINTER("laser_pointer", "Laser Pointer", "RAIL", 75, 2, 12, 0, 0.92f, 1.12f)
}

data class ActiveGrenadeState(
    val id: Long,
    val posX: Float,
    val posY: Float,
    val posZ: Float,
    val velX: Float,
    val velY: Float,
    val velZ: Float,
    val spinDeg: Float,
    val fuseRemainingSec: Float,
    val pinPulled: Boolean = true,
    val exploded: Boolean = false,
    val explosionAge: Float = 0f,
    val elapsedSec: Float = 0f
)

object GameCatalog {
    val weapons: List<WeaponSpec> = listOf(
        WeaponSpec(
            id = "m9_tac",
            name = "PKV3 Tactical",
            category = WeaponCategory.PISTOL,
            coinPrice = 0,
            usdPrice = "FREE",
            starterUnlocked = true,
            power = 42,
            fireRate = 68,
            stability = 82,
            magSize = 15,
            reloadMs = 2000L,
            fireDelayMs = 300L,
            isAutomatic = false,
            hasScope = false,
            scopeZoom = 1.6f,
            recoilKick = 1.0f,
            muzzleColor = Color(0xFFFFC14D),
            description = "Balanced sidearm with 15-round mag, crisp blowback & night sights.",
            previewDrawableRes = R.drawable.img_weapon_pistol
        ),
        WeaponSpec(
            id = "desert_fang",
            name = "Desert Fang",
            category = WeaponCategory.PISTOL,
            coinPrice = 160,
            usdPrice = "COINS",
            starterUnlocked = false,
            power = 76,
            fireRate = 40,
            stability = 54,
            magSize = 7,
            reloadMs = 1400L,
            fireDelayMs = 340L,
            isAutomatic = false,
            hasScope = true,
            scopeZoom = 2.0f,
            recoilKick = 1.35f,
            muzzleColor = Color(0xFFFF9800),
            description = "Heavy-caliber chrome hand cannon with mounted reflex optic."
        ),
        WeaponSpec(
            id = "mk47_viper",
            name = "M249 Viper LMG",
            category = WeaponCategory.RIFLE,
            coinPrice = 220,
            usdPrice = "COINS",
            starterUnlocked = false,
            power = 72,
            fireRate = 84,
            stability = 74,
            magSize = 100,
            reloadMs = 2200L,
            fireDelayMs = 105L,
            isAutomatic = true,
            hasScope = true,
            scopeZoom = 2.8f,
            recoilKick = 0.85f,
            muzzleColor = Color(0xFFFFC857),
            description = "Heavy squad machine gun with bipod, camo box mag & mounted optic.",
            previewDrawableRes = R.drawable.img_weapon_lmg
        ),
        WeaponSpec(
            id = "arc18_carbine",
            name = "ARC-18 Carbine",
            category = WeaponCategory.RIFLE,
            coinPrice = 260,
            usdPrice = "COINS",
            starterUnlocked = false,
            power = 62,
            fireRate = 90,
            stability = 86,
            magSize = 32,
            reloadMs = 1450L,
            fireDelayMs = 95L,
            isAutomatic = true,
            hasScope = true,
            scopeZoom = 3.2f,
            recoilKick = 0.6f,
            muzzleColor = Color(0xFFFFD166),
            description = "Ultra-stable modular carbine built for fast target transitions."
        ),
        WeaponSpec(
            id = "awm_recon",
            name = "AWM Recon",
            category = WeaponCategory.SNIPER,
            coinPrice = 380,
            usdPrice = "COINS",
            starterUnlocked = false,
            power = 95,
            fireRate = 24,
            stability = 76,
            magSize = 5,
            reloadMs = 2100L,
            fireDelayMs = 680L,
            isAutomatic = false,
            hasScope = true,
            scopeZoom = 6.0f,
            recoilKick = 1.6f,
            muzzleColor = Color(0xFFFFE082),
            description = "Long-range bolt-action rifle with 6x illuminated mil-dot scope.",
            previewDrawableRes = R.drawable.img_weapon_sniper
        ),
        WeaponSpec(
            id = "bar50_apex",
            name = "BAR-50 Apex",
            category = WeaponCategory.SNIPER,
            coinPrice = 620,
            usdPrice = "COINS",
            starterUnlocked = false,
            power = 100,
            fireRate = 30,
            stability = 60,
            magSize = 8,
            reloadMs = 2400L,
            fireDelayMs = 600L,
            isAutomatic = false,
            hasScope = true,
            scopeZoom = 8.0f,
            recoilKick = 1.85f,
            muzzleColor = Color(0xFFFF9100),
            description = "Anti-materiel precision platform with massive 8x ballistic optic."
        ),
        WeaponSpec(
            id = "m870_breach",
            name = "M870 Breacher",
            category = WeaponCategory.SHOTGUN,
            coinPrice = 290,
            usdPrice = "COINS",
            starterUnlocked = false,
            power = 88,
            fireRate = 34,
            stability = 56,
            magSize = 8,
            reloadMs = 1950L,
            fireDelayMs = 520L,
            isAutomatic = false,
            hasScope = false,
            scopeZoom = 1.4f,
            recoilKick = 1.55f,
            muzzleColor = Color(0xFFFF7A29),
            description = "Pump-action tactical scattergun delivering thunderous feedback."
        ),
        WeaponSpec(
            id = "str12_auto",
            name = "STR-12 Auto",
            category = WeaponCategory.SHOTGUN,
            coinPrice = 490,
            usdPrice = "COINS",
            starterUnlocked = false,
            power = 82,
            fireRate = 62,
            stability = 64,
            magSize = 12,
            reloadMs = 1850L,
            fireDelayMs = 260L,
            isAutomatic = true,
            hasScope = true,
            scopeZoom = 1.9f,
            recoilKick = 1.25f,
            muzzleColor = Color(0xFFFF944D),
            description = "Drum-fed automatic shotgun with rapid room-clearing cadence."
        ),
        WeaponSpec(
            id = "volt9_pulse",
            name = "Volt-9 Pulse",
            category = WeaponCategory.SPECIAL,
            coinPrice = 540,
            usdPrice = "COINS",
            starterUnlocked = false,
            power = 80,
            fireRate = 94,
            stability = 92,
            magSize = 40,
            reloadMs = 1350L,
            fireDelayMs = 80L,
            isAutomatic = true,
            hasScope = true,
            scopeZoom = 3.5f,
            recoilKick = 0.4f,
            muzzleColor = Color(0xFF2FD4F4),
            description = "Fictional plasma simulator emitting crisp electric cyan pulses."
        ),
        WeaponSpec(
            id = "nova_railx",
            name = "Nova Rail-X",
            category = WeaponCategory.SPECIAL,
            coinPrice = 780,
            usdPrice = "COINS",
            starterUnlocked = false,
            power = 98,
            fireRate = 52,
            stability = 95,
            magSize = 10,
            reloadMs = 1600L,
            fireDelayMs = 380L,
            isAutomatic = false,
            hasScope = true,
            scopeZoom = 5.5f,
            recoilKick = 0.9f,
            muzzleColor = Color(0xFF9C5CFF),
            description = "Prototype electromagnetic rail launcher with holographic scope."
        ),
        WeaponSpec(
            id = "pulse_pistol",
            name = "Pulse Pistol",
            category = WeaponCategory.PISTOL,
            coinPrice = 140,
            usdPrice = "COINS",
            starterUnlocked = true,
            power = 54,
            fireRate = 82,
            stability = 90,
            magSize = 18,
            reloadMs = 1350L,
            fireDelayMs = 165L,
            isAutomatic = false,
            hasScope = true,
            scopeZoom = 1.8f,
            recoilKick = 0.65f,
            muzzleColor = Color(0xFF2FD4F4),
            description = "Rapid-cycle kinetic sidearm with crisp micro-reflex sights & low recoil."
        ),
        WeaponSpec(
            id = "burst_carbine",
            name = "Burst Carbine",
            category = WeaponCategory.RIFLE,
            coinPrice = 210,
            usdPrice = "COINS",
            starterUnlocked = true,
            power = 68,
            fireRate = 86,
            stability = 88,
            magSize = 30,
            reloadMs = 1550L,
            fireDelayMs = 115L,
            isAutomatic = true,
            hasScope = true,
            scopeZoom = 3.0f,
            recoilKick = 0.58f,
            muzzleColor = Color(0xFFFFD54F),
            description = "Tactical modular carbine tuned for tight 3-round bursts and gyro accuracy."
        ),
        WeaponSpec(
            id = "compact_smg",
            name = "Compact SMG",
            category = WeaponCategory.RIFLE,
            coinPrice = 180,
            usdPrice = "COINS",
            starterUnlocked = true,
            power = 48,
            fireRate = 96,
            stability = 84,
            magSize = 36,
            reloadMs = 1280L,
            fireDelayMs = 74L,
            isAutomatic = true,
            hasScope = false,
            scopeZoom = 1.8f,
            recoilKick = 0.48f,
            muzzleColor = Color(0xFFFFAB40),
            description = "Featherweight close-quarters SMG built for fast AR mobility."
        ),
        WeaponSpec(
            id = "marksman_rifle",
            name = "Marksman Rifle",
            category = WeaponCategory.SNIPER,
            coinPrice = 320,
            usdPrice = "COINS",
            starterUnlocked = true,
            power = 89,
            fireRate = 48,
            stability = 90,
            magSize = 12,
            reloadMs = 1780L,
            fireDelayMs = 310L,
            isAutomatic = false,
            hasScope = true,
            scopeZoom = 4.5f,
            recoilKick = 0.92f,
            muzzleColor = Color(0xFF7BFFB0),
            description = "Semi-auto precision DMR with 4.5x optic and rapid follow-up shots."
        )
    )

    val attachments: List<AttachmentId> = AttachmentId.entries
    val skins: List<SkinId> = SkinId.entries

    fun attachmentById(id: String): AttachmentId? =
        attachments.firstOrNull { it.id == id }

    fun effectiveMagSize(weapon: WeaponSpec, attachmentIds: Set<String>): Int {
        val bonus = attachmentIds.mapNotNull { attachmentById(it)?.magBonus }.sum()
        return (weapon.magSize + bonus).coerceAtLeast(weapon.magSize)
    }

    fun effectiveRecoilMult(attachmentIds: Set<String>): Float {
        var mult = 1.0f
        attachmentIds.forEach { id ->
            attachmentById(id)?.let { mult *= it.recoilMult }
        }
        return mult.coerceIn(0.45f, 1.35f)
    }

    fun effectiveDamage(basePower: Int, attachmentIds: Set<String>): Int {
        val bonus = attachmentIds.mapNotNull { attachmentById(it)?.damageBonus }.sum()
        return (basePower + bonus).coerceIn(10, 125)
    }

    // Virtual coins only — zero real-money purchases, cards, UPI, or payment gateways.
    const val NO_ADS_COIN_COST = 500

    val coinPacks: List<CoinPack> = emptyList()

    val dailyRewards: List<DailyRewardDef> = listOf(
        DailyRewardDef(1, 50, "DAY 1"),
        DailyRewardDef(2, 75, "DAY 2"),
        DailyRewardDef(3, 100, "DAY 3"),
        DailyRewardDef(4, 150, "DAY 4"),
        DailyRewardDef(5, 200, "DAY 5"),
        DailyRewardDef(6, 275, "DAY 6"),
        DailyRewardDef(7, 500, "DAY 7")
    )

    val achievements: List<AchievementDef> = listOf(
        AchievementDef("first_shot", "First Trigger Pull", "Fire your first 10 simulated rounds", 10, 40),
        AchievementDef("marksman_50", "Range Marksman", "Hit 25 targets accurately", 25, 90),
        AchievementDef("scope_pro", "Eagle Optics", "Score 10 hits while looking through a scope", 10, 120),
        AchievementDef("arsenal_4", "Gun Collector", "Unlock 4 weapons in the showroom", 4, 150),
        AchievementDef("skin_fan", "Custom Coat", "Unlock 3 weapon skins", 3, 110),
        AchievementDef("ar_explorer", "Field Scout", "Enter AR Mode to preview a 3D weapon", 1, 75)
    )

    val starterLeaderboard: List<LeaderboardRow> = listOf(
        LeaderboardRow(1, "Valkyrie_99", 4820, "AWM Recon"),
        LeaderboardRow(2, "GhostOps", 4190, "Nova Rail-X"),
        LeaderboardRow(3, "IronSight", 3640, "MK-47 Viper"),
        LeaderboardRow(4, "DeltaWave", 2950, "ARC-18 Carbine"),
        LeaderboardRow(5, "ApexZero", 2310, "STR-12 Auto"),
        LeaderboardRow(6, "TacticFox", 1680, "M9 Tactical")
    )

    fun weaponById(id: String): WeaponSpec =
        weapons.firstOrNull { it.id == id } ?: weapons.first()

    fun skinById(id: String): SkinId =
        skins.firstOrNull { it.id == id } ?: SkinId.DEFAULT

    fun envById(id: String): EnvironmentMap =
        EnvironmentMap.entries.firstOrNull { it.id == id } ?: EnvironmentMap.DESERT_RANGE
}
