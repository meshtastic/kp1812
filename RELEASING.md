# Releasing kp1812

kp1812 publishes `org.meshtastic:kp1812` to Maven Central with the Kotlin
Toolchain (`./kotlin publish mavenCentral`), from `.github/workflows/release.yml`. Each release also
carries a static `Kp1812.xcframework.zip` and the `Package.swift` that names it,
for SwiftPM.

## Secrets

The repository needs these GitHub Actions secrets, passed as the Toolchain's
`KOTLIN_TOOLCHAIN_SIGNING_KEY`, `KOTLIN_TOOLCHAIN_SIGNING_KEY_PASSPHRASE` and
`KOTLIN_TOOLCHAIN_MAVEN_CENTRAL_USERNAME`/`_PASSWORD`:

| Secret | Holds |
| --- | --- |
| `SIGNING_KEY` | The org's Maven signing key `4C9706AEE7CC2A92`, ASCII-armored |
| `SIGNING_PASSWORD` | That key's passphrase |
| `OSSRH_USERNAME`, `OSSRH_PASSWORD` | Sonatype Central Portal credentials |
| `CODECOV_TOKEN` | Optional. The coverage status is informational either way |

Export the key with `gpg --pinentry-mode loopback --armor --export-secret-keys
4C9706AEE7CC2A92`, which asks for the passphrase in the terminal.

## Cutting a release

1. Pick `X.Y.Z` (SemVer; before 1.0 a minor may break).
2. On a branch, run `scripts/changelog.sh cut X.Y.Z`. That folds the
   `changelog.d/` fragments into `## [Unreleased]` and moves it under a dated `## [X.Y.Z]` heading and updates the compare
   links, touching nothing else. It refuses an empty Unreleased. No committed
   file holds the version: `kp1812/module.yaml` carries the placeholder
   `0.0.0-SNAPSHOT`, and `scripts/set-version.sh` writes the version from the
   `vX.Y.Z` tag with `git describe`; anywhere off a release tag it is the next
   patch as a `-SNAPSHOT`.
3. If the public API changed, regenerate the dump **on macOS** (`./kotlin build`,
   then `./kotlin do updateAbi -m kp1812`) and commit
   both `api/kp1812.api` and `api/kp1812.klib.api`.
4. Commit `chore(release): X.Y.Z` (signed off), open the PR and merge it.
5. `gh workflow run release.yml --repo meshtastic/kp1812 -f version=X.Y.Z`. Add
   `-f dry_run=true` to run every gate and build everything without tagging,
   publishing or uploading; a dry run may start from any branch. Pushing a
   `vX.Y.Z` tag on `main` runs the same workflow. Dispatch right after the merge:
   the green-CI gate waits for the macOS checks on that commit.

## What the workflow checks, in order

Each gate is a command of `release-checks.sh` from the
[`kotlin-toolchain-release`](https://github.com/meshtastic/.github/tree/master/actions/kotlin-toolchain-release)
action, which a maintainer can also run from a shell.

1. The commit is on `main` (skipped for a dry run).
2. Any existing `vX.Y.Z` tag points at this commit. The workflow then tags the
   commit locally, checks `git describe` resolves it to `vX.Y.Z` and writes that
   version with `scripts/set-version.sh`; the tag reaches origin only after
   every gate.
3. `scripts/changelog.sh notes X.Y.Z` finds a non-empty section. It becomes the
   GitHub Release body verbatim.
4. Every check the `main` ruleset requires and the two macOS CI jobs passed on
   this commit (`green-ci`): the Apple test binaries and the full klib ABI check. The workflow
   runs on macOS, because the Toolchain builds Apple targets only there.
5. `./kotlin build`, the JVM, Wasm and macOS tests and the ABI check, then
   `./kotlin publish mavenLocal` into `$MAVEN_LOCAL`. The Toolchain never signs
   a Maven Local publication, so the staged copy is unsigned; the Central upload
   is signed.
6. No staged POM or Gradle module file depends on a `-SNAPSHOT`
   (`no-snapshots`). Central rejects that only after upload.
7. The wasm artifacts are staged as `kp1812-wasm-js` and `kp1812-wasm-wasi`
   (`wasm-ids`). Toolchains before 0.15.0 stage
   `kp1812-wasmjs` and `kp1812-wasmwasi`, which the gate refuses.
8. The Central bundle (`./kotlin task :kp1812:prepareMavenCentralBundle`) holds
   exactly the staged files, byte for byte apart from signatures and checksums
   (`bundle`), so the attested files are the uploaded ones.

Then it builds the XCFramework and the Swift package and attests every staged
artifact and the zip. Unless `X.Y.Z` is already on `repo1.maven.org` or its
GitHub Release exists (`uploaded`), it runs `./kotlin publish mavenCentral` and
checks the uploaded bundle against the checked one. Only after the upload does
it push the annotated `vX.Y.Z` tag and create the GitHub Release, which marks
the upload for a re-run while it waits in the Portal (`publishingMode: manual`).
If a step after the upload fails, the job names the deployment: drop it in the
Portal before re-running, or the re-run uploads a second one. If a deployment
is dropped after the GitHub Release exists, re-run with `-f force_upload=true`.

A dry run signs with a throwaway key and runs the real `./kotlin publish
mavenCentral` against a local stand-in for the Portal (`rehearse`). It runs
every gate, then fails listing each one a real release would have stopped at.

## XCFramework and Swift package

The same job links a static framework per Apple target from the build's klibs
with the Toolchain's `konanc`, builds `Kp1812.xcframework` and zips it with
`scripts/swift-package.sh`, which adds the Mac Catalyst and visionOS slices
relabeled from iOS (`scripts/apple-retag.sh`). It attests the zip and attaches it
to the release with the `Package.swift` that names it by URL and checksum. A
re-run replaces both, so the checksum always matches the zip beside it. A dry
run builds and zips, and attests and uploads nothing.

## After releasing

`repo1.maven.org` lags the Central Portal by 10 to 30 minutes. Downstream bumps
wait until `https://repo1.maven.org/maven2/org/meshtastic/kp1812-jvm/X.Y.Z/`
resolves.
