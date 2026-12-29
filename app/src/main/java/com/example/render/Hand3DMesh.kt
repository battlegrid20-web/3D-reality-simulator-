package com.example.render

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-detail anatomical rigged 3D dual-hand + forearm tactical arm mesh.
 *
 * Key fixes vs. previous blocky primitive mesh:
 *  - Replaces rectangular box palms & knuckles with smooth lofted oval anatomical palms,
 *    thenar thumb mounds, rounded domed carbon knuckle pods, and 12-segment sculpted limbs.
 *  - Corrects palm orientation and wrist alignment so forearm -> wrist -> palm -> grip follow
 *    a natural ergonomic axis with zero clipping or twisting.
 *  - Uses 3-segment curved phalanges (proximal -> intermediate -> distal) with subtle nails
 *    wrapping tightly around the pistol grip; left support fingers tuck cleanly forward/below
 *    right fingers (Weaver / thumbs-forward grip) without interpenetrating.
 *  - Tags faces with PartGroup.TRIGGER_FINGER and PartGroup.LEFT_HAND so Weapon3DRenderer
 *    animates real trigger-finger squeeze on fire and left-hand mag reload motion!
 *  - Marks organic curved surfaces isSmooth = true to suppress blocky dark polygon outlines.
 */
object Hand3DMeshBuilder {
    private val cache = mutableMapOf<String, List<Face3D>>()

    fun buildHandRig(weaponId: String, rig: WeaponRigSpec): List<Face3D> {
        val key = "$weaponId|vfg=${rig.hasVerticalGripPose}|lsr=${rig.hasLaserClearance}"
        return cache.getOrPut(key) { generate(rig) }
    }

    private fun generate(rig: WeaponRigSpec): List<Face3D> {
        val out = mutableListOf<Face3D>()
        var seed = rig.hashCode()
        fun nextSeed(): Int {
            seed = seed * 1664525 + 1013904223
            return seed
        }

        // Smooth tapered oriented 3D limb segment between p0 and p1
        fun limb(
            p0: Vec3, p1: Vec3,
            r0y: Float, r0z: Float,
            r1y: Float, r1z: Float,
            segments: Int,
            mat: PartMaterial,
            group: PartGroup,
            capEnd: Boolean = true,
            capStart: Boolean = false,
            capMat: PartMaterial = mat
        ) {
            val dx = p1.x - p0.x
            val dy = p1.y - p0.y
            val dz = p1.z - p0.z
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
            val fwd = Vec3(dx / len, dy / len, dz / len)
            val ref = if (abs(fwd.y) < 0.85f) Vec3(0f, 1f, 0f) else Vec3(1f, 0f, 0f)
            val rx = fwd.y * ref.z - fwd.z * ref.y
            val ry = fwd.z * ref.x - fwd.x * ref.z
            val rz = fwd.x * ref.y - fwd.y * ref.x
            val rLen = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(1e-4f)
            val side = Vec3(rx / rLen, ry / rLen, rz / rLen)
            val up = Vec3(
                side.y * fwd.z - side.z * fwd.y,
                side.z * fwd.x - side.x * fwd.z,
                side.x * fwd.y - side.y * fwd.x
            )

            val ring0 = ArrayList<Vec3>(segments)
            val ring1 = ArrayList<Vec3>(segments)
            for (i in 0 until segments) {
                val a = (2.0 * Math.PI * i / segments).toFloat()
                val ca = cos(a)
                val sa = sin(a)
                ring0.add(
                    Vec3(
                        p0.x + side.x * ca * r0z + up.x * sa * r0y,
                        p0.y + side.y * ca * r0z + up.y * sa * r0y,
                        p0.z + side.z * ca * r0z + up.z * sa * r0y
                    )
                )
                ring1.add(
                    Vec3(
                        p1.x + side.x * ca * r1z + up.x * sa * r1y,
                        p1.y + side.y * ca * r1z + up.y * sa * r1y,
                        p1.z + side.z * ca * r1z + up.z * sa * r1y
                    )
                )
            }
            for (i in 0 until segments) {
                val j = (i + 1) % segments
                val aMid = (2.0 * Math.PI * (i + 0.5f) / segments).toFloat()
                val cm = cos(aMid)
                val sm = sin(aMid)
                val n = Vec3(
                    side.x * cm + up.x * sm,
                    side.y * cm + up.y * sm,
                    side.z * cm + up.z * sm
                )
                out.add(Face3D(listOf(ring0[i], ring1[i], ring1[j], ring0[j]), n, mat, nextSeed(), isSlide = false, isSmooth = true, partGroup = group))
            }
            if (capEnd) {
                out.add(Face3D(ring1, fwd, capMat, nextSeed(), isSlide = false, isSmooth = true, partGroup = group))
            }
            if (capStart) {
                out.add(Face3D(ring0.reversed(), Vec3(-fwd.x, -fwd.y, -fwd.z), capMat, nextSeed(), isSlide = false, isSmooth = true, partGroup = group))
            }
        }

        // Smooth rounded ellipsoid (for knuckles, joint spheres, thumb mounds, rounded fingertips)
        fun ellipsoid(
            center: Vec3,
            rx: Float, ry: Float, rz: Float,
            latSteps: Int, lonSteps: Int,
            mat: PartMaterial,
            group: PartGroup
        ) {
            val rings = ArrayList<List<Vec3>>(latSteps + 1)
            for (lat in 0..latSteps) {
                val theta = (Math.PI * lat / latSteps).toFloat()
                val st = sin(theta)
                val ct = cos(theta)
                val ring = ArrayList<Vec3>(lonSteps)
                for (lon in 0 until lonSteps) {
                    val phi = (2.0 * Math.PI * lon / lonSteps).toFloat()
                    val cp = cos(phi)
                    val sp = sin(phi)
                    ring.add(Vec3(center.x + rx * st * cp, center.y + ry * ct, center.z + rz * st * sp))
                }
                rings.add(ring)
            }
            for (lat in 0 until latSteps) {
                val r0 = rings[lat]
                val r1 = rings[lat + 1]
                for (lon in 0 until lonSteps) {
                    val j = (lon + 1) % lonSteps
                    val thetaMid = (Math.PI * (lat + 0.5f) / latSteps).toFloat()
                    val phiMid = (2.0 * Math.PI * (lon + 0.5f) / lonSteps).toFloat()
                    val nx = sin(thetaMid) * cos(phiMid) / rx.coerceAtLeast(1e-4f)
                    val ny = cos(thetaMid) / ry.coerceAtLeast(1e-4f)
                    val nz = sin(thetaMid) * sin(phiMid) / rz.coerceAtLeast(1e-4f)
                    val nl = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                    val n = Vec3(nx / nl, ny / nl, nz / nl)
                    out.add(Face3D(listOf(r0[lon], r1[lon], r1[j], r0[j]), n, mat, nextSeed(), isSlide = false, isSmooth = true, partGroup = group))
                }
            }
        }

        // Smooth contoured anatomical finger (3 tapered phalanges + full joint spheres + separate dorsal nail plate)
        // Taper ratios match reference Three.js rig: r -> 0.90r -> 0.78r -> 0.65r
        fun finger(
            p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3,
            baseR: Float,
            group: PartGroup,
            skinMat: PartMaterial = PartMaterial.SKIN,
            creaseMat: PartMaterial = PartMaterial.SKIN_SHADOW
        ) {
            ellipsoid(p0, baseR, baseR, baseR * 0.98f, 3, 7, skinMat, group)
            limb(p0, p1, baseR, baseR * 0.96f, baseR * 0.90f, baseR * 0.88f, 10, skinMat, group, capEnd = false)
            ellipsoid(p1, baseR * 0.92f, baseR * 0.92f, baseR * 0.90f, 3, 7, skinMat, group)
            limb(p1, p2, baseR * 0.90f, baseR * 0.88f, baseR * 0.78f, baseR * 0.76f, 10, creaseMat, group, capEnd = false)
            ellipsoid(p2, baseR * 0.80f, baseR * 0.80f, baseR * 0.78f, 3, 7, creaseMat, group)
            limb(p2, p3, baseR * 0.78f, baseR * 0.76f, baseR * 0.65f, baseR * 0.63f, 10, skinMat, group, capEnd = false)
            ellipsoid(p3, baseR * 0.66f, baseR * 0.64f, baseR * 0.63f, 3, 7, skinMat, group)
            // Glossy sculpted fingernail plate on outer dorsal tip
            ellipsoid(
                center = Vec3(p3.x + baseR * 0.10f, p3.y + baseR * 0.28f, p3.z + baseR * 0.36f),
                rx = baseR * 0.44f,
                ry = baseR * 0.26f,
                rz = baseR * 0.18f,
                latSteps = 3,
                lonSteps = 6,
                mat = PartMaterial.SKIN_NAIL,
                group = group
            )
        }

        fun boxPatch(
            cx: Float, cy: Float, cz: Float,
            sx: Float, sy: Float, sz: Float,
            mat: PartMaterial,
            group: PartGroup,
            tiltZDeg: Float = 0f
        ) {
            val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
            val rad = Math.toRadians(tiltZDeg.toDouble()).toFloat()
            val c = cos(rad); val s = sin(rad)
            fun p(lx: Float, ly: Float, lz: Float) = Vec3(cx + lx * c - ly * s, cy + lx * s + ly * c, cz + lz)
            val v = arrayOf(
                p(-hx, -hy, -hz), p(hx, -hy, -hz), p(hx, hy, -hz), p(-hx, hy, -hz),
                p(-hx, -hy, hz),  p(hx, -hy, hz),  p(hx, hy, hz),  p(-hx, hy, hz)
            )
            fun n(nx: Float, ny: Float, nz: Float) = Vec3(nx * c - ny * s, nx * s + ny * c, nz)
            out.add(Face3D(listOf(v[4], v[5], v[6], v[7]), n(0f, 0f, 1f), mat, nextSeed(), isSmooth = true, partGroup = group))
            out.add(Face3D(listOf(v[1], v[0], v[3], v[2]), n(0f, 0f, -1f), mat, nextSeed(), isSmooth = true, partGroup = group))
            out.add(Face3D(listOf(v[5], v[1], v[2], v[6]), n(1f, 0f, 0f), mat, nextSeed(), isSmooth = true, partGroup = group))
            out.add(Face3D(listOf(v[0], v[4], v[7], v[3]), n(-1f, 0f, 0f), mat, nextSeed(), isSmooth = true, partGroup = group))
            out.add(Face3D(listOf(v[7], v[6], v[2], v[3]), n(0f, 1f, 0f), mat, nextSeed(), isSmooth = true, partGroup = group))
            out.add(Face3D(listOf(v[0], v[1], v[5], v[4]), n(0f, -1f, 0f), mat, nextSeed(), isSmooth = true, partGroup = group))
        }

        val g = rig.gripAnchor
        val rGrp = PartGroup.RIGHT_HAND
        val lGrp = PartGroup.LEFT_HAND
        val (rightIk, leftIk) = HandRigMath.buildWeaponHandSkeleton(rig)

        // ============================================================
        // 1. RIGHT (DOMINANT TRIGGER) HAND + FOREARM + OLIVE SLEEVE (2-Bone IK Solved!)
        // ============================================================
        val rWrist = rightIk.wrist
        val rElbow = rightIk.elbow
        val rShoulder = rightIk.shoulder
        val rForearmMid = Vec3(
            rElbow.x + (rWrist.x - rElbow.x) * 0.45f,
            rElbow.y + (rWrist.y - rElbow.y) * 0.45f,
            rElbow.z + (rWrist.z - rElbow.z) * 0.45f
        )
        val rSleeveMid = Vec3(
            rShoulder.x + (rElbow.x - rShoulder.x) * 0.58f,
            rShoulder.y + (rElbow.y - rShoulder.y) * 0.58f,
            rShoulder.z + (rElbow.z - rShoulder.z) * 0.58f
        )
        val rForearmEnd = rElbow

        fun sleeveFolds(pStart: Vec3, pEnd: Vec3, rStart: Float, rEnd: Float, count: Int, group: PartGroup) {
            for (i in 0 until count) {
                val t0 = i.toFloat() / count
                val t1 = (i + 0.62f) / count
                val a = Vec3(
                    pStart.x + (pEnd.x - pStart.x) * t0,
                    pStart.y + (pEnd.y - pStart.y) * t0,
                    pStart.z + (pEnd.z - pStart.z) * t0
                )
                val b = Vec3(
                    pStart.x + (pEnd.x - pStart.x) * t1,
                    pStart.y + (pEnd.y - pStart.y) * t1,
                    pStart.z + (pEnd.z - pStart.z) * t1
                )
                val r = rStart + (rEnd - rStart) * t0
                val mat = if (i % 2 == 0) PartMaterial.SLEEVE_OLIVE else PartMaterial.GLOVE_CARBON
                limb(a, b, r * 1.07f, r * 1.09f, r * 1.03f, r * 1.05f, 12, mat, group, capEnd = true, capStart = true)
            }
        }

        // Sleeve extends seamlessly from off-screen shoulder past elbow up to mid-forearm so folds & patch stay visible!
        val rSleeveCuff = Vec3(
            rForearmEnd.x + (rWrist.x - rForearmEnd.x) * 0.36f,
            rForearmEnd.y + (rWrist.y - rForearmEnd.y) * 0.36f,
            rForearmEnd.z + (rWrist.z - rForearmEnd.z) * 0.36f
        )
        ellipsoid(rShoulder, 0.146f, 0.150f, 0.152f, 4, 10, PartMaterial.SLEEVE_OLIVE, rGrp)
        limb(rShoulder, rSleeveMid, 0.148f, 0.152f, 0.138f, 0.144f, 12, PartMaterial.SLEEVE_OLIVE, rGrp, capEnd = false, capStart = true)
        limb(rSleeveMid, rForearmEnd, 0.138f, 0.144f, 0.124f, 0.128f, 12, PartMaterial.SLEEVE_OLIVE, rGrp, capEnd = false)
        ellipsoid(rForearmEnd, 0.122f, 0.122f, 0.126f, 4, 9, PartMaterial.SLEEVE_OLIVE, rGrp)
        limb(rForearmEnd, rSleeveCuff, 0.122f, 0.124f, 0.112f, 0.114f, 12, PartMaterial.SLEEVE_OLIVE, rGrp, capEnd = true)
        // Bunched/rolled pleated cloth folds clearly visible between elbow and mid-forearm
        val rFoldStart = Vec3(
            rForearmEnd.x + (rWrist.x - rForearmEnd.x) * 0.14f,
            rForearmEnd.y + (rWrist.y - rForearmEnd.y) * 0.14f,
            rForearmEnd.z + (rWrist.z - rForearmEnd.z) * 0.14f
        )
        val rFoldEnd = Vec3(
            rForearmEnd.x + (rWrist.x - rForearmEnd.x) * 0.44f,
            rForearmEnd.y + (rWrist.y - rForearmEnd.y) * 0.44f,
            rForearmEnd.z + (rWrist.z - rForearmEnd.z) * 0.44f
        )
        sleeveFolds(rFoldStart, rFoldEnd, 0.124f, 0.110f, 5, rGrp)
        // Stitched fuzzy Velcro utility patch positioned cleanly on visible outer right sleeve near cuff
        boxPatch(
            cx = (rForearmEnd.x + rSleeveCuff.x) * 0.5f - 0.02f,
            cy = (rForearmEnd.y + rSleeveCuff.y) * 0.5f + 0.01f,
            cz = (rForearmEnd.z + rSleeveCuff.z) * 0.5f + 0.122f,
            sx = 0.16f, sy = 0.14f, sz = 0.022f,
            mat = PartMaterial.SLEEVE_PATCH,
            group = rGrp,
            tiltZDeg = 18f
        )
        boxPatch(
            cx = (rForearmEnd.x + rSleeveCuff.x) * 0.5f - 0.04f,
            cy = (rForearmEnd.y + rSleeveCuff.y) * 0.5f + 0.092f,
            cz = (rForearmEnd.z + rSleeveCuff.z) * 0.5f + 0.116f,
            sx = 0.17f, sy = 0.032f, sz = 0.020f,
            mat = PartMaterial.SLEEVE_OLIVE,
            group = rGrp,
            tiltZDeg = 18f
        )

        // Anatomical exposed human forearm (muscle belly tapering smoothly from sleeve cuff to wrist)
        val rSkinMid = Vec3(
            rSleeveCuff.x + (rWrist.x - rSleeveCuff.x) * 0.50f,
            rSleeveCuff.y + (rWrist.y - rSleeveCuff.y) * 0.50f,
            rSleeveCuff.z + (rWrist.z - rSleeveCuff.z) * 0.50f
        )
        limb(rSleeveCuff, rSkinMid, 0.100f, 0.102f, 0.092f, 0.090f, 12, PartMaterial.SKIN, rGrp, capEnd = false)
        limb(rSkinMid, rWrist, 0.092f, 0.090f, 0.080f, 0.075f, 12, PartMaterial.SKIN, rGrp, capEnd = false)
        ellipsoid(rWrist, 0.082f, 0.079f, 0.075f, 4, 9, PartMaterial.SKIN, rGrp)

        // Wide tactical dark velcro wrist cuff strap & rubberized pull tab logo
        limb(
            Vec3(rWrist.x - 0.032f, rWrist.y - 0.010f, rWrist.z + 0.014f),
            Vec3(rWrist.x + 0.058f, rWrist.y + 0.016f, rWrist.z - 0.020f),
            0.096f, 0.092f, 0.096f, 0.092f, 12, PartMaterial.GLOVE_CARBON, rGrp, capEnd = true, capStart = true
        )
        boxPatch(
            cx = rWrist.x + 0.025f,
            cy = rWrist.y + 0.008f,
            cz = rWrist.z + 0.086f,
            sx = 0.055f, sy = 0.048f, sz = 0.018f,
            mat = PartMaterial.SLEEVE_PATCH,
            group = rGrp,
            tiltZDeg = -10f
        )

        // Sculpted gloved right palm & metacarpal arch (ellipsoid wraps cleanly — zero blocky box!)
        ellipsoid(
            center = Vec3(g.x - 0.055f, g.y - 0.012f, g.z + 0.076f),
            rx = 0.118f, ry = 0.115f, rz = 0.052f,
            latSteps = 5, lonSteps = 10,
            mat = PartMaterial.GLOVE_FABRIC,
            group = rGrp
        )
        // Padded heel / web of glove hugging the backstrap & beavertail cleanly
        ellipsoid(
            center = Vec3(g.x - 0.125f, g.y + 0.012f, g.z + 0.016f),
            rx = 0.068f, ry = 0.128f, rz = 0.076f,
            latSteps = 5, lonSteps = 10,
            mat = PartMaterial.GLOVE_FABRIC,
            group = rGrp
        )
        // Thenar thumb muscle mound & hypothenar outer palm pad (matching reference anatomical muscle sculpting)
        ellipsoid(
            center = Vec3(g.x - 0.068f, g.y + 0.075f, g.z - 0.018f),
            rx = 0.065f, ry = 0.055f, rz = 0.048f,
            latSteps = 4, lonSteps = 8,
            mat = PartMaterial.GLOVE_FABRIC,
            group = rGrp
        )
        ellipsoid(
            center = Vec3(g.x - 0.072f, g.y - 0.088f, g.z + 0.062f),
            rx = 0.058f, ry = 0.062f, rz = 0.046f,
            latSteps = 4, lonSteps = 8,
            mat = PartMaterial.GLOVE_FABRIC,
            group = rGrp
        )
        // Subtle anatomical palm crease contour ribs along inner hand wrap
        for (c in 0..2) {
            ellipsoid(
                center = Vec3(g.x - 0.018f, g.y + 0.025f - c * 0.044f, g.z + 0.106f),
                rx = 0.068f - c * 0.008f,
                ry = 0.007f,
                rz = 0.009f,
                latSteps = 2, lonSteps = 6,
                mat = PartMaterial.SKIN_SHADOW,
                group = rGrp
            )
        }

        // Large textured molded carbon/rubber knuckle shell + 4 individual finger-joint guard bars!
        ellipsoid(
            center = Vec3(g.x + 0.008f, g.y - 0.008f, g.z + 0.114f),
            rx = 0.068f, ry = 0.102f, rz = 0.032f,
            latSteps = 4, lonSteps = 9,
            mat = PartMaterial.GLOVE_CARBON,
            group = rGrp
        )
        for (k in 0..3) {
            val t = k / 3f
            val ky = g.y + 0.084f - t * 0.178f
            val kx = g.x + 0.052f - t * 0.044f
            // Molded dark rubberized armor rib protecting each proximal fingerless cuff
            boxPatch(
                cx = kx + 0.026f,
                cy = ky,
                cz = g.z + 0.112f,
                sx = 0.058f, sy = 0.028f, sz = 0.026f,
                mat = PartMaterial.GLOVE_CARBON,
                group = rGrp,
                tiltZDeg = -8f
            )
            ellipsoid(
                center = Vec3(kx, ky, g.z + 0.120f),
                rx = 0.024f, ry = 0.026f, rz = 0.020f,
                latSteps = 4, lonSteps = 8,
                mat = PartMaterial.GLOVE_CARBON,
                group = rGrp
            )
        }

        // Exposed fingerless skin fingers (Middle, Ring, Pinky) wrapping snugly around pistol frontstrap!
        for (i in 0..2) {
            val fy = g.y - 0.008f - i * 0.056f
            val fx = g.x + 0.034f - i * 0.014f
            val r = 0.0255f - i * 0.0020f
            val p0 = Vec3(fx, fy, g.z + 0.100f)
            val p1 = Vec3(fx + 0.068f, fy - 0.002f, g.z + 0.082f) // outer right -> front corner
            val p2 = Vec3(fx + 0.088f, fy - 0.006f, g.z + 0.010f) // wraps right across frontstrap
            val p3 = Vec3(fx + 0.066f, fy - 0.009f, g.z - 0.058f) // tucks neatly onto left grip edge
            finger(p0, p1, p2, p3, r, rGrp)
        }

        // Right Index (Trigger) Finger — tagged TRIGGER_FINGER so it curls on shot!
        val tBase = Vec3(g.x + 0.042f, g.y + 0.085f, g.z + 0.098f)
        val tMid1 = Vec3(g.x + 0.132f, g.y + 0.105f, g.z + 0.088f)
        val tMid2 = Vec3(rig.triggerPos.x + 0.052f, rig.triggerPos.y + 0.032f, g.z + 0.062f)
        val tTip = Vec3(rig.triggerPos.x + 0.004f, rig.triggerPos.y - 0.004f, rig.triggerPos.z + 0.012f)
        finger(tBase, tMid1, tMid2, tTip, 0.026f, PartGroup.TRIGGER_FINGER)

        // Right Thumb resting comfortably on rear-left frame safety ledge (full joint spheres + nail)
        val th0 = Vec3(g.x - 0.075f, g.y + 0.092f, g.z - 0.042f)
        val th1 = Vec3(g.x - 0.005f, g.y + 0.108f, g.z - 0.078f)
        val th2 = Vec3(g.x + 0.068f, g.y + 0.118f, g.z - 0.082f)
        ellipsoid(th0, 0.031f, 0.029f, 0.028f, 3, 7, PartMaterial.SKIN, rGrp)
        limb(th0, th1, 0.031f, 0.028f, 0.027f, 0.024f, 10, PartMaterial.SKIN, rGrp, capEnd = false)
        ellipsoid(th1, 0.027f, 0.025f, 0.024f, 3, 7, PartMaterial.SKIN, rGrp)
        limb(th1, th2, 0.026f, 0.024f, 0.021f, 0.020f, 10, PartMaterial.SKIN, rGrp, capEnd = false)
        ellipsoid(th2, 0.022f, 0.021f, 0.020f, 3, 7, PartMaterial.SKIN, rGrp)
        ellipsoid(Vec3(th2.x + 0.008f, th2.y + 0.011f, th2.z - 0.010f), 0.015f, 0.010f, 0.008f, 3, 6, PartMaterial.SKIN_NAIL, rGrp)

        // ============================================================
        // 2. LEFT SUPPORT HAND + FOREARM + OLIVE SLEEVE (2-Bone IK Solved!)
        // ============================================================
        val s = rig.gripSocketLeft
        if (rig.hasVerticalGripPose) {
            // Dedicated vertical foregrip fist wrap anchored directly to GripSocket_Left (zero clipping!)
            val lWrist = leftIk.wrist
            val lForearm = leftIk.elbow
            val lSleeveBack = leftIk.shoulder
            val lVgCuff = Vec3(
                lForearm.x + (lWrist.x - lForearm.x) * 0.36f,
                lForearm.y + (lWrist.y - lForearm.y) * 0.36f,
                lForearm.z + (lWrist.z - lForearm.z) * 0.36f
            )
            ellipsoid(lSleeveBack, 0.142f, 0.146f, 0.148f, 4, 10, PartMaterial.SLEEVE_OLIVE, lGrp)
            limb(lSleeveBack, lForearm, 0.144f, 0.148f, 0.124f, 0.128f, 12, PartMaterial.SLEEVE_OLIVE, lGrp, capEnd = false, capStart = true)
            ellipsoid(lForearm, 0.122f, 0.122f, 0.126f, 4, 9, PartMaterial.SLEEVE_OLIVE, lGrp)
            limb(lForearm, lVgCuff, 0.122f, 0.124f, 0.112f, 0.114f, 12, PartMaterial.SLEEVE_OLIVE, lGrp, capEnd = true)
            val lVgFoldStart = Vec3(
                lForearm.x + (lWrist.x - lForearm.x) * 0.14f,
                lForearm.y + (lWrist.y - lForearm.y) * 0.14f,
                lForearm.z + (lWrist.z - lForearm.z) * 0.14f
            )
            val lVgFoldEnd = Vec3(
                lForearm.x + (lWrist.x - lForearm.x) * 0.44f,
                lForearm.y + (lWrist.y - lForearm.y) * 0.44f,
                lForearm.z + (lWrist.z - lForearm.z) * 0.44f
            )
            sleeveFolds(lVgFoldStart, lVgFoldEnd, 0.124f, 0.110f, 5, lGrp)
            val lVgSkinMid = Vec3(
                lVgCuff.x + (lWrist.x - lVgCuff.x) * 0.50f,
                lVgCuff.y + (lWrist.y - lVgCuff.y) * 0.50f,
                lVgCuff.z + (lWrist.z - lVgCuff.z) * 0.50f
            )
            limb(lVgCuff, lVgSkinMid, 0.096f, 0.096f, 0.088f, 0.088f, 12, PartMaterial.SKIN, lGrp, capEnd = false)
            limb(lVgSkinMid, lWrist, 0.088f, 0.088f, 0.078f, 0.076f, 12, PartMaterial.SKIN, lGrp, capEnd = false)
            ellipsoid(lWrist, 0.080f, 0.078f, 0.076f, 4, 9, PartMaterial.SKIN, lGrp)
            limb(
                Vec3(lWrist.x - 0.022f, lWrist.y - 0.010f, lWrist.z - 0.012f),
                Vec3(lWrist.x + 0.045f, lWrist.y + 0.018f, lWrist.z + 0.020f),
                0.090f, 0.088f, 0.090f, 0.088f, 12, PartMaterial.GLOVE_CARBON, lGrp, capEnd = true, capStart = true
            )
            // Palm wrapped tightly along the left-rear face of the vertical grip shaft
            ellipsoid(Vec3(s.x - 0.018f, s.y - 0.004f, s.z - 0.044f), 0.068f, 0.086f, 0.036f, 5, 10, PartMaterial.GLOVE_FABRIC, lGrp)
            // Molded knuckle pod along outer vertical shaft
            ellipsoid(Vec3(s.x + 0.032f, s.y - 0.004f, s.z - 0.056f), 0.032f, 0.074f, 0.026f, 4, 8, PartMaterial.GLOVE_CARBON, lGrp)
            // 4 fingers curling cleanly horizontally around the front (+X) & far (+Z) side of the vertical grip
            for (i in 0..3) {
                val fy = s.y + 0.052f - i * 0.036f
                val r = 0.0215f - i * 0.0012f
                val p0 = Vec3(s.x + 0.030f, fy, s.z - 0.046f)
                val p1 = Vec3(s.x + 0.058f, fy - 0.002f, s.z + 0.002f)
                val p2 = Vec3(s.x + 0.046f, fy - 0.004f, s.z + 0.048f)
                val p3 = Vec3(s.x + 0.004f, fy - 0.006f, s.z + 0.052f)
                finger(p0, p1, p2, p3, r, lGrp, PartMaterial.SKIN_SHADOW, PartMaterial.SKIN_SHADOW)
            }
            // High thumb bracing along upper-left side of vertical grip mount
            val vt0 = Vec3(s.x - 0.028f, s.y + 0.062f, s.z - 0.042f)
            val vt1 = Vec3(s.x + 0.012f, s.y + 0.095f, s.z - 0.048f)
            val vt2 = Vec3(s.x + 0.058f, s.y + 0.112f, s.z - 0.040f)
            limb(vt0, vt1, 0.025f, 0.023f, 0.022f, 0.020f, 9, PartMaterial.SKIN, lGrp, capEnd = false)
            limb(vt1, vt2, 0.021f, 0.020f, 0.018f, 0.017f, 9, PartMaterial.SKIN_SHADOW, lGrp, capEnd = true)
        } else if (rig.isTwoHandedLongGun) {
            val lWrist = leftIk.wrist
            val lForearm = leftIk.elbow
            val lForearmMid = Vec3(
                lForearm.x + (lWrist.x - lForearm.x) * 0.48f,
                lForearm.y + (lWrist.y - lForearm.y) * 0.48f,
                lForearm.z + (lWrist.z - lForearm.z) * 0.48f
            )
            val lSleeveBack = leftIk.shoulder

            val lLgCuff = Vec3(
                lForearm.x + (lWrist.x - lForearm.x) * 0.36f,
                lForearm.y + (lWrist.y - lForearm.y) * 0.36f,
                lForearm.z + (lWrist.z - lForearm.z) * 0.36f
            )
            ellipsoid(lSleeveBack, 0.142f, 0.146f, 0.148f, 4, 10, PartMaterial.SLEEVE_OLIVE, lGrp)
            limb(lSleeveBack, lForearm, 0.144f, 0.148f, 0.124f, 0.128f, 12, PartMaterial.SLEEVE_OLIVE, lGrp, capEnd = false, capStart = true)
            ellipsoid(lForearm, 0.122f, 0.122f, 0.126f, 4, 9, PartMaterial.SLEEVE_OLIVE, lGrp)
            limb(lForearm, lLgCuff, 0.122f, 0.124f, 0.112f, 0.114f, 12, PartMaterial.SLEEVE_OLIVE, lGrp, capEnd = true)
            val lLgFoldStart = Vec3(
                lForearm.x + (lWrist.x - lForearm.x) * 0.14f,
                lForearm.y + (lWrist.y - lForearm.y) * 0.14f,
                lForearm.z + (lWrist.z - lForearm.z) * 0.14f
            )
            val lLgFoldEnd = Vec3(
                lForearm.x + (lWrist.x - lForearm.x) * 0.44f,
                lForearm.y + (lWrist.y - lForearm.y) * 0.44f,
                lForearm.z + (lWrist.z - lForearm.z) * 0.44f
            )
            sleeveFolds(lLgFoldStart, lLgFoldEnd, 0.124f, 0.110f, 5, lGrp)
            boxPatch(
                cx = (lForearm.x + lLgCuff.x) * 0.5f - 0.02f,
                cy = (lForearm.y + lLgCuff.y) * 0.5f + 0.01f,
                cz = (lForearm.z + lLgCuff.z) * 0.5f - 0.120f,
                sx = 0.16f, sy = 0.14f, sz = 0.022f,
                mat = PartMaterial.SLEEVE_PATCH,
                group = lGrp,
                tiltZDeg = -16f
            )
            val lLgSkinMid = Vec3(
                lLgCuff.x + (lWrist.x - lLgCuff.x) * 0.50f,
                lLgCuff.y + (lWrist.y - lLgCuff.y) * 0.50f,
                lLgCuff.z + (lWrist.z - lLgCuff.z) * 0.50f
            )
            limb(lLgCuff, lLgSkinMid, 0.098f, 0.098f, 0.090f, 0.090f, 12, PartMaterial.SKIN, lGrp, capEnd = false)
            limb(lLgSkinMid, lWrist, 0.090f, 0.090f, 0.080f, 0.078f, 12, PartMaterial.SKIN, lGrp, capEnd = false)
            ellipsoid(lWrist, 0.082f, 0.080f, 0.078f, 4, 9, PartMaterial.SKIN, lGrp)
            limb(
                Vec3(lWrist.x - 0.02f, lWrist.y - 0.01f, lWrist.z - 0.01f),
                Vec3(lWrist.x + 0.045f, lWrist.y + 0.03f, lWrist.z + 0.02f),
                0.088f, 0.086f, 0.088f, 0.086f, 12, PartMaterial.GLOVE_CARBON, lGrp, capEnd = true, capStart = true
            )
            val laserClearY = if (rig.hasLaserClearance) -0.024f else 0f
            val laserClearZ = rig.supportThumbClearanceZ
            // Contoured left palm cupping underneath handguard
            ellipsoid(Vec3(s.x, s.y - 0.042f, s.z), 0.105f, 0.048f, 0.095f, 5, 10, PartMaterial.GLOVE_FABRIC, lGrp)
            // Curled fingers gripping far (+Z) edge of forend (clears rail laser when equipped)
            for (i in 0..3) {
                val fx = s.x - 0.062f + i * 0.044f
                val fp0 = Vec3(fx, s.y - 0.045f, s.z + 0.076f)
                val fp1 = Vec3(fx, s.y + 0.018f + laserClearY * 0.4f, s.z + 0.108f + laserClearZ)
                val fp2 = Vec3(fx, s.y + 0.072f + laserClearY, s.z + 0.098f + laserClearZ * 0.7f)
                val fp3 = Vec3(fx, s.y + 0.090f + laserClearY, s.z + 0.062f + laserClearZ * 0.4f)
                finger(fp0, fp1, fp2, fp3, 0.022f, lGrp)
            }
            // Left thumb resting forward along near (-Z) rail
            val lt0 = Vec3(s.x - 0.05f, s.y + 0.008f, s.z - 0.078f)
            val lt1 = Vec3(s.x + 0.03f, s.y + 0.038f, s.z - 0.085f)
            val lt2 = Vec3(s.x + 0.11f, s.y + 0.058f, s.z - 0.078f)
            limb(lt0, lt1, 0.027f, 0.025f, 0.024f, 0.022f, 8, PartMaterial.SKIN, lGrp, capEnd = false)
            limb(lt1, lt2, 0.023f, 0.021f, 0.020f, 0.018f, 8, PartMaterial.SKIN_SHADOW, lGrp, capEnd = true)
        } else {
            // Pistol cupped/thumbs-forward Weaver support grip (2-Bone IK solved, zero-clip under trigger guard!)
            val lWrist = leftIk.wrist
            val lForearm = leftIk.elbow
            val lForearmMid = Vec3(
                lForearm.x + (lWrist.x - lForearm.x) * 0.48f,
                lForearm.y + (lWrist.y - lForearm.y) * 0.48f,
                lForearm.z + (lWrist.z - lForearm.z) * 0.48f
            )
            val lSleeveBack = leftIk.shoulder

            val lSleeveCuff = Vec3(
                lForearm.x + (lWrist.x - lForearm.x) * 0.36f,
                lForearm.y + (lWrist.y - lForearm.y) * 0.36f,
                lForearm.z + (lWrist.z - lForearm.z) * 0.36f
            )
            ellipsoid(lSleeveBack, 0.142f, 0.146f, 0.148f, 4, 10, PartMaterial.SLEEVE_OLIVE, lGrp)
            limb(lSleeveBack, lForearm, 0.144f, 0.148f, 0.122f, 0.128f, 12, PartMaterial.SLEEVE_OLIVE, lGrp, capEnd = false, capStart = true)
            ellipsoid(lForearm, 0.120f, 0.120f, 0.124f, 4, 9, PartMaterial.SLEEVE_OLIVE, lGrp)
            limb(lForearm, lSleeveCuff, 0.120f, 0.122f, 0.110f, 0.112f, 12, PartMaterial.SLEEVE_OLIVE, lGrp, capEnd = true)
            val lFoldStart = Vec3(
                lForearm.x + (lWrist.x - lForearm.x) * 0.14f,
                lForearm.y + (lWrist.y - lForearm.y) * 0.14f,
                lForearm.z + (lWrist.z - lForearm.z) * 0.14f
            )
            val lFoldEnd = Vec3(
                lForearm.x + (lWrist.x - lForearm.x) * 0.44f,
                lForearm.y + (lWrist.y - lForearm.y) * 0.44f,
                lForearm.z + (lWrist.z - lForearm.z) * 0.44f
            )
            sleeveFolds(lFoldStart, lFoldEnd, 0.122f, 0.108f, 5, lGrp)
            boxPatch(
                cx = (lForearm.x + lSleeveCuff.x) * 0.5f - 0.02f,
                cy = (lForearm.y + lSleeveCuff.y) * 0.5f + 0.01f,
                cz = (lForearm.z + lSleeveCuff.z) * 0.5f - 0.118f,
                sx = 0.16f, sy = 0.14f, sz = 0.022f,
                mat = PartMaterial.SLEEVE_PATCH,
                group = lGrp,
                tiltZDeg = -18f
            )
            boxPatch(
                cx = (lForearm.x + lSleeveCuff.x) * 0.5f - 0.04f,
                cy = (lForearm.y + lSleeveCuff.y) * 0.5f + 0.090f,
                cz = (lForearm.z + lSleeveCuff.z) * 0.5f - 0.114f,
                sx = 0.17f, sy = 0.032f, sz = 0.020f,
                mat = PartMaterial.SLEEVE_OLIVE,
                group = lGrp,
                tiltZDeg = -18f
            )

            // Smooth anatomical left forearm from sleeve cuff to wide tactical velcro wrist cuff strap
            val lSkinMid = Vec3(
                lSleeveCuff.x + (lWrist.x - lSleeveCuff.x) * 0.50f,
                lSleeveCuff.y + (lWrist.y - lSleeveCuff.y) * 0.50f,
                lSleeveCuff.z + (lWrist.z - lSleeveCuff.z) * 0.50f
            )
            limb(lSleeveCuff, lSkinMid, 0.096f, 0.096f, 0.088f, 0.088f, 12, PartMaterial.SKIN, lGrp, capEnd = false)
            limb(lSkinMid, lWrist, 0.088f, 0.088f, 0.080f, 0.076f, 12, PartMaterial.SKIN, lGrp, capEnd = false)
            ellipsoid(lWrist, 0.082f, 0.079f, 0.076f, 4, 9, PartMaterial.SKIN, lGrp)
            limb(
                Vec3(lWrist.x - 0.028f, lWrist.y - 0.010f, lWrist.z - 0.014f),
                Vec3(lWrist.x + 0.056f, lWrist.y + 0.022f, lWrist.z + 0.024f),
                0.095f, 0.092f, 0.095f, 0.092f, 12, PartMaterial.GLOVE_CARBON, lGrp, capEnd = true, capStart = true
            )

            // Contoured left palm seated flat against open left grip panel (zero clip!)
            ellipsoid(
                center = Vec3(s.x - 0.02f, s.y - 0.015f, s.z - 0.028f),
                rx = 0.105f, ry = 0.112f, rz = 0.046f,
                latSteps = 5, lonSteps = 10,
                mat = PartMaterial.GLOVE_FABRIC,
                group = lGrp
            )
            // Molded carbon knuckle bar + 3 knuckle domes on outer left hand
            limb(
                Vec3(s.x + 0.072f, s.y + 0.058f, s.z - 0.058f),
                Vec3(s.x + 0.036f, s.y - 0.108f, s.z - 0.060f),
                0.028f, 0.022f, 0.025f, 0.020f, 10, PartMaterial.GLOVE_CARBON, lGrp, capEnd = true, capStart = true
            )
            for (k in 0..2) {
                val t = k / 2f
                ellipsoid(
                    center = Vec3(s.x + 0.072f - t * 0.034f, s.y + 0.045f - t * 0.135f, s.z - 0.068f),
                    rx = 0.022f, ry = 0.024f, rz = 0.018f,
                    latSteps = 4, lonSteps = 8,
                    mat = PartMaterial.GLOVE_CARBON,
                    group = lGrp
                )
            }

            val pLaserClearY = if (rig.hasLaserClearance) -0.022f else 0f
            val pLaserClearZ = rig.supportThumbClearanceZ
            // Left support thumb pointing forward cleanly along left frame dust cover rail (clears laser when mounted)
            val lt0 = Vec3(s.x + 0.015f, s.y + 0.104f + pLaserClearY * 0.5f, s.z - 0.022f)
            val lt1 = Vec3(s.x + 0.132f, s.y + 0.140f + pLaserClearY, s.z - 0.018f)
            val lt2 = Vec3(s.x + 0.246f, s.y + 0.160f + pLaserClearY, s.z - 0.016f)
            ellipsoid(lt0, 0.028f, 0.026f, 0.025f, 3, 7, PartMaterial.SKIN, lGrp)
            limb(lt0, lt1, 0.028f, 0.025f, 0.024f, 0.022f, 10, PartMaterial.SKIN, lGrp, capEnd = false)
            ellipsoid(lt1, 0.024f, 0.022f, 0.021f, 3, 7, PartMaterial.SKIN, lGrp)
            limb(lt1, lt2, 0.023f, 0.021f, 0.019f, 0.018f, 10, PartMaterial.SKIN, lGrp, capEnd = false)
            ellipsoid(lt2, 0.019f, 0.018f, 0.017f, 3, 7, PartMaterial.SKIN, lGrp)
            ellipsoid(Vec3(lt2.x + 0.008f, lt2.y + 0.009f, lt2.z - 0.009f), 0.013f, 0.009f, 0.007f, 3, 6, PartMaterial.SKIN_NAIL, lGrp)

            // Left fingers cleanly cupping OUTSIDE/FORWARD under the trigger guard (zero clipping!)
            for (i in 0..2) {
                val fy = s.y - 0.022f - i * 0.054f
                val fx = s.x + 0.064f - i * 0.014f
                val r = 0.0235f - i * 0.0018f
                val p0 = Vec3(fx, fy, s.z - 0.052f)
                val p1 = Vec3(fx + 0.072f, fy - 0.004f, s.z - 0.008f)
                val p2 = Vec3(fx + 0.102f, fy - 0.008f, s.z + 0.064f + pLaserClearZ * 0.6f)
                val p3 = Vec3(fx + 0.076f, fy - 0.010f, s.z + 0.114f + pLaserClearZ)
                finger(p0, p1, p2, p3, r, lGrp, PartMaterial.SKIN_SHADOW, PartMaterial.SKIN_SHADOW)
            }
        }

        return out
    }
}
