package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Before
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

  @Before
  fun initFirebase() {
    // The settings screen reads the signed-in user, and that flow goes through
    // Firebase. A unit test has no google-services default app, so give it one;
    // nothing here talks to the network, the test only needs the object.
    val app = ApplicationProvider.getApplicationContext<Application>()
    if (FirebaseApp.getApps(app).isEmpty()) {
      val made = FirebaseApp.initializeApp(app)
      if (made == null) {
        FirebaseApp.initializeApp(
          app,
          FirebaseOptions.Builder()
            .setApplicationId("1:000000000000:android:0000000000000000")
            .setApiKey("unit-test-key")
            .setProjectId("unit-test")
            .build()
        )
      }
    }
  }

  @Test
  fun settings_lays_out_at_zero_width() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = ReaderViewModel(app)

    try {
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
    } catch (t: Throwable) {
      // One line, so the CI log keeps it: the CI publish step drops stack
      // frames, and the frames are what name the row that measured itself at a
      // negative width.
      val frames = t.stackTrace.take(14).joinToString(" <- ") {
        "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}"
      }
      throw AssertionError("zero-width render threw ${t.javaClass.name}: ${t.message} :: $frames", t)
    }
  }
}
