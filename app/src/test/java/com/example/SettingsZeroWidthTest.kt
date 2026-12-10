package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.ui.SettingsScreen
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.ReaderViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The settings screen must lay out when its parent gives it no width.
 *
 * An activity recreation measures once before the window has a size, and in
 * that pass a material ListItem with a leading avatar and supporting text
 * asks its supporting content for its minimum intrinsic height at a negative
 * width. Compose throws "maxWidth(-242) must be >= than minWidth(0)" there.
 *
 * Zero width is the whole point of the test: at any normal width the layout is
 * fine, which is why the crash only ever showed once.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class SettingsZeroWidthTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun settings_lays_out_at_zero_width() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = ReaderViewModel(app)

    composeTestRule.setContent {
      CompositionLocalProvider(LocalIsDarkTheme provides false) {
        MyApplicationTheme(darkTheme = false) {
          Box(Modifier.width(0.dp)) {
            SettingsScreen(viewModel = viewModel)
          }
        }
      }
    }

    composeTestRule.waitForIdle()
  }
}
