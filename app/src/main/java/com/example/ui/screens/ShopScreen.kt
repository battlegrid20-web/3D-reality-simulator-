package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FrontHand
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GameCatalog
import com.example.model.SkinId
import com.example.model.WeaponCategory
import com.example.model.WeaponSpec
import com.example.ui.components.AdBannerStrip
import com.example.ui.components.CoinBalancePill
import com.example.ui.components.RefBackCircleButton
import com.example.ui.components.RefIndoorRangeBackground
import com.example.ui.components.WeaponShowcaseView
import com.example.ui.theme.OlivePlayGreen
import com.example.ui.theme.RefBlueSelected
import com.example.ui.theme.RefCoinGold
import com.example.ui.theme.RefTabActive
import com.example.ui.theme.RefTabDark
import com.example.viewmodel.GameUiState

/**
 * Exact match for Screenshot_20261225_091716 (WEAPON tab with 2x4 category grid)
 * and Screenshot_20261225_091721 (SKINS tab with 2x5 textured swatch stack).
 */
@Composable
fun ShopScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onOpenCoinStore: () -> Unit,
    onSelectCategory: (WeaponCategory) -> Unit,
    onSetTab: (Int) -> Unit,
    onCycleWeapon: (Int) -> Unit,
    onSelectSkin: (SkinId) -> Unit,
    onEquipOrBuyWeapon: (WeaponSpec) -> Unit,
    onEquipOrBuySkin: (SkinId) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedWeapon = GameCatalog.weaponById(state.shopSelectedWeaponId)
    val previewSkin = if (state.shopTabIndex == 1) state.shopSelectedSkinId else state.equippedSkin
    val weaponUnlocked = state.unlockedWeapons.contains(selectedWeapon.id)
    val weaponEquipped = state.progress.equippedWeaponId == selectedWeapon.id
    val skinUnlocked = state.unlockedSkins.contains(state.shopSelectedSkinId.id)
    val skinEquipped = state.progress.equippedSkinId == state.shopSelectedSkinId.id

    var yawDeg by remember { mutableFloatStateOf(-12f) }
    var pitchDeg by remember { mutableFloatStateOf(5f) }
    var force3dMesh by remember { mutableStateOf(true) }

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
        ) {
            RefIndoorRangeBackground(showFloorStrip = false)

            // Center / Right rotatable 3D weapon preview
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            yawDeg += dragAmount.x * 0.6f
                            pitchDeg = (pitchDeg + dragAmount.y * 0.3f).coerceIn(-36f, 36f)
                        }
                    }
            ) {
                WeaponShowcaseView(
                    weapon = selectedWeapon,
                    skin = previewSkin,
                    yawDeg = yawDeg,
                    pitchDeg = pitchDeg,
                    zoom = 1.32f,
                    offsetNormX = if (state.shopTabIndex == 1) 0.16f else 0.11f,
                    offsetNormY = 0.04f,
                    graphicsQuality = state.graphicsQuality,
                    force3dMesh = force3dMesh,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                // TOP-LEFT: '<' back circle + gold 396+ coin bar
                Row(
                    modifier = Modifier.align(Alignment.TopStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RefBackCircleButton(onClick = onBack, testTag = "shop_back_btn")
                    CoinBalancePill(coins = state.progress.coins, onAddClick = onOpenCoinStore)
                }

                // TOP-CENTER: WEAPON | SKINS sharp rectangular tabs with crisp white borders
                Row(
                    modifier = Modifier.align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RefShopTab(
                        text = "WEAPON",
                        selected = state.shopTabIndex == 0,
                        onClick = { onSetTab(0) },
                        tag = "shop_tab_weapons"
                    )
                    RefShopTab(
                        text = "SKINS",
                        selected = state.shopTabIndex == 1,
                        onClick = { onSetTab(1) },
                        tag = "shop_tab_skins"
                    )
                }

                // Optional top-right PHOTO / 3D switch when weapon has a photorealistic render
                if (selectedWeapon.previewDrawableRes != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 6.dp)
                            .height(48.dp)
                            .clickable { force3dMesh = !force3dMesh }
                            .testTag("shop_view_mode_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .background(if (force3dMesh) RefBlueSelected else RefTabDark)
                                .border(1.8.dp, Color.White)
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (force3dMesh) "3D MESH" else "HD PHOTO",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }

                if (state.shopTabIndex == 0) {
                    // EXACT 2x4 CATEGORY ICON GRID ON LEFT (blue active highlight!)
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 34.dp, top = 26.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CategoryIconTile(
                                icon = Icons.Filled.GpsFixed,
                                contentDesc = "Pistol",
                                selected = state.shopCategory == WeaponCategory.PISTOL || state.shopCategory == WeaponCategory.ALL,
                                onClick = { onSelectCategory(WeaponCategory.PISTOL) },
                                tag = "shop_cat_pistol"
                            )
                            CategoryIconTile(
                                icon = Icons.Filled.Hardware,
                                contentDesc = "Knife",
                                selected = state.shopCategory == WeaponCategory.KNIFE,
                                onClick = { onSelectCategory(WeaponCategory.KNIFE) },
                                tag = "shop_cat_knife"
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CategoryIconTile(
                                icon = Icons.Filled.GpsFixed,
                                contentDesc = "Rifle",
                                selected = state.shopCategory == WeaponCategory.RIFLE,
                                onClick = { onSelectCategory(WeaponCategory.RIFLE) },
                                tag = "shop_cat_rifle",
                                subLabel = "AK"
                            )
                            CategoryIconTile(
                                icon = Icons.Filled.Whatshot,
                                contentDesc = "Grenade",
                                selected = state.shopCategory == WeaponCategory.GRENADE,
                                onClick = { onSelectCategory(WeaponCategory.GRENADE) },
                                tag = "shop_cat_grenade"
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CategoryIconTile(
                                icon = Icons.Filled.RocketLaunch,
                                contentDesc = "Launcher & Special",
                                selected = state.shopCategory == WeaponCategory.SPECIAL,
                                onClick = { onSelectCategory(WeaponCategory.SPECIAL) },
                                tag = "shop_cat_special"
                            )
                            CategoryIconTile(
                                icon = Icons.Filled.FrontHand,
                                contentDesc = "Gloves",
                                selected = state.shopCategory == WeaponCategory.GLOVES,
                                onClick = { onSelectCategory(WeaponCategory.GLOVES) },
                                tag = "shop_cat_gloves"
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CategoryIconTile(
                                icon = Icons.Filled.Star,
                                contentDesc = "VIP Sniper",
                                selected = state.shopCategory == WeaponCategory.SNIPER,
                                onClick = { onSelectCategory(WeaponCategory.SNIPER) },
                                tag = "shop_cat_vip",
                                subLabel = "VIP"
                            )
                            CategoryIconTile(
                                icon = Icons.Filled.CardGiftcard,
                                contentDesc = "Shotgun Crate",
                                selected = state.shopCategory == WeaponCategory.SHOTGUN,
                                onClick = { onSelectCategory(WeaponCategory.SHOTGUN) },
                                tag = "shop_cat_crate"
                            )
                        }
                    }

                    // Thin tall white chevron arrow LEFT (between icon grid & weapon)
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(end = 250.dp, top = 16.dp)
                            .size(56.dp)
                            .clickable { onCycleWeapon(-1) }
                            .testTag("shop_prev_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChevronLeft,
                            contentDescription = "Previous weapon",
                            tint = Color.White,
                            modifier = Modifier.size(52.dp)
                        )
                    }

                    // Thin tall white chevron arrow RIGHT
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(top = 16.dp)
                            .size(56.dp)
                            .clickable { onCycleWeapon(1) }
                            .testTag("shop_next_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = "Next weapon",
                            tint = Color.White,
                            modifier = Modifier.size(52.dp)
                        )
                    }

                    // Compact bottom-right action strip (Equip / Buy with Coins + USD)
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 22.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = selectedWeapon.name.uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = "MAG ${selectedWeapon.magSize} • PWR ${selectedWeapon.power}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = RefCoinGold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .width(154.dp)
                                .background(
                                    when {
                                        weaponEquipped -> RefTabActive
                                        weaponUnlocked -> OlivePlayGreen
                                        else -> RefCoinGold
                                    }
                                )
                                .border(2.dp, Color.White)
                                .clickable { onEquipOrBuyWeapon(selectedWeapon) }
                                .testTag("shop_weapon_action_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    weaponEquipped -> "EQUIPPED"
                                    weaponUnlocked -> "EQUIP"
                                    else -> "${selectedWeapon.coinPrice} COINS"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (!weaponUnlocked) Color(0xFF1A1200) else Color.White
                            )
                        }
                    }
                } else {
                    // EXACT 2x5 VERTICAL SKIN SWATCH LIST ON LEFT (matching Screenshot_20261225_091721!)
                    val col1 = listOf(SkinId.DEFAULT, SkinId.FOREST, SkinId.FLAME, SkinId.SEA, SkinId.GOLD)
                    val col2 = listOf(SkinId.EMERALD, SkinId.GRADIENT, SkinId.RAGE, SkinId.SPACE, SkinId.ASIMOV)

                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 18.dp, top = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            col1.forEach { skin ->
                                RefSkinRowCard(
                                    skin = skin,
                                    selected = state.shopSelectedSkinId == skin,
                                    owned = state.unlockedSkins.contains(skin.id),
                                    onClick = { onSelectSkin(skin) }
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            col2.forEach { skin ->
                                RefSkinRowCard(
                                    skin = skin,
                                    selected = state.shopSelectedSkinId == skin,
                                    owned = state.unlockedSkins.contains(skin.id),
                                    onClick = { onSelectSkin(skin) }
                                )
                            }
                        }
                    }

                    // Bottom-right Apply / Buy Skin action button
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 26.dp, bottom = 10.dp)
                            .height(48.dp)
                            .width(178.dp)
                            .background(
                                when {
                                    skinEquipped -> RefTabActive
                                    skinUnlocked -> OlivePlayGreen
                                    else -> RefCoinGold
                                }
                            )
                            .border(2.dp, Color.White)
                            .clickable { onEquipOrBuySkin(state.shopSelectedSkinId) }
                            .testTag("shop_skin_action_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                skinEquipped -> "ACTIVE: ${state.shopSelectedSkinId.displayName.uppercase()}"
                                skinUnlocked -> "APPLY SKIN"
                                else -> "${state.shopSelectedSkinId.coinPrice} COINS"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (!skinUnlocked) Color(0xFF1A1200) else Color.White
                        )
                    }
                }
            }
        }

        AdBannerStrip(
            visible = !state.progress.noAds,
            onRemoveAdsClick = onOpenCoinStore
        )
    }
}

@Composable
private fun RefShopTab(text: String, selected: Boolean, onClick: () -> Unit, tag: String) {
    Box(
        modifier = Modifier
            .width(142.dp)
            .height(38.dp)
            .background(if (selected) RefTabActive else RefTabDark)
            .border(2.dp, Color.White)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 16.sp),
            color = Color.White
        )
    }
}

@Composable
private fun CategoryIconTile(
    icon: ImageVector,
    contentDesc: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    subLabel: String? = null
) {
    Box(
        modifier = Modifier
            .width(86.dp)
            .height(50.dp)
            .background(if (selected) RefBlueSelected else RefTabDark)
            .border(2.dp, Color.White)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = Color.White,
                modifier = Modifier.size(if (subLabel != null) 22.dp else 28.dp)
            )
            if (subLabel != null) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun RefSkinRowCard(
    skin: SkinId,
    selected: Boolean,
    owned: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .width(126.dp)
            .height(44.dp)
            .background(if (selected) Color(0xCC4B5A75) else Color(0xDD28181D))
            .border(if (selected) 2.5.dp else 1.8.dp, if (selected) Color(0xFFFFD84D) else Color.White)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("shop_skin_${skin.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Textured square swatch preview
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(
                    Brush.linearGradient(
                        listOf(skin.primaryColor, skin.secondaryColor, skin.accentColor)
                    )
                )
                .border(1.dp, Color.White)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (skin.patternType) {
                    "camo" -> {
                        drawCircle(skin.secondaryColor, radius = 10f, center = Offset(10f, 12f))
                        drawCircle(skin.accentColor, radius = 8f, center = Offset(24f, 24f))
                    }
                    "asimov" -> {
                        drawCircle(skin.accentColor, radius = 7f, center = Offset(12f, 12f))
                        drawCircle(skin.secondaryColor, radius = 8f, center = Offset(24f, 24f))
                    }
                    "space" -> {
                        drawCircle(Color.White, radius = 2.5f, center = Offset(10f, 10f))
                        drawCircle(Color.White, radius = 3.5f, center = Offset(24f, 18f))
                    }
                    else -> Unit
                }
            }
            if (owned) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Owned",
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).size(12.dp)
                )
            }
        }
        Text(
            text = skin.displayName.uppercase(),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 1
        )
    }
}
