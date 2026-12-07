package com.diajarkoding.imfit.core.config

/**
 * Experiment flag (BuildConfig.SERVER_FIRST_READS) for history reads outside the active session.
 *
 * When [serverFirstReads] is true, screens such as Progress and the Home last-workout card must
 * refresh from the server before rendering; local Room data is only a cache filled by that refresh
 * (plus sessions that have not been uploaded yet). Active session start/run/finish stays Room-first.
 */
data class ReadPolicy(val serverFirstReads: Boolean) {
    companion object {
        val LocalFirst = ReadPolicy(serverFirstReads = false)
        val ServerFirst = ReadPolicy(serverFirstReads = true)
    }
}
