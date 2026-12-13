# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.2.2] - 2026-12-13

### Changed

- A release notifies klibs.io, so each new version is listed there without waiting for its
  Maven Central scan.

## [0.2.1] - 2026-12-10

### Changed

- Built and published with the Kotlin Toolchain instead of Gradle, on Kotlin
  2.5.0. Artifacts, artifactIds, klib names and the XCFramework headers are
  unchanged. The POMs differ in shape: the root POM is `packaging=pom` and
  depends on `kp1812-jvm`, the stdlib is a runtime dependency, and they no
  longer carry `inceptionYear` or the license `distribution`. The javadoc jar
  is the Toolchain's placeholder; the API docs are the Dokka site.

## [0.2.0] - 2026-10-23

### Added

- Swift Package Manager: the XCFramework adds Mac Catalyst 15 (arm64, x86_64)
  and visionOS 1 (device and simulator) slices. Kotlin/Native has no target for
  either, so they're the iOS binaries with the platform rewritten, and the
  conformance suite runs on both in CI.

## [0.1.0] - 2026-10-02

### Added

- Initial implementation of Recommendation ITU-R P.1812-8: free-space and
  line-of-sight loss, β₀, effective earth radius, smooth-earth heights and
  horizon geometry, Bullington and delta-Bullington diffraction,
  spherical-earth first-term diffraction, diffraction for p% time,
  troposcatter, ducting / layer reflection, location variability, and their
  combination into basic transmission loss and field strength.
- Public API: `TerrainPath`, `Atmosphere`, `Prediction`, `Polarization`,
  `P1812.predict()` and `P1812.receivedPower()`.
- Conformance suite checking every function against calls captured from the
  ITU reference implementation over its 19 official validation profiles,
  executing on all 13 targets.
- End-to-end conformance: 63 whole-model cases spanning 0.03–6 GHz (the
  Recommendation's full range), time percentages 1/10/20/50, both
  polarizations and profiles of 6–2001 points. Worst deviation in basic
  transmission loss is 3.3e-9 dB.
- The fixture pipeline itself, under `scripts/`: capture from the reference,
  emit the Kotlin, pinned to `eeveetza/Py1812` at `6c9061dd` (P.1812-8), so a
  regeneration says what it was captured from and cannot drift silently.
- Swift Package Manager: each release attaches a static `Kp1812.xcframework.zip`
  (iOS 15, macOS 12, tvOS 15) and the `Package.swift` naming it.

[Unreleased]: https://github.com/meshtastic/kp1812/compare/v0.2.2...HEAD
[0.2.2]: https://github.com/meshtastic/kp1812/compare/v0.2.1...v0.2.2
[0.2.1]: https://github.com/meshtastic/kp1812/compare/v0.2.0...v0.2.1
[0.2.0]: https://github.com/meshtastic/kp1812/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/meshtastic/kp1812/commits/v0.1.0
