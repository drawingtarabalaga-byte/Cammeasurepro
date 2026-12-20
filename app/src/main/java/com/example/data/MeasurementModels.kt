package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MeasurementMode(
    val code: String,
    val badge: String,
    val title: String,
    val rangeLabel: String,
    val shortDesc: String,
) {
    OPTION_A(
        code = "OPTION_A",
        badge = "Opsi A",
        title = "Kamera Sudut",
        rangeLabel = "10 – 50 m",
        shortDesc = "Sudut kemiringan kamera & tinggi mata",
    ),
    OPTION_B(
        code = "OPTION_B",
        badge = "Opsi B",
        title = "Kamera Stadia",
        rangeLabel = "50 – 100 m",
        shortDesc = "Zoom optik & skala tinggi objek referensi",
    ),
    GPS(
        code = "GPS",
        badge = "GPS",
        title = "Titik ke Titik GPS",
        rangeLabel = "> 100 m",
        shortDesc = "Koordinat satelit Titik A ke Titik B",
    );

    companion object {
        fun fromCode(code: String): MeasurementMode =
            entries.firstOrNull { it.code == code } ?: OPTION_A
    }
}

enum class DistanceUnit(val symbol: String, val label: String) {
    METER("m", "Meter (m)"),
    FEET("ft", "Kaki (ft)");

    companion object {
        fun fromName(name: String?): DistanceUnit =
            entries.firstOrNull { it.name == name } ?: METER
    }
}

data class ReferenceObject(
    val id: String,
    val label: String,
    val heightMeters: Double,
) {
    companion object {
        val presets: List<ReferenceObject> = listOf(
            ReferenceObject("person", "Orang", 1.70),
            ReferenceObject("door", "Pintu", 2.00),
            ReferenceObject("car", "Mobil", 1.50),
            ReferenceObject("sign", "Rambu", 2.50),
            ReferenceObject("floor", "1 Lantai", 3.50),
            ReferenceObject("pole", "Tiang", 9.00),
        )
    }
}

data class GpsPoint(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double? = null,
    val accuracyMeters: Float? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "measurements")
data class MeasurementRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val modeCode: String,
    val distanceMeters: Double,
    val note: String,
    val detailSummary: String,
    val latitudeA: Double? = null,
    val longitudeA: Double? = null,
    val latitudeB: Double? = null,
    val longitudeB: Double? = null,
    val bearingDeg: Double? = null,
    val elevationDeltaMeters: Double? = null,
    val accuracyMeters: Float? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
) {
    val mode: MeasurementMode
        get() = MeasurementMode.fromCode(modeCode)
}
