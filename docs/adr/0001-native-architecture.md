# ADR-0001: Native Kotlin + Swift instead of a cross-platform framework

- Status: Accepted
- Date: 2026-10-13

## Context

Afterlens is mostly camera capture, a GPU pipeline, hardware video encoding and a network server. The UI has about 8 screens. Development is done by AI agents and reviewed by a beginner owner. iOS must be built without a local Mac.

## Options

1. Native Kotlin (Android) + native Swift (iOS)
2. Kotlin Multiplatform: shared logic, native camera
3. Flutter
4. React Native

## Decision

Option 1. The camera, encoder and server code is platform-native in every option; a cross-platform UI saves little for 8 screens and adds a bridging layer in the performance-critical path. Native code has the most documentation and examples, which helps agents and makes errors easier to read for a beginner. KMP stays an option for sharing the RTSP server core later (a future ADR).

## Consequences

- Two UI implementations; mitigated by one design system (doc 15) and identical state names (doc 03).
- The iOS RTSP server is written in Swift (ADR planned in P12), not shared with Android.
