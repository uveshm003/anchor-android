# 11. Wi-Fi trigger: network callback with location info, and background location

Date: 2026-11-28 · Status: Accepted (maintainer approved "Background location, on add", 2026-11-28) · Issue: #93

## Context

A mode should start while the phone is connected to a chosen Wi-Fi network, or to one access point of it
(roughly room-level with several access points or mesh nodes). Checked on developer.android.com, 2026-11-28:

- **Android 12+ hides location data by default.** `ConnectivityManager.getNetworkCapabilities()` removes
  location-sensitive data. Only a `NetworkCallback` created with `FLAG_INCLUDE_LOCATION_INFO` gets SSID/BSSID in
  `WifiInfo`, and then only subject to the app's location permission and the location toggle.
- **The PendingIntent variant takes no flags**, so it can't carry SSID/BSSID.
- **SSID/BSSID need the `getScanResults()` permissions** (`ACCESS_FINE_LOCATION`); otherwise
  `getSSID()` is `<unknown ssid>` and `getBSSID()` is `02:00:00:00:00:00`.
- **Background location:** reading location data while the app isn't visible requires `ACCESS_BACKGROUND_LOCATION`.
  On Android 11+, the user grants it on a settings page ("Allow all the time"). The app should first explain
  why, using `getBackgroundPermissionOptionLabel()`.

## Decision

- **Watcher:** `WifiWatcher` is a `ProcessWatcher` (ADR 0010). While the blocker service runs, it registers a
  context `NetworkCallback(FLAG_INCLUDE_LOCATION_INFO)` for Wi-Fi.
  - On each change it submits `TriggerStarted(Wifi(ssid, bssid))`, and `TriggerEnded` when the network is lost.
  - When the phone roams, it reports the new access point before ending the old one.
  - Only changes are submitted (`WifiTracker`).
- **Engine handover:** a session that ends with its trigger carries on while another of its mode's triggers is
  still on. Roaming between access points of "any access point" doesn't end and restart the session. The same
  applies to a mode with a schedule and USB when only one of them ends.
- **Permissions:** `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION` and
  `ACCESS_NETWORK_STATE` are declared. Nothing is asked for up front. Turning on the Wi-Fi trigger in the
  editor opens setup steps:
  1. An explanation, then precise location.
  2. An explanation naming the system's "Allow all the time" label, then background location.
  3. The current network: "Any access point of X" or "This access point only".
- **Refresh:** after modes change, the controller refreshes every watcher. A network the phone is already on
  then reaches a mode that just gained it (the earlier callback may have seen a redacted SSID).
- **Explain:** Wi-Fi and Place triggers need `Location` and `BackgroundLocation`. The Modes list shows what's
  missing.

## Consequences

- Wi-Fi modes work with Anchor closed, as long as blocking is on and location is "Allow all the time".
- With location only "while using the app", the trigger works only while Anchor is open; the editor and Modes
  list say so.
- **Policy:** a Play release needs the background-location declaration and a short video. Anchor still has no
  `INTERNET`, so location data never leaves the phone.
- If the user turns location off, SSIDs are redacted and Wi-Fi triggers end (the tracker treats a hidden SSID
  as "not connected").
- Places (#53–#55) reuse the same background-location permission; their own ADR covers geofencing.
