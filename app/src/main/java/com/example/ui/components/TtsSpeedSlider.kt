package com.example.ui.components

import com.example.ui.theme.ControlMetrics
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.GeoBorder
import com.example.ui.theme.GeoOnSurface
import com.example.ui.theme.GeoOnSurfaceVariant
import com.example.ui.theme.GeoPrimary
import com.example.ui.theme.GeoSecondary
import com.example.ui.theme.GeoSurface
import com.example.ui.theme.GeoSurfaceVariant
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt

const val MIN_SPEECH_SPEED = 0.25f
const val MAX_SPEECH_SPEED = 2.0f
const val SPEECH_SPEED_STEP = 0.25f

val PRESET_SPEECH_RATES = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

/**
 * Steps the speech rate by [delta] (default ±0.25x) and snaps to the nearest 0.05x increment
 * within [MIN_SPEECH_SPEED]..[MAX_SPEECH_SPEED].
 */
fun stepSpeechSpeed(current: Float, delta: Float = SPEECH_SPEED_STEP): Float {
    val next = current + delta
    val nearestQuarter = round(current * 4f) / 4f
    val snapped = if (abs(current - nearestQuarter) < 0.03f && abs(abs(delta) - 0.25f) < 0.01f) {
        round((nearestQuarter + delta) * 4f) / 4f
    } else {
        round(next * 20f) / 20f
    }
    return snapped.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
}

/**
 * Formats a speech speed value cleanly with fixed two-decimal tabular layout
 * (e.g. "0.25x", "0.50x", "1.00x", "1.25x", "2.00x") so text length stays constant.
 */
fun formatSpeechSpeed(speed: Float): String {
    val rounded20 = round(speed.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED) * 20f).toInt()
    val clean = rounded20 / 20f
    return String.format(Locale.US, "%.2fx", clean)
}

/**
 * Fixed-width tabular speed text that automatically scales its font size if needed
 * (e.g. under large accessibility font scales) so the entire speed string is always
 * rendered inside a completely constant-width container.
 */
@Composable
fun FixedTabularSpeedText(
    speedText: String,
    color: Color,
    modifier: Modifier = Modifier,
    maxFontSize: TextUnit = 11.5.sp,
    minFontSize: TextUnit = 8.sp,
    fontWeight: FontWeight = FontWeight.Bold
) {
    var scaledFontSize by remember(speedText, maxFontSize) { mutableStateOf(maxFontSize) }
    var readyToDraw by remember(speedText, maxFontSize) { mutableStateOf(false) }

    Text(
        text = speedText,
        style = LocalTextStyle.current.copy(
            fontFeatureSettings = "tnum",
            textAlign = TextAlign.Center
        ),
        fontSize = scaledFontSize,
        fontWeight = fontWeight,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.drawWithContent {
            if (readyToDraw) drawContent()
        },
        onTextLayout = { result ->
            if (result.didOverflowWidth && scaledFontSize.value > minFontSize.value) {
                val next = (scaledFontSize.value - 0.5f).coerceAtLeast(minFontSize.value)
                if (next != scaledFontSize.value) {
                    scaledFontSize = next.sp
                } else {
                    readyToDraw = true
                }
            } else {
                readyToDraw = true
            }
        }
    )
}

/**
 * Reusable interactive button that fires [onStep] on single tap AND auto-repeats rapidly
 * when held down (after [initialDelayMillis], every [repeatIntervalMillis]).
 */
@Composable
fun HoldRepeatStepButton(
    onStep: () -> Unit,
    enabled: Boolean = true,
    initialDelayMillis: Long = 220L,
    repeatIntervalMillis: Long = 100L,
    shape: Shape = ControlMetrics.shape,
    containerColor: Color = GeoSurface,
    activeContainerColor: Color = GeoPrimary.copy(alpha = 0.16f),
    borderColor: Color = GeoPrimary.copy(alpha = 0.35f),
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val currentOnStep by rememberUpdatedState(onStep)
    val currentEnabled by rememberUpdatedState(enabled)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var didHoldRepeat by remember { mutableStateOf(false) }

    LaunchedEffect(interactionSource) {
        var repeatJob: Job? = null
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    repeatJob?.cancel()
                    didHoldRepeat = false
                    if (currentEnabled) {
                        repeatJob = launch {
                            delay(initialDelayMillis)
                            while (currentEnabled) {
                                didHoldRepeat = true
                                currentOnStep()
                                delay(repeatIntervalMillis)
                            }
                        }
                    }
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    repeatJob?.cancel()
                    repeatJob = null
                }
            }
        }
    }

    val effectiveBg = when {
        !enabled -> containerColor.copy(alpha = 0.45f)
        isPressed -> activeContainerColor
        else -> containerColor
    }
    val effectiveBorder = when {
        !enabled -> borderColor.copy(alpha = 0.18f)
        isPressed -> GeoPrimary
        else -> borderColor
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(effectiveBg)
            .border(1.dp, effectiveBorder, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                enabled = enabled,
                onClick = {
                    if (didHoldRepeat) {
                        didHoldRepeat = false
                    } else {
                        currentOnStep()
                    }
                }
            )
    ) {
        content()
    }
}

/**
 * Unified Speech Speed Selection Popup Dialog (used in both the main screen Sprech-Tempo bar
 * and the Grammar Tables header). Uses the standardized slightly-rounded 14.dp popup border.
 */
@Composable
fun SpeechSpeedSelectionDialog(
    initialSpeed: Float,
    onConfirmSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
    appLanguage: String = LocalAppLanguage.current
) {
    var tempSpeed by remember(initialSpeed) {
        mutableFloatStateOf(initialSpeed.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        com.example.ui.theme.FrostedWindowBackdrop()
        Card(
            shape = ControlMetrics.panel,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            border = BorderStroke(1.dp, GeoBorder),
            modifier = Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth(0.9f)
                .padding(16.dp)
                .testTag("speech_speed_selection_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = when (appLanguage.lowercase()) {
                        "en" -> "Select speech rate"
                        "ar" -> "اختيار سرعة النطق"
                        else -> "Sprechtempo wählen"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Preset buttons grid: 0.25x..2.00x in rows of 4
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presetRows = PRESET_SPEECH_RATES.chunked(4)

                    presetRows.forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                val isSelected = (round(tempSpeed * 20f) == round(preset * 20f))
                                Surface(
                                    onClick = { tempSpeed = preset },
                                    shape = ControlMetrics.shape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        if (isSelected) 1.5.dp else 1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else GeoBorder
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(ControlMetrics.standard)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 4.dp)
                                    ) {
                                        FixedTabularSpeedText(
                                            speedText = formatSpeechSpeed(preset),
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxFontSize = 12.sp,
                                            minFontSize = 9.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                            val remaining = 4 - rowPresets.size
                            if (remaining > 0) {
                                repeat(remaining) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = GeoBorder.copy(alpha = 0.6f)
                )

                // Fine-tuning section: Eigene Geschwindigkeit (±0.25x steps + hold-to-repeat)
                val canDecreaseCustom = tempSpeed > MIN_SPEECH_SPEED + 0.01f
                val canIncreaseCustom = tempSpeed < MAX_SPEECH_SPEED - 0.01f
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = when (appLanguage.lowercase()) {
                            "en" -> "Custom speed (±0.25x):"
                            "ar" -> "سرعة مخصصة (±0.25x):"
                            else -> "Eigene Geschwindigkeit (±0,25x):"
                        },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HoldRepeatStepButton(
                            onStep = {
                                tempSpeed = stepSpeechSpeed(tempSpeed, -SPEECH_SPEED_STEP)
                            },
                            enabled = canDecreaseCustom,
                            shape = ControlMetrics.shape,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            activeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            borderColor = GeoBorder,
                            modifier = Modifier
                                .weight(1f)
                                .height(ControlMetrics.standard)
                                .testTag("grammar_speed_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Langsamer",
                                tint = if (canDecreaseCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Surface(
                            shape = ControlMetrics.shape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .width(96.dp)
                                .height(ControlMetrics.standard)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp)
                            ) {
                                FixedTabularSpeedText(
                                    speedText = formatSpeechSpeed(tempSpeed),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxFontSize = 14.5.sp,
                                    minFontSize = 10.sp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        HoldRepeatStepButton(
                            onStep = {
                                tempSpeed = stepSpeechSpeed(tempSpeed, +SPEECH_SPEED_STEP)
                            },
                            enabled = canIncreaseCustom,
                            shape = ControlMetrics.shape,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            activeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            borderColor = GeoBorder,
                            modifier = Modifier
                                .weight(1f)
                                .height(ControlMetrics.standard)
                                .testTag("grammar_speed_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Schneller",
                                tint = if (canIncreaseCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Action buttons: [ Abbrechen / Cancel ] [ Bestätigen / Confirm ]
                val cancelLabel = when (appLanguage.lowercase()) {
                    "en" -> "Cancel"
                    "ar" -> "إلغاء"
                    else -> "Abbrechen"
                }
                val confirmLabel = when (appLanguage.lowercase()) {
                    "en" -> "Confirm"
                    "ar" -> "تأكيد"
                    else -> "Bestätigen"
                }
                AdaptiveDialogActionBar(
                    actions = listOf(
                        DialogActionItem(
                            label = cancelLabel,
                            onClick = onDismiss,
                            style = DialogActionStyle.OUTLINED,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            borderColor = GeoBorder
                        ),
                        DialogActionItem(
                            label = confirmLabel,
                            onClick = {
                                onConfirmSpeed(tempSpeed)
                                onDismiss()
                            },
                            style = DialogActionStyle.PRIMARY,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ),
                    horizontalSpacing = 10.dp
                )
            }
        }
    }
}

/**
 * Smooth, jitter-free linear slider built directly on BoxWithConstraints + absolute pointer X mapping.
 * Avoids Material 3 Slider's track-to-thumb coordinate drift and ensures zero oscillation during drag.
 */
@Composable
fun SmoothLinearSpeedSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    var isDragging by remember { mutableStateOf(false) }

    val targetFraction = ((value - MIN_SPEECH_SPEED) / (MAX_SPEECH_SPEED - MIN_SPEECH_SPEED)).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = if (isDragging) 0 else 95),
        label = "smooth_speed_fraction"
    )
    val visualFraction = if (isDragging) targetFraction else animatedFraction

    val thumbRadiusDp by animateDpAsState(
        targetValue = if (isDragging) 9.dp else 7.5.dp,
        animationSpec = tween(durationMillis = 95),
        label = "smooth_speed_thumb_radius"
    )

    val activeStartColor = GeoPrimary
    val activeEndColor = GeoSecondary
    val inactiveTrackColor = GeoOnSurfaceVariant.copy(alpha = 0.22f)
    val haloColor = GeoPrimary.copy(alpha = if (isDragging) 0.24f else 0.14f)

    BoxWithConstraints(
        modifier = modifier.height(ControlMetrics.compact),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val thumbPadPx = with(density) { 10.dp.toPx() }
        val usableWidth = (widthPx - thumbPadPx * 2f).coerceAtLeast(1f)

        fun mapPointerXToSpeed(pointerX: Float): Float {
            val f = ((pointerX - thumbPadPx) / usableWidth).coerceIn(0f, 1f)
            return MIN_SPEECH_SPEED + f * (MAX_SPEECH_SPEED - MIN_SPEECH_SPEED)
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(widthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            latestOnValueChange(mapPointerXToSpeed(startOffset.x))
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            latestOnValueChange(mapPointerXToSpeed(change.position.x))
                        },
                        onDragEnd = {
                            isDragging = false
                            latestOnValueChangeFinished()
                        },
                        onDragCancel = {
                            isDragging = false
                            latestOnValueChangeFinished()
                        }
                    )
                }
                .pointerInput(widthPx) {
                    detectTapGestures(
                        onTap = { tapOffset ->
                            latestOnValueChange(mapPointerXToSpeed(tapOffset.x))
                            latestOnValueChangeFinished()
                        }
                    )
                }
        ) {
            val padPx = 10.dp.toPx()
            val trackWidth = (size.width - padPx * 2f).coerceAtLeast(1f)
            val centerY = size.height / 2f
            val trackHeight = 6.dp.toPx()
            val trackRadius = trackHeight / 2f
            val thumbCenterX = padPx + trackWidth * visualFraction.coerceIn(0f, 1f)
            val thumbRadiusPx = thumbRadiusDp.toPx()

            // Inactive track capsule
            drawRoundRect(
                color = inactiveTrackColor,
                topLeft = Offset(padPx, centerY - trackRadius),
                size = Size(trackWidth, trackHeight),
                cornerRadius = CornerRadius(trackRadius, trackRadius)
            )

            // Active smooth gradient capsule
            val activeWidth = (thumbCenterX - padPx).coerceAtLeast(0f)
            if (activeWidth > 0.5f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(activeStartColor, activeEndColor),
                        startX = padPx,
                        endX = padPx + trackWidth
                    ),
                    topLeft = Offset(padPx, centerY - trackRadius),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = CornerRadius(trackRadius, trackRadius)
                )
            }

            // Soft thumb halo
            drawCircle(
                color = haloColor,
                radius = thumbRadiusPx + 4.dp.toPx(),
                center = Offset(thumbCenterX, centerY)
            )

            // Crisp white outer ring
            drawCircle(
                color = Color.White.copy(alpha = 0.94f),
                radius = thumbRadiusPx + 1.6.dp.toPx(),
                center = Offset(thumbCenterX, centerY)
            )

            // Solid accent thumb core
            drawCircle(
                color = activeStartColor,
                radius = thumbRadiusPx,
                center = Offset(thumbCenterX, centerY)
            )
        }
    }
}

/**
 * Speech speed control container:
 * - No +/- buttons on the bar so the smooth slider stretches across the full middle width.
 * - Clean vertical divider line separating "Sprech-Tempo" from the slider track.
 * - Fixed-width, slightly rounded (10.dp), arrow-free speed value box ("1.00x") that opens
 *   the unified SpeechSpeedSelectionDialog on tap.
 */
@Composable
fun SprechTempoControl(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    appLanguage: String = LocalAppLanguage.current
) {
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    var rawSliderValue by remember { mutableFloatStateOf(speed.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)) }
    var isDragging by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(speed) {
        if (!isDragging) {
            rawSliderValue = speed.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
        }
    }

    val displaySpeed by remember {
        derivedStateOf {
            (round(rawSliderValue * 20f) / 20f).coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
        }
    }

    val surface = MaterialTheme.colorScheme.surfaceContainerHigh
    val capsuleShape = RoundedCornerShape(26.dp)

    Surface(
        shape = capsuleShape,
        color = surface,
        border = BorderStroke(1.2.dp, GeoBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("sprech_tempo_container")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(GeoPrimary.copy(alpha = 0.15f))
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_playback_speed),
                        contentDescription = null,
                        tint = GeoPrimary,
                        modifier = Modifier
                            .size(14.dp)
                            .testTag("sprech_tempo_icon")
                    )
                }

                Text(
                    text = strings.speechTempoTitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = GeoOnSurface,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("sprech_tempo_title")
                )
            }

            // Styled Vertical Divider separating "Sprech-Tempo" from the slider track
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                GeoBorder.copy(alpha = 0.2f),
                                GeoPrimary.copy(alpha = 0.45f),
                                GeoBorder.copy(alpha = 0.2f)
                            )
                        )
                    )
                    .testTag("sprech_tempo_divider")
            )

            // Full-Length Smooth, Jitter-Free Linear Slider
            SmoothLinearSpeedSlider(
                value = rawSliderValue,
                onValueChange = { raw ->
                    isDragging = true
                    rawSliderValue = raw.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
                },
                onValueChangeFinished = {
                    isDragging = false
                    val snapped = (round(rawSliderValue * 20f) / 20f).coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
                    rawSliderValue = snapped
                    onSpeedChange(snapped)
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("sprech_tempo_slider")
            )

            // Fixed-Width Speech Speed Value Box (slightly rounded 10.dp, zero arrows, opens unified dialog)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(56.dp)
                    .height(28.dp)
                    .clip(ControlMetrics.shape)
                    .background(GeoPrimary.copy(alpha = 0.12f))
                    .border(1.dp, GeoPrimary.copy(alpha = 0.35f), ControlMetrics.shape)
                    .clickable { showSpeedDialog = true }
                    .padding(horizontal = 4.dp)
                    .testTag("sprech_tempo_value")
            ) {
                FixedTabularSpeedText(
                    speedText = formatSpeechSpeed(displaySpeed),
                    color = GeoPrimary,
                    maxFontSize = 11.5.sp,
                    minFontSize = 8.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showSpeedDialog) {
        SpeechSpeedSelectionDialog(
            initialSpeed = displaySpeed,
            onConfirmSpeed = { newSpeed ->
                rawSliderValue = newSpeed
                onSpeedChange(newSpeed)
            },
            onDismiss = { showSpeedDialog = false },
            appLanguage = appLanguage
        )
    }
}

/**
 * Compact smooth Playback Speed Slider with full-length track and a fixed-width
 * slightly rounded (10.dp) tabular speed label (without +/- buttons or arrows).
 */
@Composable
fun TtsSpeedSlider(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    sliderWidth: Dp = 180.dp
) {
    val appLanguage = LocalAppLanguage.current
    var rawSliderValue by remember { mutableFloatStateOf(speed.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)) }
    var isDragging by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(speed) {
        if (!isDragging) {
            rawSliderValue = speed.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
        }
    }

    val displaySpeed by remember {
        derivedStateOf {
            (round(rawSliderValue * 20f) / 20f).coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .wrapContentHeight()
            .testTag("tts_speed_control_container")
    ) {
        SmoothLinearSpeedSlider(
            value = rawSliderValue,
            onValueChange = { raw ->
                isDragging = true
                rawSliderValue = raw.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
            },
            onValueChangeFinished = {
                isDragging = false
                val snapped = (round(rawSliderValue * 20f) / 20f).coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
                rawSliderValue = snapped
                onSpeedChange(snapped)
            },
            modifier = Modifier
                .width(sliderWidth)
                .testTag("tts_speed_slider")
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(54.dp)
                .height(28.dp)
                .clip(ControlMetrics.shape)
                .background(GeoPrimary.copy(alpha = 0.12f))
                .border(1.dp, GeoPrimary.copy(alpha = 0.35f), ControlMetrics.shape)
                .clickable { showSpeedDialog = true }
                .padding(horizontal = 4.dp)
                .testTag("tts_speed_value_label")
        ) {
            FixedTabularSpeedText(
                speedText = formatSpeechSpeed(displaySpeed),
                color = GeoPrimary,
                maxFontSize = 11.sp,
                minFontSize = 8.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showSpeedDialog) {
        SpeechSpeedSelectionDialog(
            initialSpeed = displaySpeed,
            onConfirmSpeed = { newSpeed ->
                rawSliderValue = newSpeed
                onSpeedChange(newSpeed)
            },
            onDismiss = { showSpeedDialog = false },
            appLanguage = appLanguage
        )
    }
}

/**
 * Unified compact speech-speed capsule used identically on both the Home screen
 * and the Grammar Tables window. Reuses Deklo's playback speed icon, tabular
 * speed readout, capsule styling, and opens the shared SpeechSpeedSelectionDialog.
 */
@Composable
fun CompactSpeechSpeedCapsule(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    appLanguage: String = LocalAppLanguage.current
) {
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    var showSpeedDialog by remember { mutableStateOf(false) }

    Surface(
        onClick = { showSpeedDialog = true },
        shape = ControlMetrics.dialog,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.2.dp, GeoBorder),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(ControlMetrics.compact)
            .testTag("speech_speed_capsule_button")
    ) {
        Row(
            modifier = Modifier.padding(start = 7.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(GeoPrimary.copy(alpha = 0.15f))
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_playback_speed),
                    contentDescription = strings.speechTempoTitle,
                    tint = GeoPrimary,
                    modifier = Modifier
                        .size(15.dp)
                        .testTag("speech_speed_capsule_icon")
                )
            }
            FixedTabularSpeedText(
                speedText = formatSpeechSpeed(speed),
                color = GeoPrimary,
                maxFontSize = 12.sp,
                minFontSize = 8.5.sp,
                modifier = Modifier
                    .width(44.dp)
                    .testTag("speech_speed_capsule_text")
            )
        }
    }

    if (showSpeedDialog) {
        SpeechSpeedSelectionDialog(
            initialSpeed = speed,
            onConfirmSpeed = onSpeedChange,
            onDismiss = { showSpeedDialog = false },
            appLanguage = appLanguage
        )
    }
}

/**
 * Speech speed slider capsule placed alongside CompactSpeechSpeedCapsule on the Home screen.
 * Shares the exact same speech speed setting, range (0.25x - 2.00x), and increments (0.05x).
 * Updates speed immediately as the user drags and syncs bidirectionally with the speed button.
 */
@Composable
fun SpeechSpeedSliderBar(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    appLanguage: String = LocalAppLanguage.current
) {
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    var isDragging by remember { mutableStateOf(false) }
    var dragSpeed by remember(speed) {
        mutableFloatStateOf(speed.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED))
    }

    LaunchedEffect(speed) {
        if (!isDragging) {
            dragSpeed = speed.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
        }
    }

    val effectiveSpeed = if (isDragging) dragSpeed else speed.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
    val targetFraction = ((effectiveSpeed - MIN_SPEECH_SPEED) / (MAX_SPEECH_SPEED - MIN_SPEECH_SPEED)).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = if (isDragging) 0 else 95),
        label = "speech_speed_fraction"
    )
    val visualFraction = if (isDragging) targetFraction else animatedFraction
    val thumbRadiusDp by animateDpAsState(
        targetValue = if (isDragging) 8.5.dp else 7.dp,
        animationSpec = tween(durationMillis = 95),
        label = "speech_speed_thumb_radius"
    )

    val activeStartColor = GeoPrimary
    val activeEndColor = GeoSecondary
    val inactiveTrackColor = GeoOnSurfaceVariant.copy(alpha = 0.22f)
    val haloColor = GeoPrimary.copy(alpha = if (isDragging) 0.24f else 0.14f)

    Surface(
        shape = ControlMetrics.dialog,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.2.dp, GeoBorder),
        modifier = modifier
            .height(ControlMetrics.compact)
            .testTag("speech_speed_slider_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 7.dp, end = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Speedometer icon inside circle matching CompactSpeechSpeedCapsule
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(GeoPrimary.copy(alpha = 0.15f))
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_playback_speed),
                    contentDescription = strings.speechSpeedTitle,
                    tint = GeoPrimary,
                    modifier = Modifier
                        .size(15.dp)
                        .testTag("speech_speed_slider_icon")
                )
            }

            // Visible localized label "Speech speed" (Sprech-Tempo / Speech Speed / سرعة النطق)
            Text(
                text = strings.speechSpeedTitle,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = GeoOnSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .testTag("speech_speed_slider_label")
            )

            // Slider track
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .height(ControlMetrics.compact)
                    .semantics { contentDescription = strings.speechSpeedTitle }
                    .testTag("speech_speed_control_slider"),
                contentAlignment = Alignment.Center
            ) {
                val density = LocalDensity.current
                val widthPx = with(density) { maxWidth.toPx() }
                val thumbPadPx = with(density) { 9.dp.toPx() }
                val usableWidth = (widthPx - thumbPadPx * 2f).coerceAtLeast(1f)

                fun mapPointerXToSpeed(pointerX: Float): Float {
                    val fraction = ((pointerX - thumbPadPx) / usableWidth).coerceIn(0f, 1f)
                    val raw = MIN_SPEECH_SPEED + fraction * (MAX_SPEECH_SPEED - MIN_SPEECH_SPEED)
                    return (round(raw * 20f) / 20f).coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(widthPx) {
                            detectHorizontalDragGestures(
                                onDragStart = { startOffset ->
                                    isDragging = true
                                    val snapped = mapPointerXToSpeed(startOffset.x)
                                    dragSpeed = snapped
                                    onSpeedChange(snapped)
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    val snapped = mapPointerXToSpeed(change.position.x)
                                    dragSpeed = snapped
                                    onSpeedChange(snapped)
                                },
                                onDragEnd = {
                                    isDragging = false
                                    onSpeedChange(dragSpeed)
                                },
                                onDragCancel = {
                                    isDragging = false
                                    onSpeedChange(dragSpeed)
                                }
                            )
                        }
                        .pointerInput(widthPx) {
                            detectTapGestures(
                                onTap = { tapOffset ->
                                    val snapped = mapPointerXToSpeed(tapOffset.x)
                                    dragSpeed = snapped
                                    onSpeedChange(snapped)
                                }
                            )
                        }
                ) {
                    val padPx = 9.dp.toPx()
                    val trackWidth = (size.width - padPx * 2f).coerceAtLeast(1f)
                    val centerY = size.height / 2f
                    val trackHeight = 5.5.dp.toPx()
                    val trackRadius = trackHeight / 2f
                    val thumbCenterX = padPx + trackWidth * visualFraction.coerceIn(0f, 1f)
                    val thumbRadiusPx = thumbRadiusDp.toPx()

                    drawRoundRect(
                        color = inactiveTrackColor,
                        topLeft = Offset(padPx, centerY - trackRadius),
                        size = Size(trackWidth, trackHeight),
                        cornerRadius = CornerRadius(trackRadius, trackRadius)
                    )

                    val activeWidth = (thumbCenterX - padPx).coerceAtLeast(0f)
                    if (activeWidth > 0.5f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(activeStartColor, activeEndColor),
                                startX = padPx,
                                endX = padPx + trackWidth
                            ),
                            topLeft = Offset(padPx, centerY - trackRadius),
                            size = Size(activeWidth, trackHeight),
                            cornerRadius = CornerRadius(trackRadius, trackRadius)
                        )
                    }

                    drawCircle(
                        color = haloColor,
                        radius = thumbRadiusPx + 3.5.dp.toPx(),
                        center = Offset(thumbCenterX, centerY)
                    )

                    drawCircle(
                        color = Color.White.copy(alpha = 0.94f),
                        radius = thumbRadiusPx + 1.5.dp.toPx(),
                        center = Offset(thumbCenterX, centerY)
                    )

                    drawCircle(
                        color = activeStartColor,
                        radius = thumbRadiusPx,
                        center = Offset(thumbCenterX, centerY)
                    )
                }
            }
        }
    }
}

/**
 * Unified compact speech-speed control reused across the Home screen and Grammar window:
 * - Centered compact rounded capsule block with clear side margins (never stretches edge-to-edge).
 * - Long stepped slider displaying contrasting circular dots for all supported [PRESET_SPEECH_RATES].
 * - Slim vertical pill thumb with rounded ends and two subtle grip lines (with full >=48dp touch height).
 * - Single inner speed button capsule at the right with the speedometer icon and live tabular value;
 *   tapping opens the unified [SpeechSpeedSelectionDialog]. No visible "Sprech-Tempo" label.
 */
@Composable
fun UnifiedSpeechSpeedControl(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    appLanguage: String = LocalAppLanguage.current,
    buttonTestTag: String = "speech_speed_capsule_button"
) {
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    var isDragging by remember { mutableStateOf(false) }
    var dragSpeed by remember(speed) {
        mutableFloatStateOf(speed.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED))
    }
    var showSpeedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(speed) {
        if (!isDragging) {
            dragSpeed = speed.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
        }
    }

    val effectiveSpeed = if (isDragging) dragSpeed else speed.coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
    val displaySpeed by remember(effectiveSpeed) {
        derivedStateOf {
            (round(effectiveSpeed * 20f) / 20f).coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
        }
    }
    val targetFraction = ((effectiveSpeed - MIN_SPEECH_SPEED) / (MAX_SPEECH_SPEED - MIN_SPEECH_SPEED)).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = if (isDragging) 0 else 95),
        label = "unified_speed_fraction"
    )
    val visualFraction = if (isDragging) targetFraction else animatedFraction
    val thumbWidthDp by animateDpAsState(
        targetValue = if (isDragging) 9.dp else 8.dp,
        animationSpec = tween(durationMillis = 95),
        label = "unified_speed_thumb_width"
    )

    val activeTrackColor = lerp(GeoPrimary, MaterialTheme.colorScheme.surfaceContainerHigh, 0.12f)
    val thumbFillColor = GeoPrimary
    val thumbGripColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
    val inactiveTrackColor = GeoOnSurfaceVariant.copy(alpha = 0.24f)
    val filledDotColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
    val unfilledDotColor = GeoOnSurface.copy(alpha = 0.72f)
    val outerContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val innerButtonColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val buttonInteractionSource = remember { MutableInteractionSource() }
    val formattedSpeed = formatSpeechSpeed(displaySpeed)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = outerContainerColor,
            border = BorderStroke(1.dp, GeoBorder),
            modifier = Modifier
                .widthIn(max = 312.dp)
                .fillMaxWidth()
                .height(50.dp)
                .semantics { contentDescription = strings.speechSpeedTitle }
                .testTag("speech_speed_slider_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "${strings.speechSpeedTitle}: $formattedSpeed" }
                        .testTag("speech_speed_control_slider"),
                    contentAlignment = Alignment.Center
                ) {
                    val density = LocalDensity.current
                    val widthPx = with(density) { maxWidth.toPx() }
                    val trackPadPx = with(density) { 4.dp.toPx() }
                    val dotInsetPx = with(density) { 10.dp.toPx() }
                    val travelWidth = (widthPx - dotInsetPx * 2f).coerceAtLeast(1f)

                    fun mapPointerXToSpeed(pointerX: Float): Float {
                        val fraction = ((pointerX - dotInsetPx) / travelWidth).coerceIn(0f, 1f)
                        val raw = MIN_SPEECH_SPEED + fraction * (MAX_SPEECH_SPEED - MIN_SPEECH_SPEED)
                        return (round(raw * 20f) / 20f).coerceIn(MIN_SPEECH_SPEED, MAX_SPEECH_SPEED)
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(widthPx) {
                                detectHorizontalDragGestures(
                                    onDragStart = { startOffset ->
                                        isDragging = true
                                        val snapped = mapPointerXToSpeed(startOffset.x)
                                        dragSpeed = snapped
                                        onSpeedChange(snapped)
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        val snapped = mapPointerXToSpeed(change.position.x)
                                        dragSpeed = snapped
                                        onSpeedChange(snapped)
                                    },
                                    onDragEnd = {
                                        isDragging = false
                                        onSpeedChange(dragSpeed)
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                        onSpeedChange(dragSpeed)
                                    }
                                )
                            }
                            .pointerInput(widthPx) {
                                detectTapGestures(
                                    onTap = { tapOffset ->
                                        val snapped = mapPointerXToSpeed(tapOffset.x)
                                        dragSpeed = snapped
                                        onSpeedChange(snapped)
                                    }
                                )
                            }
                    ) {
                        val edgePadPx = trackPadPx
                        val insetPx = dotInsetPx
                        val fullTrackWidth = (size.width - edgePadPx * 2f).coerceAtLeast(1f)
                        val usableWidth = (size.width - insetPx * 2f).coerceAtLeast(1f)
                        val centerY = size.height / 2f
                        val trackHeight = 8.dp.toPx()
                        val trackRadius = trackHeight / 2f
                        val thumbCenterX = insetPx + usableWidth * visualFraction.coerceIn(0f, 1f)

                        // Unfilled stepped track capsule
                        drawRoundRect(
                            color = inactiveTrackColor,
                            topLeft = Offset(edgePadPx, centerY - trackRadius),
                            size = Size(fullTrackWidth, trackHeight),
                            cornerRadius = CornerRadius(trackRadius, trackRadius)
                        )

                        // Filled track portion up to thumb center
                        val activeWidth = (thumbCenterX - edgePadPx).coerceAtLeast(0f)
                        if (activeWidth > 0.5f) {
                            drawRoundRect(
                                color = activeTrackColor,
                                topLeft = Offset(edgePadPx, centerY - trackRadius),
                                size = Size(activeWidth.coerceAtMost(fullTrackWidth), trackHeight),
                                cornerRadius = CornerRadius(trackRadius, trackRadius)
                            )
                        }

                        // Evenly spaced circular dots for every supported speech-speed preset
                        val dotRadius = 2.1.dp.toPx()
                        PRESET_SPEECH_RATES.forEach { preset ->
                            val stepFraction = ((preset - MIN_SPEECH_SPEED) / (MAX_SPEECH_SPEED - MIN_SPEECH_SPEED))
                                .coerceIn(0f, 1f)
                            val dotX = insetPx + usableWidth * stepFraction
                            val isFilled = dotX <= thumbCenterX
                            drawCircle(
                                color = if (isFilled) filledDotColor else unfilledDotColor,
                                radius = dotRadius,
                                center = Offset(dotX, centerY)
                            )
                        }

                        // Slim vertical rounded pill thumb with two subtle vertical grip lines
                        val thumbWidthPx = thumbWidthDp.toPx()
                        val thumbHeightPx = 20.dp.toPx()
                        val thumbCorner = thumbWidthPx / 2f
                        val thumbLeft = thumbCenterX - thumbWidthPx / 2f
                        val thumbTop = centerY - thumbHeightPx / 2f

                        drawRoundRect(
                            color = thumbFillColor,
                            topLeft = Offset(thumbLeft, thumbTop),
                            size = Size(thumbWidthPx, thumbHeightPx),
                            cornerRadius = CornerRadius(thumbCorner, thumbCorner)
                        )

                        val gripOffsetX = 1.25.dp.toPx()
                        val gripHalfHeight = 3.6.dp.toPx()
                        val gripStrokePx = 0.95.dp.toPx()
                        drawLine(
                            color = thumbGripColor,
                            start = Offset(thumbCenterX - gripOffsetX, centerY - gripHalfHeight),
                            end = Offset(thumbCenterX - gripOffsetX, centerY + gripHalfHeight),
                            strokeWidth = gripStrokePx,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = thumbGripColor,
                            start = Offset(thumbCenterX + gripOffsetX, centerY - gripHalfHeight),
                            end = Offset(thumbCenterX + gripOffsetX, centerY + gripHalfHeight),
                            strokeWidth = gripStrokePx,
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Inner capsule speed button with 48dp accessible hit area & concentric 40dp visual pill
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "${strings.speechSpeedTitle}: $formattedSpeed" }
                        .clickable(
                            interactionSource = buttonInteractionSource,
                            indication = null,
                            onClick = { showSpeedDialog = true }
                        )
                        .testTag(buttonTestTag)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = innerButtonColor,
                        border = BorderStroke(1.dp, GeoBorder.copy(alpha = 0.72f)),
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .indication(buttonInteractionSource, ripple(bounded = true))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_playback_speed),
                                contentDescription = null,
                                tint = GeoPrimary,
                                modifier = Modifier
                                    .size(17.dp)
                                    .testTag("speech_speed_capsule_icon")
                            )
                            FixedTabularSpeedText(
                                speedText = formattedSpeed,
                                color = GeoPrimary,
                                maxFontSize = 12.5.sp,
                                minFontSize = 9.sp,
                                modifier = Modifier
                                    .widthIn(min = 40.dp)
                                    .testTag("speech_speed_capsule_text")
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSpeedDialog) {
        SpeechSpeedSelectionDialog(
            initialSpeed = displaySpeed,
            onConfirmSpeed = { newSpeed ->
                dragSpeed = newSpeed
                onSpeedChange(newSpeed)
            },
            onDismiss = { showSpeedDialog = false },
            appLanguage = appLanguage
        )
    }
}

/**
 * Backwards compatibility alias for VolumeControlBar.
 */
@Deprecated("Use UnifiedSpeechSpeedControl instead", ReplaceWith("UnifiedSpeechSpeedControl(1.0f, {}, modifier, appLanguage)"))
@Composable
fun VolumeControlBar(
    modifier: Modifier = Modifier,
    appLanguage: String = LocalAppLanguage.current
) {
    UnifiedSpeechSpeedControl(
        speed = 1.0f,
        onSpeedChange = {},
        modifier = modifier,
        appLanguage = appLanguage
    )
}

