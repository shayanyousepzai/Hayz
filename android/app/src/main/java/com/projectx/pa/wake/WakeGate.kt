package com.projectx.pa.wake

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the screens and the hands-free listener tell each other, inside the app only. */
object WakeGate {
    /** True while Hayz is listening to you or talking, so the spotter lets go of the microphone. */
    val hayzUsingMic = MutableStateFlow(false)

    /** True while a Hayz screen can be seen. */
    @Volatile
    var appVisible = false

    private val wakes = MutableStateFlow(0L)

    /** Goes up by one each time "Hey Z" is heard and not yet answered by opening the microphone. */
    val wanted: StateFlow<Long> = wakes.asStateFlow()

    /** "Hey Z" was heard: the screens open the microphone. */
    fun wake() {
        wakes.value = wakes.value + 1
    }
}
