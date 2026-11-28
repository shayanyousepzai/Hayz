package com.projectx.pa.connection

import com.projectx.pa.health.HealthState

/** What the corner label says. */
enum class LinkStatus { NOT_CHECKED, CHECKING, ONLINE, OFFLINE, SETUP_NEEDED, AI_OFF }

fun linkStatus(setUp: Boolean, health: HealthState, aiOn: Boolean = true): LinkStatus = when {
    !aiOn -> LinkStatus.AI_OFF
    !setUp -> LinkStatus.SETUP_NEEDED
    else -> when (health) {
        HealthState.NOT_CHECKED -> LinkStatus.NOT_CHECKED
        HealthState.CHECKING -> LinkStatus.CHECKING
        HealthState.ONLINE -> LinkStatus.ONLINE
        HealthState.OFFLINE -> LinkStatus.OFFLINE
    }
}

/** How far the Setup screen has got. */
enum class SetupProgress { WAITING, CONNECTING, BAD_CODE, UNREACHABLE, FAILED, CONNECTED_FIRST, CONNECTED }
