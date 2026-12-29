package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import android.util.Log
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.ads.UnityAdsManager
import com.example.ads.findActivity
import com.example.model.EnvironmentMap
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize
import com.example.ui.theme.CoinGold
import com.example.ui.theme.HudCircleActiveBg
import com.example.ui.theme.HudCircleBg
import com.example.ui.theme.OlivePlayGreen
import com.example.ui.theme.OlivePlayGreenDark
import com.example.ui.theme.OlivePlayGreenLight
import com.example.ui.theme.OlivePlayText
import com.example.ui.theme.RefCoinDark
import com.example.ui.theme.RefCoinGold
import com.example.ui.theme.StrikeGreen
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Full-bleed blurred warm copper sniper-scope cinematic background matching
 * the Loading and Main Menu reference screenshots.
 */
@Composable
fun RefScopeMenuBackground(
    zoom: Float = 1.0f,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize().background(Color(0xFF1F1215))) {
        val previewPainter = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_env_range_1798170915666)
        } else null
        AsyncImage(
            model = R.drawable.img_env_range_1798170915666,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .scale(1.12f * zoom)
                .blur(12.dp)
        )
        // Warm plum-copper cinematic tint + bokeh depth overlay + macro optical scope silhouette
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xCC2B141A),
                        Color(0x994A2218),
                        Color(0xB8211E32),
                        Color(0xE01A1014)
                    )
                )
            )
            // Soft warm skin/amber bokeh blobs on left
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x66D68E68), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.72f),
                    radius = size.height * 0.48f
                ),
                radius = size.height * 0.48f,
                center = Offset(size.width * 0.12f, size.height * 0.72f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x558A5268), Color.Transparent),
                    center = Offset(size.width * 0.62f, size.height * 0.28f),
                    radius = size.height * 0.55f
                ),
                radius = size.height * 0.55f,
                center = Offset(size.width * 0.62f, size.height * 0.28f)
            )
            // Cinematic blurred macro optical scope cylinder facing forward-right
            val lensX = size.width * 0.37f
            val lensY = size.height * 0.52f
            val lensR = size.height * 0.20f
            // Barrel tube angling from upper-left to lens
            val tubePath = Path().apply {
                moveTo(size.width * 0.16f, size.height * 0.30f)
                lineTo(lensX + lensR * 0.45f, lensY - lensR * 0.85f)
                lineTo(lensX - lensR * 0.55f, lensY + lensR * 0.90f)
                lineTo(size.width * 0.08f, size.height * 0.62f)
                close()
            }
            drawPath(
                tubePath,
                brush = Brush.linearGradient(
                    listOf(Color(0xAA4D3434), Color(0xCC1E171B), Color(0x99382C2E))
                )
            )
            // Outer metallic objective lens rim
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF0A080A), Color(0xFF23181C), Color(0xFF6B4840)),
                    center = Offset(lensX, lensY),
                    radius = lensR
                ),
                radius = lensR,
                center = Offset(lensX, lensY)
            )
            drawCircle(
                color = Color(0x66C7927A),
                radius = lensR * 0.96f,
                center = Offset(lensX, lensY),
                style = Stroke(width = 6f)
            )
            // Lower rifle mount silhouette
            drawRoundRect(
                brush = Brush.linearGradient(listOf(Color(0xCC1A1315), Color(0xAA593D38))),
                topLeft = Offset(size.width * 0.20f, size.height * 0.68f),
                size = Size(size.width * 0.18f, size.height * 0.45f),
                cornerRadius = CornerRadius(24f, 24f)
            )
        }
    }
}

/**
 * Blurred warm reddish-brown indoor shooting range background with glowing lane
 * target silhouettes matching the Home, Weapon Shop, and Skins reference screenshots.
 */
@Composable
fun RefIndoorRangeBackground(
    showFloorStrip: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize().background(Color(0xFF281218))) {
        val previewPainter = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_env_warehouse_1798170916143)
        } else null
        AsyncImage(
            model = R.drawable.img_env_warehouse_1798170916143,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .scale(1.06f)
                .blur(10.dp)
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Warm burgundy/amber indoor shooting range wash
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xA8541B20),
                        Color(0xAA3A151B),
                        Color(0xCC1E1418),
                        Color(0xD857464A)
                    )
                )
            )
            // Soft ceiling overhead range lights
            for (i in 0..3) {
                val lx = size.width * (0.20f + i * 0.20f)
                drawOval(
                    brush = Brush.radialGradient(
                        listOf(Color(0x88FFE6CF), Color.Transparent),
                        center = Offset(lx, size.height * 0.09f),
                        radius = size.width * 0.12f
                    ),
                    topLeft = Offset(lx - size.width * 0.08f, size.height * 0.03f),
                    size = Size(size.width * 0.16f, size.height * 0.12f)
                )
            }
            // Soft glowing blurred firing lane targets along the back wall
            val laneY = size.height * 0.44f
            for (i in 0..4) {
                val tx = size.width * (0.45f + i * 0.09f)
                drawRect(
                    brush = Brush.radialGradient(
                        listOf(Color(0x66FFFFFF), Color(0x22FFFFFF), Color.Transparent),
                        center = Offset(tx, laneY),
                        radius = size.height * 0.12f
                    ),
                    topLeft = Offset(tx - size.height * 0.055f, laneY - size.height * 0.09f),
                    size = Size(size.height * 0.11f, size.height * 0.18f)
                )
                drawCircle(
                    color = Color(0x4480242A),
                    radius = size.height * 0.022f,
                    center = Offset(tx, laneY - size.height * 0.01f)
                )
            }
            // Dark backstop wall band
            drawRect(
                color = Color(0x88130A0C),
                topLeft = Offset(0f, size.height * 0.56f),
                size = Size(size.width, size.height * 0.10f)
            )
            // Optional darker lower floor strip matching Home Screen
            if (showFloorStrip) {
                drawRect(
                    color = Color(0xB8211C21),
                    topLeft = Offset(0f, size.height * 0.64f),
                    size = Size(size.width, size.height * 0.36f)
                )
            }
        }
    }
}

/**
 * Full-bleed environment background for Gameplay (supports indoor range + generated maps).
 */
@Composable
fun EnvironmentBackground(
    env: EnvironmentMap,
    blurRadius: Dp = 2.dp,
    parallaxX: Float = 0f,
    parallaxY: Float = 0f,
    zoom: Float = 1.0f,
    modifier: Modifier = Modifier
) {
    val safeZoom = zoom.coerceIn(1f, 5.2f)
    Box(modifier = modifier.fillMaxSize().clipToBounds().background(Color(0xFF1A222B))) {
        if (env.drawableRes != null) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(env.drawableRes)
            } else null

            AsyncImage(
                model = env.drawableRes,
                contentDescription = env.title,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1.08f * safeZoom
                        scaleX = s
                        scaleY = s
                        translationX = parallaxX * size.width * 0.22f
                        translationY = parallaxY * size.height * 0.22f
                    }
                    .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
            )
            // Properly centered subtle vignette (previous pixel-space offset (0.5, 0.45) darkened the whole viewport!)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val vignetteRadius = size.maxDimension * 0.85f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0x140A1016), Color(0x52070B10)),
                        center = center,
                        radius = vignetteRadius
                    )
                )
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF07101A), Color(0xFF0E2133), Color(0xFF070C12))
                    )
                )
                val horizonY = size.height * (0.56f + parallaxY * 0.1f)
                val vanishingX = size.width * (0.5f + parallaxX * 0.15f)
                for (i in 1..10) {
                    val t = (i / 10f) * (i / 10f)
                    val y = horizonY + (size.height - horizonY) * t
                    drawLine(Color(0x442FD4F4), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                }
                for (i in -8..8) {
                    drawLine(
                        Color(0x332FD4F4),
                        Offset(vanishingX, horizonY),
                        Offset(vanishingX + i * size.width * 0.14f, size.height),
                        strokeWidth = 1.4f
                    )
                }
            }
        }
    }
}

/**
 * Exact reference top-left coin bar:
 * Circular gold coin emblem overlapping a dark rectangular counter box + olive-green '+' square.
 */
@Composable
fun CoinBalancePill(
    coins: Int,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onAddClick)
            .testTag("coin_balance_pill"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Gold circular coin badge
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFFFFD84D), RefCoinGold, RefCoinDark)))
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(2.5.dp, Color(0xFF422800), CircleShape)
            )
        }
        // Dark rectangular coin number box overlapping slightly
        Row(
            modifier = Modifier
                .offset(x = (-6).dp)
                .height(30.dp)
                .background(Color(0xCC2C2324))
                .border(1.5.dp, Color.White)
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "$coins",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1
            )
            // Square olive-green '+' button with white border
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(OlivePlayGreen)
                    .border(1.dp, Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add Coins",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Exact reference circular white-bordered '<' Back button.
 */
@Composable
fun RefBackCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "back_btn"
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0x77161215))
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.ChevronLeft,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/**
 * Sharp-cornered rectangular olive-green PLAY button with crisp white border
 * matching Main Menu and Home Screen screenshots.
 */
@Composable
fun GlossyGreenButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    height: Dp = 54.dp,
    testTag: String = "green_cta_button"
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "btnScale"
    )
    Box(
        modifier = modifier
            .scale(scale)
            .height(height)
            .background(
                Brush.verticalGradient(
                    listOf(OlivePlayGreenLight, OlivePlayGreen, OlivePlayGreenDark)
                )
            )
            .border(2.dp, Color.White)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 22.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = OlivePlayText, modifier = Modifier.size(22.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                ),
                color = OlivePlayText,
                maxLines = 1
            )
        }
    }
}

/**
 * White-bordered circular HUD control button enforcing >= 48.dp touch target.
 */
@Composable
fun TacticalCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    isActive: Boolean = false,
    accentColor: Color = OlivePlayGreenLight,
    fillBg: Color? = null,
    size: Dp = 52.dp,
    testTag: String = "hud_circle_btn"
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 550f),
        label = "hudScale"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(
            modifier = Modifier
                .scale(scale)
                .size(size.coerceAtLeast(48.dp))
                .clip(CircleShape)
                .background(fillBg ?: if (isActive) HudCircleActiveBg else HudCircleBg)
                .border(
                    width = 2.dp,
                    color = if (isActive) accentColor else Color.White,
                    shape = CircleShape
                )
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isActive && fillBg == null) accentColor else Color.White,
                modifier = Modifier.size((size.value * 0.50f).dp)
            )
        }
        if (label != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

/**
 * Sharp rectangular bordered button matching PRIVACY, MORE GAMES, AR MODE style.
 */
@Composable
fun TacticalPillButton(
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    borderColor: Color = Color.White,
    bgColor: Color = Color(0xAA2F2530),
    accentColor: Color = TextPrimary,
    testTag: String = "rect_btn"
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(0.dp),
        color = bgColor,
        border = BorderStroke(1.8.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, letterSpacing = 1.sp),
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Dedicated separate white-styled bottom Unity Ads LIVE banner strip.
 * Used ONLY on Main Menu, Home, Weapon Shop, and Game Over screens — never during active gameplay.
 * Uses a wide 728x90 Leaderboard banner on spacious landscape screens and 320x50 Banner on compact screens.
 */
@Composable
fun AdBannerStrip(
    visible: Boolean,
    onRemoveAdsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return

    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val activity = remember(context) { context.findActivity() }
    val adsInitialized by UnityAdsManager.isInitialized.collectAsStateWithLifecycle()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ad_banner_strip")
    ) {
        var forceStandardBanner by remember {
            mutableStateOf(UnityAdsManager.shouldPreferStandardBanner())
        }
        val useLeaderboard = (maxWidth - 104.dp) >= 728.dp && !forceStandardBanner
        val bannerWidthDp = if (useLeaderboard) 728 else 320
        val bannerHeightDp = if (useLeaderboard) 90 else 50
        val stripHeight = if (useLeaderboard) 90.dp else 54.dp

        var bannerLoaded by remember(bannerWidthDp, bannerHeightDp) { mutableStateOf(false) }

        val bannerView = remember(activity, isPreview, adsInitialized, bannerWidthDp, bannerHeightDp) {
            if (isPreview || activity == null || !adsInitialized || activity.isFinishing || activity.isDestroyed) {
                null
            } else {
                runCatching {
                    BannerView(
                        activity,
                        UnityAdsManager.BANNER_PLACEMENT_ID,
                        UnityBannerSize(bannerWidthDp, bannerHeightDp)
                    ).apply {
                        layoutParams = android.view.ViewGroup.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        listener = object : BannerView.IListener {
                            override fun onBannerLoaded(bannerAdView: BannerView?) {
                                UnityAdsManager.onBannerLoadSucceeded()
                                activity.runOnUiThread { bannerLoaded = true }
                            }

                            override fun onBannerShown(bannerAdView: BannerView?) = Unit

                            override fun onBannerClick(bannerAdView: BannerView?) = Unit

                            override fun onBannerFailedToLoad(
                                bannerAdView: BannerView?,
                                errorInfo: BannerErrorInfo?
                            ) {
                                val isNoFill = errorInfo?.errorMessage?.contains("NO_FILL", ignoreCase = true) == true ||
                                    errorInfo?.errorMessage?.contains("No fill", ignoreCase = true) == true ||
                                    errorInfo?.errorCode?.name?.contains("NO_FILL", ignoreCase = true) == true
                                Log.d(
                                    "UnityAdsBanner",
                                    "Banner (${bannerWidthDp}x$bannerHeightDp) unavailable: ${errorInfo?.errorCode} ${errorInfo?.errorMessage}"
                                )
                                UnityAdsManager.onBannerLoadFailed(
                                    wasLeaderboard = useLeaderboard && !forceStandardBanner,
                                    isNoFill = isNoFill
                                )
                                activity.runOnUiThread {
                                    bannerLoaded = false
                                    if (useLeaderboard && !forceStandardBanner && !isNoFill) {
                                        // Switch size only on non-NO_FILL errors so we don't double-fire NO_FILL requests
                                        forceStandardBanner = true
                                    }
                                }
                            }

                            override fun onBannerLeftApplication(bannerAdView: BannerView?) = Unit
                        }
                    }
                }.getOrNull()
            }
        }

        DisposableEffect(bannerView, adsInitialized) {
            if (bannerView != null && adsInitialized && UnityAdsManager.canRequestBanner()) {
                runCatching { bannerView.load() }
            }
            onDispose { }
        }

        androidx.compose.runtime.LaunchedEffect(bannerView, adsInitialized, bannerLoaded) {
            if (bannerView != null && adsInitialized && !bannerLoaded) {
                val waitMs = UnityAdsManager.remainingBannerCooldownMs().coerceAtLeast(60_000L)
                kotlinx.coroutines.delay(waitMs)
                if (!bannerLoaded && UnityAdsManager.canRequestBanner()) {
                    runCatching { bannerView.load() }
                }
            }
        }

        DisposableEffect(bannerView) {
            onDispose {
                runCatching { bannerView?.destroy() }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(stripHeight),
            color = Color(0xFFF6F6F6),
            border = BorderStroke(1.dp, Color(0x22000000))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(stripHeight),
                    contentAlignment = Alignment.Center
                ) {
                    if (!bannerLoaded) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(RefCoinGold),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "AD",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFF1A1A1A)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (UnityAdsManager.TEST_MODE) "Unity Ads • Test Mode" else "Unity Ads • Live",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = Color(0xFF2B2B2E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (bannerView != null) {
                        androidx.compose.runtime.key(bannerView) {
                            AndroidView(
                                factory = { bannerView },
                                modifier = Modifier
                                    .width(bannerWidthDp.dp)
                                    .height(bannerHeightDp.dp)
                                    .alpha(if (bannerLoaded) 1f else 0f)
                                    .align(Alignment.Center)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color(0xFF1B1B1E))
                        .clickable(onClick = onRemoveAdsClick)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "NO ADS",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Full-screen circular optical sniper scope overlay with guaranteed clear transparent glass lens,
 * specular glass reflections, mil-dot reticle, rangefinder readout, and adjustable 2x/4x/6x/8x/10x zoom.
 *
 * Uses a thick circular outer Stroke (inner edge == lensRadius) instead of PathFillType.EvenOdd so
 * hardware/software Skia renderers and emulators can NEVER fill the center lens with black.
 */
@Composable
fun OpticalScopeOverlay(
    zoomLevel: Float,
    selectedZoom: Float = zoomLevel,
    weaponName: String,
    isSpecialActive: Boolean,
    currentFov: Float = 20f,
    onSelectZoom: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val zoomPresets = remember { listOf(2f to "2x", 4f to "4x", 6f to "6x", 8f to "8x", 10f to "SNP") }
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val radius = (size.height * 0.44f).coerceAtMost(size.width * 0.35f)

            // 1. Hollow outer matte scope body using circular Stroke (center lens is 100% untouched!)
            val outerStrokeWidth = size.maxDimension * 1.45f
            drawCircle(
                color = Color(0xDE080D14),
                radius = radius + outerStrokeWidth * 0.5f,
                center = Offset(cx, cy),
                style = Stroke(width = outerStrokeWidth)
            )

            // 2. Subtle optical glass edge coating + crystal-clear bright center (zero blackout!)
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        0.68f to Color(0x063CC8F5),
                        0.90f to Color(0x1E3CC8F5),
                        1.0f to Color(0x48071018)
                    ),
                    center = Offset(cx, cy),
                    radius = radius
                ),
                radius = radius,
                center = Offset(cx, cy)
            )

            // 3. Realistic curved diagonal glass lens reflection highlights
            drawArc(
                color = Color(0x28FFFFFF),
                startAngle = 202f,
                sweepAngle = 54f,
                useCenter = false,
                topLeft = Offset(cx - radius * 0.88f, cy - radius * 0.88f),
                size = Size(radius * 1.76f, radius * 1.76f),
                style = Stroke(width = radius * 0.08f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
            drawArc(
                color = Color(0x18FFFFFF),
                startAngle = 24f,
                sweepAngle = 36f,
                useCenter = false,
                topLeft = Offset(cx - radius * 0.84f, cy - radius * 0.84f),
                size = Size(radius * 1.68f, radius * 1.68f),
                style = Stroke(width = radius * 0.045f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )

            // 4. Machined anodized aluminum scope bezel & metallic inner ring
            drawCircle(
                color = if (isSpecialActive) CoinGold else Color(0xFF212A33),
                radius = radius + 7f,
                center = Offset(cx, cy),
                style = Stroke(width = 14f)
            )
            drawCircle(
                color = Color(0x44000000),
                radius = radius + 15f,
                center = Offset(cx, cy),
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = if (isSpecialActive) Color(0xCCFFE082) else Color(0x88D6F0FF),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = 2.2f)
            )

            // 5. Fine etched mil-dot sniper crosshair + holdover stadia posts
            val hairColor = if (isSpecialActive) CoinGold else Color(0xDD111820)
            val glowColor = if (isSpecialActive) Color(0x55FFD54F) else Color(0x55FFFFFF)
            val centerDotColor = if (isSpecialActive) CoinGold else Color(0xFFFF3B30)

            // Subtle bright halo beneath fine hairs so reticle stays legible on dark & bright targets
            drawLine(glowColor, Offset(cx - radius, cy), Offset(cx + radius, cy), strokeWidth = 3.2f)
            drawLine(glowColor, Offset(cx, cy - radius), Offset(cx, cy + radius), strokeWidth = 3.2f)
            drawLine(hairColor, Offset(cx - radius, cy), Offset(cx + radius, cy), strokeWidth = 1.6f)
            drawLine(hairColor, Offset(cx, cy - radius), Offset(cx, cy + radius), strokeWidth = 1.6f)

            // Thick outer duplex posts
            drawLine(Color(0xEE0B0E12), Offset(cx - radius, cy), Offset(cx - radius * 0.46f, cy), strokeWidth = 5.5f)
            drawLine(Color(0xEE0B0E12), Offset(cx + radius * 0.46f, cy), Offset(cx + radius, cy), strokeWidth = 5.5f)
            drawLine(Color(0xEE0B0E12), Offset(cx, cy + radius * 0.46f), Offset(cx, cy + radius), strokeWidth = 5.5f)

            // Mil-dot range ticks scaled crisply
            val step = radius * 0.13f
            for (i in 1..3) {
                val halfTick = if (i == 2) 10f else 6f
                drawLine(Color(0xF0FFFFFF), Offset(cx - halfTick, cy + i * step), Offset(cx + halfTick, cy + i * step), strokeWidth = 1.8f)
                drawLine(Color(0xF0FFFFFF), Offset(cx - halfTick, cy - i * step), Offset(cx + halfTick, cy - i * step), strokeWidth = 1.8f)
                drawLine(Color(0xF0FFFFFF), Offset(cx - i * step, cy - halfTick), Offset(cx - i * step, cy + halfTick), strokeWidth = 1.8f)
                drawLine(Color(0xF0FFFFFF), Offset(cx + i * step, cy - halfTick), Offset(cx + i * step, cy + halfTick), strokeWidth = 1.8f)
            }
            // Illuminated precision center dot
            drawCircle(color = centerDotColor.copy(alpha = 0.35f), radius = 8f, center = Offset(cx, cy))
            drawCircle(color = centerDotColor, radius = 3.8f, center = Offset(cx, cy))
        }

        // Top rangefinder & optic telemetry badge
        val estRange = (90 + (selectedZoom * 28f)).toInt()
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xCC0A1118))
                .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(weaponName.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text("${"%.1f".format(zoomLevel)}x", style = MaterialTheme.typography.labelSmall, color = StrikeGreen)
            Text("FOV ${currentFov.toInt()}°", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            Text("${estRange}m", style = MaterialTheme.typography.labelSmall, color = CoinGold)
        }

        // Bottom-left adjustable zoom selector pills (2x / 4x / 6x / 8x / SNIPER 10x) — min 48.dp touch target!
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            zoomPresets.forEach { (zoomVal, label) ->
                val isSelected = kotlin.math.abs(selectedZoom - zoomVal) < 0.6f
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .clickable { onSelectZoom(zoomVal) }
                        .testTag("scope_zoom_${label.lowercase()}_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) StrikeGreen.copy(alpha = 0.90f) else Color(0xB80A1118))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color.White else Color(0x66FFFFFF),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = if (isSelected) TacticalObsidian else Color.White
                        )
                    }
                }
            }
        }
    }
}
