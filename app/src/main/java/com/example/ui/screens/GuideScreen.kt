package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DistanceUnit
import com.example.data.MeasurementMode
import com.example.data.UserPreferences
import com.example.sensor.DistanceMath
import com.example.ui.components.ModePill
import com.example.ui.components.modeAccentColors
import com.example.ui.theme.ReadoutMediumStyle

@Composable
fun GuideScreen(
    preferences: UserPreferences,
    onUnitSelected: (DistanceUnit) -> Unit,
    onEyeHeightChanged: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.guide_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Settings card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.guide_settings_section),
                            style = MaterialTheme.typography.titleLarge,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.guide_unit_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                DistanceUnit.entries.forEachIndexed { index, unitOption ->
                                    SegmentedButton(
                                        selected = preferences.unit == unitOption,
                                        onClick = { onUnitSelected(unitOption) },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = DistanceUnit.entries.size,
                                        ),
                                        modifier = Modifier.testTag("unit_option_${unitOption.name.lowercase()}"),
                                    ) {
                                        Text(unitOption.label)
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.guide_eye_height_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${DistanceMath.formatNumber(preferences.defaultEyeHeightMeters, 2)} m",
                                    style = ReadoutMediumStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = stringResource(R.string.guide_eye_height_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Slider(
                                value = preferences.defaultEyeHeightMeters.toFloat(),
                                onValueChange = { onEyeHeightChanged(it.toDouble()) },
                                valueRange = 0.8f..2.2f,
                                modifier = Modifier.testTag("guide_eye_height_slider"),
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.guide_tips_section),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            item {
                GuideModeCard(
                    mode = MeasurementMode.OPTION_A,
                    icon = Icons.Rounded.CameraAlt,
                    steps = listOf(
                        "Atur tinggi kamera dari tanah (umumnya tinggi badan dikurangi 12 cm).",
                        "Pilih jenis target (Tembok, Pohon, Tiang, dll.) di bagian atas layar.",
                        "Arahkan titik bidik ke dasar objek (2–50 m), lalu ketuk layar atau tekan Kunci Target.",
                        "Layar akan membekukan target & mengunci fokus agar Anda bisa menyimpan hasil dengan tenang.",
                    ),
                )
            }

            item {
                GuideModeCard(
                    mode = MeasurementMode.OPTION_B,
                    icon = Icons.Rounded.Straighten,
                    steps = listOf(
                        "Pilih tinggi objek referensi (Orang 1,7 m, Tembok 3 m, Pohon 8 m, atau Kustom).",
                        "Zoom ke objek (40–90 m) — kamera boleh dimiringkan ke atas seperti rangefinder.",
                        "Tekan Kunci Target untuk membekukan gambar & sudut elevasi.",
                        "Geser garis Atas & Bawah pada gambar diam agar pas dengan objek. Jarak miring, jarak datar, dan elevasi langsung tampil.",
                    ),
                )
            }

            item {
                GuideModeCard(
                    mode = MeasurementMode.GPS,
                    icon = Icons.Rounded.GpsFixed,
                    steps = listOf(
                        "Peta otomatis menampilkan citra satelit (bisa beralih ke Peta Jalan kapan saja).",
                        "Ketuk langsung titik di peta atau geser crosshair lalu tekan Tandai Titik A & Tambah Titik.",
                        "Mendukung banyak titik & jarak sangat jauh hingga ribuan kilometer seperti Google Maps.",
                        "Gunakan tombol GPS untuk memusatkan ke lokasi Anda atau tombol Koordinat untuk input manual.",
                    ),
                )
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun GuideModeCard(
    mode: MeasurementMode,
    icon: ImageVector,
    steps: List<String>,
) {
    val colors = modeAccentColors(mode)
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.container),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column {
                    ModePill(mode = mode, showRange = true)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = mode.title,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }

            steps.forEachIndexed { idx, step ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.container),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onContainer,
                        )
                    }
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
