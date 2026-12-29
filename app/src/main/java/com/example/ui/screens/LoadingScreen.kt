package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.RefScopeMenuBackground
import com.example.ui.theme.OlivePlayGreen

/**
 * Exact match for Screenshot_20261225_091323 / 091559:
 * Blurred copper sniper-scope macro photo, centered cream-white "Loading" text,
 * thin sharp-bordered rectangular green progress bar.
 */
@Composable
fun LoadingScreen(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "loadProgress"
    )

    Box(modifier = modifier.fillMaxSize()) {
        RefScopeMenuBackground(zoom = 1.0f + animatedProgress * 0.04f)

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_game_logo),
                contentDescription = "Game Logo",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier
                    .padding(bottom = 14.dp)
                    .height(104.dp)
                    .width(104.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    .border(2.5.dp, Color.White, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    .background(Color(0xFF114882), androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
            )
            Text(
                text = "Loading",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    shadow = Shadow(
                        color = Color(0xFF1A0E12),
                        offset = Offset(0f, 3f),
                        blurRadius = 6f
                    )
                ),
                color = Color(0xFFFFE6D6)
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Sharp rectangular white-bordered progress bar with dark charcoal track & olive-green fill
            Box(
                modifier = Modifier
                    .width(240.dp)
                    .height(16.dp)
                    .background(Color(0xE03A2E38))
                    .border(2.dp, Color.White)
                    .padding(1.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress.coerceAtLeast(0.05f))
                        .fillMaxHeight()
                        .background(OlivePlayGreen)
                )
            }
        }
    }
}
