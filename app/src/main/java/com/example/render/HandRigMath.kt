package com.example.render

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Unit Quaternion for gimbal-lock-free 3D FPS weapon, camera, and hand rig rotations.
 * Eliminates unwanted wrist twisting, axis flipping, and Euler coupling during recoil/reload.
 */
data class Quat(val x: Float, val y: Float, val z: Float, val w: Float) {
    fun normalized(): Quat {
        val len = sqrt(x * x + y * y + z * z + w * w).coerceAtLeast(1e-6f)
        return Quat(x / len, y / len, z / len, w / len)
    }

    operator fun times(o: Quat): Quat = Quat(
        x = w * o.x + x * o.w + y * o.z - z * o.y,
        y = w * o.y - x * o.z + y * o.w + z * o.x,
        z = w * o.z + x * o.y - y * o.x + z * o.w,
        w = w * o.w - x * o.x - y * o.y - z * o.z
    )

    fun rotate(v: Vec3): Vec3 {
        // Optimized q * v * q^-1 without building a matrix
        val tx = 2f * (y * v.z - z * v.y)
        val ty = 2f * (z * v.x - x * v.z)
        val tz = 2f * (x * v.y - y * v.x)
        return Vec3(
            v.x + w * tx + (y * tz - z * ty),
            v.y + w * ty + (z * tx - x * tz),
            v.z + w * tz + (x * ty - y * tx)
        )
    }

    companion object {
        val IDENTITY = Quat(0f, 0f, 0f, 1f)

        fun fromAxisAngle(ax: Float, ay: Float, az: Float, deg: Float): Quat {
            val half = Math.toRadians((deg * 0.5f).toDouble()).toFloat()
            val s = sin(half)
            val len = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(1e-6f)
            return Quat(ax / len * s, ay / len * s, az / len * s, cos(half)).normalized()
        }

        fun slerp(a: Quat, b: Quat, tRaw: Float): Quat {
            val t = tRaw.coerceIn(0f, 1f)
            var bx = b.x; var by = b.y; var bz = b.z; var bw = b.w
            var dot = a.x * bx + a.y * by + a.z * bz + a.w * bw
            if (dot < 0f) {
                dot = -dot
                bx = -bx; by = -by; bz = -bz; bw = -bw
            }
            if (dot > 0.9995f) {
                return Quat(
                    a.x + t * (bx - a.x),
                    a.y + t * (by - a.y),
                    a.z + t * (bz - a.z),
                    a.w + t * (bw - a.w)
                ).normalized()
            }
            val theta0 = acos(dot.coerceIn(-1f, 1f))
            val theta = theta0 * t
            val sinTheta = sin(theta)
            val sinTheta0 = sin(theta0).coerceAtLeast(1e-5f)
            val s0 = cos(theta) - dot * sinTheta / sinTheta0
            val s1 = sinTheta / sinTheta0
            return Quat(
                s0 * a.x + s1 * bx,
                s0 * a.y + s1 * by,
                s0 * a.z + s1 * bz,
                s0 * a.w + s1 * bw
            ).normalized()
        }
    }
}

/**
 * Analytical 2-bone Inverse Kinematics (IK) solver for natural shoulder -> elbow -> wrist arm chains.
 * Locks wrists cleanly onto the weapon grip socket without stretching or elbow flipping.
 */
data class ArmIkChain(
    val shoulder: Vec3,
    val elbow: Vec3,
    val wrist: Vec3
)

object HandRigMath {
    private fun sub(a: Vec3, b: Vec3) = Vec3(a.x - b.x, a.y - b.y, a.z - b.z)
    private fun add(a: Vec3, b: Vec3) = Vec3(a.x + b.x, a.y + b.y, a.z + b.z)
    private fun scale(a: Vec3, s: Float) = Vec3(a.x * s, a.y * s, a.z * s)
    private fun dot(a: Vec3, b: Vec3) = a.x * b.x + a.y * b.y + a.z * b.z
    private fun length(a: Vec3) = sqrt(a.x * a.x + a.y * a.y + a.z * a.z).coerceAtLeast(1e-5f)
    private fun norm(a: Vec3): Vec3 = scale(a, 1f / length(a))
    private fun cross(a: Vec3, b: Vec3) = Vec3(
        a.y * b.z - a.z * b.y,
        a.z * b.x - a.x * b.z,
        a.x * b.y - a.y * b.x
    )

    /**
     * Law-of-cosines 2-bone IK solver computing exact natural elbow joint position.
     * [bendPoleHint] biases which direction the elbow hinges (downward/outward naturally).
     */
    fun solveTwoBoneIk(
        shoulder: Vec3,
        targetWrist: Vec3,
        upperLen: Float,
        forearmLen: Float,
        bendPoleHint: Vec3
    ): ArmIkChain {
        val toTarget = sub(targetWrist, shoulder)
        val rawDist = length(toTarget)
        val minReach = abs(upperLen - forearmLen) + 0.04f
        val maxReach = (upperLen + forearmLen) - 0.02f
        val dist = rawDist.coerceIn(minReach, maxReach)

        val dir = norm(toTarget)
        // Compute clamped wrist so bones never over-extend
        val wrist = add(shoulder, scale(dir, dist))

        // Law of cosines for distance along shoulder->wrist axis
        val cosA = ((upperLen * upperLen + dist * dist - forearmLen * forearmLen) /
            (2f * upperLen * dist)).coerceIn(-1f, 1f)
        val along = upperLen * cosA
        val perpLen = sqrt((upperLen * upperLen - along * along).coerceAtLeast(0f))

        // Orthogonal bend vector from pole hint
        val toPole = sub(bendPoleHint, shoulder)
        val proj = scale(dir, dot(toPole, dir))
        var bendDir = sub(toPole, proj)
        if (length(bendDir) < 1e-4f) {
            bendDir = cross(dir, Vec3(0f, 1f, 0f))
            if (length(bendDir) < 1e-4f) bendDir = Vec3(0f, -1f, 0f)
        }
        bendDir = norm(bendDir)

        val elbow = add(add(shoulder, scale(dir, along)), scale(bendDir, perpLen))
        return ArmIkChain(shoulder = shoulder, elbow = elbow, wrist = wrist)
    }

    /**
     * Dedicated named hand skeleton attached directly to GripSocket_Right and GripSocket_Left.
     * Both arm chains stay rigidly solved in weapon-local space so wrist, palm, fingers,
     * and sleeves remain perfectly locked during breathing, sprinting, gyro aiming, firing, and reloading.
     * Bone lengths are proportioned at ~80-84% extension so both elbows keep a clear, natural bend
     * (never straight stiff sticks or floating wrists).
     */
    fun buildWeaponHandSkeleton(rig: WeaponRigSpec): Pair<ArmIkChain, ArmIkChain> {
        val g = rig.gripSocketRight
        val s = rig.gripSocketLeft

        // Right (dominant) arm: shoulder tucked down-back-outward (+Z), elbow visibly bent down & outward,
        // forearm angling smoothly inward to wrist seated tightly behind GripSocket_Right.
        val rightWrist = Vec3(g.x - 0.125f, g.y - 0.034f, g.z + 0.088f)
        val rightShoulder = Vec3(g.x - 0.62f, g.y - 0.56f, g.z + 0.56f)
        val rightDist = length(sub(rightWrist, rightShoulder))
        val rightUpper = (rightDist * 0.62f).coerceIn(0.50f, 0.72f)
        val rightForearm = (rightDist * 0.58f).coerceIn(0.46f, 0.68f)
        val rightPole = Vec3(g.x - 0.24f, g.y - 0.48f, g.z + 0.68f)
        val rightChain = solveTwoBoneIk(rightShoulder, rightWrist, rightUpper, rightForearm, rightPole)

        // Left (support) arm:
        // - Vertical foregrip override: wrist approaches upright shaft cleanly from lower-left
        // - Two-handed long gun: wrist cups underneath handguard/forend
        // - Pistol cupped/Weaver support grip: wrist sits forward/under trigger guard framing right hand
        val leftWrist = when {
            rig.hasVerticalGripPose -> Vec3(s.x - 0.052f, s.y - 0.022f, s.z - 0.098f)
            rig.isTwoHandedLongGun -> Vec3(s.x - 0.074f, s.y - 0.086f, s.z - 0.105f)
            else -> Vec3(s.x - 0.068f, s.y - 0.042f, s.z - 0.108f)
        }
        val leftShoulder = when {
            rig.hasVerticalGripPose -> Vec3(
                g.x - 0.52f + (s.x - g.x) * 0.24f,
                g.y - 0.58f,
                g.z - 0.76f
            )
            rig.isTwoHandedLongGun -> Vec3(
                g.x - 0.54f + (s.x - g.x) * 0.22f,
                g.y - 0.60f,
                g.z - 0.78f
            )
            else -> Vec3(s.x - 0.54f, s.y - 0.56f, s.z - 0.72f)
        }
        val leftDist = length(sub(leftWrist, leftShoulder))
        val leftUpper = (leftDist * 0.63f).coerceIn(0.52f, 0.84f)
        val leftForearm = (leftDist * 0.59f).coerceIn(0.48f, 0.80f)
        val leftPole = when {
            rig.hasVerticalGripPose -> Vec3(s.x - 0.28f, s.y - 0.44f, s.z - 0.66f)
            rig.isTwoHandedLongGun -> Vec3(s.x - 0.30f, s.y - 0.46f, s.z - 0.64f)
            else -> Vec3(s.x - 0.26f, s.y - 0.46f, s.z - 0.62f)
        }
        val leftChain = solveTwoBoneIk(leftShoulder, leftWrist, leftUpper, leftForearm, leftPole)

        return rightChain to leftChain
    }
}
