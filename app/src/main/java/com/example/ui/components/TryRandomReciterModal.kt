package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.audio.RouletteSoundEngine
import com.example.data.CountryCatalog
import com.example.data.DefaultReciters
import com.example.data.ManualSurah
import com.example.data.Reciter
import com.example.ui.screens.ReciterAvatar
import com.example.ui.theme.ArabicTitleStyle
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.SakinahGold
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Unique Horizontal Side-to-Side "Try a Random Reciter" Roulette Modal.
 *
 * Features:
 * - Dark Smoked Glass overlay modal with glowing center lens and depth-scaled horizontal portrait track
 * - Realistic mechanical ratchet wheel sound ("prrrr... pot-pot-pot") synthesized natively via AudioTrack
 *   on every portrait crossing the center marker, ending with a warm acoustic chime + 25ms haptic lock-in
 * - Auto-spins on open, supports "Spin Again", and opens the selected reciter's full profile on portrait tap
 *   or via the "Open Reciter" button
 */
@Composable
fun TryRandomReciterModal(
    reciters: List<Reciter>,
    manualSurahs: List<ManualSurah>,
    onSelectReciter: (Reciter) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalSakinahPalette.current

    val pool = remember(reciters) {
        val playable = reciters.filter { it.published && !it.isUpcoming }
        if (playable.isNotEmpty()) playable else reciters.filter { it.published }
    }

    if (pool.isEmpty()) {
        onDismiss()
        return
    }

    val soundEngine = remember(context) { RouletteSoundEngine(context) }
    DisposableEffect(soundEngine) {
        onDispose { soundEngine.release() }
    }

    val scrollPosition = remember { Animatable(0f) }
    var spinTrigger by remember { mutableIntStateOf(1) }
    var isSpinning by remember { mutableStateOf(true) }
    var lockedWinner by remember { mutableStateOf<Reciter?>(null) }
    var lastWinnerId by remember { mutableStateOf<String?>(null) }
    var settledSlotIndex by remember { mutableIntStateOf(0) }

    // Realistic weighted mechanical wheel deceleration easing: rapid "prrrr" -> slow "pot... pot... pot"
    val mechanicalWheelEasing = remember {
        Easing { fraction ->
            1f - (1f - fraction.coerceIn(0f, 1f)).pow(4.2f)
        }
    }

    LaunchedEffect(spinTrigger, pool.size) {
        if (pool.isEmpty()) return@LaunchedEffect
        isSpinning = true
        lockedWinner = null

        val currentSlot = scrollPosition.value.roundToInt()
        val extraSpins = Random.nextInt(28, 39)
        var targetSlot = currentSlot + extraSpins
        var candidate = pool[wrapPoolIndex(targetSlot, pool.size)]

        // Guarantee a fresh reciter when re-spinning with > 1 reciter in pool
        if (pool.size > 1 && candidate.id == lastWinnerId) {
            targetSlot += Random.nextInt(1, pool.size)
            candidate = pool[wrapPoolIndex(targetSlot, pool.size)]
        }

        var lastTickedSlot = currentSlot
        var lastTickMs = 0L

        scrollPosition.animateTo(
            targetValue = targetSlot.toFloat(),
            animationSpec = tween(
                durationMillis = 3550,
                easing = mechanicalWheelEasing
            )
        ) {
            val crossedSlot = value.roundToInt()
            if (crossedSlot != lastTickedSlot) {
                val now = System.currentTimeMillis()
                val remaining = abs(targetSlot - value)
                val isSlowFinal = remaining < 6.5f
                // Avoid stacking multiple overlapping audio frames within 18ms during peak burst
                if (isSlowFinal || now - lastTickMs >= 20L) {
                    val volScale = if (isSlowFinal) 1.0f else 0.72f
                    soundEngine.playRatchetTick(
                        isSlowDecelerating = isSlowFinal,
                        volumeScale = volScale
                    )
                    if (remaining in 0.5f..3.6f) {
                        soundEngine.triggerMicroTickHaptic()
                    }
                    lastTickMs = now
                }
                lastTickedSlot = crossedSlot
            }
        }

        settledSlotIndex = targetSlot
        lastWinnerId = candidate.id
        lockedWinner = candidate
        isSpinning = false
        soundEngine.playLockInChimeAndHaptic()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        BackHandler(onBack = onDismiss)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD9050608))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 18.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = if (palette.isSmokedGlass) Color(0xF5111216) else Color(0xF50E1522),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                shadowElevation = 28.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("try_random_reciter_modal")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header: Title + Close (X) button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SakinahGold.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, SakinahGold.copy(alpha = 0.45f)),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = SakinahGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Try a Random Reciter",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp
                                    ),
                                    color = Color.White
                                )
                                Text(
                                    text = if (isSpinning) "Discovering a voice for you…" else "Tap portrait to open profile",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSpinning) Color.White.copy(alpha = 0.6f) else palette.accent
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .testTag("random_reciter_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // Horizontal Side-to-Side Roulette Reel with Center Focus Lens
                    val lensGlowAlpha by animateFloatAsState(
                        targetValue = if (!isSpinning && lockedWinner != null) 0.92f else 0.35f,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 300f),
                        label = "center_lens_glow"
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .testTag("random_reciter_horizontal_reel"),
                        contentAlignment = Alignment.Center
                    ) {
                        val density = LocalDensity.current
                        val itemSpacingPx = with(density) { 108.dp.toPx() }
                        val currentFloatPos = scrollPosition.value
                        val centerSlot = currentFloatPos.roundToInt()

                        // Ambient horizontal hairline track behind portraits
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.12f),
                                            palette.accent.copy(alpha = 0.38f),
                                            Color.White.copy(alpha = 0.12f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        // Soft radial glow behind the center focus lens
                        Box(
                            modifier = Modifier
                                .size(152.dp)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            (if (!isSpinning) SakinahGold else palette.accent).copy(alpha = 0.24f * lensGlowAlpha),
                                            Color.Transparent
                                        )
                                    ),
                                    shape = CircleShape
                                )
                        )

                        // Render the 7 visible horizontal portraits around the current center slot
                        for (offset in -3..3) {
                            val slotIdx = centerSlot + offset
                            val reciter = pool[wrapPoolIndex(slotIdx, pool.size)]
                            val deltaSlots = slotIdx - currentFloatPos
                            val dist = abs(deltaSlots)
                            val normalizedDist = (dist / 1.85f).coerceIn(0f, 1f)
                            val scale = 1.12f - (0.37f * normalizedDist) // 1.12 center -> 0.75 edge
                            val itemAlpha = 1.0f - (0.62f * normalizedDist) // 1.00 center -> 0.38 edge
                            val tx = deltaSlots * itemSpacingPx
                            val isLockedCenterPortrait = !isSpinning && lockedWinner != null && slotIdx == settledSlotIndex

                            Box(
                                modifier = Modifier
                                    .zIndex(if (dist < 0.5f) 3f else 1f)
                                    .graphicsLayer {
                                        translationX = tx
                                        scaleX = scale
                                        scaleY = scale
                                        alpha = itemAlpha
                                    }
                                    .size(96.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (isLockedCenterPortrait) {
                                            Modifier
                                                .clickable {
                                                    onDismiss()
                                                    onSelectReciter(reciter)
                                                }
                                                .testTag("random_reciter_center_portrait")
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                ReciterAvatar(
                                    photoUrl = reciter.photoUrl,
                                    name = reciter.name,
                                    size = 94.dp,
                                    modifier = Modifier.border(
                                        width = if (dist < 0.45f) 2.dp else 1.dp,
                                        color = if (dist < 0.45f) {
                                            Color.White.copy(alpha = 0.85f)
                                        } else {
                                            Color.White.copy(alpha = 0.20f)
                                        },
                                        shape = CircleShape
                                    )
                                )
                            }
                        }

                        // Edge smoked glass fade vignettes (left & right)
                        val modalBgColor = if (palette.isSmokedGlass) Color(0xF5111216) else Color(0xF50E1522)
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxHeight()
                                .width(58.dp)
                                .zIndex(4f)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(modalBgColor, Color.Transparent)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .width(58.dp)
                                .zIndex(4f)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, modalBgColor)
                                    )
                                )
                        )

                        // Center Focus Ring / Glowing Lens Overlay + Top/Bottom Pointer Markers
                        val ringAccent = if (!isSpinning && lockedWinner != null) SakinahGold else palette.accent
                        Box(
                            modifier = Modifier
                                .zIndex(5f)
                                .size(122.dp)
                                .border(
                                    width = if (!isSpinning) 2.5.dp else 2.dp,
                                    brush = Brush.sweepGradient(
                                        listOf(
                                            ringAccent.copy(alpha = 0.95f * lensGlowAlpha),
                                            Color.White.copy(alpha = 0.85f * lensGlowAlpha),
                                            ringAccent.copy(alpha = 0.65f * lensGlowAlpha),
                                            Color.White.copy(alpha = 0.9f * lensGlowAlpha),
                                            ringAccent.copy(alpha = 0.95f * lensGlowAlpha)
                                        )
                                    ),
                                    shape = CircleShape
                                )
                        )

                        // Top & Bottom Precision Center Pointer Triangles
                        Canvas(
                            modifier = Modifier
                                .zIndex(6f)
                                .width(22.dp)
                                .height(166.dp)
                        ) {
                            val cx = size.width / 2f
                            val topTri = Path().apply {
                                moveTo(cx, 16f)
                                lineTo(cx - 8f, 3f)
                                lineTo(cx + 8f, 3f)
                                close()
                            }
                            val bottomTri = Path().apply {
                                moveTo(cx, size.height - 16f)
                                lineTo(cx - 8f, size.height - 3f)
                                lineTo(cx + 8f, size.height - 3f)
                                close()
                            }
                            drawPath(topTri, color = ringAccent)
                            drawPath(bottomTri, color = ringAccent.copy(alpha = 0.72f))
                            drawCircle(
                                color = Color.White.copy(alpha = 0.9f),
                                radius = 2.2f,
                                center = Offset(cx, 7f)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Winner Metadata Reveal Area (fixed min height so modal never jumps awkwardly)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                            .padding(horizontal = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val activeDuringSpin = pool[wrapPoolIndex(scrollPosition.value.roundToInt(), pool.size)]

                        if (isSpinning || lockedWinner == null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = activeDuringSpin.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Spinning reciters…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.45f)
                                )
                            }
                        } else {
                            val winner = lockedWinner!!
                            val surahCount = remember(winner.id, manualSurahs) {
                                DefaultReciters.countDistinctAvailableSurahs(winner, manualSurahs)
                            }
                            val riwayahLabel = remember(winner.bio) {
                                deriveRiwayahBadge(winner.bio)
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = true,
                                enter = fadeIn(tween(260)) +
                                    scaleIn(initialScale = 0.94f, animationSpec = tween(260)) +
                                    slideInVertically(tween(260)) { 18 },
                                exit = fadeOut(tween(120))
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("random_reciter_result_info")
                                ) {
                                    if (winner.arabicName.isNotBlank()) {
                                        Text(
                                            text = winner.arabicName,
                                            style = ArabicTitleStyle.copy(fontSize = 18.sp),
                                            color = SakinahGold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(Modifier.height(2.dp))
                                    }

                                    Text(
                                        text = winner.name,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 21.sp
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(Modifier.height(8.dp))

                                    // Riwayah / Style Badge + Available Surah Count + Country Flag
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color.White.copy(alpha = 0.09f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                                        ) {
                                            Text(
                                                text = riwayahLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = Color.White.copy(alpha = 0.92f),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                maxLines = 1
                                            )
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = palette.accent.copy(alpha = 0.18f),
                                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                                        ) {
                                            Text(
                                                text = "$surahCount Surahs",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = palette.accent,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(7.dp))

                                    val promptText = if (winner.country.isNotBlank()) {
                                        "${CountryCatalog.formatWithFlag(winner.country)}  •  Tap portrait to open profile"
                                    } else {
                                        "Tap portrait to open profile"
                                    }
                                    Text(
                                        text = promptText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.62f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Bottom Action Buttons: Open Reciter (primary) + Spin Again (secondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { spinTrigger += 1 },
                            enabled = !isSpinning,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                1.dp,
                                if (!isSpinning) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.10f)
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White.copy(alpha = 0.06f),
                                contentColor = Color.White,
                                disabledContentColor = Color.White.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("random_reciter_spin_again_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Spin Again",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = {
                                val winner = lockedWinner ?: return@Button
                                onDismiss()
                                onSelectReciter(winner)
                            },
                            enabled = !isSpinning && lockedWinner != null,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF0A0B0E),
                                disabledContainerColor = Color.White.copy(alpha = 0.16f),
                                disabledContentColor = Color.White.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .weight(1.15f)
                                .height(48.dp)
                                .testTag("random_reciter_open_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Open Reciter",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun wrapPoolIndex(rawIndex: Int, size: Int): Int {
    if (size <= 0) return 0
    return ((rawIndex % size) + size) % size
}

private fun deriveRiwayahBadge(bio: String): String {
    val lower = bio.lowercase()
    return when {
        lower.contains("warsh") -> "Warsh 'an Nafi"
        lower.contains("qalun") -> "Qalun 'an Nafi"
        lower.contains("mujawwad") -> "Hafs • Mujawwad"
        lower.contains("muallim") || lower.contains("teacher") -> "Hafs • Muallim"
        lower.contains("hafs") -> "Hafs 'an Asim"
        else -> "Hafs 'an Asim • Murattal"
    }
}
