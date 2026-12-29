package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.model.GraphicsQuality
import com.example.model.SkinId
import com.example.model.WeaponSpec
import com.example.render.Weapon3DCanvas

/**
 * Displays the weapon either as its studio-grade photorealistic PNG cutout with
 * interactive 3D tilt, ambient ground shadow, and live skin tinting, or falls back
 * to the procedural 360-degree rotatable 3D mesh canvas.
 */
@Composable
fun WeaponShowcaseView(
    weapon: WeaponSpec,
    skin: SkinId,
    yawDeg: Float,
    pitchDeg: Float,
    zoom: Float = 1.25f,
    offsetNormX: Float = 0f,
    offsetNormY: Float = 0f,
    graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    force3dMesh: Boolean = false,
    modifier: Modifier = Modifier
) {
    val drawableRes = weapon.previewDrawableRes
    if (drawableRes != null && !force3dMesh) {
        val density = LocalDensity.current.density
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            // Soft elliptical studio shadow beneath the floating weapon
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = size.width * offsetNormX
                        translationY = size.height * (offsetNormY + 0.22f)
                    }
            ) {
                val shadowW = size.width * (0.28f * zoom).coerceIn(0.24f, 0.46f)
                val shadowH = size.height * 0.08f
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x66000000), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = shadowW * 0.55f
                    ),
                    topLeft = Offset(size.width * 0.5f - shadowW * 0.5f, size.height * 0.5f - shadowH * 0.5f),
                    size = Size(shadowW, shadowH)
                )
            }

            // Crisp weapon render with interactive 3D drag-perspective & optional skin tint
            val skinTint = if (skin != SkinId.DEFAULT) {
                ColorFilter.tint(
                    color = skin.primaryColor.copy(alpha = 0.36f),
                    blendMode = BlendMode.SrcAtop
                )
            } else null

            Box(
                modifier = Modifier
                    .fillMaxSize(if (zoom > 1.28f) 0.78f else 0.74f)
                    .padding(horizontal = 24.dp, vertical = 14.dp)
                    .graphicsLayer {
                        translationX = size.width * offsetNormX * 1.15f
                        translationY = size.height * offsetNormY * 1.05f
                        rotationY = (yawDeg * 0.65f).coerceIn(-38f, 38f)
                        rotationX = (-pitchDeg * 0.55f).coerceIn(-24f, 24f)
                        cameraDistance = 14f * density
                        scaleX = (zoom / 1.25f).coerceIn(0.85f, 1.22f)
                        scaleY = (zoom / 1.25f).coerceIn(0.85f, 1.22f)
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = weapon.name,
                    contentScale = ContentScale.Fit,
                    colorFilter = skinTint,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    } else {
        Weapon3DCanvas(
            weapon = weapon,
            skin = skin,
            yawDeg = yawDeg,
            pitchDeg = pitchDeg,
            zoom = zoom,
            offsetNormX = offsetNormX,
            offsetNormY = offsetNormY,
            showPedestal = false,
            graphicsQuality = graphicsQuality,
            modifier = modifier
        )
    }
}
