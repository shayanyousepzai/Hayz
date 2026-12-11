package com.projectx.pa.connection

import java.net.URI
import java.net.URISyntaxException

/**
 * The laptop server, through the phone's own 127.0.0.1, which `adb reverse tcp:8000 tcp:8000`
 * forwards to the computer.
 */
const val LOCAL_SERVER_ADDRESS = "http://127.0.0.1:8000"

/** The address a new install starts with: the online server (hayz.properties, D-065). */
val DEFAULT_SERVER_ADDRESS: String =
    parseServerAddress(com.projectx.pa.BuildConfig.SERVER_ADDRESS) ?: LOCAL_SERVER_ADDRESS

/**
 * Tidies a typed server address, or returns null if the app must not use it. Only `https` is allowed,
 * except plain `http` to exactly 127.0.0.1 for testing (and Android blocks that in release builds).
 */
fun parseServerAddress(input: String): String? {
    val uri = try {
        URI(input.trim())
    } catch (_: URISyntaxException) {
        return null
    }
    val scheme = uri.scheme?.lowercase() ?: return null
    val host = uri.host ?: return null
    val secureEnough = scheme == "https" || (scheme == "http" && host == "127.0.0.1")
    if (!secureEnough || uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) return null
    if (uri.port != -1 && uri.port !in 1..65535) return null
    val port = if (uri.port == -1) "" else ":${uri.port}"
    return "$scheme://$host$port${uri.rawPath.orEmpty().trimEnd('/')}"
}
