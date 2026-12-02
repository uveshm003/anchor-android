package io.github.uveshm003.anchor.feature.modes.editor

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.uveshm003.anchor.core.data.platform.WifiConnection
import io.github.uveshm003.anchor.core.designsystem.component.AnchorIcons
import io.github.uveshm003.anchor.core.designsystem.component.AnchorListRow
import io.github.uveshm003.anchor.core.designsystem.component.ListRowTrailing
import io.github.uveshm003.anchor.feature.modes.R

/**
 * "Wi-Fi network" (ADR 0011). Turning it on opens setup steps instead of asking for anything up front: precise
 * location (Android treats Wi-Fi names as location), then "Allow all the time", then the network itself.
 */
@Composable
internal fun WifiTrigger(state: ModeEditorUiState, onTrigger: (TriggerChange) -> Unit) {
    val wifi = state.draft.wifi
    Column {
        AnchorListRow(
            title = stringResource(R.string.feature_modes_wifi),
            supportingText = wifi?.let {
                stringResource(
                    if (it.bssid == null) R.string.feature_modes_wifi_any else R.string.feature_modes_wifi_ap,
                    it.ssid,
                )
            } ?: stringResource(R.string.feature_modes_wifi_body),
            leadingIcon = AnchorIcons.Wifi,
            trailing = ListRowTrailing.Switch(wifi != null || state.wifiSetup) { on ->
                if (on) onTrigger(TriggerChange.WifiSetup(open = true)) else onTrigger(TriggerChange.Wifi(null))
                if (!on) onTrigger(TriggerChange.WifiSetup(open = false))
            },
        )
        if (wifi != null || state.wifiSetup) WifiSteps(state, onTrigger)
    }
}

@Composable
private fun WifiSteps(state: ModeEditorUiState, onTrigger: (TriggerChange) -> Unit) {
    val recheck = { _: Any -> onTrigger(TriggerChange.WifiSetup(open = state.wifiSetup)) }
    val foreground = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions(), recheck)
    val background = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), recheck)
    val always = LocalContext.current.packageManager.backgroundPermissionOptionLabel.toString()
        .ifBlank { stringResource(R.string.feature_modes_wifi_always_fallback) }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (state.location) {
            LocationAccess.None -> Step(stringResource(R.string.feature_modes_wifi_location_why)) {
                FilledTonalButton(
                    onClick = {
                        foreground.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.feature_modes_wifi_allow_location)) }
            }

            LocationAccess.WhileOpen -> Step(stringResource(R.string.feature_modes_wifi_background_why, always)) {
                FilledTonalButton(
                    onClick = { background.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.feature_modes_wifi_allow_background, always)) }
            }

            LocationAccess.Always -> Unit
        }
        if (state.location != LocationAccess.None) NetworkChoice(state, onTrigger)
    }
}

/** The current network as "any access point" or "this access point only". */
@Composable
private fun NetworkChoice(state: ModeEditorUiState, onTrigger: (TriggerChange) -> Unit) {
    val chosen = state.draft.wifi
    val current: WifiConnection? = state.currentWifi
    val ssid = chosen?.ssid ?: current?.ssid
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (ssid == null) {
            Text(stringResource(R.string.feature_modes_wifi_not_connected), style = MaterialTheme.typography.bodyMedium)
        } else {
            NetworkChips(ssid, chosen, current, onTrigger)
        }
        if (current != null && chosen != null && current.ssid != chosen.ssid) {
            Text(
                stringResource(R.string.feature_modes_wifi_elsewhere, current.ssid),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NetworkChips(
    ssid: String,
    chosen: WifiDraft?,
    current: WifiConnection?,
    onTrigger: (TriggerChange) -> Unit,
) {
    val bssid = chosen?.bssid ?: current?.bssid?.takeIf { current.ssid == ssid }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = chosen != null && chosen.bssid == null,
            onClick = { onTrigger(TriggerChange.Wifi(WifiDraft(ssid))) },
            label = { Text(stringResource(R.string.feature_modes_wifi_use_any, ssid)) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        if (bssid != null) {
            FilterChip(
                selected = chosen?.bssid != null,
                onClick = { onTrigger(TriggerChange.Wifi(WifiDraft(ssid, bssid))) },
                label = { Text(stringResource(R.string.feature_modes_wifi_use_ap)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun Step(text: String, action: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
        action()
    }
}
