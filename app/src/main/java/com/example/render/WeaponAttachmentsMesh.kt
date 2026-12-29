package com.example.render

import com.example.model.AttachmentId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates real 3D modular attachment geometry snapped directly onto the active
 * weapon's [WeaponRigSpec] sockets so attachments move, recoil, and rotate identically
 * with the gun and IK hands.
 */
object WeaponAttachmentsMeshBuilder {

    fun buildAttachments(rig: WeaponRigSpec, equipped: Set<String>): List<Face3D> {
        if (equipped.isEmpty()) return emptyList()
        val faces = ArrayList<Face3D>(120)
        if (AttachmentId.HOLO_SIGHT.id in equipped) {
            appendHoloSight(faces, rig)
        }
        if (AttachmentId.SUPPRESSOR.id in equipped) {
            appendSuppressor(faces, rig)
        }
        if (AttachmentId.VERTICAL_GRIP.id in equipped) {
            appendVerticalGrip(faces, rig)
        }
        if (AttachmentId.EXTENDED_MAG.id in equipped) {
            appendExtendedMag(faces, rig)
        }
        if (AttachmentId.LASER_POINTER.id in equipped) {
            appendLaserPointer(faces, rig)
        }
        return faces
    }

    private fun appendBox(
        out: MutableList<Face3D>,
        cx: Float, cy: Float, cz: Float,
        hx: Float, hy: Float, hz: Float,
        mat: PartMaterial,
        group: PartGroup = PartGroup.WEAPON,
        seed: Int = 71
    ) {
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        val p000 = Vec3(x0, y0, z0); val p100 = Vec3(x1, y0, z0)
        val p110 = Vec3(x1, y1, z0); val p010 = Vec3(x0, y1, z0)
        val p001 = Vec3(x0, y0, z1); val p101 = Vec3(x1, y0, z1)
        val p111 = Vec3(x1, y1, z1); val p011 = Vec3(x0, y1, z1)
        out += Face3D(listOf(p001, p101, p111, p011), Vec3(0f, 0f, 1f), mat, seed + 1, partGroup = group)
        out += Face3D(listOf(p100, p000, p010, p110), Vec3(0f, 0f, -1f), mat, seed + 2, partGroup = group)
        out += Face3D(listOf(p011, p111, p110, p010), Vec3(0f, 1f, 0f), mat, seed + 3, partGroup = group)
        out += Face3D(listOf(p000, p100, p101, p001), Vec3(0f, -1f, 0f), mat, seed + 4, partGroup = group)
        out += Face3D(listOf(p101, p100, p110, p111), Vec3(1f, 0f, 0f), mat, seed + 5, partGroup = group)
        out += Face3D(listOf(p000, p001, p011, p010), Vec3(-1f, 0f, 0f), mat, seed + 6, partGroup = group)
    }

    private fun appendCylinderX(
        out: MutableList<Face3D>,
        xStart: Float, xEnd: Float,
        cy: Float, cz: Float,
        radius: Float,
        segments: Int,
        mat: PartMaterial,
        endCapMat: PartMaterial = mat,
        seed: Int = 90
    ) {
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val y0 = cy + cos(a0.toDouble()).toFloat() * radius
            val z0 = cz + sin(a0.toDouble()).toFloat() * radius
            val y1 = cy + cos(a1.toDouble()).toFloat() * radius
            val z1 = cz + sin(a1.toDouble()).toFloat() * radius
            val mid = (a0 + a1) * 0.5f
            val ny = cos(mid.toDouble()).toFloat()
            val nz = sin(mid.toDouble()).toFloat()
            out += Face3D(
                listOf(Vec3(xStart, y0, z0), Vec3(xEnd, y0, z0), Vec3(xEnd, y1, z1), Vec3(xStart, y1, z1)),
                Vec3(0f, ny, nz), mat, seed + i, isSmooth = true
            )
            // Front cap wedge
            out += Face3D(
                listOf(Vec3(xEnd, cy, cz), Vec3(xEnd, y0, z0), Vec3(xEnd, y1, z1)),
                Vec3(1f, 0f, 0f), endCapMat, seed + 40 + i
            )
        }
    }

    private fun appendHoloSight(out: MutableList<Face3D>, rig: WeaponRigSpec) {
        val baseY = rig.scopeMountY - 0.02f
        val mountX = if (rig.isTwoHandedLongGun) 0.05f else 0.0f
        // Machined brushed-steel rail riser & clamp screws
        appendBox(out, mountX, baseY, 0f, 0.11f, 0.022f, 0.058f, PartMaterial.SLIDE_METAL, seed = 101)
        // Outer protective hood (left/right/top bars)
        appendBox(out, mountX, baseY + 0.085f, 0.052f, 0.095f, 0.072f, 0.012f, PartMaterial.SECONDARY_TRIM, seed = 110)
        appendBox(out, mountX, baseY + 0.085f, -0.052f, 0.095f, 0.072f, 0.012f, PartMaterial.SECONDARY_TRIM, seed = 120)
        appendBox(out, mountX, baseY + 0.155f, 0f, 0.095f, 0.012f, 0.064f, PartMaterial.METAL_DARK, seed = 130)
        // Reflective sapphire glass lens & crisp holographic dot
        appendBox(out, mountX + 0.03f, baseY + 0.085f, 0f, 0.008f, 0.058f, 0.042f, PartMaterial.OPTIC_GLASS, seed = 140)
        appendBox(out, mountX + 0.01f, baseY + 0.085f, 0f, 0.01f, 0.014f, 0.014f, PartMaterial.ACCENT_ENERGY, seed = 148)
    }

    private fun appendSuppressor(out: MutableList<Face3D>, rig: WeaponRigSpec) {
        val len = if (rig.isTwoHandedLongGun) 0.36f else 0.28f
        val rad = if (rig.isTwoHandedLongGun) 0.056f else 0.046f
        val x0 = rig.muzzleTip.x - 0.02f
        appendCylinderX(
            out, x0, x0 + len, rig.muzzleTip.y, rig.muzzleTip.z,
            radius = rad, segments = 16,
            mat = PartMaterial.METAL_DARK,
            endCapMat = PartMaterial.BORED_HOLE,
            seed = 200
        )
        // Machined stainless mounting collar & baffle rings for real-steel depth
        appendCylinderX(
            out, x0 + 0.02f, x0 + 0.065f, rig.muzzleTip.y, rig.muzzleTip.z,
            radius = rad * 1.14f, segments = 16,
            mat = PartMaterial.SLIDE_METAL,
            endCapMat = PartMaterial.METAL_DARK,
            seed = 215
        )
        appendCylinderX(
            out, x0 + len - 0.055f, x0 + len - 0.02f, rig.muzzleTip.y, rig.muzzleTip.z,
            radius = rad * 1.07f, segments = 16,
            mat = PartMaterial.SLIDE_METAL,
            endCapMat = PartMaterial.BORED_HOLE,
            seed = 230
        )
    }

    private fun appendVerticalGrip(out: MutableList<Face3D>, rig: WeaponRigSpec) {
        val sock = rig.verticalGripSocket
        val gx = sock?.x ?: if (rig.isTwoHandedLongGun) rig.supportGripAnchor.x + 0.06f else rig.muzzleTip.x * 0.42f
        val gy = sock?.y ?: if (rig.isTwoHandedLongGun) rig.supportGripAnchor.y - 0.02f else rig.muzzleTip.y - 0.16f
        appendBox(out, gx, gy + 0.05f, 0f, 0.065f, 0.020f, 0.042f, PartMaterial.METAL_DARK, seed = 300)
        appendBox(out, gx, gy - 0.07f, 0f, 0.036f, 0.105f, 0.034f, PartMaterial.GLOVE_CARBON, seed = 310)
        // Rubberized ribbed band
        appendBox(out, gx, gy - 0.04f, 0f, 0.040f, 0.018f, 0.037f, PartMaterial.SECONDARY_TRIM, seed = 320)
        appendBox(out, gx, gy - 0.10f, 0f, 0.040f, 0.018f, 0.037f, PartMaterial.SECONDARY_TRIM, seed = 330)
    }

    private fun appendExtendedMag(out: MutableList<Face3D>, rig: WeaponRigSpec) {
        val mx = rig.gripAnchor.x + if (rig.isTwoHandedLongGun) 0.34f else 0.02f
        val my = rig.gripAnchor.y - 0.24f
        appendBox(
            out, mx, my, 0f,
            hx = if (rig.isTwoHandedLongGun) 0.058f else 0.048f,
            hy = 0.14f,
            hz = 0.038f,
            mat = PartMaterial.METAL_DARK,
            group = PartGroup.MAGAZINE,
            seed = 400
        )
        appendBox(
            out, mx, my - 0.14f, 0f,
            hx = if (rig.isTwoHandedLongGun) 0.064f else 0.054f,
            hy = 0.018f,
            hz = 0.042f,
            mat = PartMaterial.ACCENT_ENERGY,
            group = PartGroup.MAGAZINE,
            seed = 410
        )
    }

    private fun appendLaserPointer(out: MutableList<Face3D>, rig: WeaponRigSpec) {
        val sock = rig.laserSocket
        val lx = sock?.x ?: if (rig.isTwoHandedLongGun) rig.muzzleTip.x * 0.56f else rig.muzzleTip.x * 0.52f
        val ly = sock?.y ?: (rig.muzzleTip.y - 0.065f)
        val lz = sock?.z ?: 0.062f
        appendBox(out, lx, ly, lz, 0.075f, 0.026f, 0.024f, PartMaterial.METAL_DARK, seed = 500)
        appendBox(out, lx + 0.072f, ly, lz, 0.012f, 0.014f, 0.014f, PartMaterial.ACCENT_ENERGY, seed = 510)
    }
}
