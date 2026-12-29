package com.example.render

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.model.ActiveGrenadeState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Procedural 3D Fragmentation Grenade Mesh, Articulated Safety Spoon,
 * 22-Puff Volumetric Smoke Plume System & Throw Physics Simulation.
 *
 * Ported natively to Jetpack Compose Canvas from the Three.js reference:
 *  - Ribbed olive-drab oval body (#4B5842, scale 0.95 x 1.22 x 0.95)
 *  - 5 tapered horizontal torus segment ribs (i = -2..2)
 *  - Dark collar (#262B2D) & brushed metal fuse head (#9AA3AD)
 *  - Hinged safety spoon lever pivoting outward after elapsed > 1.2s
 *  - Pull-pin shaft & tilted metal key ring
 *  - 22-puff swirling volumetric smoke plume (fuse wisp + post-blast cloud)
 */
object Grenade3DMeshBuilder {

    enum class GrenadeMat { BODY_OLIVE, FUSE_METAL, COLLAR_DARK, RING_METAL }

    data class GrenadeFace(
        val verts: List<Vec3>,
        val normal: Vec3,
        val mat: GrenadeMat,
        val isSpoon: Boolean = false
    )

    data class SmokePuffSpec(
        val angle: Float,
        val speedY: Float,
        val driftRadius: Float,
        val phase: Float,
        val baseScale: Float,
        val lightTint: Boolean
    )

    // Spoon hinge pivot matching Three.js reference scaled into normalized mesh space
    private const val MODEL_SCALE = 4.2f
    private val SPOON_PIVOT = Vec3(0.035f * MODEL_SCALE, 0.165f * MODEL_SCALE, 0f)

    private var cachedMesh: List<GrenadeFace>? = null
    private var cachedSmokeSpecs: List<SmokePuffSpec>? = null

    fun smokePuffSpecs(puffCount: Int = 22): List<SmokePuffSpec> {
        cachedSmokeSpecs?.takeIf { it.size == puffCount }?.let { return it }
        val specs = List(puffCount) { i ->
            SmokePuffSpec(
                angle = (i.toFloat() / puffCount) * (2f * PI.toFloat()),
                speedY = 0.35f + (i % 5) * 0.12f,
                driftRadius = 0.18f + (i % 3) * 0.16f,
                phase = i * 0.55f,
                baseScale = 0.25f + (i % 4) * 0.14f,
                lightTint = (i % 3 == 0)
            )
        }
        cachedSmokeSpecs = specs
        return specs
    }

    fun buildMesh(): List<GrenadeFace> {
        cachedMesh?.let { return it }
        val faces = ArrayList<GrenadeFace>(420)
        val s = MODEL_SCALE

        // 1. Main oval olive-drab body (radius 0.11, scale 0.95 x 1.22 x 0.95)
        val rings = 10
        val segs = 16
        val coreR = 0.11f * s
        for (r in 0 until rings) {
            val phi0 = (-0.48f + (r.toFloat() / rings) * 0.96f) * PI.toFloat()
            val phi1 = (-0.48f + ((r + 1).toFloat() / rings) * 0.96f) * PI.toFloat()
            val y0 = sin(phi0) * coreR * 1.22f
            val y1 = sin(phi1) * coreR * 1.22f
            val rad0 = cos(phi0) * coreR * 0.95f
            val rad1 = cos(phi1) * coreR * 0.95f

            for (seg in 0 until segs) {
                val a0 = (seg.toFloat() / segs) * (2f * PI.toFloat())
                val a1 = ((seg + 1).toFloat() / segs) * (2f * PI.toFloat())
                val p00 = Vec3(cos(a0) * rad0, y0, sin(a0) * rad0)
                val p10 = Vec3(cos(a1) * rad0, y0, sin(a1) * rad0)
                val p11 = Vec3(cos(a1) * rad1, y1, sin(a1) * rad1)
                val p01 = Vec3(cos(a0) * rad1, y1, sin(a0) * rad1)
                val midA = (a0 + a1) * 0.5f
                val midP = (phi0 + phi1) * 0.5f
                val n = normalizeG(Vec3(cos(midA) * cos(midP), sin(midP), sin(midA) * cos(midP)))
                faces += GrenadeFace(listOf(p00, p10, p11, p01), n, GrenadeMat.BODY_OLIVE)
            }
        }

        // 2. Five horizontal tapered torus segment ribs (i = -2..2)
        for (i in -2..2) {
            val majorR = (0.105f - abs(i) * 0.012f) * s
            val tubeR = 0.011f * s
            val centerY = (i * 0.036f) * s
            addTorusY(faces, centerY, majorR, tubeR, majorSegs = 14, minorSegs = 4, GrenadeMat.BODY_OLIVE)
        }

        // 3. Dark collar (y=0.135) & brushed metal fuse head (y=0.168)
        addCylinderY(faces, (0.135f - 0.0175f) * s, (0.135f + 0.0175f) * s, 0.048f * s, 0.042f * s, 12, GrenadeMat.COLLAR_DARK)
        addCylinderY(faces, (0.168f - 0.0225f) * s, (0.168f + 0.0225f) * s, 0.035f * s, 0.032f * s, 12, GrenadeMat.FUSE_METAL)

        // 4. Hinged SafetySpoon / lever (marked isSpoon = true so it pivots around SPOON_PIVOT)
        val spoonW = 0.018f * s
        val spoonH = 0.21f * s
        val spoonD = 0.045f * s
        val spCx = SPOON_PIVOT.x + 0.012f * s
        val spCy = SPOON_PIVOT.y - 0.095f * s
        addBox(
            out = faces,
            cx = spCx, cy = spCy, cz = 0f,
            hx = spoonW * 0.5f, hy = spoonH * 0.5f, hz = spoonD * 0.5f,
            mat = GrenadeMat.BODY_OLIVE,
            isSpoon = true
        )

        // 5. Pull pin shaft (horizontal along +X at y=0.168, z=0.025)
        val pinLen = 0.085f * s
        val pinR = 0.007f * s
        addCylinderX(faces, 0.01f * s - pinLen * 0.5f, 0.01f * s + pinLen * 0.5f, 0.168f * s, 0.025f * s, pinR, 6, GrenadeMat.RING_METAL)

        // 6. Tilted circular pull-pin key ring (position 0.065, 0.168, 0.045; rotY = 0.5 rad)
        val ringR = 0.028f * s
        val ringThick = 0.0065f * s
        val ringCenter = Vec3(0.065f * s, 0.168f * s, 0.045f * s)
        val ringSegs = 12
        val cosRy = cos(0.5f)
        val sinRy = sin(0.5f)
        for (i in 0 until ringSegs) {
            val a0 = (i.toFloat() / ringSegs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / ringSegs) * 2f * PI.toFloat()
            fun ringPt(a: Float, rad: Float): Vec3 {
                val lx = cos(a) * rad
                val ly = sin(a) * rad
                return Vec3(
                    ringCenter.x + lx * cosRy,
                    ringCenter.y + ly,
                    ringCenter.z - lx * sinRy
                )
            }
            val p0 = ringPt(a0, ringR + ringThick)
            val p1 = ringPt(a1, ringR + ringThick)
            val p2 = ringPt(a1, ringR - ringThick)
            val p3 = ringPt(a0, ringR - ringThick)
            faces += GrenadeFace(listOf(p0, p1, p2, p3), normalizeG(Vec3(sinRy, 0f, cosRy)), GrenadeMat.RING_METAL)
        }

        cachedMesh = faces
        return faces
    }

    private fun addTorusY(
        out: MutableList<GrenadeFace>,
        centerY: Float,
        majorR: Float,
        tubeR: Float,
        majorSegs: Int,
        minorSegs: Int,
        mat: GrenadeMat
    ) {
        val majorStep = (2.0 * PI / majorSegs).toFloat()
        val minorStep = (2.0 * PI / minorSegs).toFloat()
        for (i in 0 until majorSegs) {
            val u0 = i * majorStep
            val u1 = (i + 1) * majorStep
            val cu0 = cos(u0); val su0 = sin(u0)
            val cu1 = cos(u1); val su1 = sin(u1)
            for (j in 0 until minorSegs) {
                val v0 = j * minorStep
                val v1 = (j + 1) * minorStep
                val r0 = majorR + cos(v0) * tubeR
                val r1 = majorR + cos(v1) * tubeR
                val y0 = centerY + sin(v0) * tubeR
                val y1 = centerY + sin(v1) * tubeR
                val midU = (u0 + u1) * 0.5f
                val midV = (v0 + v1) * 0.5f
                val n = normalizeG(Vec3(cos(midU) * cos(midV), sin(midV), sin(midU) * cos(midV)))
                out += GrenadeFace(
                    listOf(
                        Vec3(cu0 * r0, y0, su0 * r0),
                        Vec3(cu1 * r0, y0, su1 * r0),
                        Vec3(cu1 * r1, y1, su1 * r1),
                        Vec3(cu0 * r1, y1, su0 * r1)
                    ),
                    n,
                    mat
                )
            }
        }
    }

    private fun addCylinderY(
        out: MutableList<GrenadeFace>,
        y0: Float,
        y1: Float,
        rBottom: Float,
        rTop: Float,
        segs: Int,
        mat: GrenadeMat
    ) {
        val step = (2.0 * PI / segs).toFloat()
        for (i in 0 until segs) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val bx0 = cos(a0) * rBottom; val bz0 = sin(a0) * rBottom
            val bx1 = cos(a1) * rBottom; val bz1 = sin(a1) * rBottom
            val tx0 = cos(a0) * rTop; val tz0 = sin(a0) * rTop
            val tx1 = cos(a1) * rTop; val tz1 = sin(a1) * rTop
            val mid = (a0 + a1) * 0.5f
            out += GrenadeFace(
                listOf(Vec3(bx0, y0, bz0), Vec3(bx1, y0, bz1), Vec3(tx1, y1, tz1), Vec3(tx0, y1, tz0)),
                Vec3(cos(mid), 0f, sin(mid)),
                mat
            )
            out += GrenadeFace(
                listOf(Vec3(0f, y1, 0f), Vec3(tx0, y1, tz0), Vec3(tx1, y1, tz1)),
                Vec3(0f, 1f, 0f),
                mat
            )
        }
    }

    private fun addCylinderX(
        out: MutableList<GrenadeFace>,
        x0: Float,
        x1: Float,
        cy: Float,
        cz: Float,
        radius: Float,
        segs: Int,
        mat: GrenadeMat
    ) {
        val step = (2.0 * PI / segs).toFloat()
        for (i in 0 until segs) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val y0 = cy + cos(a0) * radius; val z0 = cz + sin(a0) * radius
            val y1 = cy + cos(a1) * radius; val z1 = cz + sin(a1) * radius
            val mid = (a0 + a1) * 0.5f
            out += GrenadeFace(
                listOf(Vec3(x0, y0, z0), Vec3(x0, y1, z1), Vec3(x1, y1, z1), Vec3(x1, y0, z0)),
                Vec3(0f, cos(mid), sin(mid)),
                mat
            )
        }
    }

    private fun addBox(
        out: MutableList<GrenadeFace>,
        cx: Float,
        cy: Float,
        cz: Float,
        hx: Float,
        hy: Float,
        hz: Float,
        mat: GrenadeMat,
        isSpoon: Boolean = false
    ) {
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        out += GrenadeFace(listOf(Vec3(x0, y0, z1), Vec3(x1, y0, z1), Vec3(x1, y1, z1), Vec3(x0, y1, z1)), Vec3(0f, 0f, 1f), mat, isSpoon)
        out += GrenadeFace(listOf(Vec3(x1, y0, z0), Vec3(x0, y0, z0), Vec3(x0, y1, z0), Vec3(x1, y1, z0)), Vec3(0f, 0f, -1f), mat, isSpoon)
        out += GrenadeFace(listOf(Vec3(x1, y0, z1), Vec3(x1, y0, z0), Vec3(x1, y1, z0), Vec3(x1, y1, z1)), Vec3(1f, 0f, 0f), mat, isSpoon)
        out += GrenadeFace(listOf(Vec3(x0, y0, z0), Vec3(x0, y0, z1), Vec3(x0, y1, z1), Vec3(x0, y1, z0)), Vec3(-1f, 0f, 0f), mat, isSpoon)
        out += GrenadeFace(listOf(Vec3(x0, y1, z1), Vec3(x1, y1, z1), Vec3(x1, y1, z0), Vec3(x0, y1, z0)), Vec3(0f, 1f, 0f), mat, isSpoon)
        out += GrenadeFace(listOf(Vec3(x0, y0, z0), Vec3(x1, y0, z0), Vec3(x1, y0, z1), Vec3(x0, y0, z1)), Vec3(0f, -1f, 0f), mat, isSpoon)
    }

    /**
     * Advances grenade throw arc, floor bounce/roll damping, elapsed smoke phase, and fuse countdown.
     */
    fun stepPhysics(g: ActiveGrenadeState, dt: Float): ActiveGrenadeState {
        val nextElapsed = g.elapsedSec + dt
        if (g.exploded) {
            return g.copy(explosionAge = g.explosionAge + dt, elapsedSec = nextElapsed)
        }
        val gravity = -9.8f
        val vx = g.velX
        var vy = g.velY + gravity * dt
        val vz = g.velZ
        val px = g.posX + vx * dt
        var py = g.posY + vy * dt
        val pz = g.posZ + vz * dt

        var nextVx = vx
        var nextVz = vz
        val floorY = -0.55f
        if (py < floorY) {
            py = floorY
            vy = -vy * 0.42f
            nextVx *= 0.78f
            nextVz *= 0.78f
            if (abs(vy) < 0.35f) vy = 0f
        }

        val newFuse = (g.fuseRemainingSec - dt).coerceAtLeast(0f)
        val shouldExplode = newFuse <= 0f
        return g.copy(
            posX = px.coerceIn(-12f, 12f),
            posY = py.coerceIn(-1f, 12f),
            posZ = pz.coerceIn(0.4f, 18f),
            velX = nextVx,
            velY = vy,
            velZ = nextVz,
            spinDeg = (g.spinDeg + dt * (180f + abs(nextVz) * 65f)) % 360f,
            fuseRemainingSec = newFuse,
            exploded = shouldExplode,
            explosionAge = if (shouldExplode) 0.01f else 0f,
            elapsedSec = nextElapsed
        )
    }

    fun computeBlastDamage(
        grenadeX: Float,
        grenadeY: Float,
        grenadeZ: Float,
        targetX: Float,
        targetY: Float,
        targetZ: Float,
        blastRadius: Float = 4.5f,
        maxDamage: Int = 95
    ): Int {
        val dx = targetX - grenadeX
        val dy = targetY - grenadeY
        val dz = targetZ - grenadeZ
        val dist = sqrt(dx * dx + dy * dy + dz * dz)
        if (dist >= blastRadius) return 0
        val falloff = 1f - (dist / blastRadius)
        return (maxDamage * falloff * falloff.coerceAtLeast(0.35f)).toInt().coerceIn(8, maxDamage)
    }

    internal fun spoonPivotPoint(): Vec3 = SPOON_PIVOT
}

/**
 * Renders the procedural 3D ribbed grenade, articulated spoon lever,
 * arc preview, blast flash/shockwave, and 22-puff volumetric smoke plume.
 */
@Composable
fun GrenadeOverlayCanvas(
    grenades: List<ActiveGrenadeState>,
    showArcPreview: Boolean = false,
    aimYawDeg: Float = 0f,
    aimPitchDeg: Float = 0f,
    modifier: Modifier = Modifier
) {
    val mesh = remember { Grenade3DMeshBuilder.buildMesh() }
    val smokeSpecs = remember { Grenade3DMeshBuilder.smokePuffSpecs(puffCount = 22) }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // Trajectory arc preview when holding/cooking grenade
        if (showArcPreview) {
            val path = Path()
            val startX = w * 0.54f
            val startY = h * 0.72f
            path.moveTo(startX, startY)
            for (i in 1..14) {
                val t = i * 0.085f
                val px = startX + (aimYawDeg * 0.45f) * t - w * 0.04f * t
                val py = startY - (h * 0.34f + aimPitchDeg * 1.4f) * t + h * 0.34f * t * t
                path.lineTo(px, py)
            }
            drawPath(
                path = path,
                color = Color(0xBB38D34C),
                style = Stroke(
                    width = 4f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            )
            val endX = startX + (aimYawDeg * 0.45f) * 1.19f - w * 0.04f * 1.19f
            val endY = startY - (h * 0.34f + aimPitchDeg * 1.4f) * 1.19f + h * 0.34f * 1.19f * 1.19f
            drawCircle(
                color = Color(0xCCFF8A3D),
                radius = 18f,
                center = Offset(endX, endY),
                style = Stroke(width = 3f)
            )
        }

        for (g in grenades) {
            val depth = (g.posZ + 1.8f).coerceAtLeast(1.4f)
            val persp = 2.8f / depth
            val sx = w * 0.5f + g.posX * min(w, h) * 0.22f * persp
            val sy = h * 0.56f - g.posY * min(w, h) * 0.24f * persp
            val modelScale = (min(w, h) * 0.14f * persp).coerceIn(18f, 95f)

            if (g.exploded) {
                // Expanding 22-puff volumetric smoke plume (stays visible and drifts upward)
                drawSmokePlume(
                    specs = smokeSpecs,
                    cx = sx,
                    cy = sy,
                    unitPx = modelScale * 1.25f,
                    elapsed = g.elapsedSec,
                    detonated = true,
                    fadeOutMul = (1f - ((g.explosionAge - 1.5f) / 1.1f).coerceIn(0f, 1f))
                )

                // Initial fiery blast core & shockwave ring during first 0.85s
                if (g.explosionAge < 0.85f) {
                    val p = (g.explosionAge / 0.85f).coerceIn(0f, 1f)
                    val alpha = (1f - p).coerceAtLeast(0f)
                    val rad = (70f + p * 280f) * persp.coerceIn(0.45f, 1.4f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(
                                Color(0xFFFFF4C2).copy(alpha = alpha),
                                Color(0xFFFF7A21).copy(alpha = alpha * 0.85f),
                                Color(0xFF3E2414).copy(alpha = alpha * 0.35f),
                                Color.Transparent
                            ),
                            center = Offset(sx, sy),
                            radius = rad
                        ),
                        radius = rad,
                        center = Offset(sx, sy)
                    )
                    drawCircle(
                        color = Color(0xFFFFC14D).copy(alpha = alpha * 0.8f),
                        radius = rad * 1.18f,
                        center = Offset(sx, sy),
                        style = Stroke(width = (10f * (1f - p)).coerceAtLeast(1f))
                    )
                }
                continue
            }

            // Fuse smoke wisp trailing alongside live grenade (intensity = 0.32)
            drawSmokePlume(
                specs = smokeSpecs,
                cx = sx,
                cy = sy - modelScale * 0.35f,
                unitPx = modelScale * 0.95f,
                elapsed = g.elapsedSec,
                detonated = false,
                fadeOutMul = 1f
            )

            // Safety spoon flips outward smoothly after elapsed > 1.2s (lerp -0.08 -> -0.65 rad)
            val spoonFlipFrac = ((g.elapsedSec - 1.2f) / 0.65f).coerceIn(0f, 1f)
            val spoonRotZRad = -0.08f + (-0.65f - (-0.08f)) * spoonFlipFrac

            drawGrenade3DModel(
                mesh = mesh,
                cx = sx,
                cy = sy,
                scale = modelScale,
                yawDeg = g.spinDeg * 0.8f,
                pitchDeg = g.spinDeg * 0.55f,
                spoonRotZRad = spoonRotZRad
            )

            // Blinking red fuse indicator near detonation
            if (g.fuseRemainingSec < 1.2f && ((g.fuseRemainingSec * 10f).toInt() % 2 == 0)) {
                drawCircle(
                    color = Color(0xAAFF2D2D),
                    radius = 11f * persp.coerceIn(0.5f, 1.3f),
                    center = Offset(sx, sy - modelScale * 0.52f)
                )
            }
        }
    }
}

private fun DrawScope.drawSmokePlume(
    specs: List<Grenade3DMeshBuilder.SmokePuffSpec>,
    cx: Float,
    cy: Float,
    unitPx: Float,
    elapsed: Float,
    detonated: Boolean,
    fadeOutMul: Float
) {
    if (fadeOutMul <= 0.01f) return
    val intensity = if (detonated) 1.0f else 0.32f
    for (p in specs) {
        val cycle = ((elapsed * p.speedY + p.phase) % 2.4f) / 2.4f
        val yOffset = if (detonated) cycle * 1.9f else 0.16f + cycle * 0.55f
        val spread = if (detonated) 0.2f + cycle * 1.15f else 0.05f + cycle * 0.22f
        val px = cx + cos(p.angle + elapsed * 0.4f) * spread * unitPx
        val py = cy - yOffset * unitPx
        val puffRadius = p.baseScale * (if (detonated) 1.1f + cycle * 2.4f else 0.65f + cycle * 0.7f) * unitPx * 0.55f
        val fade = sin(cycle * PI.toFloat()).coerceAtLeast(0f)
        val alpha = (fade * 0.72f * intensity * fadeOutMul).coerceIn(0f, 0.9f)
        if (alpha <= 0.01f || puffRadius <= 1f) continue

        val baseColor = if (p.lightTint) Color(0xFFD8DEE4) else Color(0xFFB8C2CC)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to lerp(baseColor, Color(0xFFF5F8FA), 0.55f).copy(alpha = alpha * 0.95f),
                    0.45f to baseColor.copy(alpha = alpha * 0.65f),
                    0.80f to Color(0xFFA0A8B0).copy(alpha = alpha * 0.22f),
                    1.0f to Color(0xFFA0A8B0).copy(alpha = 0f)
                ),
                center = Offset(px, py),
                radius = puffRadius
            ),
            radius = puffRadius,
            center = Offset(px, py)
        )
    }
}

private fun DrawScope.drawGrenade3DModel(
    mesh: List<Grenade3DMeshBuilder.GrenadeFace>,
    cx: Float,
    cy: Float,
    scale: Float,
    yawDeg: Float,
    pitchDeg: Float,
    spoonRotZRad: Float
) {
    val q = (Quat.fromAxisAngle(0f, 1f, 0f, yawDeg) * Quat.fromAxisAngle(1f, 0f, 0f, pitchDeg)).normalized()
    val pivot = Grenade3DMeshBuilder.spoonPivotPoint()
    val cosSp = cos(spoonRotZRad)
    val sinSp = sin(spoonRotZRad)
    val keyDir = normalizeG(Vec3(0.45f, 0.78f, 0.62f))
    val viewDir = Vec3(0f, 0f, 1f)
    val halfDir = normalizeG(Vec3(keyDir.x + viewDir.x, keyDir.y + viewDir.y, keyDir.z + viewDir.z))

    data class ProjG(val pts: List<Offset>, val z: Float, val color: Color)
    val projected = ArrayList<ProjG>(mesh.size)

    for (f in mesh) {
        val rotNormalLocal = if (f.isSpoon) {
            Vec3(f.normal.x * cosSp - f.normal.y * sinSp, f.normal.x * sinSp + f.normal.y * cosSp, f.normal.z)
        } else f.normal
        val rn = normalizeG(q.rotate(rotNormalLocal))
        if (rn.z < -0.15f) continue

        var avgZ = 0f
        val pts = f.verts.map { v ->
            val lv = if (f.isSpoon) {
                val dx = v.x - pivot.x
                val dy = v.y - pivot.y
                Vec3(pivot.x + dx * cosSp - dy * sinSp, pivot.y + dx * sinSp + dy * cosSp, v.z)
            } else v
            val rv = q.rotate(lv)
            avgZ += rv.z
            Offset(cx + rv.x * scale, cy - rv.y * scale)
        }
        avgZ /= f.verts.size

        val base = when (f.mat) {
            Grenade3DMeshBuilder.GrenadeMat.BODY_OLIVE -> Color(0xFF4B5842)
            Grenade3DMeshBuilder.GrenadeMat.FUSE_METAL -> Color(0xFF9AA3AD)
            Grenade3DMeshBuilder.GrenadeMat.COLLAR_DARK -> Color(0xFF262B2D)
            Grenade3DMeshBuilder.GrenadeMat.RING_METAL -> Color(0xFFB4BDC7)
        }
        val ndl = (rn.x * keyDir.x + rn.y * keyDir.y + rn.z * keyDir.z).coerceAtLeast(0f)
        val ndh = (rn.x * halfDir.x + rn.y * halfDir.y + rn.z * halfDir.z).coerceAtLeast(0f)
        val isMetallic = f.mat == Grenade3DMeshBuilder.GrenadeMat.FUSE_METAL || f.mat == Grenade3DMeshBuilder.GrenadeMat.RING_METAL
        val specPow = if (isMetallic) 32f else 18f
        val specGain = if (isMetallic) 0.62f else 0.34f
        val spec = ndh.toDouble().pow(specPow.toDouble()).toFloat() * specGain
        val lit = lerp(Color(0xFF141812), base, (0.34f + ndl * 0.72f).coerceIn(0f, 1f))
        val finalColor = lerp(lit, Color.White, spec.coerceIn(0f, 0.6f))
        projected += ProjG(pts, avgZ, finalColor)
    }

    projected.sortBy { it.z }
    for (p in projected) {
        val path = Path().apply {
            moveTo(p.pts[0].x, p.pts[0].y)
            for (i in 1 until p.pts.size) lineTo(p.pts[i].x, p.pts[i].y)
            close()
        }
        drawPath(path, p.color)
        drawPath(path, Color(0x28000000), style = Stroke(width = 0.7f))
    }
}

private fun normalizeG(v: Vec3): Vec3 {
    val len = sqrt(v.x * v.x + v.y * v.y + v.z * v.z).coerceAtLeast(1e-5f)
    return Vec3(v.x / len, v.y / len, v.z / len)
}
