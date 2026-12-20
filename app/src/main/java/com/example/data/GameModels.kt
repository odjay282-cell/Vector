package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CarArchetype {
    SEDAN,       // BMW M5 CS style
    HOT_HATCH,   // Swift RS Turbo style
    CLASSIC_BOX, // Maruti 800 Classic style
    HATCH_AERO,  // Baleno Aero GT style
    GT_COUPE,    // Track GT3 style
    RALLY_SEDAN  // AWD Rally Turbo style
}

enum class GameMode(val title: String, val subtitle: String) {
    RACE("Circuit Race", "Battle 3 AI or live rivals"),
    TIME_ATTACK("Time Attack", "Chase gold lap records"),
    DRIFT("Drift Zone", "Chain massive slip angles"),
    FREE_ROAM("Free Roam", "Cruise, gears & interior view")
}

enum class CameraMode(val label: String) {
    CHASE("Chase"),
    COCKPIT("Cockpit"),
    HOOD("Hood"),
    ORBIT("Orbit"),
    TOP("Top");

    fun next(): CameraMode {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }
}

enum class TransmissionMode(val label: String) {
    MANUAL("Manual"),
    AUTO("Auto")
}

data class CarSpec(
    val id: String,
    val name: String,
    val brandTag: String,
    val carClass: String,
    val archetype: CarArchetype,
    val defaultColorHex: String,
    val priceCredits: Int,
    val horsepower: Int,
    val topSpeedKmh: Int,
    val maxRpm: Int,
    val redlineRpm: Int,
    val gearRatios: FloatArray, // forward gears 1..N
    val accelerationPower: Float,
    val grip: Float,
    val driftFactor: Float,
    val weightKg: Int,
    val drivetrain: String,
    val lengthM: Float,
    val widthM: Float,
    val heightM: Float,
    val description: String
)

data class TrackSpec(
    val id: String,
    val name: String,
    val region: String,
    val difficulty: String,
    val lapLengthKm: Float,
    val surfaceGrip: Float, // 1.0 dry, 0.86 wet, 0.72 snow
    val skyTopColor: Long,
    val skyHorizonColor: Long,
    val fogColor: Long,
    val groundColor: Long,
    val asphaltColor: Long,
    val shoulderColor: Long,
    val sunDirX: Float,
    val sunDirY: Float,
    val sunDirZ: Float,
    val ambientStrength: Float,
    val nightLights: Boolean,
    val trackSeed: Int,
    val trackRadius: Float,
    val defaultLaps: Int
)

data class LevelSpec(
    val index: Int,
    val title: String,
    val mapId: String,
    val gameMode: GameMode,
    val laps: Int,
    val targetTimeMs: Long,
    val targetDriftScore: Int,
    val rewardCredits: Int,
    val aiDifficulty: Float
)

object CarCatalog {
    val paintSwatches: List<String> = listOf(
        "#1E5BFF", // Sapphire Blue
        "#E52D3F", // Rally Crimson
        "#F2F4F8", // Pearl White
        "#101722", // Obsidian Black
        "#FF8A1E", // Sunset Orange
        "#00C9B8", // Cyber Teal
        "#FFD12A", // Track Yellow
        "#7E8A9C"  // Titanium Silver
    )

    val all: List<CarSpec> = listOf(
        CarSpec(
            id = "m5_cs",
            name = "Valkyrie M5 CS",
            brandTag = "M-SERIES STYLE",
            carClass = "S",
            archetype = CarArchetype.SEDAN,
            defaultColorHex = "#1E5BFF",
            priceCredits = 0,
            horsepower = 627,
            topSpeedKmh = 305,
            maxRpm = 7600,
            redlineRpm = 7000,
            gearRatios = floatArrayOf(3.8f, 2.5f, 1.85f, 1.42f, 1.15f, 0.94f, 0.78f),
            accelerationPower = 1.28f,
            grip = 1.05f,
            driftFactor = 0.88f,
            weightKg = 1865,
            drivetrain = "AWD",
            lengthM = 4.96f,
            widthM = 1.92f,
            heightM = 1.44f,
            description = "Twin-turbo V8 executive monster with 7-speed gearbox, quad LEDs, and sculpted carbon cockpit."
        ),
        CarSpec(
            id = "swift_rs",
            name = "Swift RS Turbo",
            brandTag = "HOT HATCH",
            carClass = "B",
            archetype = CarArchetype.HOT_HATCH,
            defaultColorHex = "#E52D3F",
            priceCredits = 0,
            horsepower = 148,
            topSpeedKmh = 218,
            maxRpm = 6800,
            redlineRpm = 6200,
            gearRatios = floatArrayOf(3.6f, 2.25f, 1.62f, 1.24f, 0.98f, 0.82f),
            accelerationPower = 0.92f,
            grip = 1.08f,
            driftFactor = 0.76f,
            weightKg = 980,
            drivetrain = "FWD",
            lengthM = 3.89f,
            widthM = 1.75f,
            heightM = 1.49f,
            description = "Agile featherweight hatchback tuned for tight mountain hairpins and crisp 6-speed manual shifts."
        ),
        CarSpec(
            id = "city_800",
            name = "Maruti 800 Classic",
            brandTag = "CITY ICON",
            carClass = "D",
            archetype = CarArchetype.CLASSIC_BOX,
            defaultColorHex = "#F2F4F8",
            priceCredits = 0,
            horsepower = 48,
            topSpeedKmh = 148,
            maxRpm = 6200,
            redlineRpm = 5600,
            gearRatios = floatArrayOf(3.5f, 2.15f, 1.52f, 1.12f, 0.88f),
            accelerationPower = 0.62f,
            grip = 0.96f,
            driftFactor = 0.65f,
            weightKg = 660,
            drivetrain = "FWD",
            lengthM = 3.34f,
            widthM = 1.52f,
            heightM = 1.42f,
            description = "Beloved retro boxy commuter with upright cabin glass, nostalgic 5-speed stick, and pure joy."
        ),
        CarSpec(
            id = "baleno_gt",
            name = "Baleno Aero GT",
            brandTag = "TOURING HATCH",
            carClass = "C",
            archetype = CarArchetype.HATCH_AERO,
            defaultColorHex = "#7E8A9C",
            priceCredits = 12000,
            horsepower = 122,
            topSpeedKmh = 198,
            maxRpm = 6500,
            redlineRpm = 6000,
            gearRatios = floatArrayOf(3.55f, 2.2f, 1.58f, 1.18f, 0.90f),
            accelerationPower = 0.84f,
            grip = 1.02f,
            driftFactor = 0.72f,
            weightKg = 960,
            drivetrain = "FWD",
            lengthM = 3.99f,
            widthM = 1.77f,
            heightM = 1.48f,
            description = "Sleek everyday grand-tour hatch with low aero nose, digital cockpit bar, and smooth highway poise."
        ),
        CarSpec(
            id = "rally_x",
            name = "Strada Rally X",
            brandTag = "RALLY AWD",
            carClass = "A",
            archetype = CarArchetype.RALLY_SEDAN,
            defaultColorHex = "#00C9B8",
            priceCredits = 20000,
            horsepower = 335,
            topSpeedKmh = 268,
            maxRpm = 7200,
            redlineRpm = 6700,
            gearRatios = floatArrayOf(3.75f, 2.42f, 1.76f, 1.34f, 1.06f, 0.86f),
            accelerationPower = 1.14f,
            grip = 1.16f,
            driftFactor = 0.96f,
            weightKg = 1390,
            drivetrain = "AWD",
            lengthM = 4.42f,
            widthM = 1.84f,
            heightM = 1.46f,
            description = "Homologation tarmac weapon with wide fender arches, roof scoop, tall rear wing, and endless grip."
        ),
        CarSpec(
            id = "apex_gt",
            name = "Apex GT3 Coupe",
            brandTag = "TRACK SPECIAL",
            carClass = "S+",
            archetype = CarArchetype.GT_COUPE,
            defaultColorHex = "#FF8A1E",
            priceCredits = 28000,
            horsepower = 590,
            topSpeedKmh = 332,
            maxRpm = 8800,
            redlineRpm = 8300,
            gearRatios = floatArrayOf(3.9f, 2.6f, 1.92f, 1.48f, 1.18f, 0.96f, 0.80f),
            accelerationPower = 1.42f,
            grip = 1.22f,
            driftFactor = 0.94f,
            weightKg = 1430,
            drivetrain = "RWD",
            lengthM = 4.62f,
            widthM = 1.98f,
            heightM = 1.28f,
            description = "Low-slung motorsport coupe with towering swan-neck wing, blistering 8800 RPM flat-out pace."
        )
    )

    fun byId(id: String): CarSpec = all.firstOrNull { it.id == id } ?: all.first()
}

object TrackCatalog {
    val all: List<TrackSpec> = listOf(
        TrackSpec(
            id = "coastal",
            name = "Coastal Highway",
            region = "Amalfi Cliffs",
            difficulty = "Easy",
            lapLengthKm = 2.4f,
            surfaceGrip = 1.0f,
            skyTopColor = 0xFF1A3A6E,
            skyHorizonColor = 0xFFF29B5E,
            fogColor = 0xFFD9986E,
            groundColor = 0xFF165B7A,
            asphaltColor = 0xFF282D37,
            shoulderColor = 0xFF6B5C49,
            sunDirX = 0.55f, sunDirY = 0.35f, sunDirZ = 0.75f,
            ambientStrength = 0.48f,
            nightLights = false,
            trackSeed = 1,
            trackRadius = 210f,
            defaultLaps = 2
        ),
        TrackSpec(
            id = "city_night",
            name = "City Night Circuit",
            region = "Neon Bay",
            difficulty = "Medium",
            lapLengthKm = 2.7f,
            surfaceGrip = 0.88f,
            skyTopColor = 0xFF050A18,
            skyHorizonColor = 0xFF14284B,
            fogColor = 0xFF10203D,
            groundColor = 0xFF121826,
            asphaltColor = 0xFF1A1F2B,
            shoulderColor = 0xFF263042,
            sunDirX = -0.3f, sunDirY = 0.7f, sunDirZ = 0.5f,
            ambientStrength = 0.34f,
            nightLights = true,
            trackSeed = 2,
            trackRadius = 230f,
            defaultLaps = 2
        ),
        TrackSpec(
            id = "mountain",
            name = "Mountain Touge",
            region = "Dolomite Pass",
            difficulty = "Hard",
            lapLengthKm = 2.9f,
            surfaceGrip = 0.96f,
            skyTopColor = 0xFF1F2248,
            skyHorizonColor = 0xFFD87368,
            fogColor = 0xFF7D5D73,
            groundColor = 0xFF233A29,
            asphaltColor = 0xFF2C3038,
            shoulderColor = 0xFF565A52,
            sunDirX = -0.6f, sunDirY = 0.38f, sunDirZ = 0.65f,
            ambientStrength = 0.42f,
            nightLights = false,
            trackSeed = 3,
            trackRadius = 245f,
            defaultLaps = 2
        ),
        TrackSpec(
            id = "desert",
            name = "Desert Canyon",
            region = "Red Rock Valley",
            difficulty = "Medium",
            lapLengthKm = 3.1f,
            surfaceGrip = 0.94f,
            skyTopColor = 0xFF26629B,
            skyHorizonColor = 0xFFF4B879,
            fogColor = 0xFFDC9C6A,
            groundColor = 0xFFB56E42,
            asphaltColor = 0xFF33302E,
            shoulderColor = 0xFFC5824E,
            sunDirX = 0.4f, sunDirY = 0.68f, sunDirZ = 0.55f,
            ambientStrength = 0.52f,
            nightLights = false,
            trackSeed = 4,
            trackRadius = 265f,
            defaultLaps = 2
        ),
        TrackSpec(
            id = "circuit",
            name = "Grand Prix Park",
            region = "Apex Speedway",
            difficulty = "Medium",
            lapLengthKm = 2.6f,
            surfaceGrip = 1.06f,
            skyTopColor = 0xFF205CA8,
            skyHorizonColor = 0xFF9AC9EE,
            fogColor = 0xFF8AB5DB,
            groundColor = 0xFF2B6032,
            asphaltColor = 0xFF262B33,
            shoulderColor = 0xFF427A3E,
            sunDirX = 0.35f, sunDirY = 0.8f, sunDirZ = 0.4f,
            ambientStrength = 0.55f,
            nightLights = false,
            trackSeed = 5,
            trackRadius = 225f,
            defaultLaps = 3
        ),
        TrackSpec(
            id = "snow_pass",
            name = "Alpine Snow Pass",
            region = "Glacier Ridge",
            difficulty = "Pro",
            lapLengthKm = 2.8f,
            surfaceGrip = 0.76f,
            skyTopColor = 0xFF233A5C,
            skyHorizonColor = 0xFFB9D4EA,
            fogColor = 0xFFA2BED6,
            groundColor = 0xFFD9E6F2,
            asphaltColor = 0xFF3B4352,
            shoulderColor = 0xFFBFD0E0,
            sunDirX = 0.5f, sunDirY = 0.55f, sunDirZ = 0.65f,
            ambientStrength = 0.58f,
            nightLights = false,
            trackSeed = 6,
            trackRadius = 235f,
            defaultLaps = 2
        )
    )

    fun byId(id: String): TrackSpec = all.firstOrNull { it.id == id } ?: all.first()
}

object LevelCatalog {
    val all: List<LevelSpec> = listOf(
        LevelSpec(1, "Coastal Warmup", "coastal", GameMode.RACE, 1, 58_000, 0, 2500, 0.62f),
        LevelSpec(2, "Golden Lap", "coastal", GameMode.TIME_ATTACK, 1, 48_000, 0, 3000, 0.7f),
        LevelSpec(3, "Sunset Drift", "coastal", GameMode.DRIFT, 1, 75_000, 1200, 3500, 0.7f),
        LevelSpec(4, "Midnight Sprint", "city_night", GameMode.RACE, 2, 105_000, 0, 4200, 0.72f),
        LevelSpec(5, "Neon Time Trial", "city_night", GameMode.TIME_ATTACK, 1, 52_000, 0, 4500, 0.78f),
        LevelSpec(6, "Wet Street Drift", "city_night", GameMode.DRIFT, 1, 80_000, 2000, 5000, 0.78f),
        LevelSpec(7, "Touge Showdown", "mountain", GameMode.RACE, 2, 118_000, 0, 5600, 0.80f),
        LevelSpec(8, "Hairpin Mastery", "mountain", GameMode.DRIFT, 1, 85_000, 2600, 6200, 0.84f),
        LevelSpec(9, "Red Rock Dash", "desert", GameMode.TIME_ATTACK, 1, 49_000, 0, 6800, 0.86f),
        LevelSpec(10, "Canyon Thunder", "desert", GameMode.RACE, 2, 108_000, 0, 7500, 0.88f),
        LevelSpec(11, "Speedway Finals", "circuit", GameMode.RACE, 3, 150_000, 0, 9000, 0.92f),
        LevelSpec(12, "Glacier Legend", "snow_pass", GameMode.RACE, 2, 122_000, 0, 12000, 0.96f)
    )
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Driver",
    val selectedCarId: String = "m5_cs",
    val carColorHex: String = "#1E5BFF",
    val credits: Long = 10000L,
    val unlockedCarIds: List<String> = listOf("city_800", "swift_rs", "m5_cs"),
    val completedLevels: Long = 0L,
    val totalWins: Long = 0L,
    val totalDistanceKm: Double = 0.0,
    val bestLapMs: Long = 0L,
    val transmissionMode: String = TransmissionMode.MANUAL.name,
    val cameraMode: String = CameraMode.CHASE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RaceRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostUserId: String = "",
    val hostName: String = "",
    val mapId: String = "coastal",
    val gameMode: String = GameMode.RACE.name,
    val laps: Long = 2L,
    val status: String = "WAITING",
    val memberUids: List<String> = emptyList(),
    val maxPlayers: Long = 4L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RacerState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Racer",
    val carId: String = "m5_cs",
    val carColorHex: String = "#1E5BFF",
    val memberUids: List<String> = emptyList(),
    val posX: Double = 0.0,
    val posZ: Double = 0.0,
    val headingDeg: Double = 0.0,
    val speedKmh: Double = 0.0,
    val gear: Long = 1L,
    val progress: Double = 0.0,
    val finished: Boolean = false,
    val finishTimeMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Driver",
    val carId: String = "m5_cs",
    val carName: String = "Valkyrie M5 CS",
    val mapId: String = "coastal",
    val gameMode: String = GameMode.RACE.name,
    val lapTimeMs: Long = 0L,
    val topSpeedKmh: Long = 0L,
    val score: Long = 0L,
    val publicEntry: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)
