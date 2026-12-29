package com.example.render

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.model.BulletProjectile
import com.example.model.GraphicsQuality
import com.example.model.HandAnimState
import com.example.model.ShellCasing
import com.example.model.SkinId
import com.example.model.SmokePuff
import com.example.model.WeaponCategory
import com.example.model.WeaponSpec
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private data class ProjectedFace(
    val points: Array<Offset>,
    val avgZ: Float,
    val color: Color,
    val edgeColor: Color,
    val isSmooth: Boolean
)

/**
 * Unified real 3D Weapon + optional anatomical 3D Tactical Hand/Forearm renderer.
 * Used across Home, Shop, and AR Mode.
 */
@Composable
fun Weapon3DCanvas(
    weapon: WeaponSpec,
    skin: SkinId,
    yawDeg: Float,
    pitchDeg: Float,
    rollDeg: Float = 0f,
    zoom: Float = 1f,
    offsetNormX: Float = 0f,
    offsetNormY: Float = 0f,
    showPedestal: Boolean = false,
    showHand: Boolean = false,
    muzzleFlashAlpha: Float = 0f,
    recoilProgress: Float = 0f,
    reloadProgress: Float = 0f,
    switchDropProgress: Float = 0f,
    graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    shells: List<ShellCasing> = emptyList(),
    smokePuffs: List<SmokePuff> = emptyList(),
    bullets: List<BulletProjectile> = emptyList(),
    drawTracerToCrosshair: Boolean = false,
    equippedAttachments: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val weaponMesh = remember(weapon.id) { Weapon3DMeshBuilder.buildWeapon(weapon) }
    val rig = remember(weapon.id, equippedAttachments) {
        Weapon3DMeshBuilder.resolveRig(weapon, equippedAttachments)
    }
    val attachMesh = remember(weapon.id, equippedAttachments) {
        WeaponAttachmentsMeshBuilder.buildAttachments(rig, equippedAttachments)
    }
    val handMesh = remember(weapon.id, showHand, rig.hasVerticalGripPose, rig.hasLaserClearance) {
        if (showHand) Hand3DMeshBuilder.buildHandRig(weapon.id, rig) else emptyList()
    }

    // Crisp AR/Studio framing for weapon + tactical hands
    val safeCamDist = if (showHand) 5.20f else 4.65f
    val safeZoom = if (showHand) zoom * 0.92f else zoom

    Canvas(modifier = modifier) {
        drawUnified3DScene(
            weapon = weapon,
            skin = skin,
            weaponMesh = weaponMesh,
            attachmentMesh = attachMesh,
            handMesh = handMesh,
            rig = rig,
            yawDeg = yawDeg,
            camPitchDeg = pitchDeg.coerceIn(-45f, 45f),
            localMuzzlePitchDeg = 0f,
            localBarrelRollDeg = rollDeg.coerceIn(-35f, 35f),
            recoilKickDeg = recoilProgress * rig.recoilClimbDeg * 0.45f,
            zoom = safeZoom,
            offsetNormX = offsetNormX,
            offsetNormY = offsetNormY,
            camDist = safeCamDist,
            showPedestal = showPedestal,
            muzzleFlashAlpha = muzzleFlashAlpha,
            recoilProgress = recoilProgress,
            reloadProgress = reloadProgress,
            switchDropProgress = switchDropProgress,
            graphicsQuality = graphicsQuality,
            shells = shells,
            smokePuffs = smokePuffs,
            bullets = bullets,
            drawTracerToCrosshair = drawTracerToCrosshair,
            pivotAroundGrip = false,
            hasSuppressor = "suppressor" in equippedAttachments,
            hasLaser = "laser_pointer" in equippedAttachments
        )
    }
}

/**
 * True 3D First-Person Rear/Over-the-Barrel Weapon + Articulated Dual-Hand/Forearm Rig.
 *
 * Key rotation bug fixes:
 *  - Single source of truth for recoil kick (eliminates double pitch application!).
 *  - Proper local-to-world Euler order: local muzzle climb (Z) -> local cant/roll (X)
 *    -> world turntable yaw (Y) -> subtle clamped camera sway (X).
 *  - Sway inputs are strictly clamped so aiming drags can NEVER spin the gun sideways.
 *  - Smooth idle breathing, aim stabilization, trigger finger squeeze, slide blowback,
 *    and multi-phase reload (magazine drop + left support hand drop/return).
 */
@Composable
fun FirstPersonRearWeaponCanvas(
    weapon: WeaponSpec,
    skin: SkinId,
    isAiming: Boolean,
    recoilProgress: Float,
    recoilAngleDeg: Float = 0f,
    muzzleFlashAlpha: Float,
    reloadProgress: Float,
    switchDropProgress: Float,
    handAnimState: HandAnimState = HandAnimState.IDLE,
    handBreathPhase: Float = 0f,
    gripOffsetX: Float = 0f,
    gripOffsetY: Float = 0f,
    gripRotationDeg: Float = 0f,
    swayX: Float = 0f,
    swayY: Float = 0f,
    walkBobPhase: Float = 0f,
    moveMagnitude: Float = 0f,
    isSprinting: Boolean = false,
    isCrouching: Boolean = false,
    jumpOffsetY: Float = 0f,
    shells: List<ShellCasing> = emptyList(),
    smokePuffs: List<SmokePuff> = emptyList(),
    bullets: List<BulletProjectile> = emptyList(),
    graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    equippedAttachments: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val weaponMesh = remember(weapon.id) { Weapon3DMeshBuilder.buildWeapon(weapon) }
    val rig = remember(weapon.id, equippedAttachments) {
        Weapon3DMeshBuilder.resolveRig(weapon, equippedAttachments)
    }
    val attachMesh = remember(weapon.id, equippedAttachments) {
        WeaponAttachmentsMeshBuilder.buildAttachments(rig, equippedAttachments)
    }
    val handMesh = remember(weapon.id, rig.hasVerticalGripPose, rig.hasLaserClearance) {
        Hand3DMeshBuilder.buildHandRig(weapon.id, rig)
    }
    // Smooth critically-damped ADS transition in and out (never snaps abruptly)
    val aimLerp by animateFloatAsState(
        targetValue = if (isAiming) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "adsAlign"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // Smooth natural idle breathing (stabilized tightly while aiming or crouching!)
        val idleWeight = when {
            isAiming -> 0.18f
            isCrouching -> 0.45f
            handAnimState == HandAnimState.IDLE -> 1.0f
            else -> 0.32f
        }
        val breathX = cos(handBreathPhase.toDouble()).toFloat() * 0.0040f * idleWeight
        val breathY = sin(handBreathPhase.toDouble()).toFloat() * 0.0062f * idleWeight
        val breathPitch = sin(handBreathPhase.toDouble()).toFloat() * 0.65f * idleWeight
        val breathRoll = cos((handBreathPhase * 0.5).toDouble()).toFloat() * 0.55f * idleWeight

        // Rhythmic walk/sprint weapon bob + jump/land inertia
        val bobAmp = if (isAiming) 0.25f else if (isSprinting) 1.65f else 1.0f
        val moveBobX = cos((walkBobPhase * 0.5f).toDouble()).toFloat() * 0.011f * moveMagnitude * bobAmp
        val moveBobY = abs(sin(walkBobPhase.toDouble()).toFloat()) * 0.014f * moveMagnitude * bobAmp
        val sprintTuckYaw = if (isSprinting && !isAiming) -14f * moveMagnitude else 0f
        val sprintTuckPitch = if (isSprinting && !isAiming) -8f * moveMagnitude else 0f
        val sprintTuckRoll = if (isSprinting && !isAiming) -12f * moveMagnitude else 0f
        val crouchDropY = if (isCrouching) 0.032f else 0f
        val crouchCantRoll = if (isCrouching && isAiming) -4f else 0f

        // Strictly clamped weapon sway so dragging aim never spins the gun/hand!
        val clampedSwayX = swayX.coerceIn(-18f, 18f)
        val clampedSwayY = swayY.coerceIn(-14f, 14f)

        // Smoothly glide from natural lower-right hip-fire into true dead-center ADS sights
        // (yaw=90°, pitch=0°, roll=0°, offsetX=0, offsetY=rig.adsOffsetY).
        // Gyro sway and recoil always apply to the unified weapon rig pivot so hands stay locked!
        val yawDeg = rig.fpYawDeg + (90f - rig.fpYawDeg) * aimLerp + sprintTuckYaw + (clampedSwayX * 0.24f * (1f - aimLerp * 0.62f))

        // Single, unified recoil kick around local weapon Z (muzzle ALWAYS climbs straight up!)
        val crouchRecoilMult = if (isCrouching) 0.72f else 1.0f
        val singleRecoilDeg = max(
            recoilProgress * rig.recoilClimbDeg,
            (recoilAngleDeg / 15f).coerceIn(0f, 1f) * rig.recoilClimbDeg * 0.72f
        ) * crouchRecoilMult

        val localMuzzlePitchDeg = rig.fpPitchDeg * (1f - aimLerp) + breathPitch + sprintTuckPitch + (clampedSwayY * -0.15f * (1f - aimLerp * 0.62f))
        val localBarrelRollDeg = rig.fpRollDeg * (1f - aimLerp) + gripRotationDeg.coerceIn(-25f, 25f) * (1f - aimLerp * 0.85f) + breathRoll + sprintTuckRoll + crouchCantRoll

        val offsetX = (rig.fpOffsetX * (1f - aimLerp) + breathX + moveBobX + (clampedSwayX * 0.0010f * (1f - aimLerp * 0.68f)) + (gripOffsetX / 360f) * (1f - aimLerp * 0.55f)).coerceIn(-0.24f, 0.28f)
        val offsetY = (rig.fpOffsetY + (rig.adsOffsetY - rig.fpOffsetY) * aimLerp + breathY + moveBobY + crouchDropY + jumpOffsetY + (clampedSwayY * 0.0008f * (1f - aimLerp * 0.68f)) + (gripOffsetY / 320f) * (1f - aimLerp * 0.55f)).coerceIn(-0.08f, 0.36f)
        val scale = rig.fpScale + (rig.adsScale - rig.fpScale) * aimLerp

        drawUnified3DScene(
            weapon = weapon,
            skin = skin,
            weaponMesh = weaponMesh,
            attachmentMesh = attachMesh,
            handMesh = handMesh,
            rig = rig,
            yawDeg = yawDeg,
            camPitchDeg = 0f,
            localMuzzlePitchDeg = localMuzzlePitchDeg,
            localBarrelRollDeg = localBarrelRollDeg,
            recoilKickDeg = singleRecoilDeg,
            zoom = scale,
            offsetNormX = offsetX,
            offsetNormY = offsetY,
            camDist = rig.fpCamDist,
            showPedestal = false,
            muzzleFlashAlpha = muzzleFlashAlpha,
            recoilProgress = recoilProgress,
            reloadProgress = reloadProgress,
            switchDropProgress = switchDropProgress,
            graphicsQuality = graphicsQuality,
            shells = shells,
            smokePuffs = smokePuffs,
            bullets = bullets,
            drawTracerToCrosshair = true,
            pivotAroundGrip = true,
            hasSuppressor = "suppressor" in equippedAttachments,
            hasLaser = "laser_pointer" in equippedAttachments
        )
    }
}

private fun DrawScope.drawUnified3DScene(
    weapon: WeaponSpec,
    skin: SkinId,
    weaponMesh: List<Face3D>,
    attachmentMesh: List<Face3D> = emptyList(),
    handMesh: List<Face3D>,
    rig: WeaponRigSpec,
    yawDeg: Float,
    camPitchDeg: Float,
    localMuzzlePitchDeg: Float,
    localBarrelRollDeg: Float,
    recoilKickDeg: Float,
    zoom: Float,
    offsetNormX: Float,
    offsetNormY: Float,
    camDist: Float,
    showPedestal: Boolean,
    muzzleFlashAlpha: Float,
    recoilProgress: Float,
    reloadProgress: Float,
    switchDropProgress: Float,
    graphicsQuality: GraphicsQuality,
    shells: List<ShellCasing>,
    smokePuffs: List<SmokePuff>,
    bullets: List<BulletProjectile>,
    drawTracerToCrosshair: Boolean,
    pivotAroundGrip: Boolean,
    hasSuppressor: Boolean = false,
    hasLaser: Boolean = false
) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return

    // Individual per-weapon reload animation curve (Pistol mag+slide, AWM/Sniper bolt, LMG cover+belt, Carbine, Shotgun shell/pump, Energy)
    val rPose = WeaponReloadController.evaluate(weapon, reloadProgress)
    val switchDipY = switchDropProgress * 0.34f

    val recoilBackLocal = recoilProgress * rig.recoilBackDist
    val slideBackLocal = max(recoilProgress * rig.slideBlowbackDist, rPose.slideBackX)
    val triggerPullLocal = recoilProgress * 0.026f

    val centerX = w * (0.5f + offsetNormX)
    val centerY = h * (0.5f + offsetNormY + rPose.weaponDipY + switchDipY)
    val baseScale = min(w * 0.36f, h * 0.62f) * zoom

    // Showroom / AR shadow pedestal
    if (showPedestal) {
        val pedY = centerY + baseScale * 0.68f
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x99000000), Color(0x3838D34C), Color.Transparent),
                center = Offset(centerX, pedY),
                radius = baseScale * 1.45f
            ),
            topLeft = Offset(centerX - baseScale * 1.38f, pedY - baseScale * 0.24f),
            size = androidx.compose.ui.geometry.Size(baseScale * 2.76f, baseScale * 0.48f)
        )
        drawOval(
            color = Color(0x4D38D34C),
            topLeft = Offset(centerX - baseScale * 1.15f, pedY - baseScale * 0.18f),
            size = androidx.compose.ui.geometry.Size(baseScale * 2.3f, baseScale * 0.36f),
            style = Stroke(width = 2.2f)
        )
    }

    // Gimbal-lock-free Quaternion composition:
    // qLocalPitch (local Z muzzle climb) -> qLocalRoll (local X cant)
    // -> qWorldYaw (world Y 360° turntable) -> qCamPitch (world X AR elevation)
    val qLocalPitch = Quat.fromAxisAngle(0f, 0f, 1f, localMuzzlePitchDeg + recoilKickDeg + rPose.weaponPitchDeg)
    val qLocalRoll = Quat.fromAxisAngle(1f, 0f, 0f, localBarrelRollDeg + rPose.weaponRollDeg)
    val qWorldYaw = Quat.fromAxisAngle(0f, 1f, 0f, yawDeg + rPose.weaponYawDeg)
    val qCamPitch = Quat.fromAxisAngle(1f, 0f, 0f, camPitchDeg)
    val qTotal = (qCamPitch * qWorldYaw * qLocalRoll * qLocalPitch).normalized()

    val pivot = if (pivotAroundGrip) rig.gripAnchor else Vec3(0f, 0f, 0f)

    fun transformLocalToWorld(v: Vec3, partGroup: PartGroup): Vec3 {
        var lx = v.x - pivot.x - recoilBackLocal
        var ly = v.y - pivot.y
        var lz = v.z - pivot.z

        when (partGroup) {
            PartGroup.SLIDE -> lx -= slideBackLocal
            PartGroup.TRIGGER, PartGroup.TRIGGER_FINGER -> lx -= triggerPullLocal
            PartGroup.MAGAZINE -> {
                lx += rPose.magOffsetX
                ly += rPose.magOffsetY
                lz += rPose.magOffsetZ
            }
            PartGroup.BOLT_HANDLE -> {
                lx -= rPose.boltBackX
                ly += rPose.boltLiftY
            }
            PartGroup.TOP_COVER -> {
                lx -= rPose.topCoverBackX
                ly += rPose.topCoverLiftY
            }
            PartGroup.SHELL_INSERT -> {
                lx += rPose.shellOffsetX
                ly += rPose.shellOffsetY
            }
            PartGroup.RIGHT_HAND -> {
                lx += rPose.rightHandPullX
            }
            PartGroup.LEFT_HAND -> {
                lx += rPose.leftHandX
                ly += rPose.leftHandY
                lz += rPose.leftHandZ
            }
            else -> Unit
        }

        return qTotal.rotate(Vec3(lx, ly, lz))
    }

    fun rotateNormal(n: Vec3): Vec3 = normalize(qTotal.rotate(n))

    fun projectWorld(rv: Vec3): Offset {
        val depth = (camDist - rv.z).coerceAtLeast(1.45f)
        val p = camDist / depth
        return Offset(centerX + rv.x * baseScale * p, centerY - rv.y * baseScale * p)
    }

    // Ultra-realistic Real-Steel PBR Lighting:
    //  - 3-point studio/outdoor rig + procedural Sky/Horizon/Ground IBL reflection
    //  - Dual-lobe metallic specular (tight chrome glint + broad brushed-steel sheen)
    //  - Anisotropic horizontal machining grain on steel slides/barrels/receivers
    //  - Conductor-tinted Fresnel rim & razor-thin metallic bevel highlights (zero cartoon black ink!)
    val keyDir = normalize(Vec3(0.42f, 0.78f, 0.64f))
    val fillDir = normalize(Vec3(-0.76f, 0.24f, 0.38f))
    val rimDir = normalize(Vec3(-0.52f, 0.50f, -0.69f))
    val viewDir = Vec3(0f, 0f, 1f)
    val keyHalf = normalize(Vec3(keyDir.x + viewDir.x, keyDir.y + viewDir.y, keyDir.z + viewDir.z))
    val fillHalf = normalize(Vec3(fillDir.x + viewDir.x, fillDir.y + viewDir.y, fillDir.z + viewDir.z))
    val tightPow = if (graphicsQuality == GraphicsQuality.LOW) 28f else 72f
    val broadPow = if (graphicsQuality == GraphicsQuality.LOW) 8f else 18f

    val projected = ArrayList<ProjectedFace>(weaponMesh.size + handMesh.size)

    fun pushFaces(list: List<Face3D>) {
        for (face in list) {
            if (face.partGroup == PartGroup.SHELL_INSERT && !rPose.showShell) continue
            val rn = rotateNormal(face.normal)
            if (rn.z < -0.18f && face.material != PartMaterial.OPTIC_GLASS) continue

            val nVerts = face.verts.size
            val pts = Array(nVerts) { Offset.Zero }
            var sumZ = 0f
            var avgLocalX = 0f
            var avgLocalY = 0f
            for (i in 0 until nVerts) {
                val lv = face.verts[i]
                avgLocalX += lv.x
                avgLocalY += lv.y
                val rv = transformLocalToWorld(lv, face.partGroup)
                sumZ += rv.z
                pts[i] = projectWorld(rv)
            }
            val avgZ = sumZ / nVerts
            avgLocalX /= nVerts
            avgLocalY /= nVerts

            val nDotK = max(0f, dot(rn, keyDir))
            val nDotF = max(0f, dot(rn, fillDir))
            val nDotV = max(0f, rn.z)
            val fresnel = (1f - nDotV).pow(3.2f)

            val isSkin = face.material == PartMaterial.SKIN ||
                face.material == PartMaterial.SKIN_SHADOW ||
                face.material == PartMaterial.SKIN_NAIL
            val isSteel = face.material == PartMaterial.SLIDE_METAL ||
                face.material == PartMaterial.METAL_DARK ||
                (face.material == PartMaterial.PRIMARY_BODY && (skin == SkinId.DEFAULT || skin.metalness >= 0.45f))

            // Reflected view vector R = 2(N·V)N - V for procedural horizon IBL band!
            val reflY = 2f * nDotV * rn.y
            val reflZ = (2f * nDotV * rn.z - 1f)
            // Crisp studio horizon band gives machined steel slides/receivers a real-metal glint!
            val horizonBand = (1f - abs(reflY - 0.14f) * 3.8f).coerceIn(0f, 1f).pow(2.2f)
            val skyBounce = ((reflY + 0.25f) * 0.85f).coerceIn(0f, 1f)
            val groundBounce = ((-reflY + 0.15f) * 0.55f).coerceIn(0f, 1f)

            // Brushed steel horizontal micro-grain variation (eliminates flat plastic faces)
            val brushedGrain = if (isSteel) {
                val band = sin((avgLocalY * 72f + face.faceSeed * 0.7f).toDouble()).toFloat() * 0.5f + 0.5f
                0.93f + band * 0.14f
            } else 1f

            // Diffuse wrap for skin vs crisp micro-facet falloff for real steel
            val diffuseKey = if (isSkin) {
                ((dot(rn, keyDir) + 0.35f) / 1.35f).coerceIn(0f, 1f)
            } else if (isSteel) {
                nDotK.pow(1.12f)
            } else {
                nDotK
            }

            // Metalness & dual-lobe specular response
            val metalness = when (face.material) {
                PartMaterial.SLIDE_METAL -> 0.92f
                PartMaterial.METAL_DARK -> 0.78f
                PartMaterial.OPTIC_GLASS -> 0.95f
                PartMaterial.PRIMARY_BODY -> if (skin == SkinId.DEFAULT) 0.72f else (0.35f + skin.metalness * 0.60f)
                PartMaterial.SECONDARY_TRIM -> 0.26f
                PartMaterial.GLOVE_CARBON -> 0.44f
                else -> 0.0f
            }
            val specTightStrength = when (face.material) {
                PartMaterial.SLIDE_METAL -> 1.15f
                PartMaterial.METAL_DARK -> 0.82f
                PartMaterial.OPTIC_GLASS -> 1.35f
                PartMaterial.PRIMARY_BODY -> 0.48f + metalness * 0.58f
                PartMaterial.GLOVE_CARBON -> 0.42f
                PartMaterial.SKIN_NAIL -> 0.45f
                PartMaterial.SKIN, PartMaterial.SKIN_SHADOW -> 0.22f
                else -> 0.10f
            }
            val specBroadStrength = specTightStrength * if (isSteel) 0.48f else 0.28f
            val nDotH = max(0f, dot(rn, keyHalf))
            val nDotHF = max(0f, dot(rn, fillHalf))
            val specTight = nDotH.pow(tightPow) * specTightStrength
            val specBroad = (nDotH.pow(broadPow) * 0.78f + nDotHF.pow(broadPow * 0.8f) * 0.26f) * specBroadStrength
            val envReflect = if (isSteel || face.material == PartMaterial.OPTIC_GLASS) {
                val reflGain = when (face.material) {
                    PartMaterial.SLIDE_METAL -> 0.48f
                    PartMaterial.OPTIC_GLASS -> 0.62f
                    PartMaterial.METAL_DARK -> 0.28f
                    else -> 0.22f * metalness
                }
                (horizonBand * 0.78f + skyBounce * 0.34f - groundBounce * 0.12f) * reflGain * (0.65f + fresnel * 0.8f)
            } else 0f

            val rimStrength = when (face.material) {
                PartMaterial.SLIDE_METAL -> 0.52f
                PartMaterial.METAL_DARK -> 0.38f
                PartMaterial.OPTIC_GLASS -> 0.60f
                PartMaterial.GLOVE_CARBON -> 0.32f
                PartMaterial.SKIN, PartMaterial.SKIN_SHADOW -> 0.18f
                else -> 0.24f
            }
            val rim = (max(0f, dot(rn, rimDir)).pow(2.4f) * 0.55f + fresnel * 0.55f) * rimStrength

            // Grounded hemisphere ambient + deeper lower-frame contact AO for real-world weight
            val hemiAmbient = (0.28f + rn.y * 0.15f + (if (isSteel) -0.05f else 0f)).coerceIn(0.14f, 0.46f)
            val contactAo = (0.78f + ((avgLocalY + 0.45f) / 0.90f).coerceIn(0f, 1f) * 0.24f)

            val baseColor = resolveFaceColor(face, skin, weapon)
            val shade = when (face.material) {
                PartMaterial.BORED_HOLE -> 0.06f
                PartMaterial.ACCENT_ENERGY -> 1.05f
                else -> ((hemiAmbient + diffuseKey * (if (isSteel) 0.56f else 0.62f) + nDotF * 0.18f) * contactAo * brushedGrain).coerceIn(0.14f, 1.22f)
            }

            // Conductor-tinted specular: raw steel reflects crisp cool silver; colored metals tint highlights
            val specTintR = if (isSteel) (0.72f + baseColor.red * 0.32f) else 0.98f
            val specTintG = if (isSteel) (0.75f + baseColor.green * 0.30f) else 0.95f
            val specTintB = if (isSteel) (0.80f + baseColor.blue * 0.28f) else 0.93f

            val sssR = if (isSkin) (1f - nDotK) * 0.095f else 0f
            val sssG = if (isSkin) (1f - nDotK) * 0.032f else 0f
            val fillBlue = if (isSkin) nDotF * 0.055f else if (isSteel) (skyBounce * 0.045f + nDotF * 0.04f) else nDotF * 0.03f
            val opticStreak = if (face.material == PartMaterial.OPTIC_GLASS) {
                val diag = (1f - abs((avgLocalX + avgLocalY * 0.65f) * 4.5f) % 1.2f).coerceIn(0f, 1f)
                diag.pow(5f) * 0.38f
            } else 0f
            val totalSpec = (specTight + specBroad + envReflect + opticStreak).coerceIn(0f, 1.35f)
            val darkBoost = if (reflZ > 0.2f && isSteel) 0.02f else 0f

            val shaded = Color(
                red = (baseColor.red * shade + totalSpec * specTintR + rim * (if (isSkin) 0.72f else 0.56f) + sssR + darkBoost).coerceIn(0f, 1f),
                green = (baseColor.green * shade + totalSpec * specTintG + rim * (if (isSkin) 0.60f else 0.62f) + sssG + darkBoost).coerceIn(0f, 1f),
                blue = (baseColor.blue * shade + totalSpec * specTintB + rim * (if (isSkin) 0.62f else 0.76f) + fillBlue + darkBoost).coerceIn(0f, 1f),
                alpha = if (face.material == PartMaterial.OPTIC_GLASS) 0.86f else 1f
            )

            // NO thick cartoon black ink outlines!
            // Smooth/curved faces fill seamlessly; sharp machined steel edges catch a subtle specular bevel glint.
            val edgeColor = when {
                face.material == PartMaterial.ACCENT_ENERGY -> skin.accentColor.copy(alpha = 0.82f)
                face.material == PartMaterial.BORED_HOLE -> Color(0xFF040507)
                face.isSmooth -> shaded
                isSteel -> lerp(shaded, Color(0xFFDDE6F0), (0.08f + fresnel * 0.24f + nDotK * 0.14f).coerceIn(0.06f, 0.38f))
                else -> lerp(shaded, Color(0xFF0B0E12), 0.12f)
            }
            projected.add(ProjectedFace(pts, avgZ, shaded, edgeColor, face.isSmooth))
        }
    }

    // Unified depth-sort across gun + modular 3D attachments + articulated dual hands + sleeves!
    pushFaces(weaponMesh)
    if (attachmentMesh.isNotEmpty()) {
        pushFaces(attachmentMesh)
    }
    if (handMesh.isNotEmpty()) {
        pushFaces(handMesh)
    }
    projected.sortBy { it.avgZ }

    // Project exact 3D muzzle tip (extended forward if suppressor mounted) & ejection port
    val muzzleLocal = if (hasSuppressor) {
        Vec3(
            rig.muzzleTip.x + (if (rig.isTwoHandedLongGun) 0.34f else 0.26f),
            rig.muzzleTip.y,
            rig.muzzleTip.z
        )
    } else {
        rig.muzzleTip
    }
    val muzzleWorld = transformLocalToWorld(muzzleLocal, PartGroup.WEAPON)
    val muzzleScreen = projectWorld(muzzleWorld)
    val ejectWorld = transformLocalToWorld(rig.ejectionPort, PartGroup.WEAPON)
    val ejectScreen = projectWorld(ejectWorld)

    // Live laser sight beam from mounted rail pointer socket to center aim crosshair
    if (hasLaser) {
        val lSock = rig.laserSocket
        val laserLocal = if (lSock != null) {
            Vec3(lSock.x + 0.082f, lSock.y, lSock.z)
        } else {
            Vec3(rig.muzzleTip.x * 0.54f + 0.08f, rig.muzzleTip.y - 0.065f, 0.062f)
        }
        val laserStart = projectWorld(
            transformLocalToWorld(laserLocal, PartGroup.WEAPON)
        )
        val crosshair = Offset(w * 0.5f, h * 0.5f)
        drawLine(
            brush = Brush.linearGradient(
                listOf(Color(0xCC38FF6E), Color(0x5538FF6E), Color(0x0038FF6E)),
                start = laserStart,
                end = crosshair
            ),
            start = laserStart,
            end = crosshair,
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
        if (drawTracerToCrosshair) {
            drawCircle(color = Color(0xEE38FF6E), radius = 3.5f, center = crosshair)
        }
    }

    // Bullet tracer line directly from exact 3D muzzle tip into center crosshair
    if (drawTracerToCrosshair && muzzleFlashAlpha > 0.12f) {
        val crosshair = Offset(w * 0.5f, h * 0.5f)
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = muzzleFlashAlpha * 0.95f),
                    weapon.muzzleColor.copy(alpha = muzzleFlashAlpha * 0.72f),
                    Color.Transparent
                ),
                start = muzzleScreen,
                end = crosshair
            ),
            start = muzzleScreen,
            end = crosshair,
            strokeWidth = 3.5f + muzzleFlashAlpha * 3.5f,
            cap = StrokeCap.Round
        )
    }

    // Muzzle flash behind barrel tip when facing away
    if (muzzleFlashAlpha > 0.02f && muzzleWorld.z < 0.25f) {
        drawMuzzleFlash(
            center = muzzleScreen,
            radius = baseScale * (0.34f + muzzleFlashAlpha * 0.26f),
            alpha = muzzleFlashAlpha,
            flashColor = weapon.muzzleColor
        )
    }

    // Razor-thin seamless edges (metallic bevel sheen instead of heavy dark ink outlines)
    val seamStroke = if (graphicsQuality == GraphicsQuality.LOW) 0.45f else 0.70f
    val crispStroke = if (graphicsQuality == GraphicsQuality.LOW) 0.35f else 0.62f
    val path = Path()
    for (pf in projected) {
        val pts = pf.points
        if (pts.size < 3) continue
        path.reset()
        path.moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) {
            path.lineTo(pts[i].x, pts[i].y)
        }
        path.close()
        drawPath(path, color = pf.color)
        drawPath(
            path,
            color = pf.edgeColor,
            style = Stroke(width = if (pf.isSmooth) seamStroke else crispStroke)
        )
    }

    // Muzzle flash in front when barrel faces viewer
    if (muzzleFlashAlpha > 0.02f && muzzleWorld.z >= 0.25f) {
        drawMuzzleFlash(
            center = muzzleScreen,
            radius = baseScale * (0.34f + muzzleFlashAlpha * 0.26f),
            alpha = muzzleFlashAlpha,
            flashColor = weapon.muzzleColor
        )
    }

    // Gunsmoke puffs rising from exact projected muzzle tip
    if (graphicsQuality != GraphicsQuality.LOW) {
        for (puff in smokePuffs) {
            drawCircle(
                color = Color(0xFFDCE2E8).copy(alpha = puff.alpha * 0.34f),
                radius = puff.radius * baseScale * 0.08f,
                center = Offset(
                    muzzleScreen.x + puff.x * baseScale * 0.32f,
                    muzzleScreen.y + puff.y * baseScale * 0.38f
                )
            )
        }
    }

    // Visible 3D flying bullets rocketing straight out of the rotated barrel muzzle!
    if (bullets.isNotEmpty()) {
        val barrelDir = normalize(qTotal.rotate(Vec3(1f, 0f, 0f)))
        for (bullet in bullets) {
            val headDist = bullet.dist
            val tailDist = (bullet.dist - 1.15f).coerceAtLeast(0f)
            val headWorld = Vec3(
                muzzleWorld.x + barrelDir.x * headDist,
                muzzleWorld.y + barrelDir.y * headDist,
                muzzleWorld.z + barrelDir.z * headDist
            )
            val tailWorld = Vec3(
                muzzleWorld.x + barrelDir.x * tailDist,
                muzzleWorld.y + barrelDir.y * tailDist,
                muzzleWorld.z + barrelDir.z * tailDist
            )
            val headDepth = (camDist - headWorld.z)
            if (headDepth < 0.35f) continue
            val tailDepth = (camDist - tailWorld.z).coerceAtLeast(0.35f)
            val headScale = (camDist / headDepth).coerceIn(0.18f, 3.2f)
            val headScreen = Offset(centerX + headWorld.x * baseScale * headScale, centerY - headWorld.y * baseScale * headScale)
            val tailScale = (camDist / tailDepth).coerceIn(0.18f, 3.2f)
            val tailScreen = Offset(centerX + tailWorld.x * baseScale * tailScale, centerY - tailWorld.y * baseScale * tailScale)

            // Glowing tracer streak tail from muzzle to bullet tip
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        weapon.muzzleColor.copy(alpha = bullet.alpha * 0.72f),
                        Color(0xFFFFF4D1).copy(alpha = bullet.alpha * 0.98f)
                    ),
                    start = tailScreen,
                    end = headScreen
                ),
                start = tailScreen,
                end = headScreen,
                strokeWidth = (5.5f * headScale).coerceIn(2.5f, 16f),
                cap = StrokeCap.Round
            )
            // Metallic glowing bullet tip core + outer flash halo
            val bulletR = (5.2f * headScale).coerceIn(2.6f, 13f)
            drawCircle(
                color = weapon.muzzleColor.copy(alpha = bullet.alpha * 0.55f),
                radius = bulletR * 2.1f,
                center = headScreen
            )
            drawCircle(
                color = Color(0xFFFFD56B).copy(alpha = bullet.alpha),
                radius = bulletR,
                center = headScreen
            )
            drawCircle(
                color = Color.White.copy(alpha = bullet.alpha),
                radius = bulletR * 0.52f,
                center = headScreen
            )
        }
    }

    // Spinning brass shell casings ejecting cleanly from exact 3D ejection port with specular glint
    for (casing in shells) {
        val sxPos = ejectScreen.x + casing.x * baseScale * 0.85f
        val syPos = ejectScreen.y + casing.y * baseScale * 0.72f
        val cosR = cos(casing.rotation)
        val sinR = sin(casing.rotation)
        val startPt = Offset(sxPos - cosR * 9.5f, syPos - sinR * 9.5f)
        val endPt = Offset(sxPos + cosR * 9.5f, syPos + sinR * 9.5f)
        // Dark outer rim for readability on bright AR camera feeds
        drawLine(
            color = Color(0xFF4B3209).copy(alpha = casing.alpha * 0.85f),
            start = startPt,
            end = endPt,
            strokeWidth = 7.4f,
            cap = StrokeCap.Round
        )
        // Polished brass casing body
        drawLine(
            color = Color(0xFFE9BA4F).copy(alpha = casing.alpha),
            start = startPt,
            end = endPt,
            strokeWidth = 5.0f,
            cap = StrokeCap.Round
        )
        // Bright specular spin glint
        drawLine(
            color = Color(0xFFFFF3C2).copy(alpha = casing.alpha * 0.9f),
            start = Offset(sxPos - cosR * 4.5f, syPos - sinR * 4.5f),
            end = Offset(sxPos + cosR * 1.5f, syPos + sinR * 1.5f),
            strokeWidth = 2.0f,
            cap = StrokeCap.Round
        )
    }
}

private fun resolveFaceColor(face: Face3D, skin: SkinId, weapon: WeaponSpec): Color {
    val f = ((abs(face.faceSeed) % 100) / 100f)
    return when (face.material) {
        PartMaterial.BORED_HOLE -> Color(0xFF030405)
        PartMaterial.METAL_DARK -> lerp(Color(0xFF171B20), Color(0xFF28303A), f * 0.35f) // Parkerized cold-blued gunmetal
        PartMaterial.SLIDE_METAL -> {
            if (skin == SkinId.DEFAULT) lerp(Color(0xFF9EAAB6), Color(0xFFCBD4DE), f * 0.45f) // Machined brushed stainless steel
            else lerp(Color(0xFF6B747E), skin.primaryColor, 0.38f)
        }
        PartMaterial.OPTIC_GLASS -> Color(0xFF0F3B52) // Deep multi-coated sapphire tactical lens
        PartMaterial.ACCENT_ENERGY -> when {
            weapon.category == WeaponCategory.SPECIAL -> weapon.muzzleColor
            skin == SkinId.ASIMOV -> Color(0xFFFF6D1F)
            skin == SkinId.GOLD -> Color(0xFFFFE57F)
            skin == SkinId.EMERALD -> Color(0xFF69F0AE)
            skin == SkinId.DEFAULT -> Color(0xFF6BFF9E) // Crisp tritium night-sight fiber dots
            else -> skin.accentColor
        }
        PartMaterial.SKIN -> lerp(Color(0xFFC78D6B), Color(0xFFB57B59), f * 0.18f)
        PartMaterial.SKIN_SHADOW -> lerp(Color(0xFF98664F), Color(0xFF875843), f * 0.22f)
        PartMaterial.SKIN_NAIL -> lerp(Color(0xFFE4B9A5), Color(0xFFD6A894), f * 0.16f)
        PartMaterial.GLOVE_FABRIC -> lerp(Color(0xFF74684F), Color(0xFF594F3B), f * 0.28f) // Olive-tan Cordura leather
        PartMaterial.GLOVE_CARBON -> lerp(Color(0xFF343735), Color(0xFF212422), (abs(face.faceSeed % 7) / 7f) * 0.35f) // Textured dark carbon armor
        PartMaterial.SLEEVE_OLIVE -> {
            // Subtle ripstop plaid weave shading mirroring olive military jacket photo
            val grid = if ((abs(face.faceSeed) % 5) == 0) 0.18f else 0.0f
            lerp(Color(0xFF585C43), Color(0xFF424631), (f * 0.30f + grid).coerceIn(0f, 1f))
        }
        PartMaterial.SLEEVE_PATCH -> lerp(Color(0xFF7A7B6D), Color(0xFF656659), (abs(face.faceSeed % 9) / 9f) * 0.45f) // Fuzzy Velcro patch
        PartMaterial.SECONDARY_TRIM -> {
            when {
                skin == SkinId.ASIMOV -> Color(0xFF1D2229)
                weapon.category == WeaponCategory.SNIPER && skin == SkinId.DEFAULT -> Color(0xFF31392D)
                weapon.category == WeaponCategory.PISTOL && skin == SkinId.DEFAULT -> Color(0xFF14181D) // Stippled matte black grip
                else -> lerp(Color(0xFF181C22), skin.secondaryColor, 0.44f)
            }
        }
        PartMaterial.PRIMARY_BODY -> {
            if (skin == SkinId.DEFAULT && weapon.category == WeaponCategory.SNIPER) {
                return lerp(Color(0xFF3D4737), Color(0xFF56624D), 0.35f + f * 0.38f) // Cerakote OD steel
            }
            if (skin == SkinId.DEFAULT && weapon.id == "mk47_viper") {
                return lerp(Color(0xFF2B3137), Color(0xFF47505A), 0.35f + f * 0.38f) // Forged blued steel AK receiver
            }
            if (skin == SkinId.DEFAULT && weapon.category == WeaponCategory.PISTOL) {
                return lerp(Color(0xFF272E36), Color(0xFF424C57), 0.38f + f * 0.30f) // Cold-blued machined pistol steel
            }
            if (skin == SkinId.DEFAULT) {
                return lerp(Color(0xFF2C343D), Color(0xFF4B5663), 0.36f + f * 0.36f) // Real mil-spec anodized gunmetal
            }
            var sumX = 0f
            var sumY = 0f
            val vc = face.verts.size
            for (i in 0 until vc) {
                sumX += face.verts[i].x
                sumY += face.verts[i].y
            }
            val vx = if (vc > 0) sumX / vc else 0f
            val vy = if (vc > 0) sumY / vc else 0f
            when (skin.patternType) {
                "camo" -> when {
                    f < 0.34f -> skin.primaryColor
                    f < 0.67f -> skin.secondaryColor
                    else -> skin.accentColor
                }
                "flame" -> lerp(skin.secondaryColor, lerp(skin.primaryColor, skin.accentColor, ((vx + 1f) * 0.5f).coerceIn(0f, 1f)), (0.35f + f * 0.65f).coerceIn(0f, 1f))
                "wave" -> lerp(skin.secondaryColor, skin.accentColor, ((sin((vx * 4f + vy * 3f).toDouble()).toFloat() + 1f) * 0.45f).coerceIn(0f, 1f))
                "metallic" -> lerp(skin.secondaryColor, skin.primaryColor, 0.6f + f * 0.4f)
                "crystal" -> lerp(skin.secondaryColor, skin.accentColor, 0.3f + ((f + abs(vy)) % 1f) * 0.6f)
                "gradient" -> {
                    val t = ((vx + 1.1f) / 2.2f).coerceIn(0f, 1f)
                    if (t < 0.5f) lerp(skin.primaryColor, skin.secondaryColor, t * 2f)
                    else lerp(skin.secondaryColor, skin.accentColor, (t - 0.5f) * 2f)
                }
                "hazard" -> if (((vx * 6f).toInt() + (face.faceSeed and 1)) % 2 == 0) skin.primaryColor else skin.secondaryColor
                "space" -> if (f > 0.86f) Color(0xFFF3ECFF) else lerp(skin.secondaryColor, skin.primaryColor, (0.3f + f * 0.7f).coerceIn(0f, 1f))
                "asimov" -> when {
                    vx > 0.4f && vy > 0.05f -> skin.accentColor
                    f < 0.28f -> skin.secondaryColor
                    else -> skin.primaryColor
                }
                else -> lerp(skin.secondaryColor, skin.primaryColor, 0.72f + f * 0.2f)
            }
        }
    }
}

private fun DrawScope.drawMuzzleFlash(center: Offset, radius: Float, alpha: Float, flashColor: Color) {
    // Soft ambient gunpowder bloom
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF8DC).copy(alpha = alpha * 0.92f),
                flashColor.copy(alpha = alpha * 0.68f),
                Color(0xFFFF6D1F).copy(alpha = alpha * 0.28f),
                Color.Transparent
            ),
            center = center,
            radius = radius * 1.65f
        ),
        radius = radius * 1.65f,
        center = center
    )
    // Sharp supersonic gas-port spikes
    for (i in 0 until 8) {
        val a = Math.toRadians((i * 45 + 14).toDouble()).toFloat()
        val len = radius * if (i % 2 == 0) 1.50f else 0.82f
        val end = Offset(center.x + cos(a) * len, center.y + sin(a) * len)
        drawLine(
            brush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = alpha), flashColor.copy(alpha = alpha * 0.55f), Color.Transparent),
                start = center,
                end = end
            ),
            start = center,
            end = end,
            strokeWidth = if (i % 2 == 0) 8.5f else 4.2f,
            cap = StrokeCap.Round
        )
    }
    // Hot white combustion core
    drawCircle(
        color = Color.White.copy(alpha = alpha * 0.98f),
        radius = radius * 0.24f,
        center = center
    )
}

private fun dot(a: Vec3, b: Vec3): Float = a.x * b.x + a.y * b.y + a.z * b.z

private fun normalize(v: Vec3): Vec3 {
    val len = sqrt(v.x * v.x + v.y * v.y + v.z * v.z).coerceAtLeast(1e-5f)
    return Vec3(v.x / len, v.y / len, v.z / len)
}
