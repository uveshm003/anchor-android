package io.github.uveshm003.anchor.core.designsystem.component

import androidx.annotation.DrawableRes
import io.github.uveshm003.anchor.core.designsystem.R

/**
 * Anchor's icon set: a subset of Material Symbols (outlined, Apache-2.0) checked in as vector drawables.
 * Use with `Icon(painterResource(AnchorIcons.Add), contentDescription = …)`; add icons here as features need them.
 *
 * Source: `google/material-design-icons`, `symbols/android/<name>/materialsymbolsoutlined/<name>_24px.xml`.
 * Modified: the AppCompat tint `?attr/colorControlNormal` is replaced by the framework
 * `?android:attr/colorControlNormal` (no AppCompat here). Keep `android:autoMirrored` on directional icons (RTL).
 */
object AnchorIcons {
    @DrawableRes val Add = R.drawable.core_designsystem_ic_add

    @DrawableRes val Anchor = R.drawable.core_designsystem_ic_anchor

    @DrawableRes val ArrowBack = R.drawable.core_designsystem_ic_arrow_back

    @DrawableRes val ArrowDownward = R.drawable.core_designsystem_ic_arrow_downward

    @DrawableRes val ArrowUpward = R.drawable.core_designsystem_ic_arrow_upward

    @DrawableRes val BarChart = R.drawable.core_designsystem_ic_bar_chart

    @DrawableRes val Bedtime = R.drawable.core_designsystem_ic_bedtime

    @DrawableRes val Block = R.drawable.core_designsystem_ic_block

    @DrawableRes val Bluetooth = R.drawable.core_designsystem_ic_bluetooth

    @DrawableRes val Check = R.drawable.core_designsystem_ic_check

    @DrawableRes val ChevronRight = R.drawable.core_designsystem_ic_chevron_right

    @DrawableRes val Close = R.drawable.core_designsystem_ic_close

    @DrawableRes val Delete = R.drawable.core_designsystem_ic_delete

    @DrawableRes val DirectionsCar = R.drawable.core_designsystem_ic_directions_car

    @DrawableRes val DoNotDisturbOn = R.drawable.core_designsystem_ic_do_not_disturb_on

    @DrawableRes val DragHandle = R.drawable.core_designsystem_ic_drag_handle

    @DrawableRes val Edit = R.drawable.core_designsystem_ic_edit

    @DrawableRes val Emergency = R.drawable.core_designsystem_ic_emergency

    @DrawableRes val FamilyRestroom = R.drawable.core_designsystem_ic_family_restroom

    @DrawableRes val Home = R.drawable.core_designsystem_ic_home

    @DrawableRes val Info = R.drawable.core_designsystem_ic_info

    @DrawableRes val LocationOn = R.drawable.core_designsystem_ic_location_on

    @DrawableRes val Lock = R.drawable.core_designsystem_ic_lock

    @DrawableRes val Nfc = R.drawable.core_designsystem_ic_nfc

    @DrawableRes val NotificationsPaused = R.drawable.core_designsystem_ic_notifications_paused

    @DrawableRes val QrCode = R.drawable.core_designsystem_ic_qr_code

    @DrawableRes val Schedule = R.drawable.core_designsystem_ic_schedule

    @DrawableRes val School = R.drawable.core_designsystem_ic_school

    @DrawableRes val Search = R.drawable.core_designsystem_ic_search

    @DrawableRes val Settings = R.drawable.core_designsystem_ic_settings

    @DrawableRes val Timer = R.drawable.core_designsystem_ic_timer

    @DrawableRes val Tune = R.drawable.core_designsystem_ic_tune

    @DrawableRes val Warning = R.drawable.core_designsystem_ic_warning

    @DrawableRes val Work = R.drawable.core_designsystem_ic_work

    @DrawableRes val Usb = R.drawable.core_designsystem_ic_usb

    @DrawableRes val Wifi = R.drawable.core_designsystem_ic_wifi
}
