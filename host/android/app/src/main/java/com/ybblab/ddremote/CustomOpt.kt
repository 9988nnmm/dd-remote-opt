// SPDX-FileCopyrightText: 2026 ybblab and DD-Remote-Opt contributors
// SPDX-License-Identifier: Apache-2.0

package com.ybblab.ddremote

/**
 * Tuning for the local custom build (DD-Remote-Opt).
 *
 * The upstream defaults are intentionally conservative for the public service. This build targets a
 * trusted LAN / Tailscale link: higher picture bitrates, shorter send queues, and no second
 * access-password prompt for controllers that already passed pairing/token authentication.
 */
internal object CustomOpt {
    /**
     * Pairing and the per-controller secret token still gate every request. Only the extra
     * access-password / quick-unlock challenge is skipped for already-paired controllers.
     */
    const val PASSWORDLESS_PAIRED_ACCESS = true

    /** Picture-quality presets (scale permille and target bits/s). */
    const val ORIGINAL_BITRATE = 30_000_000
    const val ULTRA_BITRATE = 20_000_000
    const val HIGH_BITRATE = 12_000_000
    const val SMOOTH_BITRATE = 5_000_000

    /** Ceiling for viewer-requested caps; the H.264 frame cap protects the Binder delivery path. */
    const val MAX_VIDEO_BITRATE = 30_000_000
    const val MAX_H264_FRAME_BYTES = 768 * 1024

    /** How much video the WebRTC data channel is allowed to buffer before a resync. */
    const val VIDEO_QUEUE_MS = 60L
    const val MAX_VIDEO_QUEUE_BYTES = 128 * 1024L

    /** Frames kept in the cross-viewer application queue; less buffering means fresher video. */
    const val MAX_QUEUED_VIDEO = 4

    /**
     * A controller on a direct link lowers its own video cap to 30/20/15 fps when WebRTC RTT
     * spikes. Keep the 60 fps ceiling and let the bitrate cap + host QualityController absorb
     * the congestion instead, so the picture stays smooth.
     */
    const val PRESERVE_60FPS_ON_DIRECT_LIMITS = true
}
