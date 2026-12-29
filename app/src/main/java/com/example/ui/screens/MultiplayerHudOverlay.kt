package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.firebase.AuthUiState
import com.example.multiplayer.CloudUiState
import com.example.multiplayer.HitZone
import com.example.multiplayer.HitboxEvaluator
import com.example.render.GrenadeOverlayCanvas
import com.example.ui.theme.CoinGold
import com.example.ui.theme.StrikeGreen
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalRed
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Shared combat HUD overlay for AR & 3D Arena multiplayer matches:
 * - Shared "Align AR Space" calibration step + quick "Re-center Opponent" drift button
 * - Remote player 3D silhouettes with head/torso/limb hitboxes & live HP bars
 * - Procedural 3D grenade flights, arc preview & shockwave VFX
 * - Shooter instant hit-marker flash + floating damage numbers (-25, -40 CRIT)
 * - Target red directional damage vignette + stagger pulse + own live HP bar
 * - Elimination feed & 3-second respawn cycle banner
 */
@Composable
fun MultiplayerCombatOverlay(
    cloud: CloudUiState,
    localYawDeg: Float,
    localPitchDeg: Float,
    onThrowGrenade: () -> Unit,
    onAlignArSpace: () -> Unit = {},
    onRecenterOpponent: () -> Unit = {},
    onQuickChat: (String) -> Unit = {},
    onToggleHitDebug: () -> Unit = {},
    onUiClick: () -> Unit = {},
    onRematch: () -> Unit = {},
    onLeaveMatch: () -> Unit = {},
    showArCalibrationPrompt: Boolean = false,
    modifier: Modifier = Modifier
) {
    val myUid = (cloud.authState as? AuthUiState.SignedIn)?.user?.uid
    val remotes = cloud.players.filter { it.uid != myUid }
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        // 1. Remote player hitboxes aligned pixel-for-pixel with HitboxEvaluator raycast colliders
        if (cloud.activeRoom != null && remotes.isNotEmpty()) {
            val forgiveness = if ("laser_pointer" in cloud.equippedAttachments) 0.018f else 0.006f
            val reconOn = cloud.killstreaks.isReconActive

            remotes.forEachIndexed { idx, p ->
                if (!p.alive || p.hp <= 0) return@forEachIndexed
                val (nx, ny) = HitboxEvaluator.projectRemoteToScreen(
                    localYawDeg = localYawDeg,
                    localPitchDeg = localPitchDeg,
                    index = idx,
                    totalRemotes = remotes.size,
                    remote = p,
                    anchor = cloud.arAnchor
                )
                val colliders = HitboxEvaluator.buildCollidersForRemote(p, nx, ny, forgiveness)
                val headCollider = colliders.firstOrNull { it.hitZone == HitZone.HEAD }
                val hpFrac = (p.hp.toFloat() / p.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)

                // Render each collider zone (head, torso, limb) at its exact raycast bounds
                colliders.forEach { c ->
                    val boxWpx = (c.halfW * 2f * widthPx).roundToInt().coerceAtLeast(12)
                    val boxHpx = (c.halfH * 2f * heightPx).roundToInt().coerceAtLeast(12)
                    val leftPx = (c.centerX * widthPx).roundToInt() - boxWpx / 2
                    val topPx = (c.centerY * heightPx).roundToInt() - boxHpx / 2
                    val boxWDp = with(density) { boxWpx.toDp() }
                    val boxHDp = with(density) { boxHpx.toDp() }

                    val borderColor = when {
                        reconOn -> CoinGold
                        c.hitZone == HitZone.HEAD -> Color(0xEEFF6B6B)
                        c.hitZone == HitZone.TORSO -> Color(0xDDFF5A5A)
                        else -> Color(0xAAFF9A9A)
                    }
                    val fillColor = when {
                        reconOn -> Color(0x55FFD54F)
                        c.hitZone == HitZone.HEAD -> Color(0x42FF4444)
                        c.hitZone == HitZone.TORSO -> Color(0x30FF5A5A)
                        else -> Color(0x22FF9A9A)
                    }
                    val shape = if (c.hitZone == HitZone.HEAD) CircleShape else RoundedCornerShape(6.dp)
                    val strokeW = if (reconOn) 2.4.dp else if (c.hitZone == HitZone.LIMB) 1.2.dp else 1.8.dp

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(leftPx, topPx) }
                            .width(boxWDp)
                            .height(boxHDp)
                            .clip(shape)
                            .background(fillColor)
                            .border(strokeW, borderColor, shape)
                            .testTag("hitbox_${c.playerUid}_${c.hitZone.id}")
                            .semantics {
                                contentDescription = "playerUid=${c.playerUid},hitZone=${c.hitZone.id}"
                            }
                    )
                }

                // Name + Live HP bar anchored cleanly above the head collider
                val labelAnchorX = ((headCollider?.centerX ?: nx) * widthPx).roundToInt()
                val labelAnchorY = (((headCollider?.centerY ?: (ny - 0.085f)) - (headCollider?.halfH ?: 0.06f)) * heightPx).roundToInt()
                Column(
                    modifier = Modifier
                        .offset { IntOffset(labelAnchorX - 58, (labelAnchorY - 34).coerceAtLeast(8)) }
                        .width(116.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${p.displayName}  ${p.hp}/${p.maxHp}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .width(74.dp)
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xCC0D131A))
                            .border(1.dp, Color(0x99FFFFFF), RoundedCornerShape(4.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .width((74f * hpFrac).dp)
                                .padding(vertical = 3.dp)
                                .background(if (hpFrac > 0.35f) StrikeGreen else TacticalRed)
                        )
                    }
                }
            }

            // 1b. Off-Screen Opponent Directional Radar Arrows with distance in meters
            remotes.forEachIndexed { idx, p ->
                if (!p.alive || p.hp <= 0) return@forEachIndexed
                val radar = HitboxEvaluator.computeRadarInfo(
                    localYawDeg = localYawDeg,
                    localPitchDeg = localPitchDeg,
                    index = idx,
                    totalRemotes = remotes.size,
                    remote = p,
                    anchor = cloud.arAnchor
                )
                if (!radar.isOffScreen) return@forEachIndexed

                val edgeMarginPx = with(density) { 44.dp.toPx() }
                val cx = widthPx * 0.5f
                val cy = heightPx * 0.5f
                val maxRx = (cx - edgeMarginPx).coerceAtLeast(40f)
                val maxRy = (cy - edgeMarginPx).coerceAtLeast(40f)
                val dirX = cos(radar.bearingRad)
                val dirY = sin(radar.bearingRad)
                val scaleX = if (kotlin.math.abs(dirX) > 0.001f) maxRx / kotlin.math.abs(dirX) else Float.MAX_VALUE
                val scaleY = if (kotlin.math.abs(dirY) > 0.001f) maxRy / kotlin.math.abs(dirY) else Float.MAX_VALUE
                val t = minOf(scaleX, scaleY)
                val ax = (cx + dirX * t).roundToInt()
                val ay = (cy + dirY * t).roundToInt()
                val angleDeg = Math.toDegrees(radar.bearingRad.toDouble()).toFloat()
                val distLabel = String.format(Locale.US, "%.1fm", radar.distanceMeters)

                Column(
                    modifier = Modifier
                        .offset { IntOffset(ax - 28, ay - 26) }
                        .width(56.dp)
                        .testTag("radar_arrow_${p.uid}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xD8140C10),
                        border = BorderStroke(1.6.dp, TacticalAmber)
                    ) {
                        Canvas(modifier = Modifier.size(32.dp)) {
                            rotate(degrees = angleDeg, pivot = center) {
                                val path = Path().apply {
                                    moveTo(size.width * 0.80f, size.height * 0.50f)
                                    lineTo(size.width * 0.28f, size.height * 0.22f)
                                    lineTo(size.width * 0.42f, size.height * 0.50f)
                                    lineTo(size.width * 0.28f, size.height * 0.78f)
                                    close()
                                }
                                drawPath(path = path, color = TacticalAmber)
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xD80A1016),
                        border = BorderStroke(0.8.dp, TacticalAmber.copy(alpha = 0.7f)),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = distLabel,
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }

        // 2. Procedural 3D Grenades & Arc Preview
        if (cloud.activeGrenades.isNotEmpty() || cloud.cookingGrenade) {
            GrenadeOverlayCanvas(
                grenades = cloud.activeGrenades,
                showArcPreview = cloud.cookingGrenade,
                aimYawDeg = localYawDeg,
                aimPitchDeg = localPitchDeg,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 3. Red directional damage vignette + stagger flash + shooter hit-marker flash
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f

            if (cloud.damageFlashAlpha > 0.02f) {
                drawRect(
                    color = Color(0xFFFF2424).copy(alpha = (cloud.damageFlashAlpha * 0.34f).coerceIn(0f, 0.5f))
                )
                rotate(degrees = cloud.lastHitDirDeg, pivot = Offset(cx, cy)) {
                    drawArc(
                        color = Color(0xFFFF3B3B).copy(alpha = cloud.damageFlashAlpha.coerceIn(0f, 1f)),
                        startAngle = -118f,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = Offset(cx - 118f, cy - 118f),
                        size = Size(236f, 236f),
                        style = Stroke(width = 12f, cap = StrokeCap.Round)
                    )
                }
            }

            if (cloud.hitMarkerAlpha > 0.05f) {
                val baseHitColor = when (cloud.daily.equippedHitColor) {
                    "cyan" -> TacticalCyan
                    "gold" -> CoinGold
                    "lime" -> StrikeGreen
                    else -> if (cloud.headshotMarker) CoinGold else Color.White
                }
                val color = (if (cloud.headshotMarker) CoinGold else baseHitColor)
                    .copy(alpha = cloud.hitMarkerAlpha)
                val gap = 7f
                val len = 20f
                drawLine(color, Offset(cx - len, cy - len), Offset(cx - gap, cy - gap), strokeWidth = 3.8f)
                drawLine(color, Offset(cx + len, cy - len), Offset(cx + gap, cy - gap), strokeWidth = 3.8f)
                drawLine(color, Offset(cx - len, cy + len), Offset(cx - gap, cy + gap), strokeWidth = 3.8f)
                drawLine(color, Offset(cx + len, cy + len), Offset(cx + gap, cy + gap), strokeWidth = 3.8f)
            }
        }

        // 4. Floating damage numbers (-25, -40 CRIT)
        cloud.floatingDamage.forEach { num ->
            val alpha = (1f - num.age).coerceIn(0f, 1f)
            val px = (num.normX * widthPx).roundToInt()
            val py = (num.normY * heightPx).roundToInt()
            Text(
                text = num.text,
                color = (if (num.headshot) CoinGold else Color(0xFFFFE5B8)).copy(alpha = alpha),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = if (num.headshot) 22.sp else 17.sp
                ),
                modifier = Modifier.offset { IntOffset(px - 28, py - 12) }
            )
        }

        // 5. Elimination & Combat Feed (top-center)
        if (cloud.activeRoom != null && cloud.combatFeed.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                cloud.combatFeed.take(3).forEach { ev ->
                    val label = when (ev.eventType) {
                        "elim" -> "${ev.actorName} ELIM ${ev.targetName} (${ev.hitZone.uppercase()})"
                        "hit" -> "${ev.actorName} → ${ev.targetName} -${ev.damage}"
                        "grenade" -> "${ev.actorName} threw FRAG!"
                        "emote" -> "${ev.actorName}: ${ev.hitZone}"
                        else -> "${ev.actorName} fired"
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xB80A1219),
                        border = BorderStroke(
                            1.dp,
                            if (ev.eventType == "elim") CoinGold else TacticalCyan.copy(alpha = 0.5f)
                        )
                    ) {
                        Text(
                            text = label,
                            color = if (ev.eventType == "elim") CoinGold else Color.White,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // 5b. Killstreak Perk Banner & Kid-Safe Quick-Chat Emotes
        cloud.killstreaks.lastUnlockedBanner?.let { banner ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xEA122618),
                border = BorderStroke(2.dp, CoinGold),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 74.dp)
            ) {
                Text(
                    text = banner,
                    color = CoinGold,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }

        if (cloud.activeRoom != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 62.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                com.example.progression.QuickChatEmote.entries.forEach { emote ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xC00B1620),
                        border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .clickable { onQuickChat(emote.text) }
                            .testTag("quick_chat_${emote.id}")
                    ) {
                        Text(
                            text = emote.text,
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // 6. Own Live HP Bar + Quick "Re-center Opponent" button during active multiplayer
        if (cloud.activeRoom != null) {
            val myHpFrac = (cloud.localHp.toFloat() / cloud.localMaxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xCC0C141B),
                    border = BorderStroke(1.2.dp, if (myHpFrac > 0.35f) StrikeGreen else TacticalRed)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "HP ${cloud.localHp}/${cloud.localMaxHp}",
                            color = if (myHpFrac > 0.35f) StrikeGreen else TacticalRed,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF1F2A34))
                        ) {
                            Box(
                                modifier = Modifier
                                    .width((92f * myHpFrac).dp)
                                    .padding(vertical = 4.dp)
                                    .background(if (myHpFrac > 0.35f) StrikeGreen else TacticalRed)
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            onUiClick()
                            onRecenterOpponent()
                        }
                        .testTag("hud_recenter_opponent_btn"),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xCC0C1A24),
                    border = BorderStroke(1.2.dp, TacticalCyan)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = "Re-center Opponent",
                            tint = TacticalCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "RE-CENTER",
                            color = TacticalCyan,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                // Toggleable Hit Debug Overlay pill
                val dbgOn = cloud.hitDebug.enabled
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            onUiClick()
                            onToggleHitDebug()
                        }
                        .testTag("hit_debug_toggle_btn"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (dbgOn) Color(0xE6221B0A) else Color(0xCC0C141B),
                    border = BorderStroke(1.2.dp, if (dbgOn) CoinGold else Color(0xAAFFFFFF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BugReport,
                            contentDescription = "Toggle Hit Debug Overlay",
                            tint = if (dbgOn) CoinGold else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "DBG",
                            color = if (dbgOn) CoinGold else Color.White,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        // 6b. Toggleable Hit Debug Overlay Card
        if (cloud.hitDebug.enabled) {
            val dbg = cloud.hitDebug
            val writeColor = when (dbg.lastWriteStatus) {
                "OK" -> StrikeGreen
                "ERR" -> TacticalRed
                "PENDING" -> TacticalAmber
                else -> Color(0xFFB0BEC5)
            }
            val hpTransition = "${dbg.targetHpBefore ?: "-"} -> ${dbg.targetHpAfter ?: "-"}"
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 62.dp, end = 12.dp)
                    .widthIn(min = 210.dp, max = 268.dp)
                    .testTag("hit_debug_overlay"),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xE6081018),
                border = BorderStroke(1.4.dp, writeColor.copy(alpha = 0.9f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "HIT DEBUG (${cloud.transportLabel})",
                        color = CoinGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Last Raycast Target: ${dbg.lastRaycastTarget}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2
                    )
                    Text(
                        text = "Hit Sync Write: ${dbg.lastWriteStatus}" +
                            if (dbg.lastWriteDetail.isNotBlank()) " (${dbg.lastWriteDetail})" else "",
                        color = writeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2
                    )
                    Text(
                        text = "Target HP Before -> After: $hpTransition",
                        color = Color(0xFFE0F7FA),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "AR Anchor Aligned: ${if (cloud.arAnchor.aligned) "YES" else "NO"}",
                        color = if (cloud.arAnchor.aligned) StrikeGreen else TacticalAmber,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Shots / Hits: ${dbg.shotsEvaluated} / ${dbg.hitsConfirmed} | Opp: ${remotes.size}",
                        color = Color(0xFFB0BEC5),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // 7. Grenade Throw Action Badge
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 74.dp)
                .size(54.dp)
                .clickable(onClick = onThrowGrenade)
                .testTag("hud_grenade_btn"),
            shape = CircleShape,
            color = Color(0xD820321B),
            border = BorderStroke(2.dp, if (cloud.grenadeAmmo > 0) StrikeGreen else Color(0x66FFFFFF))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "FRAG",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = if (cloud.grenadeAmmo > 0) StrikeGreen else Color.Gray
                    )
                    Text(
                        text = "×${cloud.grenadeAmmo}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }

        // 8. Shared Anchor Alignment prompt when entering AR Combat before aligning
        if (showArCalibrationPrompt && cloud.activeRoom != null && !cloud.arAnchor.aligned) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99060D14)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = TacticalObsidian,
                    border = BorderStroke(2.dp, TacticalCyan)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CenterFocusStrong,
                            contentDescription = "Align AR Space",
                            tint = TacticalCyan,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "ALIGN AR SPACE",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                            color = TacticalCyan
                        )
                        Text(
                            text = "Point your phone forward toward your opponent and tap Align to lock a shared origin & forward axis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(320.dp)
                        )
                        Button(
                            onClick = onAlignArSpace,
                            colors = ButtonDefaults.buttonColors(containerColor = StrikeGreen),
                            modifier = Modifier.testTag("ar_align_space_btn")
                        ) {
                            Text("ALIGN NOW", color = TacticalObsidian, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 9. Respawn Overlay (3-second cycle when HP <= 0, suppressed during Final Kill / MVP)
        if (cloud.activeRoom != null && !cloud.localAlive && cloud.finalKillSlowMoSec <= 0f && !cloud.showMvpSummary) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xA60D0404)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = TacticalObsidian,
                    border = BorderStroke(2.dp, TacticalRed)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("ELIMINATED", color = TacticalRed, fontWeight = FontWeight.Black, fontSize = 22.sp)
                        Text(
                            text = "Respawning in ${cloud.respawnSecondsLeft.coerceAtLeast(1)}s...",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        // 10. Final Kill 1.5s Slow-Motion Highlight Banner
        if (cloud.finalKillSlowMoSec > 0f && cloud.finalKillBanner != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x700A0802))
                    .testTag("final_kill_banner"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xEB140F05),
                    border = BorderStroke(2.5.dp, CoinGold)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "FINAL KILL",
                            color = CoinGold,
                            fontWeight = FontWeight.Black,
                            fontSize = 28.sp,
                            letterSpacing = 3.sp
                        )
                        Text(
                            text = "SLOW MOTION",
                            color = TacticalCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = cloud.finalKillBanner,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        // 11. Match MVP & Rematch Summary Screen
        if (cloud.showMvpSummary) {
            MatchMvpSummaryDialog(
                accuracyPct = cloud.killstreaks.accuracyPct,
                headshots = cloud.killstreaks.totalHeadshots,
                longestStreak = cloud.killstreaks.longestStreak,
                eliminations = cloud.killstreaks.totalElims,
                coinsEarned = cloud.matchCoinsEarned,
                winnerTitle = cloud.matchWinnerName,
                onRematch = {
                    onUiClick()
                    onRematch()
                },
                onClose = {
                    onUiClick()
                    onLeaveMatch()
                }
            )
        }
    }
}
