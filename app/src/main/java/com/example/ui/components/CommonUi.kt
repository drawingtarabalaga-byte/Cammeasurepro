package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DistanceUnit
import com.example.data.MeasurementMode
import com.example.data.MeasurementRecord
import com.example.sensor.DistanceMath
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDarkContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ReadoutLargeStyle
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkyDarkContainer
import com.example.ui.theme.SkyOnContainer
import com.example.ui.theme.SkyTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ModeAccentColors(
    val accent: Color,
    val container: Color,
    val onContainer: Color,
)

@Composable
fun modeAccentColors(mode: MeasurementMode, forceDark: Boolean = false): ModeAccentColors {
    val isDark = forceDark || isSystemInDarkTheme()
    return when (mode) {
        MeasurementMode.OPTION_A -> if (isDark) {
            ModeAccentColors(EmeraldBright, EmeraldDarkContainer, EmeraldContainer)
        } else {
            ModeAccentColors(EmeraldPrimary, EmeraldContainer, EmeraldOnContainer)
        }

        MeasurementMode.OPTION_B -> if (isDark) {
            ModeAccentColors(AmberBright, AmberDarkContainer, AmberContainer)
        } else {
            ModeAccentColors(AmberSecondary, AmberContainer, AmberOnContainer)
        }

        MeasurementMode.GPS -> if (isDark) {
            ModeAccentColors(SkyBright, SkyDarkContainer, SkyContainer)
        } else {
            ModeAccentColors(SkyTertiary, SkyContainer, SkyOnContainer)
        }
    }
}

fun modeIcon(mode: MeasurementMode): ImageVector = when (mode) {
    MeasurementMode.OPTION_A -> Icons.Rounded.CameraAlt
    MeasurementMode.OPTION_B -> Icons.Rounded.Straighten
    MeasurementMode.GPS -> Icons.Rounded.GpsFixed
}

@Composable
fun ModePill(
    mode: MeasurementMode,
    modifier: Modifier = Modifier,
    showRange: Boolean = false,
    forceDark: Boolean = false,
) {
    val colors = modeAccentColors(mode, forceDark = forceDark)
    Surface(
        modifier = modifier,
        color = colors.container,
        shape = RoundedCornerShape(999.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
            )
            Text(
                text = if (showRange) "${mode.badge} · ${mode.rangeLabel}" else mode.badge,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onContainer,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun PermissionGateScreen(
    icon: ImageVector,
    title: String,
    description: String,
    mode: MeasurementMode,
    isPermanentlyDenied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = modeAccentColors(mode)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("permission_back_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(colors.container),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(34.dp),
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                ModePill(mode = mode, showRange = true)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = if (isPermanentlyDenied) onOpenSettings else onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("grant_permission_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                ) {
                    Text(
                        text = if (isPermanentlyDenied) {
                            stringResource(R.string.action_open_settings)
                        } else {
                            stringResource(R.string.action_grant_permission)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(text = stringResource(R.string.action_back))
                }
            }
        }
        Spacer(modifier = Modifier.weight(1.3f))
    }
}

@Composable
fun SaveMeasurementDialog(
    mode: MeasurementMode,
    distanceMeters: Double,
    unit: DistanceUnit,
    detailSummary: String,
    onDismiss: () -> Unit,
    onConfirm: (note: String) -> Unit,
) {
    var note by remember { mutableStateOf("") }
    val (valueText, unitText) = DistanceMath.formatDistanceValueAndUnit(distanceMeters, unit)
    val colors = modeAccentColors(mode)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ModePill(mode = mode)
                Text(
                    text = "Simpan Pengukuran",
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.container,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = valueText,
                                style = ReadoutLargeStyle,
                                color = colors.onContainer,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = unitText,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onContainer.copy(alpha = 0.8f),
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = detailSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onContainer.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 60) note = it },
                    label = { Text(stringResource(R.string.label_note_optional)) },
                    placeholder = { Text(stringResource(R.string.label_note_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_note_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(note) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier.testTag("confirm_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    context.startActivity(intent)
}

fun openLocationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

fun shareMeasurement(context: Context, record: MeasurementRecord, unit: DistanceUnit) {
    val formatted = DistanceMath.formatDistance(record.distanceMeters, unit)
    val dateStr = formatTimestamp(record.timestampMillis)
    val body = buildString {
        appendLine("📏 JarakPro — Hasil Pengukuran")
        appendLine("Judul: ${record.note}")
        appendLine("Metode: ${record.mode.badge} (${record.mode.title})")
        appendLine("Jarak: $formatted")
        appendLine("Detail: ${record.detailSummary}")
        if (record.latitudeA != null && record.longitudeA != null) {
            appendLine(
                "Titik A: ${DistanceMath.formatCoordinate(record.latitudeA)}, " +
                    DistanceMath.formatCoordinate(record.longitudeA),
            )
        }
        if (record.latitudeB != null && record.longitudeB != null) {
            appendLine(
                "Titik B: ${DistanceMath.formatCoordinate(record.latitudeB)}, " +
                    DistanceMath.formatCoordinate(record.longitudeB),
            )
        }
        append("Waktu: $dateStr")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(intent, "Bagikan Hasil Pengukuran"))
}

fun formatTimestamp(timestampMillis: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.forLanguageTag("id-ID"))
    return formatter.format(Date(timestampMillis))
}
