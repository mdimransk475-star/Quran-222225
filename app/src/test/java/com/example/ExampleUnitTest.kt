package com.example

import com.example.audio.AmbientIconCatalog
import com.example.data.AppLanguage
import com.example.data.DefaultReciters
import com.example.data.SakinahThemeMode
import com.example.ui.theme.paletteFor
import com.example.ui.theme.stringsFor
import java.io.File
import org.junit.Assert.*
import org.junit.Test

/**
 * Local unit tests verifying core project, manifest, catalog, theme, and localization invariants.
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun manifest_declares_valid_main_launcher_category() {
    val manifest = listOf(
      File("src/main/AndroidManifest.xml"),
      File("app/src/main/AndroidManifest.xml")
    ).first { it.exists() }.readText()

    assertTrue("Manifest must declare MAIN action", manifest.contains("android.intent.action.MAIN"))
    assertTrue("Manifest must declare category.LAUNCHER", manifest.contains("android.intent.category.LAUNCHER"))
    assertFalse("Manifest must not use invalid action.LAUNCHER", manifest.contains("android.intent.action.LAUNCHER"))
    assertTrue("MainActivity must be exported", manifest.contains("android:exported=\"true\""))
  }

  @Test
  fun ambient_icon_catalog_has_at_least_32_icons_and_fallbacks() {
    assertTrue("Should provide 32+ ambient icons", AmbientIconCatalog.allIcons.size >= 32)
    assertEquals("Volume2", AmbientIconCatalog.resolveOption(null).key)
    assertEquals("CloudRain", AmbientIconCatalog.resolveOption("cloudrain").key)
    assertEquals("Landmark", AmbientIconCatalog.resolveOption("Landmark").key)
  }

  @Test
  fun smoked_glass_theme_and_languages_resolve_cleanly() {
    val smoked = SakinahThemeMode.fromId("smoked_glass")
    assertEquals(SakinahThemeMode.MACOS_SMOKED_GLASS, smoked)
    val palette = paletteFor(smoked)
    assertTrue(palette.isSmokedGlass)
    assertTrue(palette.isDark)

    assertEquals("Settings", stringsFor(AppLanguage.ENGLISH).settingsTitle)
    assertEquals("সেটিংস", stringsFor(AppLanguage.BENGALI).settingsTitle)
    assertEquals("الإعدادات", stringsFor(AppLanguage.ARABIC).settingsTitle)
  }

  @Test
  fun seeded_reciters_and_mp3quran_servers_are_preserved() {
    assertTrue("Seeded reciters preserved", DefaultReciters.seededReciters.size >= 8)
    assertTrue(
      DefaultReciters.seededReciters.any { it.serverBaseUrl.contains("mp3quran.net") }
    )
  }
}
