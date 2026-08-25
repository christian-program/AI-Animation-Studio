package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.MotionPreset
import com.example.data.model.StudioStylePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `verify app name resource`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("AI Animation Studio", appName)
  }

  @Test
  fun `verify motion presets exist`() {
    val presets = MotionPreset.entries
    assertEquals(6, presets.size)
    assertNotNull(MotionPreset.entries.find { it.displayName == "Cinematic Zoom" })
  }

  @Test
  fun `verify studio style presets exist`() {
    val styles = StudioStylePreset.entries
    assertEquals(5, styles.size)
    assertNotNull(StudioStylePreset.entries.find { it.id == "cyberpunk" })
  }
}

