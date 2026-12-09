package io.github.uveshm003.anchor.service.blocker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.uveshm003.anchor.core.designsystem.component.AnchorButton
import io.github.uveshm003.anchor.core.designsystem.component.AnchorIcons
import io.github.uveshm003.anchor.core.feeds.FeedKind
import io.github.uveshm003.anchor.core.model.ExitRule
import io.github.uveshm003.anchor.service.blocker.R
import io.github.uveshm003.anchor.service.blocker.policy.ActivePolicy
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Read top to bottom by TalkBack: what's on, for how long, what's blocked, how it ends, then the actions. [onLeave] is
 * "Go home", or "Go back" (out of the feed) for a [feed] block.
 */
@Composable
fun BlockScreen(
    policy: ActivePolicy,
    now: Instant,
    zone: ZoneId,
    onLeave: () -> Unit,
    onEmergencyUnlock: () -> Unit,
    modifier: Modifier = Modifier,
    feed: FeedBlock? = null,
) {
    BlockFrame(title = stringResource(R.string.service_blocker_title, policy.modeName), modifier = modifier) {
        val minutes = Duration.between(policy.startedAt, now).toMinutes().coerceAtLeast(0).toInt()
        Text(
            text = pluralStringResource(R.plurals.service_blocker_elapsed, minutes, minutes),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (feed != null) {
            Text(
                text = stringResource(
                    when (feed.kind) {
                        FeedKind.Shorts -> R.string.service_blocker_feed_shorts
                        FeedKind.Reels -> R.string.service_blocker_feed_reels
                    },
                    feed.appLabel,
                ),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            text = howItEnds(policy, zone),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        AnchorButton(
            text = stringResource(
                if (feed != null) R.string.service_blocker_go_back else R.string.service_blocker_go_home,
            ),
            onClick = onLeave,
        )
        TextButton(onClick = onEmergencyUnlock) { Text(stringResource(R.string.service_blocker_emergency)) }
    }
}

/**
 * A short-form feed blocked all the time from Settings (ADR 0012). There's no session to end, so no exit rule or
 * emergency unlock: it says where to turn the setting off, and "Go back" leaves the feed.
 */
@Composable
fun FeedGuardScreen(feed: FeedBlock, onGoBack: () -> Unit, modifier: Modifier = Modifier) {
    val title = when (feed.kind) {
        FeedKind.Shorts -> R.string.service_blocker_always_shorts
        FeedKind.Reels -> R.string.service_blocker_always_reels
    }
    BlockFrame(title = stringResource(title, feed.appLabel), modifier = modifier) {
        Text(
            text = stringResource(R.string.service_blocker_always_body),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        AnchorButton(text = stringResource(R.string.service_blocker_go_back), onClick = onGoBack)
    }
}

/** The anchor icon and a heading, then [content], centred and scrollable (200 % font). */
@Composable
private fun BlockFrame(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    painterResource(AnchorIcons.Anchor),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                content()
            }
        }
    }
}

@Composable
private fun howItEnds(policy: ActivePolicy, zone: ZoneId): String = when (policy.exitRule) {
    is ExitRule.RequiresAnchor ->
        policy.requiredAnchorName
            ?.let { stringResource(R.string.service_blocker_ends_specific_anchor, it) }
            ?: stringResource(R.string.service_blocker_ends_any_anchor)

    is ExitRule.TimerEnds -> stringResource(
        R.string.service_blocker_ends_at,
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(checkNotNull(policy.endsAt).atZone(zone)),
    )

    ExitRule.TriggerEnds -> stringResource(R.string.service_blocker_ends_trigger)
}
