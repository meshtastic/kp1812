# AGENTS.md

Guidance for AI coding agents and maintainers working in this repo. `CLAUDE.md`
and `GEMINI.md` point here.

## First read

1. `README.md`: what kp1812 is, its API, and what it doesn't implement.
2. `CONTRIBUTING.md`: environment, the gate, DCO sign-off, and PR flow.
3. `scripts/README.md`: how the conformance fixtures are made, and from what.
4. The design invariants in this file. Don't violate them.

## What this is

kp1812 is Recommendation ITU-R P.1812 in pure Kotlin Multiplatform: the
International Telecommunication Union (ITU) path-specific propagation model for
point-to-area terrestrial services, 30 MHz to 6 GHz. A coverage planner runs the
same arithmetic on Android, the JVM, Apple, Linux, Windows, JS, and Wasm with
**zero runtime dependencies**. It's validated against the ITU reference rather
than against goldens this project generated for itself.

## Layout

- `kp1812/src/org/meshtastic/kp1812/` holds the whole library.
  `P1812.kt` is the public API (`P1812.predict()`, `P1812.receivedPower()`,
  `TerrainPath`, `Atmosphere`, `Prediction`, `Polarization`, `Dbm`).
  `Diffraction.kt` and `Mechanisms.kt` are the internal model, one function per
  block of the Recommendation.
- `kp1812/test/` is the conformance suite. `ReferenceFixtures.kt` and
  `E2EFixtures.kt` are **generated** (see `scripts/`), `RefCall.kt` and
  `E2ECase.kt` parse them, and the two `*Test.kt` files compare.
- `scripts/` is the fixture pipeline, pinned to one commit of the ITU reference
  implementation. The reference checkout and the raw captures are gitignored. It
  also holds `swift-package.sh`, which packages the XCFramework for Swift
  Package Manager (SwiftPM), and `apple-retag.sh`, which relabels the iOS
  binaries as Mac Catalyst and visionOS for that XCFramework and for CI.
- `plugins/` holds Toolchain plugins vendored from
  [meshtastic/toolchain-plugins](https://github.com/meshtastic/toolchain-plugins):
  `abi`, `lint` (ktlint, license headers, Native-safe test names), `kover`,
  `dokka` and `detekt`. Change them there, then re-run
  `scripts/sync-toolchain-plugins.sh <ref> abi detekt dokka kover lint`; CI's
  `--verify` fails on a local edit.

The build is the [Kotlin Toolchain](https://github.com/JetBrains/kotlin-toolchain)
(`./kotlin`, not Gradle): `project.yaml` lists the modules and
`kp1812/module.yaml` is the library. The `./kotlin` wrapper provisions the
Toolchain and its own JDK, so the machine's JDK doesn't matter. The library is
a single module: one small model, no BOM.

## Design invariants

- **Pure `kotlin.math`, one common source set.** No `expect`/`actual`, no cinterop,
  no vendored native code, and no runtime dependency. Every target compiles the
  same source. It's also why an iOS binary runs unchanged as Mac Catalyst and
  visionOS once `scripts/apple-retag.sh` rewrites its platform.
- **Equation numbers are code.** Every function names the block of the
  Recommendation it implements, which is how a conformance failure is localized
  to an equation. Keep them accurate.
- **The fixtures are generated and pinned.** Never hand-edit
  `ReferenceFixtures.kt` or `E2EFixtures.kt`. Regenerate with `scripts/`, and
  only against the commit named by `PY1812_COMMIT` in `scripts/p1812_ref.py`.
  Following a reference change is a deliberate bump of that constant, in its own
  commit, with the regenerated files beside it. The capture is platform-sensitive
  in its last digits (see `scripts/README.md`), and that isn't a model change.
- **The conformance suite runs on every target the Toolchain can run.**
  Fixtures are embedded as Kotlin strings because Kotlin/Native and Wasm have
  no filesystem in common test code. Cross-compiling a target isn't testing it,
  so CI executes the suite on `jvm`, `wasmJs`, `linuxX64`, `macosArm64`,
  `iosSimulatorArm64` and `mingwX64`, plus the relabeled Catalyst and visionOS
  binaries. The Toolchain has no test runner for js or wasmWasi and its tvOS
  simulator run aborts; the device and `iosX64` targets have no runner in CI.
- **The ITU digital maps are never read.** `DN50`/`N050` are ITU copyright and
  not redistributable. `Atmosphere` takes ΔN and N₀ directly with global medians
  as defaults, and the exporters assert every validation profile supplies its
  own.
- **`explicitApi: strict` and an ABI check with the klib dump.** After any
  public-API change, run `./kotlin build` and then
  `./kotlin do updateAbi -m kp1812` on macOS, and commit both `api/kp1812.api`
  and `api/kp1812.klib.api`. Off a Mac the Toolchain skips the Apple targets, and
  the abi plugin refuses to dump or check without them.
- **Bytecode 21, API 21.** `settings.jvm.release` in `kp1812/module.yaml` fixes
  what consumers get. The build and tests run on JetBrains Runtime 25
  (`settings.jvm.jdk`), because JDK 21's C2 vectorizer crashes compiling
  `smoothEarthHeights` once it runs hot. A consumer on JDK 21 hits it too, unless
  it runs with `-XX:-UseSuperWord`.

## Commands

```shell
./kotlin build                                            # every module; Apple targets only on macOS
./kotlin test -m kp1812 -p jvm -p wasmJs -p linuxX64      # Linux host
./kotlin test -m kp1812 -p macosArm64 -p iosSimulatorArm64   # macOS host
kotlin.bat test -m kp1812 -p mingwX64                     # Windows host
scripts/apple-retag.sh test                               # macOS host, after ./kotlin build: Mac Catalyst, visionOS
./kotlin check detekt lint -m kp1812                      # detekt, ktlint, license headers, test names
./kotlin do lintFormat -m kp1812                          # ktlint --format, and stamps missing headers
./kotlin do dokka -m kp1812                               # HTML API docs in build/dokka/kp1812
./kotlin check abi -m kp1812                              # ABI check, macOS, after ./kotlin build
scripts/apple-retag.sh xcframework build/Kp1812.xcframework  # macOS host, after ./kotlin build
scripts/swift-package.sh <ZIP_URL>                        # SwiftPM zip and Package.swift
scripts/changelog.sh notes X.Y.Z                          # what a release says
scripts/changelog.sh check                                # validate changelog.d fragments
scripts/changelog.sh preview                              # [Unreleased] as the cut will fold it
scripts/changelog.sh fold                                 # apply the fragments to CHANGELOG.md
```

`<ZIP_URL>` is the URL the zip will be served from. The `lint` plugin
(`plugins/lint`) runs ktlint, which reads `.editorconfig`, and checks the license
header. JVM coverage: `./kotlin do koverAgent -m kp1812`, then
`./kotlin test -m kp1812 -p jvm --jvm-args="$(cat build/kover/kp1812.jvm-args)"`,
then `./kotlin do koverReport -m kp1812` writes `build/kover/kp1812.xml`.

## Publishing

Maven Central via `./kotlin publish mavenCentral` (`org.meshtastic:kp1812`). The
committed version is the placeholder `0.0.0-SNAPSHOT`; the release tag is the
only version source, and `scripts/set-version.sh` writes it into
`kp1812/module.yaml` in CI. Merging a release PR starts `release.yml`; a
dispatch is only for a retry or a dry run. See `RELEASING.md`. Record a
changelog entry as a `changelog.d/<name>.<section>.md` fragment (format in
`changelog.d/README.md`); never edit `CHANGELOG.md` in a PR. Cut sections with
`scripts/changelog.sh`, never by re-rendering the file.

## Conventions

- Commits are **signed off** (DCO): `git commit -s`. The repo owner is the
  commit author, so don't add `Co-Authored-By` trailers.
- Conventional Commits, imperative mood, and a body that says what and why.
- Every source file carries the license header from
  `config/license-header.txt`; `./kotlin do lintFormat` stamps it and
  `./kotlin check lint` checks it.
- A change a consumer can notice gets a `changelog.d` fragment. Anything that
  moves an `api/*.api` dump always does, in the `breaking` section if the
  consumer has to change code rather than recompile.
- Don't auto-commit. Stage changes and describe what you did.
