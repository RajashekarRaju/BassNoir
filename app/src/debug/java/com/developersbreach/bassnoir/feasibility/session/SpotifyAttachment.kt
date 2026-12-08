package com.developersbreach.bassnoir.feasibility.session

internal const val SPOTIFY_PACKAGE = "com.spotify.music"

internal data class SpotifyCandidate(
    val announcement: SessionAnnouncement,
    val observedAtMs: Long,
) {

    val sessionId: Int = requireNotNull(announcement.sessionId).also {
        require(it > 0)
    }

    fun isFresh(
        nowMs: Long,
    ): Boolean {
        return nowMs - observedAtMs in 0..300_000L
    }
}

internal data class SpotifyTrial(
    val candidate: SpotifyCandidate,
    val expectedRoute: String,
    val released: Boolean = false,
)

internal fun SessionAnnouncement.isSpotifyAnnouncement(): Boolean {
    return reportedPackage == SPOTIFY_PACKAGE && (sessionId ?: 0) > 0 &&
        delivery == AnnouncementDelivery.IMPLICIT && identity != SenderIdentity.INCONSISTENT &&
        (senderPackage == null || senderPackage == SPOTIFY_PACKAGE)
}
