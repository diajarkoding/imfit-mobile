package com.diajarkoding.imfit.presentation.ui.auth

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.diajarkoding.imfit.theme.IMFITTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Synthetic preferences only; no persistence, account or device-setting changes. */
class AuthPreferencesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun compactTrackFitsTheThumbAndKeepsAccessibleTargetsAt320AndLargeFont() {
        val dark = mutableStateOf(false)
        val indonesian = mutableStateOf(true)
        val fontScale = mutableStateOf(1f)
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale.value)) {
                IMFITTheme(darkTheme = dark.value) {
                    Box(Modifier.width(320.dp)) {
                        AuthPreferences(dark.value, indonesian.value, {}, {})
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            for (isIndonesian in listOf(true, false)) {
                for (scale in listOf(1f, 1.5f)) {
                    rule.runOnIdle { dark.value = isDark; indonesian.value = isIndonesian; fontScale.value = scale }
                    rule.onNodeWithTag("auth_language_track", useUnmergedTree = true)
                        .assertWidthIsEqualTo(66.dp).assertHeightIsEqualTo(36.dp)
                    rule.onNodeWithTag("auth_theme_track", useUnmergedTree = true)
                        .assertWidthIsEqualTo(66.dp).assertHeightIsEqualTo(36.dp)
                    for (tag in listOf("auth_language", "auth_theme")) {
                        rule.onNodeWithTag(tag).assertIsDisplayed()
                            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                    }
                    if (isIndonesian) rule.onNodeWithTag("auth_language").assertIsOff()
                    else rule.onNodeWithTag("auth_language").assertIsOn()
                    if (isDark) rule.onNodeWithTag("auth_theme").assertIsOn()
                    else rule.onNodeWithTag("auth_theme").assertIsOff()
                }
            }
        }
    }

    @Test fun languageAndThemeSwitchesToggleOnTap() {
        val indonesian = mutableStateOf(true)
        val dark = mutableStateOf(false)
        var languageCalls = 0
        var themeCalls = 0
        rule.setContent {
            IMFITTheme {
                AuthPreferences(
                    dark.value, indonesian.value,
                    { themeCalls++; dark.value = !dark.value },
                    { languageCalls++; indonesian.value = !indonesian.value }
                )
            }
        }
        rule.onNodeWithTag("auth_language").performClick().assertIsOn()
        rule.onNodeWithTag("auth_language").performClick().assertIsOff()
        rule.onNodeWithTag("auth_theme").performClick().assertIsOn()
        rule.runOnIdle {
            assertEquals(2, languageCalls)
            assertEquals(1, themeCalls)
        }
    }
}
