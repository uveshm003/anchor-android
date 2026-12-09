package io.github.uveshm003.anchor.feature.modes

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import io.github.uveshm003.anchor.core.common.time.TestClock
import io.github.uveshm003.anchor.core.data.platform.WifiConnection
import io.github.uveshm003.anchor.core.data.repository.InstalledApp
import io.github.uveshm003.anchor.core.engine.EngineState
import io.github.uveshm003.anchor.core.engine.ModeStatus
import io.github.uveshm003.anchor.core.engine.TriggerKey
import io.github.uveshm003.anchor.core.engine.TriggerPermission
import io.github.uveshm003.anchor.core.engine.WaitReason
import io.github.uveshm003.anchor.core.feeds.FeedApps
import io.github.uveshm003.anchor.core.feeds.FeedKind
import io.github.uveshm003.anchor.core.model.Anchor
import io.github.uveshm003.anchor.core.model.AnchorId
import io.github.uveshm003.anchor.core.model.AnchorType
import io.github.uveshm003.anchor.core.model.AppPolicy
import io.github.uveshm003.anchor.core.model.ExitRule
import io.github.uveshm003.anchor.core.model.Mode
import io.github.uveshm003.anchor.core.model.ModeColor
import io.github.uveshm003.anchor.core.model.ModeIcon
import io.github.uveshm003.anchor.core.model.ModeId
import io.github.uveshm003.anchor.core.model.StartTrigger
import io.github.uveshm003.anchor.core.testing.MainDispatcherRule
import io.github.uveshm003.anchor.core.testing.data.FakeAnchorRepository
import io.github.uveshm003.anchor.core.testing.data.FakeDeviceSetup
import io.github.uveshm003.anchor.core.testing.data.FakeInstalledAppsRepository
import io.github.uveshm003.anchor.core.testing.data.FakeModeRepository
import io.github.uveshm003.anchor.core.testing.data.FakeSessionRepository
import io.github.uveshm003.anchor.core.testing.data.FakeSettingsRepository
import io.github.uveshm003.anchor.feature.modes.editor.EditorSources
import io.github.uveshm003.anchor.feature.modes.editor.ExitChoice
import io.github.uveshm003.anchor.feature.modes.editor.FeedApp
import io.github.uveshm003.anchor.feature.modes.editor.LocationAccess
import io.github.uveshm003.anchor.feature.modes.editor.ModeEditorEffect
import io.github.uveshm003.anchor.feature.modes.editor.ModeEditorViewModel
import io.github.uveshm003.anchor.feature.modes.editor.PolicyChange
import io.github.uveshm003.anchor.feature.modes.editor.ScheduleDraft
import io.github.uveshm003.anchor.feature.modes.editor.TriggerChange
import io.github.uveshm003.anchor.feature.modes.editor.WifiDraft
import io.github.uveshm003.anchor.feature.modes.list.ModesEffect
import io.github.uveshm003.anchor.feature.modes.list.ModesViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModesViewModelsTest {
    @get:Rule
    val main = MainDispatcherRule()

    // Monday 2026-11-23, 12:00 UTC.
    private val clock = TestClock(java.time.Instant.parse("2026-11-23T12:00:00Z"))
    private val work = Mode(ModeId(1), "Work", priority = 0)
    private val study = Mode(ModeId(2), "Study", priority = 1)
    private val apps = listOf(
        InstalledApp("com.android.dialer", "Phone"),
        InstalledApp("com.social", "Social"),
        InstalledApp("com.video", "Video"),
        InstalledApp("com.maps", "Maps"),
    )

    @Test
    fun list_loads_reorders_deletes_and_undoes() = runTest {
        val repo = FakeModeRepository(listOf(work, study))
        val vm = ModesViewModel(repo, FakeSessionRepository(), clock, FakeDeviceSetup())
        vm.uiState.test {
            var loaded = awaitItem()
            while (loaded.loading) loaded = awaitItem()
            assertThat(loaded.modes.map { it.name }).containsExactly("Work", "Study").inOrder()

            vm.moveDown(work.id)
            assertThat(awaitItem().modes.map { it.name }).containsExactly("Study", "Work").inOrder()
            vm.moveDown(work.id) // already last: no change
            vm.moveUp(work.id)
            assertThat(awaitItem().modes.map { it.name }).containsExactly("Work", "Study").inOrder()

            vm.effects.test {
                vm.delete(study)
                assertThat(awaitItem()).isEqualTo(ModesEffect.Deleted(study))
            }
            assertThat(awaitItem().modes.map { it.name }).containsExactly("Work")
            vm.undoDelete(study)
            assertThat(awaitItem().modes.map { it.name }).containsExactly("Work", "Study").inOrder()
        }
    }

    @Test
    fun list_explains_each_mode_and_its_missing_permissions() = runTest {
        val night = Mode(
            ModeId(3),
            "Night",
            priority = 2,
            startTriggers = setOf(StartTrigger.Schedule(setOf(1), 22 * 60, 7 * 60)),
            exitRule = ExitRule.TriggerEnds,
        )
        val sessions = FakeSessionRepository()
        val vm =
            ModesViewModel(
                FakeModeRepository(listOf(work, night)),
                sessions,
                clock,
                FakeDeviceSetup(exactAlarms = false),
            )
        vm.uiState.test {
            var state = awaitItem()
            while (state.loading) state = awaitItem()
            assertThat(state.statuses[work.id]).isEqualTo(ModeStatus.Manual)
            assertThat(
                state.statuses[night.id],
            ).isEqualTo(ModeStatus.StartsAt(java.time.Instant.parse("2026-11-23T22:00:00Z")))
            assertThat(state.missing).containsExactly(night.id, setOf(TriggerPermission.ExactAlarm))

            sessions.state.value = EngineState(spentTriggers = setOf(TriggerKey.Schedule(night.id)))
            assertThat(awaitItem().statuses[night.id]).isEqualTo(ModeStatus.Waiting(WaitReason.UsedUp))
        }
    }

    private fun editor(
        modeId: Long = 0,
        repo: FakeModeRepository = FakeModeRepository(),
        settings: FakeSettingsRepository = FakeSettingsRepository(),
        handle: SavedStateHandle = SavedStateHandle(mapOf("modeId" to modeId)),
        anchorRepo: FakeAnchorRepository = FakeAnchorRepository(),
        device: FakeDeviceSetup = FakeDeviceSetup(),
        wifi: MutableStateFlow<WifiConnection?> = MutableStateFlow(null),
        installed: List<InstalledApp> = apps,
    ) = ModeEditorViewModel(
        handle,
        repo,
        settings,
        EditorSources(FakeInstalledAppsRepository(installed), anchorRepo, {
            setOf("com.android.dialer")
        }, clock, device) {
            wifi
        },
    )

    @Test
    fun editor_blocks_only_the_shorts_feed_of_youtube_and_loads_it_back() = runTest {
        val youtube = InstalledApp(FeedApps.YOUTUBE, "YouTube")
        val repo = FakeModeRepository(listOf(work))
        val vm = editor(modeId = work.id.value, repo = repo, installed = apps + youtube)
        vm.uiState.test {
            var state = awaitItem()
            while (state.loading || state.apps.isEmpty()) state = awaitItem()
            assertThat(state.feedApps).containsExactly(FeedApp(youtube, FeedKind.Shorts))
            assertThat(state.blocksWholeApp(FeedApps.YOUTUBE)).isFalse()

            vm.setPolicy(PolicyChange.Feed("com.social", on = true)) // no feed rules: ignored
            vm.setPolicy(PolicyChange.Feed(FeedApps.YOUTUBE, on = true))
            assertThat(awaitItem().draft.feeds).containsExactly(FeedApps.YOUTUBE)
            vm.toggleApp(FeedApps.YOUTUBE)
            assertThat(awaitItem().blocksWholeApp(FeedApps.YOUTUBE)).isTrue()
            vm.toggleApp(FeedApps.YOUTUBE)
            cancelAndIgnoreRemainingEvents()
        }
        vm.effects.test {
            vm.save()
            assertThat(awaitItem()).isEqualTo(ModeEditorEffect.Saved)
        }

        val saved = repo.getModes().single { it.id == work.id }
        assertThat(saved.appPolicy).isEqualTo(AppPolicy.BlockList(emptySet(), feeds = setOf(FeedApps.YOUTUBE)))
        val reopened = editor(modeId = work.id.value, repo = repo, installed = apps + youtube)
        reopened.uiState.test {
            var state = awaitItem()
            while (state.loading) state = awaitItem()
            assertThat(state.draft.feeds).containsExactly(FeedApps.YOUTUBE)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun new_mode_validates_name_and_saves_a_block_list_without_essentials() = runTest {
        val repo = FakeModeRepository(listOf(work))
        val settings = FakeSettingsRepository()
        val vm = editor(repo = repo, settings = settings)
        vm.uiState.test {
            while (awaitItem().loading) Unit
            vm.save()
            assertThat(awaitItem().nameError).isTrue()

            vm.setName("  Deep Work ")
            vm.setLook(icon = ModeIcon.Study)
            vm.setLook(color = ModeColor.Indigo)
            vm.toggleApp("com.social")
            vm.toggleApp("com.android.dialer") // essential: ignored
            vm.setExit(ExitChoice.Timer(45))
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(vm.uiState.value.dirty).isTrue()
        vm.effects.test {
            vm.save()
            assertThat(awaitItem()).isEqualTo(ModeEditorEffect.Saved)
        }

        val saved = repo.getModes().single { it.name == "Deep Work" }
        assertThat(saved.appPolicy).isEqualTo(AppPolicy.BlockList(setOf("com.social")))
        assertThat(saved.exitRule).isEqualTo(ExitRule.TimerEnds(45))
        assertThat(saved.icon).isEqualTo(ModeIcon.Study)
        assertThat(saved.priority).isEqualTo(1)
        assertThat(settings.settings.first().defaultModeId).isEqualTo(saved.id)
    }

    @Test
    fun search_and_select_all_shown_skips_essentials_and_allow_list_saves() = runTest {
        val repo = FakeModeRepository()
        val vm = editor(repo = repo)
        vm.uiState.test {
            while (awaitItem().loading) Unit
            vm.showAppPicker(true)
            vm.setQuery("o") // Phone, Social, Video
            assertThat(expectMostRecentItem().shownApps.map { it.label }).containsExactly("Phone", "Social", "Video")
            vm.selectAllShown()
            vm.showAppPicker(false)
            val state = expectMostRecentItem()
            assertThat(state.pickingApps).isFalse()
            assertThat(state.draft.packages).containsExactly("com.social", "com.video")
            vm.setPolicy(PolicyChange.AllowList(true))
            vm.setName("Only")
            vm.setExit(ExitChoice.AnyAnchor)
            cancelAndIgnoreRemainingEvents()
        }
        vm.effects.test {
            vm.save()
            awaitItem()
        }
        val saved = repo.getModes().single()
        assertThat(saved.appPolicy).isEqualTo(AppPolicy.AllowList(setOf("com.social", "com.video")))
        assertThat(saved.exitRule).isEqualTo(ExitRule.RequiresAnchor())
    }

    @Test
    fun editing_loads_the_mode_and_a_saved_draft_survives_process_death() = runTest {
        val repo = FakeModeRepository(listOf(work.copy(appPolicy = AppPolicy.BlockList(setOf("com.video")))))
        val handle = SavedStateHandle(mapOf("modeId" to 1L))
        val first = editor(modeId = 1, repo = repo, handle = handle)
        first.uiState.test {
            var state = awaitItem()
            while (state.loading) state = awaitItem()
            assertThat(state.isNew).isFalse()
            assertThat(state.dirty).isFalse()
            assertThat(state.draft.packages).containsExactly("com.video")
            first.setName("Work 2")
            cancelAndIgnoreRemainingEvents()
        }

        val restored = editor(modeId = 1, repo = repo, handle = handle)
        restored.uiState.test {
            var state = awaitItem()
            while (state.loading || state.draft.name != "Work 2") state = awaitItem()
            assertThat(state.dirty).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun a_specific_anchor_can_be_required_once_one_is_paired() = runTest {
        val desk = Anchor(AnchorId(4), "Desk", AnchorType.Nfc, "a".repeat(64))
        val repo = FakeModeRepository()
        val vm = editor(repo = repo, anchorRepo = FakeAnchorRepository(listOf(desk)))
        vm.uiState.test {
            var state = awaitItem()
            while (state.loading || state.anchors.isEmpty()) state = awaitItem()
            vm.setName("Sleep")
            vm.setExit(ExitChoice.SpecificAnchor(desk.id.value))
            assertThat(expectMostRecentItem().draft.anchorId).isEqualTo(4)
            cancelAndIgnoreRemainingEvents()
        }
        vm.effects.test {
            vm.save()
            awaitItem()
        }
        assertThat(repo.getModes().single().exitRule).isEqualTo(ExitRule.RequiresAnchor(desk.id))
    }

    @Test
    fun a_schedule_shows_its_next_start_validates_and_can_end_the_mode() = runTest {
        val repo = FakeModeRepository()
        val device = FakeDeviceSetup(exactAlarms = false)
        val vm = editor(repo = repo, device = device)
        vm.uiState.test {
            while (awaitItem().loading) Unit
            vm.setName("Nights")
            vm.setTrigger(
                TriggerChange.Schedule(
                    ScheduleDraft(
                        days = setOf(1),
                        startMinute = 22 * 60,
                        endMinute =
                            7 * 60,
                    ),
                ),
            )
            var state = expectMostRecentItem()
            assertThat(state.nextScheduleStart).isEqualTo(java.time.LocalDateTime.parse("2026-11-23T22:00"))
            assertThat(state.exactAlarms).isFalse()

            vm.setExit(ExitChoice.TriggerEnds)
            assertThat(expectMostRecentItem().draft.endsWithTrigger).isTrue()

            vm.setTrigger(TriggerChange.Schedule(ScheduleDraft(days = emptySet())))
            vm.save()
            state = expectMostRecentItem()
            assertThat(state.scheduleError).isTrue()
            assertThat(state.nextScheduleStart).isNull()

            vm.setTrigger(
                TriggerChange.Schedule(
                    ScheduleDraft(
                        days = setOf(1, 2),
                        startMinute = 22 * 60,
                        endMinute =
                            7 * 60,
                    ),
                ),
            )
            cancelAndIgnoreRemainingEvents()
        }
        vm.effects.test {
            vm.save()
            awaitItem()
        }
        val saved = repo.getModes().single()
        assertThat(saved.startTriggers).containsExactly(
            StartTrigger.Hold,
            StartTrigger.AnchorTap,
            StartTrigger.Schedule(setOf(1, 2), 22 * 60, 7 * 60),
        )
        assertThat(saved.exitRule).isEqualTo(ExitRule.TriggerEnds)
    }

    @Test
    fun usb_trigger_saves_and_keeps_the_trigger_exit_until_the_last_trigger_is_off() = runTest {
        val repo = FakeModeRepository()
        val vm = editor(repo = repo)
        vm.uiState.test {
            while (awaitItem().loading) Unit
            vm.setName("At the PC")
            vm.setTrigger(TriggerChange.Usb(on = true))
            vm.setTrigger(TriggerChange.Schedule(ScheduleDraft()))
            vm.setExit(ExitChoice.TriggerEnds)
            vm.setTrigger(TriggerChange.Schedule(null)) // USB is still on: the trigger exit stays
            assertThat(expectMostRecentItem().draft.endsWithTrigger).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
        vm.effects.test {
            vm.save()
            awaitItem()
        }
        val saved = repo.getModes().single()
        assertThat(
            saved.startTriggers,
        ).containsExactly(StartTrigger.Hold, StartTrigger.AnchorTap, StartTrigger.UsbConnected)
        assertThat(saved.exitRule).isEqualTo(ExitRule.TriggerEnds)

        // Editing it again shows USB on; turning it off drops the trigger exit.
        val again = editor(modeId = saved.id.value, repo = repo)
        again.uiState.test {
            var state = awaitItem()
            while (state.loading) state = awaitItem()
            assertThat(state.draft.usb).isTrue()
            again.setTrigger(TriggerChange.Usb(on = false))
            assertThat(expectMostRecentItem().draft.endsWithTrigger).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun wifi_observation_only_runs_while_choosing_or_editing_a_network() = runTest {
        val network = WifiConnection("Office", null)
        val wifi = MutableStateFlow<WifiConnection?>(network)
        val vm = editor(wifi = wifi)
        vm.uiState.test {
            while (awaitItem().loading) Unit
            assertThat(wifi.subscriptionCount.value).isEqualTo(0)
            vm.setTrigger(TriggerChange.WifiSetup(open = true))
            assertThat(expectMostRecentItem().currentWifi).isEqualTo(network)
            vm.setTrigger(TriggerChange.Wifi(WifiDraft(network.ssid, null)))
            assertThat(wifi.subscriptionCount.value).isEqualTo(1)
            vm.setTrigger(TriggerChange.Wifi(null))
            assertThat(expectMostRecentItem().currentWifi).isNull()
            assertThat(wifi.subscriptionCount.value).isEqualTo(0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun wifi_setup_follows_location_access_and_saves_the_chosen_access_point() = runTest {
        val repo = FakeModeRepository()
        val device = FakeDeviceSetup(denied = setOf(TriggerPermission.Location, TriggerPermission.BackgroundLocation))
        val wifi = MutableStateFlow<WifiConnection?>(WifiConnection("Office", "aa:bb:cc:dd:ee:01"))
        val vm = editor(repo = repo, device = device, wifi = wifi)
        vm.uiState.test {
            while (awaitItem().loading) Unit
            vm.setName("Office")
            vm.setTrigger(TriggerChange.WifiSetup(open = true))
            var state = expectMostRecentItem()
            assertThat(state.wifiSetup).isTrue()
            assertThat(state.location).isEqualTo(LocationAccess.None)
            assertThat(state.currentWifi).isNull() // hidden without precise location

            device.denied = setOf(TriggerPermission.BackgroundLocation) // "While using the app"
            vm.setTrigger(TriggerChange.WifiSetup(open = true)) // after the permission result
            state = expectMostRecentItem()
            assertThat(state.location).isEqualTo(LocationAccess.WhileOpen)
            assertThat(state.currentWifi).isEqualTo(WifiConnection("Office", "aa:bb:cc:dd:ee:01"))

            device.denied = emptySet()
            vm.setTrigger(TriggerChange.WifiSetup(open = true))
            assertThat(expectMostRecentItem().location).isEqualTo(LocationAccess.Always)

            vm.setTrigger(TriggerChange.Wifi(WifiDraft("Office", "aa:bb:cc:dd:ee:01")))
            vm.setExit(ExitChoice.TriggerEnds)
            state = expectMostRecentItem()
            assertThat(state.wifiSetup).isFalse()
            assertThat(state.draft.endsWithTrigger).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
        vm.effects.test {
            vm.save()
            awaitItem()
        }
        val saved = repo.getModes().single()
        assertThat(saved.startTriggers).contains(StartTrigger.WifiNetwork("Office", "aa:bb:cc:dd:ee:01"))
        assertThat(saved.exitRule).isEqualTo(ExitRule.TriggerEnds)

        val again = editor(modeId = saved.id.value, repo = repo)
        again.uiState.test {
            var state = awaitItem()
            while (state.loading) state = awaitItem()
            assertThat(state.draft.wifi).isEqualTo(WifiDraft("Office", "aa:bb:cc:dd:ee:01"))
            again.setTrigger(TriggerChange.Wifi(null))
            assertThat(expectMostRecentItem().draft.endsWithTrigger).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun turning_the_schedule_off_drops_the_trigger_exit() = runTest {
        val vm = editor()
        vm.uiState.test {
            while (awaitItem().loading) Unit
            vm.setTrigger(TriggerChange.Schedule(ScheduleDraft()))
            vm.setExit(ExitChoice.TriggerEnds)
            vm.setTrigger(TriggerChange.Schedule(null))
            val draft = expectMostRecentItem().draft
            assertThat(draft.schedule).isNull()
            assertThat(draft.endsWithTrigger).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
