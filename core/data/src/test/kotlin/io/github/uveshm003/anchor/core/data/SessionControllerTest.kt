package io.github.uveshm003.anchor.core.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.uveshm003.anchor.core.common.time.TestClock
import io.github.uveshm003.anchor.core.data.platform.DeviceUptime
import io.github.uveshm003.anchor.core.data.repository.ModeRepository
import io.github.uveshm003.anchor.core.data.repository.OfflineAnchorRepository
import io.github.uveshm003.anchor.core.data.repository.OfflineModeRepository
import io.github.uveshm003.anchor.core.data.repository.QuotaChange
import io.github.uveshm003.anchor.core.data.repository.SettingsRepository
import io.github.uveshm003.anchor.core.data.repository.UserSettings
import io.github.uveshm003.anchor.core.data.session.EngineJson
import io.github.uveshm003.anchor.core.data.session.EngineStore
import io.github.uveshm003.anchor.core.data.session.EnvironmentSampler
import io.github.uveshm003.anchor.core.data.session.SessionController
import io.github.uveshm003.anchor.core.database.AnchorDatabase
import io.github.uveshm003.anchor.core.database.entity.OutboxEntity
import io.github.uveshm003.anchor.core.database.entity.OutboxStatus
import io.github.uveshm003.anchor.core.engine.Command
import io.github.uveshm003.anchor.core.engine.CommandExecutor
import io.github.uveshm003.anchor.core.engine.ExecutionResult
import io.github.uveshm003.anchor.core.engine.Input
import io.github.uveshm003.anchor.core.engine.Outcome
import io.github.uveshm003.anchor.core.engine.ProcessWatcher
import io.github.uveshm003.anchor.core.engine.TriggerKey
import io.github.uveshm003.anchor.core.model.AppPolicy
import io.github.uveshm003.anchor.core.model.ExitRule
import io.github.uveshm003.anchor.core.model.Mode
import io.github.uveshm003.anchor.core.model.ModeId
import io.github.uveshm003.anchor.core.model.SessionEnd
import io.github.uveshm003.anchor.core.model.StartTrigger
import io.github.uveshm003.anchor.core.testing.data.FakeModeRepository
import kotlin.reflect.KClass
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionControllerTest {
    private val db = inMemoryDb()
    private val clock = TestClock()
    private val executed = mutableListOf<Command>()
    private var failNext: KClass<out Command>? = null

    private val executor = object : CommandExecutor {
        override val handles = SessionController.COMMAND_TYPES

        override suspend fun execute(command: Command): ExecutionResult {
            if (command::class == failNext) {
                failNext = null
                return ExecutionResult.Failed("boom")
            }
            executed += command
            return ExecutionResult.Done
        }
    }

    private var refreshes = 0
    private val watcher = object : ProcessWatcher {
        override fun start() = Unit

        override fun stop() = Unit

        override fun refresh() {
            refreshes++
        }
    }

    private val settings = object : SettingsRepository {
        override val settings = MutableStateFlow(UserSettings(true, 3, true, null))

        override suspend fun setOnboardingCompleted(completed: Boolean) = Unit

        override suspend fun setDefaultMode(id: ModeId?) = Unit

        override suspend fun setAllowDefaultSmsApp(allow: Boolean) = Unit

        override suspend fun setEmergencyQuota(perWeek: Int) = QuotaChange.Changed

        override suspend fun setFeedAlwaysBlocked(packageName: String, blocked: Boolean) = settings.update {
            it.copy(
                alwaysBlockedFeeds = if (blocked) {
                    it.alwaysBlockedFeeds + packageName
                } else {
                    it.alwaysBlockedFeeds -
                        packageName
                },
            )
        }
    }

    @After
    fun close() = db.close()

    private fun TestScope.controller(
        database: AnchorDatabase = db,
        modes: ModeRepository = OfflineModeRepository(database.modeDao()),
    ) = SessionController(
        scope = backgroundScope,
        environment = EnvironmentSampler(
            clock = clock,
            modes = modes,
            anchors = OfflineAnchorRepository(database.anchorDao()),
            settings = settings,
            essentialApps = { setOf("com.android.dialer") },
            uptime = object : DeviceUptime {
                override fun elapsedRealtimeMillis() = 0L

                override fun bootCount() = 1
            },
        ),
        store = EngineStore(database.transactions(), database.engineDao(), database.sessionDao()),
        executors = setOf(executor),
        watchers = { setOf(watcher) },
    ).also { it.start() }

    private suspend fun addMode(exitRule: ExitRule = ExitRule.RequiresAnchor()): ModeId =
        OfflineModeRepository(db.modeDao())
            .upsert(
                Mode(
                    ModeId(0),
                    "Work",
                    appPolicy = AppPolicy.BlockList(setOf("com.social", "com.android.dialer")),
                    exitRule = exitRule,
                ),
            )

    @Test
    fun saving_a_scheduled_mode_arms_its_wake_up_and_refreshes_watchers() = runTest {
        // In-memory modes: their changes reach the controller on the test dispatcher.
        val modes = FakeModeRepository()
        val controller = controller(modes = modes)
        val noOp = Input.TriggerEnded(TriggerKey.Usb)
        controller.request(noOp) // queued behind the app-start reconcile
        runCurrent()
        executed.clear()

        // Monday 2026-11-23 12:00 UTC; the schedule opens at 22:00.
        clock.setInstant(java.time.Instant.parse("2026-11-23T12:00:00Z"))
        modes.upsert(
            Mode(
                ModeId(0),
                "Night",
                startTriggers = setOf(StartTrigger.Schedule(setOf(1), 22 * 60, 7 * 60)),
                exitRule = ExitRule.TriggerEnds,
            ),
        )
        runCurrent()
        controller.request(noOp) // waits for the mode-change reconcile and its commands

        val wake = executed.filterIsInstance<Command.ScheduleWake>().single()
        assertThat(wake.at).isEqualTo(java.time.Instant.parse("2026-11-23T22:00:00Z"))
        assertThat(refreshes).isEqualTo(1)
    }

    @Test
    fun blocking_a_feed_all_the_time_reaches_the_blocker_right_away() = runTest {
        val controller = controller()
        val noOp = Input.TriggerEnded(TriggerKey.Usb)
        controller.request(noOp) // queued behind the app-start reconcile
        runCurrent()
        executed.clear()

        settings.setFeedAlwaysBlocked("com.video", blocked = true)
        runCurrent()
        controller.request(noOp) // waits for the settings reconcile and its commands

        assertThat(executed.filterIsInstance<Command.GuardFeeds>().single().packages).containsExactly("com.video")
    }

    @Test
    fun start_reconciles_idle_then_hold_persists_and_executes_in_order() = runTest {
        val modeId = addMode(ExitRule.TimerEnds(25))
        val controller = controller()

        val outcome = controller.request(Input.HoldToStart(modeId))

        assertThat(outcome).isInstanceOf(Outcome.Started::class.java)
        assertThat(executed.map { it::class }).containsExactly(
            Command.ClearAppPolicy::class,
            Command.HideSessionNotification::class,
            Command.ScheduleWake::class,
            Command.GuardFeeds::class,
            Command.ApplyAppPolicy::class,
            Command.ShowSessionNotification::class,
            Command.ScheduleTimer::class,
        ).inOrder()
        val apply = executed.filterIsInstance<Command.ApplyAppPolicy>().single()
        assertThat(apply.policy).isEqualTo(AppPolicy.BlockList(setOf("com.social")))
        assertThat(db.engineDao().pendingCommands()).isEmpty()
        assertThat(EngineJson.decodeState(db.engineDao().getState()!!.json).active?.session?.modeId).isEqualTo(modeId)
        assertThat(db.sessionDao().observeActive().first()?.modeName).isEqualTo("Work")
    }

    @Test
    fun emergency_unlock_ends_and_logs_the_unlock() = runTest {
        val modeId = addMode()
        val controller = controller()
        controller.request(Input.HoldToStart(modeId))

        val outcome = controller.request(Input.EmergencyUnlock) as Outcome.Ended

        assertThat(outcome.session.endedBy).isEqualTo(SessionEnd.EmergencyUnlock)
        assertThat(db.sessionDao().observeUnlockCountSince(0).first()).isEqualTo(1)
        assertThat(executed.takeLast(2).map { it::class })
            .containsExactly(Command.ClearAppPolicy::class, Command.HideSessionNotification::class).inOrder()
    }

    @Test
    fun a_failed_command_is_marked_failed_and_reduced_before_the_next_input() = runTest {
        val modeId = addMode()
        val controller = controller()
        failNext = Command.ApplyAppPolicy::class

        controller.request(Input.HoldToStart(modeId))

        assertThat(EngineJson.decodeState(db.engineDao().getState()!!.json).degraded).isTrue()
        assertThat(db.engineDao().pendingCommands()).isEmpty()
        // The next input still runs normally.
        assertThat(controller.request(Input.StopRequested)).isInstanceOf(Outcome.Rejected::class.java)
    }

    @Test
    fun a_new_controller_on_the_same_db_reruns_pending_commands_and_restores_the_session() = runTest {
        val modeId = addMode()
        controller().request(Input.HoldToStart(modeId))
        // Simulate a crash after persisting a transition but before executing it.
        db.engineDao().insertCommands(
            listOf(
                OutboxEntity(
                    "pending-1",
                    1_000,
                    EngineJson.encodeCommand(Command.ClearAppPolicy("pending-1")),
                    OutboxStatus.Pending,
                ),
            ),
        )
        executed.clear()

        val restarted = controller()
        restarted.request(Input.StopRequested)

        assertThat(executed.first()).isEqualTo(Command.ClearAppPolicy("pending-1"))
        // App-start reconcile re-applies the still-active session.
        assertThat(executed.filterIsInstance<Command.ApplyAppPolicy>()).hasSize(1)
    }

    @Test
    fun registry_fails_fast_on_missing_or_duplicate_executors() {
        val partial = object : CommandExecutor {
            override val handles = setOf(Command.ClearAppPolicy::class)

            override suspend fun execute(command: Command) = ExecutionResult.Done
        }
        assertThrows(IllegalStateException::class.java) { SessionController.buildRegistry(setOf(partial)) }
        assertThrows(IllegalStateException::class.java) { SessionController.buildRegistry(setOf(executor, partial)) }
        assertThat(SessionController.buildRegistry(setOf(executor))).hasSize(SessionController.COMMAND_TYPES.size)
    }

    @Test
    fun a_switch_records_both_sessions() = runTest {
        val modeId = addMode(ExitRule.TimerEnds(25))
        OfflineModeRepository(db.modeDao()).upsert(
            Mode(
                ModeId(0),
                "Commute",
                priority = 1,
                startTriggers = setOf(StartTrigger.Driving),
                exitRule = ExitRule.TriggerEnds,
            ),
        )
        val controller = controller()
        controller.request(Input.HoldToStart(modeId))
        // A trigger can't override the manual session…
        assertThat(controller.request(Input.TriggerStarted(TriggerKey.Driving))).isEqualTo(Outcome.TriggersChanged)

        // …but starts its mode as soon as the manual session ends.
        val outcome = controller.request(Input.TimerElapsed(io.github.uveshm003.anchor.core.model.SessionId(1)))

        assertThat(outcome).isInstanceOf(Outcome.Switched::class.java)
        assertThat(db.sessionDao().observeHistory().first().map { it.modeName }).containsExactly("Work")
        assertThat(db.sessionDao().observeActive().first()?.modeName).isEqualTo("Commute")
    }
}
