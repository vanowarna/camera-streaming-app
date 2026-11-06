package io.github.vanowarna.afterlens.core.http

/**
 * Where [HttpServer] gets its JPEG frames (F-10, F-11). The Android implementation reads the
 * stream's GL output; tests use a fake.
 *
 * The source captures **only when asked**: [latestJpeg] runs for each snapshot and for each MJPEG
 * frame, so no frame is read back or compressed while nobody watches over HTTP.
 * [onDemandChanged] tells the source when MJPEG viewers come and go, so it can keep or drop any
 * cached frame.
 *
 * Called from the server's client threads, possibly from several at once.
 */
interface JpegSource {
    /**
     * A recent frame as JPEG, scaled to fit within [maxWidth] × [maxHeight] (aspect kept; a
     * portrait frame may fit the box turned on its side, e.g. 720 × 1280), or
     * null when no frame is available (stream starting or stopped). May block briefly (about a
     * second at most) while a frame is captured.
     */
    fun latestJpeg(maxWidth: Int, maxHeight: Int): ByteArray?

    /** True when the first MJPEG viewer connects, false when the last one leaves. */
    fun onDemandChanged(active: Boolean) = Unit
}
