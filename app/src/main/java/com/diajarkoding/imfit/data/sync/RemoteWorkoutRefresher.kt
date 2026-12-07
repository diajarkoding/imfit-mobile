package com.diajarkoding.imfit.data.sync

/**
 * Pulls the owner's workout history from the server into Room (the local cache) on demand.
 * Local rows that are still pending upload are preserved by the importer.
 *
 * Returns a failure when offline, when the user changed/is blocked, or when the server read failed.
 * Implementations must rethrow [kotlinx.coroutines.CancellationException].
 */
interface RemoteWorkoutRefresher {
    suspend fun refreshWorkoutLogsFromServer(userId: String): Result<Unit>
}
