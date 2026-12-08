package io.github.uveshm003.anchor.feature.modes

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import io.github.uveshm003.anchor.core.data.platform.WifiConnection
import io.github.uveshm003.anchor.core.data.repository.InstalledApp
import io.github.uveshm003.anchor.core.designsystem.theme.AnchorTheme
import io.github.uveshm003.anchor.core.engine.ModeStatus
import io.github.uveshm003.anchor.core.engine.TriggerPermission
import io.github.uveshm003.anchor.core.engine.WaitReason
import io.github.uveshm003.anchor.core.model.Anchor
import io.github.uveshm003.anchor.core.model.AnchorId
import io.github.uveshm003.anchor.core.model.AnchorType
import io.github.uveshm003.anchor.core.model.AppPolicy
import io.github.uveshm003.anchor.core.model.ExitRule
import io.github.uveshm003.anchor.core.model.Mode
import io.github.uveshm003.anchor.core.model.ModeColor
import io.github.uveshm003.anchor.core.model.ModeIcon
import io.github.uveshm003.anchor.core.model.ModeId
import io.github.uveshm003.anchor.core.screenshottesting.ScreenshotDevice
import io.github.uveshm003.anchor.core.screenshottesting.ScreenshotRule
import io.github.uveshm003.anchor.core.screenshottesting.ScreenshotVariant
import io.github.uveshm003.anchor.feature.modes.editor.AppPickerScreen
import io.github.uveshm003.anchor.feature.modes.editor.AutomaticSection
import io.github.uveshm003.anchor.feature.modes.editor.LocationAccess
import io.github.uveshm003.anchor.feature.modes.editor.ModeDraft
import io.github.uveshm003.anchor.feature.modes.editor.ModeEditorActions
import io.github.uveshm003.anchor.feature.modes.editor.ModeEditorScreen
import io.github.uveshm003.anchor.feature.modes.editor.ModeEditorUiState
import io.github.uveshm003.anchor.feature.modes.editor.ScheduleDraft
import io.github.uveshm003.anchor.feature.modes.editor.WifiDraft
import io.github.uveshm003.anchor.feature.modes.list.ModesScreen
import io.github.uveshm003.anchor.feature.modes.list.ModesUiState
import io.github.uveshm003.anchor.feature.modes.templates.TemplateChooser
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner

@RunWith(ParameterizedRobolectricTestRunner::class)
class ModesScreenshotTest(private val variant: ScreenshotVariant) {
    @get:Rule
    val screenshot = ScreenshotRule(variant)

    private val modes = listOf(
        Mode(ModeId(1), "Deep Work", ModeIcon.Focus, ModeColor.Teal, 0, AppPolicy.BlockList(setOf("a", "b", "c"))),
        Mode(
            ModeId(2),
            "Study",
            ModeIcon.Study,
            ModeColor.Indigo,
            1,
            AppPolicy.AllowList(setOf("a")),
            exitRule = ExitRule.TimerEnds(45),
        ),
        Mode(ModeId(3), "Sleep", ModeIcon.Sleep, ModeColor.Purple, 2, AppPolicy.BlockList(setOf("a", "b"))),
    )

    private val editor = ModeEditorUiState(
        loading = false,
        isNew = false,
        draft = ModeDraft(
            "Deep Work",
            ModeIcon.Focus,
            ModeColor.Teal,
            packages = setOf("com.social", "com.video"),
            timerMinutes = 45,
        ),
        essentials = setOf("com.android.dialer"),
        apps = listOf(
            InstalledApp("com.maps", "Maps"),
            InstalledApp("com.android.dialer", "Phone"),
            InstalledApp("com.social", "Social"),
            InstalledApp("com.video", "Video"),
        ),
    )

    private fun capture(name: String, content: @androidx.compose.runtime.Composable () -> Unit) =
        screenshot.capture(name) { dark -> AnchorTheme(darkTheme = dark, dynamicColor = false) { content() } }

    @Test
    fun modesEmpty() = capture("modes_empty") { ModesScreen(ModesUiState(loading = false), {}, {}, {}, {}, {}) }

    @Test
    fun modesList() = capture("modes_list") {
        val statuses = mapOf(
            ModeId(1) to ModeStatus.Running,
            ModeId(2) to ModeStatus.Waiting(WaitReason.OtherMode("Deep Work")),
            ModeId(3) to ModeStatus.StartsAt(java.time.Instant.parse("2026-11-23T22:00:00Z")),
        )
        val missing = mapOf(ModeId(3) to setOf(TriggerPermission.ExactAlarm))
        val state = ModesUiState(loading = false, modes = modes, statuses = statuses, missing = missing)
        ModesScreen(state, {}, {}, {}, {}, {})
    }

    @Test
    fun modeEditor() = capture("mode_editor") { ModeEditorScreen(editor, ModeEditorActions()) }

    @Test
    fun appPicker() = capture("app_picker") { AppPickerScreen(editor.copy(pickingApps = true), {}, {}, {}, {}) }

    @Test
    fun modeEditorSpecificAnchor() = capture("mode_editor_specific_anchor") {
        val anchors = listOf(
            Anchor(AnchorId(1), "Desk", AnchorType.Nfc, "a".repeat(64)),
            Anchor(AnchorId(2), "Bedroom", AnchorType.Nfc, "b".repeat(64)),
        )
        ModeEditorScreen(
            editor.copy(draft = editor.draft.copy(timerMinutes = null, anchorId = 2), anchors = anchors),
            ModeEditorActions(),
        )
    }

    @Test
    fun modeEditorSchedule() = capture("mode_editor_schedule") { ModeEditorScreen(scheduled, ModeEditorActions()) }

    @Test
    fun modeEditorWifiLocation() = capture("mode_editor_wifi_location") {
        Surface { AutomaticSection(editor.copy(wifiSetup = true, location = LocationAccess.None)) {} }
    }

    @Test
    fun modeEditorWifiChoose() = capture("mode_editor_wifi_choose") {
        val choosing = editor.copy(
            wifiSetup = true,
            location = LocationAccess.WhileOpen,
            currentWifi = WifiConnection("Office", "aa:bb:cc:dd:ee:01"),
        )
        Surface { AutomaticSection(choosing) {} }
    }

    @Test
    fun modeEditorWifiChosen() = capture("mode_editor_wifi_chosen") {
        val chosen = editor.copy(
            draft = editor.draft.copy(
                timerMinutes = null,
                wifi = WifiDraft("Office", "aa:bb:cc:dd:ee:01"),
                endsWithTrigger = true,
            ),
            location = LocationAccess.Always,
            currentWifi = WifiConnection("Office", "aa:bb:cc:dd:ee:01"),
        )
        Surface { AutomaticSection(chosen) {} }
    }

    @Test
    fun modeEditorShorts() = capture("mode_editor_shorts") {
        val youtube = InstalledApp("com.google.android.youtube", "YouTube")
        val shorts = editor.copy(
            apps = editor.apps + youtube,
            draft = editor.draft.copy(feeds = setOf(youtube.packageName)),
        )
        ModeEditorScreen(shorts, ModeEditorActions())
    }

    @Test
    fun modeEditorUsb() = capture("mode_editor_usb") {
        val usb = editor.copy(draft = editor.draft.copy(timerMinutes = null, usb = true, endsWithTrigger = true))
        ModeEditorScreen(usb, ModeEditorActions())
    }

    @Test
    fun modeEditorSchedule_fontScale2() {
        assumeTrue(variant.device == ScreenshotDevice.Phone)
        capture("mode_editor_schedule_fontscale2") {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                ModeEditorScreen(scheduled, ModeEditorActions())
            }
        }
    }

    private val scheduled get() = editor.copy(
        draft = editor.draft.copy(
            timerMinutes = null,
            schedule = ScheduleDraft(setOf(1, 2, 3, 4, 5), 22 * 60, 7 * 60),
            endsWithTrigger = true,
        ),
        nextScheduleStart = java.time.LocalDateTime.parse("2026-11-23T22:00"),
        exactAlarms = false,
    )

    @Test
    fun templateChooser() = capture("template_chooser") {
        androidx.compose.material3.Surface(androidx.compose.ui.Modifier.fillMaxSize()) { TemplateChooser(onPick = {}) }
    }

    @Test
    fun appPicker_fontScale2() {
        assumeTrue(variant.device == ScreenshotDevice.Phone)
        capture("app_picker_fontscale2") {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                AppPickerScreen(editor.copy(pickingApps = true), {}, {}, {}, {})
            }
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants() = ScreenshotVariant.parameters()
    }
}
