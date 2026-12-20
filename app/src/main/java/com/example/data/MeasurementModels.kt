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
        rangeLabel = "2 – 50 m",
        shortDesc = "Kunci target tembok/pohon dengan sudut & fokus kamera",
    ),
    OPTION_B(
        code = "OPTION_B",
        badge = "Opsi B",
        title = "Rangefinder Kamera",
        rangeLabel = "40 – 90 m",
        shortDesc = "Kunci objek miring ke atas dengan zoom & skala optik",
    ),
    GPS(
        code = "GPS",
        badge = "Opsi C",
        title = "Peta Satelit",
        rangeLabel = "> 90 m",
        shortDesc = "Ukur titik ke titik jarak jauh di peta satelit",
    );

    companion object {
        fun fromCode(code: String): MeasurementMode =
            entries.firstOrNull { it.code == code } ?: OPTION_A
    }
}

enum class TargetCategory(val label: String) {
    WALL("Tembok"),
    TREE("Pohon"),
    POLE("Tiang"),
    BUILDING("Gedung"),
    DOOR("Pintu"),
    OTHER("Lainnya"),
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
            ReferenceObject("wall", "Tembok", 3.00),
            ReferenceObject("floor", "1 Lantai", 3.50),
            ReferenceObject("tree", "Pohon", 8.00),
            ReferenceObject("pole", "Tiang", 9.00),
            ReferenceObject("car", "Mobil", 1.50),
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
