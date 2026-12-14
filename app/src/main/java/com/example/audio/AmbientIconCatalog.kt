package com.example.audio

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlutterDash
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.WindPower
import androidx.compose.ui.graphics.vector.ImageVector

enum class AmbientIconCategory(val title: String) {
    RAIN_WATER("Rain & Water"),
    SKY_NIGHT_WIND("Sky, Night & Wind"),
    NATURE_OUTDOORS("Nature & Outdoors"),
    PEACE_INDOOR_SLEEP("Peace, Indoor & Sleep")
}

data class AmbientIconOption(
    val key: String,
    val label: String,
    val category: AmbientIconCategory,
    val vector: ImageVector
)

object AmbientIconCatalog {

    val allIcons: List<AmbientIconOption> = listOf(
        // Rain & Water (7)
        AmbientIconOption("CloudRain", "Rain", AmbientIconCategory.RAIN_WATER, Icons.Rounded.WaterDrop),
        AmbientIconOption("CloudLightning", "Heavy Storm", AmbientIconCategory.RAIN_WATER, Icons.Rounded.Thunderstorm),
        AmbientIconOption("CloudDrizzle", "Drizzle", AmbientIconCategory.RAIN_WATER, Icons.Rounded.Grain),
        AmbientIconOption("Waves", "Ocean Waves", AmbientIconCategory.RAIN_WATER, Icons.Rounded.Waves),
        AmbientIconOption("Droplets", "Water Droplets", AmbientIconCategory.RAIN_WATER, Icons.Rounded.Opacity),
        AmbientIconOption("Droplet", "Waterfall / Stream", AmbientIconCategory.RAIN_WATER, Icons.Rounded.Water),
        AmbientIconOption("Umbrella", "Umbrella", AmbientIconCategory.RAIN_WATER, Icons.Rounded.Umbrella),

        // Sky, Night & Wind (9)
        AmbientIconOption("Wind", "Wind / Breeze", AmbientIconCategory.SKY_NIGHT_WIND, Icons.Rounded.Air),
        AmbientIconOption("Moon", "Crescent Moon", AmbientIconCategory.SKY_NIGHT_WIND, Icons.Rounded.Bedtime),
        AmbientIconOption("Sparkles", "Stars / Night", AmbientIconCategory.SKY_NIGHT_WIND, Icons.Rounded.AutoAwesome),
        AmbientIconOption("Star", "Star", AmbientIconCategory.SKY_NIGHT_WIND, Icons.Rounded.Star),
        AmbientIconOption("Cloud", "Cloudy Sky", AmbientIconCategory.SKY_NIGHT_WIND, Icons.Rounded.Cloud),
        AmbientIconOption("Sun", "Sun / Morning", AmbientIconCategory.SKY_NIGHT_WIND, Icons.Rounded.WbSunny),
        AmbientIconOption("Sunrise", "Sunrise", AmbientIconCategory.SKY_NIGHT_WIND, Icons.Rounded.WbTwilight),
        AmbientIconOption("Sunset", "Sunset", AmbientIconCategory.SKY_NIGHT_WIND, Icons.Rounded.BeachAccess),
        AmbientIconOption("Snowflake", "Snowflake / Winter", AmbientIconCategory.SKY_NIGHT_WIND, Icons.Rounded.AcUnit),

        // Nature & Outdoors (8)
        AmbientIconOption("Trees", "Forest / Trees", AmbientIconCategory.NATURE_OUTDOORS, Icons.Rounded.Park),
        AmbientIconOption("TreePine", "Pine Tree", AmbientIconCategory.NATURE_OUTDOORS, Icons.Rounded.Forest),
        AmbientIconOption("Leaf", "Rustling Leaves", AmbientIconCategory.NATURE_OUTDOORS, Icons.Rounded.Eco),
        AmbientIconOption("Flower2", "Flower / Meadow", AmbientIconCategory.NATURE_OUTDOORS, Icons.Rounded.LocalFlorist),
        AmbientIconOption("Bird", "Birds", AmbientIconCategory.NATURE_OUTDOORS, Icons.Rounded.FlutterDash),
        AmbientIconOption("Flame", "Campfire / Fire", AmbientIconCategory.NATURE_OUTDOORS, Icons.Rounded.LocalFireDepartment),
        AmbientIconOption("Mountain", "Mountain", AmbientIconCategory.NATURE_OUTDOORS, Icons.Rounded.Landscape),
        AmbientIconOption("Feather", "Feather", AmbientIconCategory.NATURE_OUTDOORS, Icons.Rounded.Create),

        // Peace, Indoor & Sleep (10)
        AmbientIconOption("Landmark", "Mosque / Spiritual", AmbientIconCategory.PEACE_INDOOR_SLEEP, Icons.Rounded.AccountBalance),
        AmbientIconOption("Lamp", "Lantern / Light", AmbientIconCategory.PEACE_INDOOR_SLEEP, Icons.Rounded.Lightbulb),
        AmbientIconOption("Heart", "Heart / Calm", AmbientIconCategory.PEACE_INDOOR_SLEEP, Icons.Rounded.Favorite),
        AmbientIconOption("AudioLines", "White Noise", AmbientIconCategory.PEACE_INDOOR_SLEEP, Icons.Rounded.GraphicEq),
        AmbientIconOption("Music", "Music / Chimes", AmbientIconCategory.PEACE_INDOOR_SLEEP, Icons.Rounded.MusicNote),
        AmbientIconOption("Coffee", "Cafe Ambience", AmbientIconCategory.PEACE_INDOOR_SLEEP, Icons.Rounded.Coffee),
        AmbientIconOption("Train", "Train / Journey", AmbientIconCategory.PEACE_INDOOR_SLEEP, Icons.Rounded.Train),
        AmbientIconOption("Fan", "Fan / Airflow", AmbientIconCategory.PEACE_INDOOR_SLEEP, Icons.Rounded.WindPower),
        AmbientIconOption("Clock", "Clock / Ticking", AmbientIconCategory.PEACE_INDOOR_SLEEP, Icons.Rounded.Schedule),
        AmbientIconOption("Volume2", "Volume", AmbientIconCategory.PEACE_INDOOR_SLEEP, Icons.AutoMirrored.Rounded.VolumeUp)
    )

    private val byKey: Map<String, AmbientIconOption> = allIcons.associateBy { it.key.lowercase() }

    fun resolveOption(iconName: String?): AmbientIconOption {
        val clean = iconName?.trim()?.lowercase()
        return (clean?.let { byKey[it] }) ?: byKey.getValue("volume2")
    }

    fun resolveIcon(iconName: String?): ImageVector = resolveOption(iconName).vector
}
