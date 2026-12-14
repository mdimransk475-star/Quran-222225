package com.example

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `app name and launcher icon resolve cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Sakinah", context.getString(R.string.app_name))

    val iconDrawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
    assertNotNull("Launcher icon drawable should load", iconDrawable)
    assertTrue("Launcher icon width > 0", (iconDrawable?.intrinsicWidth ?: 0) > 0)

    val launchIntent = Intent(Intent.ACTION_MAIN).apply {
      addCategory(Intent.CATEGORY_LAUNCHER)
      setPackage(context.packageName)
    }
    val resolved = context.packageManager.queryIntentActivities(launchIntent, 0)
    assertTrue("MainActivity should resolve as LAUNCHER", resolved.isNotEmpty())
  }

  @Test
  fun `main activity launches without crash`() {
    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    assertNotNull(activity)
  }
}
