package com.example.render

import com.example.model.WeaponCategory
import com.example.model.WeaponSpec
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float)

enum class PartMaterial {
    PRIMARY_BODY,   // Gets full skin texture
    SECONDARY_TRIM, // Dark polymer / stock / contrast panel
    METAL_DARK,     // Barrel / bolt / rails / trigger / dark steel
    SLIDE_METAL,    // Brushed metallic upper slide / breech
    BORED_HOLE,     // Dark barrel bore / ejection recess
    ACCENT_ENERGY,  // Glowing stripe / energy core / sight dot / scope ring
    OPTIC_GLASS,    // Reflective cyan-tinted lens glass
    SKIN,           // Exposed human hand / forearm skin
    SKIN_SHADOW,    // Deeper crease / knuckle skin shade
    SKIN_NAIL,      // Subtle fingernail tip tone
    GLOVE_FABRIC,   // Olive-brown tactical fingerless glove body
    GLOVE_CARBON,   // Molded hard carbon knuckle armor / wrist strap
    SLEEVE_OLIVE,   // Ripstop olive tactical jacket forearm sleeve
    SLEEVE_PATCH    // Velcro utility patch on tactical sleeve
}

enum class PartGroup {
    WEAPON,
    SLIDE,
    TRIGGER,
    MAGAZINE,
    BOLT_HANDLE,
    TOP_COVER,
    SHELL_INSERT,
    RIGHT_HAND,
    TRIGGER_FINGER,
    LEFT_HAND
}

data class Face3D(
    val verts: List<Vec3>,
    val normal: Vec3,
    val material: PartMaterial,
    val faceSeed: Int,
    val isSlide: Boolean = false,
    val isSmooth: Boolean = false,
    val partGroup: PartGroup = if (isSlide) PartGroup.SLIDE else PartGroup.WEAPON
)

/**
 * Exact weapon-local 3D socket & camera rig specification so weapon mesh,
 * 3D hand/forearm mesh, muzzle flash, tracer origin, shell ejection, and
 * recoil pivot are ALWAYS locked in one unified coordinate space.
 *
 * Coordinate convention (right-handed weapon local space):
 *  +X = muzzle forward
 *  +Y = up (toward sights)
 *  +Z = right side of gun (toward viewer in right-side profile)
 */
data class WeaponRigSpec(
    val gripAnchor: Vec3,        // GripSocket_Right: Right palm center locked tightly on handle backstrap
    val gripTiltDeg: Float,      // Handle angle (matches grip box tilt)
    val triggerPos: Vec3,        // Exact trigger tip where right index finger rests
    val supportGripAnchor: Vec3, // GripSocket_Left: Left support hand anchor (cups pistol OR holds foregrip)
    val muzzleTip: Vec3,         // Exact barrel tip exit for flash & tracer
    val ejectionPort: Vec3,      // Exact ejection port for brass shell casings
    val slideBlowbackDist: Float,// Distance upper slide kicks back along -X
    val isTwoHandedLongGun: Boolean,
    val fpScale: Float,          // First-person hip-fire scale factor
    val fpYawDeg: Float,         // Default hip-fire yaw (>90° angles barrel naturally inward toward center reticle)
    val fpPitchDeg: Float,       // Default hip-fire local muzzle elevation (+ = nose up, - = nose down)
    val fpRollDeg: Float,        // Default hip-fire local barrel cant (- = natural right-hand inward cant)
    val fpOffsetX: Float,        // Screen X anchor (lower-right hip-fire framing)
    val fpOffsetY: Float,        // Screen Y anchor (lower-right hip-fire framing)
    val fpCamDist: Float,        // Safe perspective camera distance (prevents clipping)
    val recoilClimbDeg: Float,   // Upward muzzle kick per shot (around local Z)
    val recoilBackDist: Float,   // Backward kick along barrel (-X)
    val scopeMountY: Float = 0.25f,
    val adsOffsetY: Float = 0.27f,
    val adsScale: Float = 1.15f,
    val hasVerticalGripPose: Boolean = false,
    val hasLaserClearance: Boolean = false,
    val verticalGripSocket: Vec3? = null,
    val laserSocket: Vec3? = null,
    val supportThumbClearanceZ: Float = 0f
) {
    /** Semantic alias matching GripSocket_Right contract. */
    val gripSocketRight: Vec3 get() = gripAnchor

    /** Semantic alias matching GripSocket_Left contract. */
    val gripSocketLeft: Vec3 get() = supportGripAnchor
}

/**
 * Generates smooth, high-detail 3D polygon meshes for all weapon classes
 * with beveled pistol slides, hollow crowns, contoured frames/beavertails,
 * exposed chambers, tritium night sights, and high-segment curved barrels.
 */
object Weapon3DMeshBuilder {
    private val cache = mutableMapOf<String, List<Face3D>>()
    private val rigCache = mutableMapOf<String, WeaponRigSpec>()
    private val resolvedRigCache = mutableMapOf<String, WeaponRigSpec>()

    fun buildWeapon(spec: WeaponSpec): List<Face3D> =
        cache.getOrPut(spec.id) { generate(spec) }

    fun rigFor(spec: WeaponSpec): WeaponRigSpec =
        rigCache.getOrPut(spec.id) { computeRig(spec) }

    /**
     * Resolves a weapon's rig with active attachment overrides (`vertical_grip`, `laser_pointer`)
     * so left/right grip sockets and attachment meshes always share one single source of truth.
     */
    fun resolveRig(spec: WeaponSpec, equippedAttachments: Set<String>): WeaponRigSpec {
        val hasVfg = "vertical_grip" in equippedAttachments
        val hasLaser = "laser_pointer" in equippedAttachments
        if (!hasVfg && !hasLaser) return rigFor(spec)

        val key = "${spec.id}|vfg=$hasVfg|lsr=$hasLaser"
        return resolvedRigCache.getOrPut(key) {
            val base = rigFor(spec)
            val vfgX = if (base.isTwoHandedLongGun) {
                base.supportGripAnchor.x + 0.06f
            } else {
                base.muzzleTip.x * 0.42f
            }
            val vfgY = if (base.isTwoHandedLongGun) {
                base.supportGripAnchor.y - 0.02f
            } else {
                base.muzzleTip.y - 0.16f
            }
            val laserX = if (base.isTwoHandedLongGun) {
                base.muzzleTip.x * 0.56f
            } else {
                base.muzzleTip.x * 0.52f
            }
            val laserY = base.muzzleTip.y - 0.065f
            val laserZ = 0.062f

            val overriddenSupport = when {
                hasVfg -> Vec3(vfgX, vfgY - 0.082f, -0.012f)
                hasLaser -> Vec3(
                    base.supportGripAnchor.x,
                    base.supportGripAnchor.y - 0.014f,
                    base.supportGripAnchor.z - 0.008f
                )
                else -> base.supportGripAnchor
            }

            base.copy(
                supportGripAnchor = overriddenSupport,
                hasVerticalGripPose = hasVfg,
                hasLaserClearance = hasLaser,
                verticalGripSocket = if (hasVfg) Vec3(vfgX, vfgY, 0f) else null,
                laserSocket = if (hasLaser) Vec3(laserX, laserY, laserZ) else null,
                supportThumbClearanceZ = if (hasLaser) 0.026f else 0f
            )
        }
    }

    private fun computeRig(spec: WeaponSpec): WeaponRigSpec = when (spec.id) {
        "pulse_pistol" -> WeaponRigSpec(
            gripAnchor = Vec3(-0.235f, -0.165f, 0f),
            gripTiltDeg = -14f,
            triggerPos = Vec3(-0.042f, -0.042f, 0.015f),
            supportGripAnchor = Vec3(-0.065f, -0.205f, -0.078f),
            muzzleTip = Vec3(0.64f, 0.165f, 0f),
            ejectionPort = Vec3(0.05f, 0.21f, 0.085f),
            slideBlowbackDist = 0.125f,
            isTwoHandedLongGun = false,
            fpScale = 1.06f,
            fpYawDeg = 109.0f,
            fpPitchDeg = 2.2f,
            fpRollDeg = -4.8f,
            fpOffsetX = 0.158f,
            fpOffsetY = 0.228f,
            fpCamDist = 4.00f,
            recoilClimbDeg = 6.2f,
            recoilBackDist = 0.090f,
            scopeMountY = 0.30f,
            adsOffsetY = 0.304f,
            adsScale = 1.18f
        )

        "compact_smg" -> WeaponRigSpec(
            gripAnchor = Vec3(-0.265f, -0.150f, 0f),
            gripTiltDeg = -18f,
            triggerPos = Vec3(-0.115f, -0.044f, 0.018f),
            supportGripAnchor = Vec3(0.39f, -0.068f, -0.056f),
            muzzleTip = Vec3(1.36f, 0.105f, 0f),
            ejectionPort = Vec3(0.08f, 0.13f, 0.095f),
            slideBlowbackDist = 0.072f,
            isTwoHandedLongGun = true,
            fpScale = 0.90f,
            fpYawDeg = 110.5f,
            fpPitchDeg = 2.0f,
            fpRollDeg = -4.6f,
            fpOffsetX = 0.174f,
            fpOffsetY = 0.220f,
            fpCamDist = 4.35f,
            recoilClimbDeg = 4.6f,
            recoilBackDist = 0.095f,
            scopeMountY = 0.30f,
            adsOffsetY = 0.218f,
            adsScale = 0.98f
        )

        "burst_carbine" -> WeaponRigSpec(
            gripAnchor = Vec3(-0.28f, -0.15f, 0f),
            gripTiltDeg = -18f,
            triggerPos = Vec3(-0.12f, -0.045f, 0.018f),
            supportGripAnchor = Vec3(0.50f, -0.064f, -0.060f),
            muzzleTip = Vec3(1.38f, 0.105f, 0f),
            ejectionPort = Vec3(0.08f, 0.13f, 0.095f),
            slideBlowbackDist = 0.075f,
            isTwoHandedLongGun = true,
            fpScale = 0.86f,
            fpYawDeg = 110.0f,
            fpPitchDeg = 1.8f,
            fpRollDeg = -4.2f,
            fpOffsetX = 0.180f,
            fpOffsetY = 0.214f,
            fpCamDist = 4.45f,
            recoilClimbDeg = 5.0f,
            recoilBackDist = 0.108f,
            scopeMountY = 0.32f,
            adsOffsetY = 0.282f,
            adsScale = 0.96f
        )

        "marksman_rifle" -> WeaponRigSpec(
            gripAnchor = Vec3(-0.27f, -0.135f, 0f),
            gripTiltDeg = -15f,
            triggerPos = Vec3(-0.11f, -0.04f, 0.018f),
            supportGripAnchor = Vec3(0.48f, -0.052f, -0.065f),
            muzzleTip = Vec3(1.62f, 0.115f, 0f),
            ejectionPort = Vec3(-0.04f, 0.13f, 0.095f),
            slideBlowbackDist = 0.088f,
            isTwoHandedLongGun = true,
            fpScale = 0.80f,
            fpYawDeg = 109.0f,
            fpPitchDeg = 1.6f,
            fpRollDeg = -3.4f,
            fpOffsetX = 0.188f,
            fpOffsetY = 0.210f,
            fpCamDist = 4.75f,
            recoilClimbDeg = 9.2f,
            recoilBackDist = 0.155f,
            scopeMountY = 0.34f,
            adsOffsetY = 0.248f,
            adsScale = 0.92f
        )

        else -> when (spec.category) {
            WeaponCategory.PISTOL -> {
                val heavy = spec.id == "desert_fang"
                WeaponRigSpec(
                    gripAnchor = Vec3(-0.24f, -0.17f, 0f),
                    gripTiltDeg = -14f,
                    triggerPos = Vec3(-0.045f, -0.042f, 0.015f),
                    supportGripAnchor = Vec3(-0.080f, -0.208f, -0.076f),
                    muzzleTip = Vec3(if (heavy) 0.72f else 0.64f, 0.165f, 0f),
                    ejectionPort = Vec3(0.05f, 0.21f, 0.085f),
                    slideBlowbackDist = 0.135f,
                    isTwoHandedLongGun = false,
                    fpScale = 1.06f,
                    fpYawDeg = 109.5f,    // Natural inward angle toward center crosshair
                    fpPitchDeg = 2.4f,    // Slight muzzle lift aiming toward center reticle
                    fpRollDeg = -5.2f,    // Natural ergonomic wrist cant
                    fpOffsetX = 0.165f,   // Lower-right hip-fire framing (clear center sightline!)
                    fpOffsetY = 0.232f,
                    fpCamDist = 4.00f,
                    recoilClimbDeg = if (heavy) 10.5f else 6.8f,
                    recoilBackDist = if (heavy) 0.14f else 0.095f,
                    scopeMountY = 0.30f,
                    adsOffsetY = if (spec.hasScope) 0.306f else 0.282f,
                    adsScale = 1.18f
                )
            }
            WeaponCategory.RIFLE -> {
                val isLmg = spec.id == "mk47_viper"
                WeaponRigSpec(
                    gripAnchor = Vec3(-0.28f, -0.15f, 0f),
                    gripTiltDeg = -18f,
                    triggerPos = Vec3(-0.12f, -0.045f, 0.018f),
                    supportGripAnchor = Vec3(if (isLmg) 0.44f else 0.50f, -0.064f, -0.060f),
                    muzzleTip = Vec3(if (isLmg) 1.48f else 1.38f, 0.105f, 0f),
                    ejectionPort = Vec3(0.08f, 0.13f, 0.095f),
                    slideBlowbackDist = 0.075f,
                    isTwoHandedLongGun = true,
                    fpScale = if (isLmg) 0.82f else 0.86f,
                    fpYawDeg = 110.0f,
                    fpPitchDeg = 1.8f,
                    fpRollDeg = -4.2f,
                    fpOffsetX = 0.180f,
                    fpOffsetY = 0.214f,
                    fpCamDist = 4.45f,
                    recoilClimbDeg = 5.4f,
                    recoilBackDist = 0.115f,
                    scopeMountY = 0.32f,
                    adsOffsetY = 0.278f,
                    adsScale = if (isLmg) 0.90f else 0.95f
                )
            }
            WeaponCategory.SNIPER -> {
                val isBar = spec.id == "bar50_apex"
                WeaponRigSpec(
                    gripAnchor = Vec3(-0.27f, -0.13f, 0f),
                    gripTiltDeg = -15f,
                    triggerPos = Vec3(-0.11f, -0.04f, 0.018f),
                    supportGripAnchor = Vec3(0.46f, -0.048f, -0.065f),
                    muzzleTip = Vec3(if (isBar) 1.72f else 1.62f, 0.115f, 0f),
                    ejectionPort = Vec3(-0.04f, 0.13f, 0.095f),
                    slideBlowbackDist = 0.09f,
                    isTwoHandedLongGun = true,
                    fpScale = 0.80f,
                    fpYawDeg = 109.0f,
                    fpPitchDeg = 1.6f,
                    fpRollDeg = -3.4f,
                    fpOffsetX = 0.188f,
                    fpOffsetY = 0.210f,
                    fpCamDist = 4.75f,
                    recoilClimbDeg = 11.5f,
                    recoilBackDist = 0.18f,
                    scopeMountY = 0.34f,
                    adsOffsetY = 0.248f,
                    adsScale = 0.92f
                )
            }
            WeaponCategory.SHOTGUN -> WeaponRigSpec(
                gripAnchor = Vec3(-0.27f, -0.14f, 0f),
                gripTiltDeg = -22f,
                triggerPos = Vec3(-0.12f, -0.04f, 0.018f),
                supportGripAnchor = Vec3(0.56f, -0.02f, -0.068f),
                muzzleTip = Vec3(1.28f, 0.125f, 0f),
                ejectionPort = Vec3(0.06f, 0.12f, 0.095f),
                slideBlowbackDist = 0.11f,
                isTwoHandedLongGun = true,
                fpScale = 0.86f,
                fpYawDeg = 110.0f,
                fpPitchDeg = 1.8f,
                fpRollDeg = -4.2f,
                fpOffsetX = 0.178f,
                fpOffsetY = 0.214f,
                fpCamDist = 4.40f,
                recoilClimbDeg = 10.5f,
                recoilBackDist = 0.17f,
                scopeMountY = 0.28f,
                adsOffsetY = 0.222f,
                adsScale = 0.95f
            )
            WeaponCategory.KNIFE -> WeaponRigSpec(
                gripAnchor = Vec3(-0.42f, 0.03f, 0f),
                gripTiltDeg = 0f,
                triggerPos = Vec3(-0.26f, 0.04f, 0.03f),
                supportGripAnchor = Vec3(-0.48f, -0.08f, -0.08f),
                muzzleTip = Vec3(0.84f, 0.06f, 0f),
                ejectionPort = Vec3(0.0f, 0.1f, 0.04f),
                slideBlowbackDist = 0f,
                isTwoHandedLongGun = false,
                fpScale = 1.00f,
                fpYawDeg = 112f,
                fpPitchDeg = 4f,
                fpRollDeg = -6f,
                fpOffsetX = 0.16f,
                fpOffsetY = 0.20f,
                fpCamDist = 4.00f,
                recoilClimbDeg = 14f,
                recoilBackDist = -0.15f,
                adsOffsetY = 0.16f,
                adsScale = 1.04f
            )
            WeaponCategory.GRENADE -> WeaponRigSpec(
                gripAnchor = Vec3(0f, -0.05f, 0f),
                gripTiltDeg = 0f,
                triggerPos = Vec3(0.14f, 0.18f, 0.05f),
                supportGripAnchor = Vec3(-0.14f, -0.06f, -0.10f),
                muzzleTip = Vec3(0.0f, 0.36f, 0f),
                ejectionPort = Vec3(0.0f, 0.32f, 0.12f),
                slideBlowbackDist = 0f,
                isTwoHandedLongGun = false,
                fpScale = 0.86f,
                fpYawDeg = 120f,
                fpPitchDeg = 6f,
                fpRollDeg = 0f,
                fpOffsetX = 0.17f,
                fpOffsetY = 0.22f,
                fpCamDist = 4.30f,
                recoilClimbDeg = 8f,
                recoilBackDist = 0.07f,
                adsOffsetY = 0.20f,
                adsScale = 0.94f
            )
            else -> WeaponRigSpec(
                gripAnchor = Vec3(-0.27f, -0.15f, 0f),
                gripTiltDeg = -18f,
                triggerPos = Vec3(-0.11f, -0.04f, 0.018f),
                supportGripAnchor = Vec3(0.42f, -0.05f, -0.065f),
                muzzleTip = Vec3(1.26f, 0.09f, 0f),
                ejectionPort = Vec3(0.12f, 0.12f, 0.095f),
                slideBlowbackDist = 0.06f,
                isTwoHandedLongGun = true,
                fpScale = 0.64f,
                fpYawDeg = 112f,
                fpPitchDeg = 2.2f,
                fpRollDeg = -3.8f,
                fpOffsetX = 0.180f,
                fpOffsetY = 0.180f,
                fpCamDist = 5.55f,
                recoilClimbDeg = 4.8f,
                recoilBackDist = 0.09f,
                scopeMountY = 0.32f,
                adsOffsetY = 0.245f,
                adsScale = 0.72f
            )
        }
    }

    private fun generate(spec: WeaponSpec): List<Face3D> {
        val out = mutableListOf<Face3D>()
        var seed = spec.id.hashCode()
        fun nextSeed(): Int {
            seed = seed * 1103515245 + 12345
            return seed
        }

        fun box(
            cx: Float, cy: Float, cz: Float,
            sx: Float, sy: Float, sz: Float,
            mat: PartMaterial,
            tiltZDeg: Float = 0f,
            isSlide: Boolean = false,
            group: PartGroup = if (isSlide) PartGroup.SLIDE else PartGroup.WEAPON,
            smooth: Boolean = false
        ) {
            val hx = sx * 0.5f
            val hy = sy * 0.5f
            val hz = sz * 0.5f
            val rad = Math.toRadians(tiltZDeg.toDouble()).toFloat()
            val c = cos(rad)
            val s = sin(rad)
            fun p(lx: Float, ly: Float, lz: Float): Vec3 {
                val rx = lx * c - ly * s
                val ry = lx * s + ly * c
                return Vec3(cx + rx, cy + ry, cz + lz)
            }
            val v = arrayOf(
                p(-hx, -hy, -hz), p(hx, -hy, -hz), p(hx, hy, -hz), p(-hx, hy, -hz),
                p(-hx, -hy, hz),  p(hx, -hy, hz),  p(hx, hy, hz),  p(-hx, hy, hz)
            )
            fun n(nx: Float, ny: Float, nz: Float) = Vec3(nx * c - ny * s, nx * s + ny * c, nz)
            out.add(Face3D(listOf(v[4], v[5], v[6], v[7]), n(0f, 0f, 1f), mat, nextSeed(), isSlide, smooth, group))
            out.add(Face3D(listOf(v[1], v[0], v[3], v[2]), n(0f, 0f, -1f), mat, nextSeed(), isSlide, smooth, group))
            out.add(Face3D(listOf(v[5], v[1], v[2], v[6]), n(1f, 0f, 0f), mat, nextSeed(), isSlide, smooth, group))
            out.add(Face3D(listOf(v[0], v[4], v[7], v[3]), n(-1f, 0f, 0f), mat, nextSeed(), isSlide, smooth, group))
            out.add(Face3D(listOf(v[7], v[6], v[2], v[3]), n(0f, 1f, 0f), mat, nextSeed(), isSlide, smooth, group))
            out.add(Face3D(listOf(v[0], v[1], v[5], v[4]), n(0f, -1f, 0f), mat, nextSeed(), isSlide, smooth, group))
        }

        /** Extrudes a 2D cross-section polygon in YZ plane along X from x0..x1 (for beveled slides & grips!). */
        fun extrudeYZ(
            x0: Float, x1: Float,
            profile: List<Pair<Float, Float>>, // (y, z) CCW when viewed from +X
            mat: PartMaterial,
            capMat: PartMaterial = mat,
            isSlide: Boolean = false,
            group: PartGroup = if (isSlide) PartGroup.SLIDE else PartGroup.WEAPON,
            smooth: Boolean = false
        ) {
            val k = profile.size
            val r0 = profile.map { (y, z) -> Vec3(x0, y, z) }
            val r1 = profile.map { (y, z) -> Vec3(x1, y, z) }
            for (i in 0 until k) {
                val j = (i + 1) % k
                val dy = profile[j].first - profile[i].first
                val dz = profile[j].second - profile[i].second
                // Outward normal perpendicular to (dy, dz)
                val ny = dz
                val nz = -dy
                val nLen = sqrt(ny * ny + nz * nz).coerceAtLeast(1e-5f)
                val n = Vec3(0f, ny / nLen, nz / nLen)
                out.add(Face3D(listOf(r0[i], r1[i], r1[j], r0[j]), n, mat, nextSeed(), isSlide, smooth, group))
            }
            out.add(Face3D(r1, Vec3(1f, 0f, 0f), capMat, nextSeed(), isSlide, smooth, group))
            out.add(Face3D(r0.reversed(), Vec3(-1f, 0f, 0f), capMat, nextSeed(), isSlide, smooth, group))
        }

        fun cylinderX(
            x0: Float, x1: Float, cy: Float, cz: Float,
            radius: Float, segments: Int, mat: PartMaterial,
            capColorMat: PartMaterial = mat,
            isSlide: Boolean = false,
            group: PartGroup = if (isSlide) PartGroup.SLIDE else PartGroup.WEAPON
        ) {
            val ring0 = ArrayList<Vec3>(segments)
            val ring1 = ArrayList<Vec3>(segments)
            for (i in 0 until segments) {
                val a = (2.0 * Math.PI * i / segments).toFloat()
                val dy = sin(a) * radius
                val dz = cos(a) * radius
                ring0.add(Vec3(x0, cy + dy, cz + dz))
                ring1.add(Vec3(x1, cy + dy, cz + dz))
            }
            for (i in 0 until segments) {
                val j = (i + 1) % segments
                val aMid = (2.0 * Math.PI * (i + 0.5f) / segments).toFloat()
                val n = Vec3(0f, sin(aMid), cos(aMid))
                out.add(Face3D(listOf(ring0[i], ring1[i], ring1[j], ring0[j]), n, mat, nextSeed(), isSlide, true, group))
            }
            out.add(Face3D(ring1, Vec3(1f, 0f, 0f), capColorMat, nextSeed(), isSlide, false, group))
            out.add(Face3D(ring0.reversed(), Vec3(-1f, 0f, 0f), capColorMat, nextSeed(), isSlide, false, group))
        }

        fun addMountedScope(xCenter: Float, yBase: Float, length: Float, tubeRadius: Float, bigBell: Boolean) {
            val mountH = 0.085f
            box(xCenter - length * 0.23f, yBase + mountH * 0.5f, 0f, 0.075f, mountH, tubeRadius * 1.9f, PartMaterial.METAL_DARK)
            box(xCenter + length * 0.23f, yBase + mountH * 0.5f, 0f, 0.075f, mountH, tubeRadius * 1.9f, PartMaterial.METAL_DARK)
            val cy = yBase + mountH + tubeRadius * 0.85f
            cylinderX(xCenter - length * 0.5f, xCenter + length * 0.34f, cy, 0f, tubeRadius, 12, PartMaterial.METAL_DARK, PartMaterial.OPTIC_GLASS)
            val bellR = if (bigBell) tubeRadius * 1.55f else tubeRadius * 1.25f
            cylinderX(xCenter + length * 0.31f, xCenter + length * 0.54f, cy, 0f, bellR, 12, PartMaterial.SECONDARY_TRIM, PartMaterial.OPTIC_GLASS)
            cylinderX(xCenter - length * 0.56f, xCenter - length * 0.38f, cy, 0f, tubeRadius * 1.22f, 12, PartMaterial.SECONDARY_TRIM, PartMaterial.OPTIC_GLASS)
            if (bigBell) {
                box(xCenter + length * 0.53f, cy + bellR * 1.35f, 0f, 0.025f, bellR * 0.95f, bellR * 1.35f, PartMaterial.SECONDARY_TRIM, tiltZDeg = -10f)
                box(xCenter - length * 0.54f, cy + tubeRadius * 1.5f, 0f, 0.025f, tubeRadius * 0.9f, tubeRadius * 1.3f, PartMaterial.SECONDARY_TRIM, tiltZDeg = 12f)
            }
            cylinderX(xCenter - 0.03f, xCenter + 0.03f, cy + tubeRadius * 1.22f, 0f, 0.042f, 10, PartMaterial.ACCENT_ENERGY, PartMaterial.METAL_DARK)
            box(xCenter, cy, tubeRadius * 1.15f, 0.08f, 0.08f, 0.06f, PartMaterial.METAL_DARK)
        }

        when (spec.category) {
            WeaponCategory.PISTOL -> {
                val heavy = spec.id == "desert_fang"
                val slideX0 = if (heavy) -0.42f else -0.38f
                val slideX1 = if (heavy) 0.58f else 0.54f
                val hw = if (heavy) 0.080f else 0.072f
                val bevelW = hw * 0.72f
                val yBot = 0.095f
                val yMid = if (heavy) 0.195f else 0.178f
                val yTop = if (heavy) 0.236f else 0.214f

                // Multi-beveled ergonomic slide profile (real tactical pistol cross-section!)
                val slideProfile = listOf(
                    yBot to hw,
                    yMid to hw,
                    yTop to bevelW,
                    yTop to -bevelW,
                    yMid to -hw,
                    yBot to -hw
                )
                extrudeYZ(slideX0, slideX1, slideProfile, PartMaterial.PRIMARY_BODY, PartMaterial.SLIDE_METAL, isSlide = true)
                // Brushed top flat deck highlight strip
                box((slideX0 + slideX1) * 0.5f, yTop + 0.004f, 0f, (slideX1 - slideX0) * 0.97f, 0.012f, bevelW * 1.78f, PartMaterial.SLIDE_METAL, isSlide = true, smooth = true)

                // Recessed ejection port with bright brushed-steel barrel hood visible inside
                box(0.055f, yTop - 0.002f, hw * 0.18f, 0.23f, 0.028f, hw * 1.32f, PartMaterial.BORED_HOLE, isSlide = true)
                box(0.065f, yTop - 0.004f, hw * 0.14f, 0.21f, 0.032f, hw * 1.18f, PartMaterial.SLIDE_METAL, isSlide = true, smooth = true)
                // External extractor bar on right slide flank
                box(-0.07f, 0.168f, hw + 0.006f, 0.10f, 0.024f, 0.014f, PartMaterial.METAL_DARK, isSlide = true)

                // Dense crisp vertical rear slide serrations (8 machined ribs matching reference)
                for (i in 0 until 8) {
                    val sx = -0.34f + i * 0.024f
                    box(sx, 0.145f, 0f, 0.012f, 0.088f, hw * 2f + 0.012f, PartMaterial.METAL_DARK, tiltZDeg = 0f, isSlide = true)
                }
                // Dense crisp vertical front press-check serrations (5 ribs matching reference)
                for (i in 0 until 5) {
                    val sx = 0.27f + i * 0.024f
                    box(sx, 0.145f, 0f, 0.012f, 0.082f, hw * 2f + 0.010f, PartMaterial.METAL_DARK, tiltZDeg = 0f, isSlide = true)
                }

                // Precision 12-segment cylindrical barrel + stainless muzzle crown + dark hollow bore
                val barrelTipX = if (heavy) 0.72f else 0.64f
                val barrelR = if (heavy) 0.048f else 0.038f
                cylinderX(0.10f, barrelTipX - 0.02f, 0.165f, 0f, barrelR, 12, PartMaterial.METAL_DARK, PartMaterial.BORED_HOLE)
                cylinderX(barrelTipX - 0.025f, barrelTipX, 0.165f, 0f, barrelR * 1.04f, 12, PartMaterial.SLIDE_METAL, PartMaterial.BORED_HOLE)
                // Inner bore recess
                cylinderX(barrelTipX - 0.01f, barrelTipX + 0.004f, 0.165f, 0f, barrelR * 0.62f, 10, PartMaterial.BORED_HOLE, PartMaterial.BORED_HOLE)
                // Full-length steel recoil guide rod + cap beneath barrel
                cylinderX(0.26f, 0.56f, 0.084f, 0f, 0.023f, 10, PartMaterial.SLIDE_METAL, PartMaterial.METAL_DARK)

                // Contoured lower alloy/polymer frame & dust cover
                val frameProfile = listOf(
                    0.002f to hw * 0.80f,
                    0.025f to hw * 0.94f,
                    0.098f to hw * 0.94f,
                    0.098f to -hw * 0.94f,
                    0.025f to -hw * 0.94f,
                    0.002f to -hw * 0.80f
                )
                extrudeYZ(-0.37f, 0.52f, frameProfile, PartMaterial.SECONDARY_TRIM, PartMaterial.METAL_DARK)

                // Machined underbarrel Picatinny tactical rail notches
                for (i in 0..3) {
                    box(0.22f + i * 0.072f, -0.008f, 0f, 0.040f, 0.024f, hw * 1.56f, PartMaterial.METAL_DARK)
                }

                // Swept ergonomic Beavertail tang (protects webbing of right hand!)
                box(-0.415f, 0.068f, 0f, 0.13f, 0.056f, hw * 1.48f, PartMaterial.SECONDARY_TRIM, tiltZDeg = 18f, smooth = true)
                box(-0.46f, 0.052f, 0f, 0.07f, 0.036f, hw * 1.24f, PartMaterial.SECONDARY_TRIM, tiltZDeg = 28f, smooth = true)

                // Controls: Takedown lever, Slide Stop, Magazine Release Button (both sides accented)
                box(0.11f, 0.068f, hw * 0.96f, 0.055f, 0.024f, 0.022f, PartMaterial.METAL_DARK)
                box(-0.15f, 0.088f, hw * 0.96f, 0.082f, 0.022f, 0.024f, PartMaterial.SLIDE_METAL)
                box(-0.15f, 0.088f, -hw * 0.96f, 0.082f, 0.022f, 0.024f, PartMaterial.SLIDE_METAL)
                cylinderX(-0.145f, -0.105f, -0.038f, -hw * 0.98f, 0.018f, 8, PartMaterial.METAL_DARK)
                cylinderX(-0.145f, -0.105f, -0.038f, hw * 0.98f, 0.018f, 8, PartMaterial.METAL_DARK)

                // Exposed skeletonized hammer at rear
                box(-0.41f, 0.132f, 0f, 0.052f, 0.095f, 0.034f, PartMaterial.SLIDE_METAL, tiltZDeg = 26f)
                box(-0.432f, 0.172f, 0f, 0.036f, 0.028f, 0.040f, PartMaterial.METAL_DARK, tiltZDeg = 26f)

                // Contoured Grip Frame angled back (-14 deg) + textured side grip inlays
                box(-0.26f, -0.215f, 0f, 0.215f, 0.45f, 0.134f, PartMaterial.SECONDARY_TRIM, tiltZDeg = -14f, smooth = true)
                // Checkered ergonomic side panels (left & right)
                box(-0.26f, -0.215f, 0.070f, 0.145f, 0.33f, 0.018f, PartMaterial.PRIMARY_BODY, tiltZDeg = -14f)
                box(-0.26f, -0.215f, -0.070f, 0.145f, 0.33f, 0.018f, PartMaterial.PRIMARY_BODY, tiltZDeg = -14f)
                // Subtle grip screws on panels
                cylinderX(-0.26f, -0.24f, -0.11f, 0.076f, 0.011f, 6, PartMaterial.SLIDE_METAL)
                cylinderX(-0.29f, -0.27f, -0.32f, 0.076f, 0.011f, 6, PartMaterial.SLIDE_METAL)

                // Removable Magazine body & flared baseplate (PartGroup.MAGAZINE animates cleanly during reload!)
                box(-0.31f, -0.36f, 0f, 0.175f, 0.22f, 0.116f, PartMaterial.METAL_DARK, tiltZDeg = -14f, group = PartGroup.MAGAZINE)
                box(-0.338f, -0.468f, 0f, 0.235f, 0.056f, 0.146f, PartMaterial.METAL_DARK, tiltZDeg = -14f, group = PartGroup.MAGAZINE)
                box(-0.342f, -0.494f, 0f, 0.19f, 0.018f, 0.11f, PartMaterial.SLIDE_METAL, tiltZDeg = -14f, group = PartGroup.MAGAZINE)

                // Open rounded Trigger Guard Loop + Curved Trigger (animates on fire!)
                box(-0.045f, -0.108f, 0f, 0.21f, 0.024f, 0.064f, PartMaterial.SECONDARY_TRIM, smooth = true)
                box(0.062f, -0.052f, 0f, 0.026f, 0.112f, 0.064f, PartMaterial.SECONDARY_TRIM, tiltZDeg = -12f, smooth = true)
                box(-0.048f, -0.046f, 0f, 0.024f, 0.088f, 0.032f, PartMaterial.SLIDE_METAL, tiltZDeg = 22f, group = PartGroup.TRIGGER)
                box(-0.040f, -0.066f, 0f, 0.018f, 0.030f, 0.030f, PartMaterial.ACCENT_ENERGY, tiltZDeg = 22f, group = PartGroup.TRIGGER)

                // Crisp 3-Dot Tritium Night Sights
                box(0.49f, yTop + 0.025f, 0f, 0.042f, 0.042f, 0.034f, PartMaterial.METAL_DARK, isSlide = true)
                box(0.468f, yTop + 0.028f, 0f, 0.014f, 0.018f, 0.018f, PartMaterial.ACCENT_ENERGY, isSlide = true)
                box(-0.33f, yTop + 0.025f, -0.032f, 0.054f, 0.042f, 0.030f, PartMaterial.METAL_DARK, isSlide = true)
                box(-0.33f, yTop + 0.025f, 0.032f, 0.054f, 0.042f, 0.030f, PartMaterial.METAL_DARK, isSlide = true)
                box(-0.354f, yTop + 0.028f, -0.032f, 0.014f, 0.016f, 0.016f, PartMaterial.ACCENT_ENERGY, isSlide = true)
                box(-0.354f, yTop + 0.028f, 0.032f, 0.014f, 0.016f, 0.016f, PartMaterial.ACCENT_ENERGY, isSlide = true)

                if (spec.hasScope) {
                    box(0.02f, yTop + 0.065f, 0f, 0.25f, 0.10f, 0.116f, PartMaterial.METAL_DARK, isSlide = true)
                    box(0.02f, yTop + 0.072f, 0f, 0.21f, 0.066f, 0.126f, PartMaterial.OPTIC_GLASS, isSlide = true)
                }
            }

            WeaponCategory.RIFLE -> {
                val isLmg = spec.id == "mk47_viper"
                val isCarbine = spec.id == "arc18_carbine"
                if (isLmg) {
                    box(0.04f, 0.09f, 0f, 0.94f, 0.22f, 0.175f, PartMaterial.PRIMARY_BODY)
                    box(0.02f, 0.21f, 0f, 0.62f, 0.055f, 0.165f, PartMaterial.SLIDE_METAL, group = PartGroup.TOP_COVER)
                    box(0.42f, 0.31f, 0f, 0.26f, 0.045f, 0.045f, PartMaterial.METAL_DARK, tiltZDeg = -22f)
                    box(0.54f, 0.24f, 0f, 0.038f, 0.14f, 0.04f, PartMaterial.METAL_DARK)
                    box(0.58f, 0.08f, 0f, 0.58f, 0.165f, 0.155f, PartMaterial.SECONDARY_TRIM)
                    box(0.58f, 0.17f, 0f, 0.56f, 0.03f, 0.095f, PartMaterial.METAL_DARK)
                    box(0.58f, -0.01f, 0f, 0.56f, 0.03f, 0.095f, PartMaterial.METAL_DARK)
                    cylinderX(0.84f, 1.40f, 0.12f, 0f, 0.042f, 12, PartMaterial.METAL_DARK, PartMaterial.BORED_HOLE)
                    cylinderX(0.84f, 1.24f, 0.03f, 0f, 0.036f, 10, PartMaterial.SECONDARY_TRIM)
                    cylinderX(1.36f, 1.50f, 0.12f, 0f, 0.052f, 12, PartMaterial.SLIDE_METAL, PartMaterial.BORED_HOLE)
                    box(1.12f, 0.21f, 0f, 0.06f, 0.14f, 0.065f, PartMaterial.METAL_DARK)
                    box(0.14f, -0.17f, 0f, 0.30f, 0.28f, 0.22f, PartMaterial.PRIMARY_BODY, group = PartGroup.MAGAZINE)
                    box(0.14f, -0.04f, 0f, 0.22f, 0.05f, 0.16f, PartMaterial.ACCENT_ENERGY, group = PartGroup.MAGAZINE)
                    cylinderX(0.92f, 1.12f, -0.18f, 0.13f, 0.022f, 8, PartMaterial.METAL_DARK)
                    cylinderX(0.92f, 1.12f, -0.18f, -0.13f, 0.022f, 8, PartMaterial.METAL_DARK)
                    box(-0.28f, -0.19f, 0f, 0.16f, 0.34f, 0.12f, PartMaterial.SECONDARY_TRIM, tiltZDeg = -18f)
                    box(-0.11f, -0.09f, 0f, 0.16f, 0.025f, 0.06f, PartMaterial.METAL_DARK)
                    box(-0.68f, 0.05f, 0f, 0.46f, 0.12f, 0.11f, PartMaterial.METAL_DARK)
                    box(-0.90f, -0.02f, 0f, 0.26f, 0.29f, 0.13f, PartMaterial.SECONDARY_TRIM, tiltZDeg = 6f)
                    box(-1.04f, -0.03f, 0f, 0.055f, 0.31f, 0.135f, PartMaterial.METAL_DARK, tiltZDeg = 6f)
                    box(-0.12f, 0.12f, 0.105f, 0.10f, 0.045f, 0.05f, PartMaterial.SLIDE_METAL, isSlide = true)
                    addMountedScope(xCenter = -0.02f, yBase = 0.23f, length = 0.46f, tubeRadius = 0.068f, bigBell = false)
                } else {
                    box(0.0f, 0.10f, 0f, 0.88f, 0.20f, 0.15f, PartMaterial.PRIMARY_BODY)
                    box(-0.05f, -0.04f, 0f, 0.62f, 0.13f, 0.14f, PartMaterial.SECONDARY_TRIM)
                    box(0.58f, 0.09f, 0f, 0.56f, 0.16f, 0.135f, PartMaterial.PRIMARY_BODY)
                    box(0.24f, 0.21f, 0f, 1.06f, 0.035f, 0.09f, PartMaterial.METAL_DARK)
                    cylinderX(0.76f, if (isCarbine) 1.24f else 1.32f, 0.10f, 0f, 0.036f, 12, PartMaterial.METAL_DARK, PartMaterial.BORED_HOLE)
                    cylinderX(if (isCarbine) 1.18f else 1.26f, if (isCarbine) 1.36f else 1.44f, 0.10f, 0f, 0.052f, 12, PartMaterial.ACCENT_ENERGY, PartMaterial.BORED_HOLE)
                    box(0.54f, -0.11f, 0f, 0.10f, 0.23f, 0.09f, PartMaterial.SECONDARY_TRIM, tiltZDeg = -8f)
                    box(-0.28f, -0.22f, 0f, 0.15f, 0.34f, 0.11f, PartMaterial.SECONDARY_TRIM, tiltZDeg = -18f)
                    box(0.14f, -0.25f, 0f, 0.14f, 0.36f, 0.10f, PartMaterial.METAL_DARK, tiltZDeg = 10f, group = PartGroup.MAGAZINE)
                    box(0.19f, -0.44f, 0f, 0.14f, 0.14f, 0.10f, PartMaterial.ACCENT_ENERGY, tiltZDeg = 12f, group = PartGroup.MAGAZINE)
                    box(-0.68f, 0.06f, 0f, 0.44f, 0.10f, 0.09f, PartMaterial.METAL_DARK)
                    box(-0.88f, -0.02f, 0f, 0.24f, 0.27f, 0.11f, PartMaterial.PRIMARY_BODY, tiltZDeg = 6f)
                    box(-1.01f, -0.03f, 0f, 0.05f, 0.29f, 0.115f, PartMaterial.SECONDARY_TRIM, tiltZDeg = 6f)
                    box(0.18f, 0.12f, 0f, 0.56f, 0.036f, 0.158f, PartMaterial.ACCENT_ENERGY)
                    box(-0.04f, 0.12f, 0.088f, 0.18f, 0.05f, 0.025f, PartMaterial.SLIDE_METAL, isSlide = true)
                    if (spec.hasScope) {
                        addMountedScope(xCenter = 0.04f, yBase = 0.22f, length = 0.52f, tubeRadius = 0.065f, bigBell = false)
                    }
                }
            }

            WeaponCategory.SNIPER -> {
                val isBar50 = spec.id == "bar50_apex"
                box(0.08f, 0.06f, 0f, 1.18f, 0.17f, 0.15f, PartMaterial.PRIMARY_BODY)
                box(-0.74f, 0.04f, 0f, 0.62f, 0.15f, 0.125f, PartMaterial.PRIMARY_BODY)
                box(-0.76f, 0.155f, 0f, 0.34f, 0.062f, 0.118f, PartMaterial.METAL_DARK)
                box(-1.06f, -0.02f, 0f, 0.09f, 0.31f, 0.135f, PartMaterial.SECONDARY_TRIM)
                box(-0.92f, -0.22f, 0f, 0.05f, 0.14f, 0.05f, PartMaterial.METAL_DARK)
                box(0.04f, 0.14f, 0f, 0.44f, 0.09f, 0.12f, PartMaterial.METAL_DARK)
                cylinderX(0.24f, if (isBar50) 1.56f else 1.48f, 0.115f, 0f, if (isBar50) 0.048f else 0.038f, 12, PartMaterial.SLIDE_METAL, PartMaterial.BORED_HOLE)
                box(if (isBar50) 1.62f else 1.53f, 0.115f, 0f, 0.22f, 0.11f, 0.12f, PartMaterial.METAL_DARK)
                cylinderX(0.68f, 1.06f, -0.06f, 0.085f, 0.022f, 8, PartMaterial.METAL_DARK)
                cylinderX(0.68f, 1.06f, -0.06f, -0.085f, 0.022f, 8, PartMaterial.METAL_DARK)
                box(-0.27f, -0.17f, 0f, 0.15f, 0.32f, 0.11f, PartMaterial.SECONDARY_TRIM, tiltZDeg = -15f)
                box(0.08f, -0.15f, 0f, 0.22f, 0.24f, 0.115f, PartMaterial.METAL_DARK, group = PartGroup.MAGAZINE)
                box(-0.14f, 0.11f, 0.115f, 0.05f, 0.035f, 0.11f, PartMaterial.SLIDE_METAL, group = PartGroup.BOLT_HANDLE)
                box(-0.14f, 0.09f, 0.175f, 0.055f, 0.055f, 0.055f, PartMaterial.METAL_DARK, group = PartGroup.BOLT_HANDLE)
                addMountedScope(xCenter = 0.06f, yBase = 0.18f, length = 0.72f, tubeRadius = 0.075f, bigBell = true)
            }

            WeaponCategory.SHOTGUN -> {
                val isAuto = spec.id == "str12_auto"
                box(-0.02f, 0.09f, 0f, 0.74f, 0.19f, 0.155f, PartMaterial.PRIMARY_BODY)
                cylinderX(0.32f, 1.24f, 0.125f, 0f, 0.048f, 12, PartMaterial.METAL_DARK, PartMaterial.BORED_HOLE)
                cylinderX(0.32f, 1.12f, 0.025f, 0f, 0.042f, 12, PartMaterial.SECONDARY_TRIM)
                box(0.58f, 0.01f, 0f, 0.38f, 0.12f, 0.145f, PartMaterial.SECONDARY_TRIM, isSlide = true)
                box(0.58f, 0.01f, 0f, 0.28f, 0.04f, 0.152f, PartMaterial.ACCENT_ENERGY, isSlide = true)
                box(-0.66f, -0.02f, 0f, 0.56f, 0.18f, 0.125f, PartMaterial.PRIMARY_BODY, tiltZDeg = 10f)
                box(-0.96f, -0.07f, 0f, 0.06f, 0.26f, 0.13f, PartMaterial.METAL_DARK, tiltZDeg = 10f)
                box(-0.28f, -0.18f, 0f, 0.15f, 0.30f, 0.115f, PartMaterial.SECONDARY_TRIM, tiltZDeg = -22f)
                if (isAuto) {
                    cylinderX(0.10f, 0.24f, -0.19f, 0f, 0.19f, 12, PartMaterial.METAL_DARK, PartMaterial.ACCENT_ENERGY, group = PartGroup.MAGAZINE)
                } else {
                    // Individual red-and-brass 12ga shell rendered only while being loaded during reload
                    cylinderX(0.12f, 0.28f, -0.02f, -0.04f, 0.036f, 10, PartMaterial.ACCENT_ENERGY, PartMaterial.SLIDE_METAL, group = PartGroup.SHELL_INSERT)
                    cylinderX(0.10f, 0.15f, -0.02f, -0.04f, 0.039f, 10, PartMaterial.SLIDE_METAL, PartMaterial.SLIDE_METAL, group = PartGroup.SHELL_INSERT)
                }
                if (spec.hasScope) {
                    addMountedScope(xCenter = 0.06f, yBase = 0.19f, length = 0.34f, tubeRadius = 0.06f, bigBell = false)
                }
            }

            WeaponCategory.KNIFE -> {
                box(0.28f, 0.04f, 0f, 0.92f, 0.14f, 0.045f, PartMaterial.SLIDE_METAL)
                box(0.76f, 0.06f, 0f, 0.24f, 0.10f, 0.03f, PartMaterial.ACCENT_ENERGY, tiltZDeg = -14f)
                box(-0.22f, 0.04f, 0f, 0.08f, 0.24f, 0.10f, PartMaterial.METAL_DARK)
                box(-0.56f, 0.03f, 0f, 0.62f, 0.13f, 0.09f, PartMaterial.SECONDARY_TRIM)
            }

            WeaponCategory.GRENADE -> {
                cylinderX(-0.18f, 0.18f, 0.0f, 0f, 0.28f, 14, PartMaterial.PRIMARY_BODY, PartMaterial.METAL_DARK)
                box(0f, 0.32f, 0f, 0.18f, 0.18f, 0.14f, PartMaterial.METAL_DARK)
                box(0.18f, 0.22f, 0f, 0.10f, 0.38f, 0.07f, PartMaterial.ACCENT_ENERGY, tiltZDeg = 18f)
            }

            WeaponCategory.GLOVES -> {
                box(0f, 0f, 0f, 0.72f, 0.42f, 0.22f, PartMaterial.GLOVE_FABRIC, smooth = true)
                box(0.28f, 0.08f, 0f, 0.28f, 0.16f, 0.25f, PartMaterial.GLOVE_CARBON, smooth = true)
                box(-0.34f, -0.02f, 0f, 0.22f, 0.36f, 0.20f, PartMaterial.SLEEVE_OLIVE, smooth = true)
            }

            WeaponCategory.SPECIAL, WeaponCategory.ALL -> {
                val isRail = spec.id == "nova_railx"
                box(0.05f, 0.09f, 0f, 0.98f, 0.23f, 0.17f, PartMaterial.PRIMARY_BODY)
                box(0.84f, 0.17f, 0f, 0.72f, 0.065f, 0.11f, PartMaterial.SECONDARY_TRIM)
                box(0.84f, 0.01f, 0f, 0.72f, 0.065f, 0.11f, PartMaterial.SECONDARY_TRIM)
                cylinderX(0.16f, if (isRail) 1.24f else 1.06f, 0.09f, 0f, 0.036f, 12, PartMaterial.ACCENT_ENERGY, PartMaterial.OPTIC_GLASS)
                box(0.06f, -0.19f, 0f, 0.22f, 0.26f, 0.12f, PartMaterial.SECONDARY_TRIM, tiltZDeg = 8f, group = PartGroup.MAGAZINE)
                box(0.06f, -0.21f, 0f, 0.12f, 0.16f, 0.132f, PartMaterial.ACCENT_ENERGY, tiltZDeg = 8f, group = PartGroup.MAGAZINE)
                box(-0.28f, -0.20f, 0f, 0.16f, 0.34f, 0.115f, PartMaterial.SECONDARY_TRIM, tiltZDeg = -18f)
                box(-0.74f, 0.03f, 0f, 0.56f, 0.20f, 0.13f, PartMaterial.PRIMARY_BODY, tiltZDeg = 4f)
                box(-1.02f, -0.02f, 0f, 0.07f, 0.27f, 0.14f, PartMaterial.ACCENT_ENERGY, tiltZDeg = 4f)
                addMountedScope(xCenter = 0.10f, yBase = 0.21f, length = 0.44f, tubeRadius = 0.07f, bigBell = isRail)
            }
        }
        return out
    }
}
