package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DistanceUnit
import com.example.data.MeasurementMode
import com.example.data.MeasurementRecord
import com.example.sensor.DistanceMath
import com.example.ui.components.ModePill
import com.example.ui.components.formatTimestamp
import com.example.ui.components.modeAccentColors
import com.example.ui.theme.ReadoutMediumStyle

@Composable
fun HomeScreen(
    unit: DistanceUnit,
    lastMeasurement: MeasurementRecord?,
    onToggleUnit: () -> Unit,
    onSelectMode: (MeasurementMode) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var estimatedDistance by remember { mutableFloatStateOf(20f) }
    val recommendedMode = DistanceMath.recommendedModeForDistance(estimatedDistance.toDouble())
    val recommendedColors = modeAccentColors(recommendedMode)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top branded bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Radar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = stringResource(R.string.home_hero_eyebrow),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Unit toggle chip (m / ft) with >=48dp touch target
                    Surface(
                        onClick = onToggleUnit,
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("unit_toggle_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (unit == DistanceUnit.METER) "m / km" else "ft",
                                style = ReadoutMediumStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Hero surveying banner with generated illustration
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_survey_1797776716952),
                            contentDescription = "Ilustrasi pengukuran jarak titik ke titik",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Subtle left scrim so typography pops with high contrast outdoors
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color(0xF5F4F7F5),
                                            0.52f to Color(0xCCF4F7F5),
                                            1.0f to Color(0x14006B5E),
                                        ),
                                    ),
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.fillMaxWidth(0.72f)) {
                                Text(
                                    text = stringResource(R.string.home_hero_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color(0xFF0E1D19),
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.home_hero_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF2E433D),
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                RangeMiniChip(
                                    label = "2–50m",
                                    accent = Color(0xFF006B5E),
                                    onClick = { onSelectMode(MeasurementMode.OPTION_A) },
                                )
                                RangeMiniChip(
                                    label = "40–90m",
                                    accent = Color(0xFFC85500),
                                    onClick = { onSelectMode(MeasurementMode.OPTION_B) },
                                )
                                RangeMiniChip(
                                    label = ">90m",
                                    accent = Color(0xFF1565A8),
                                    onClick = { onSelectMode(MeasurementMode.GPS) },
                                )
                            }
                        }
                    }
                }
            }

            // Section heading
            item {
                Text(
                    text = stringResource(R.string.home_section_modes),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            // Option A Card (2–50m)
            item {
                MeasurementModeCard(
                    mode = MeasurementMode.OPTION_A,
                    icon = Icons.Rounded.CameraAlt,
                    description = stringResource(R.string.mode_a_subtitle),
                    methodTag = "Kunci Target Tembok / Pohon",
                    isRecommended = recommendedMode == MeasurementMode.OPTION_A,
                    onClick = { onSelectMode(MeasurementMode.OPTION_A) },
                    testTag = "mode_option_a_card",
                )
            }

            // Option B Card (40–90m)
            item {
                MeasurementModeCard(
                    mode = MeasurementMode.OPTION_B,
                    icon = Icons.Rounded.Straighten,
                    description = stringResource(R.string.mode_b_subtitle),
                    methodTag = "Rangefinder + Sudut Elevasi",
                    isRecommended = recommendedMode == MeasurementMode.OPTION_B,
                    onClick = { onSelectMode(MeasurementMode.OPTION_B) },
                    testTag = "mode_option_b_card",
                )
            }

            // Option C Card (>90m Peta Satelit)
            item {
                MeasurementModeCard(
                    mode = MeasurementMode.GPS,
                    icon = Icons.Rounded.GpsFixed,
                    description = stringResource(R.string.mode_gps_subtitle),
                    methodTag = "Peta Satelit Interaktif",
                    isRecommended = recommendedMode == MeasurementMode.GPS,
                    onClick = { onSelectMode(MeasurementMode.GPS) },
                    testTag = "mode_gps_card",
                )
            }

            // Interactive Distance Recommender Helper
            item {
                val animatedAccent by animateColorAsState(
                    targetValue = recommendedColors.accent,
                    label = "recommender_accent",
                )
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_helper_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.home_helper_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = recommendedColors.container,
                            ) {
                                Text(
                                    text = "≈ ${DistanceMath.formatDistance(estimatedDistance.toDouble(), unit)}",
                                    style = ReadoutMediumStyle,
                                    color = recommendedColors.onContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }

                        Slider(
                            value = estimatedDistance,
                            onValueChange = { estimatedDistance = it },
                            valueRange = 2f..300f,
                            colors = SliderDefaults.colors(
                                thumbColor = animatedAccent,
                                activeTrackColor = animatedAccent,
                            ),
                            modifier = Modifier.testTag("distance_recommender_slider"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            QuickPresetChip("15 m", estimatedDistance <= 45f) {
                                estimatedDistance = 15f
                            }
                            QuickPresetChip("65 m", estimatedDistance > 45f && estimatedDistance <= 90f) {
                                estimatedDistance = 65f
                            }
                            QuickPresetChip("250 m", estimatedDistance > 90f) {
                                estimatedDistance = 250f
                            }
                        }

                        Button(
                            onClick = { onSelectMode(recommendedMode) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("use_recommended_mode_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = animatedAccent),
                        ) {
                            Text(
                                text = "Buka ${recommendedMode.badge} · ${recommendedMode.title}",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Latest Measurement Card
            if (lastMeasurement != null) {
                item {
                    val accent = modeAccentColors(lastMeasurement.mode)
                    Surface(
                        onClick = onOpenHistory,
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("last_measurement_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accent.container),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = accent.accent,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_last_measurement),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = lastMeasurement.note,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = formatTimestamp(lastMeasurement.timestampMillis),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = DistanceMath.formatDistance(
                                        lastMeasurement.distanceMeters,
                                        unit,
                                    ),
                                    style = ReadoutMediumStyle,
                                    color = accent.accent,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                ModePill(mode = lastMeasurement.mode)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun RangeMiniChip(
    label: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = Color(0xEBFFFFFF),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun QuickPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier.height(48.dp),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = ReadoutMediumStyle,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun MeasurementModeCard(
    mode: MeasurementMode,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    methodTag: String,
    isRecommended: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val colors = modeAccentColors(mode)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isRecommended) 1.5.dp else 1.dp,
            color = if (isRecommended) colors.accent else MaterialTheme.colorScheme.outlineVariant,
        ),
        tonalElevation = if (isRecommended) 2.dp else 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(28.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ModePill(mode = mode, showRange = true)
                    if (isRecommended) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.accent,
                        ) {
                            Text(
                                text = "Cocok",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = mode.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = methodTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = stringResource(R.string.home_start_cta),
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
