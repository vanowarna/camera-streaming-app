package io.github.vanowarna.afterlens.core.model

/** Quality presets from doc 02 F-07. Unsupported presets are hidden by capability checks (P3). */
enum class QualityPreset(val video: VideoConfig) {
    LOW(
        VideoConfig(
            width = 1280,
            height = 720,
            fps = 15,
            bitrateBps = 1_500_000,
            keyframeIntervalSeconds = 2
        )
    ),
    STANDARD(
        VideoConfig(
            width = 1920,
            height = 1080,
            fps = 25,
            bitrateBps = 4_000_000,
            keyframeIntervalSeconds = 2
        )
    ),
    HIGH(
        VideoConfig(
            width = 1920,
            height = 1080,
            fps = 30,
            bitrateBps = 6_000_000,
            keyframeIntervalSeconds = 1
        )
    ),
    ULTRA(
        VideoConfig(
            width = 3840,
            height = 2160,
            fps = 30,
            bitrateBps = 16_000_000,
            keyframeIntervalSeconds = 1
        )
    )
}
