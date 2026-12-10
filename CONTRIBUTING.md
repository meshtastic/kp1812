# Contributing to kp1812

## The rule that matters

Every change to the model keeps `ReferenceConformanceTest` and `EndToEndTest`
green on **every target**. Those suites compare the model against the
International Telecommunication Union (ITU) reference implementation over its
19 validation profiles. They're what separates this library from a
plausible-looking wrong answer.

Cross-compiling a target isn't testing it. A passing JVM test run says nothing
about Kotlin/Native or Wasm. The Kotlin Toolchain has no test runner for js or
wasmWasi and its tvOS simulator run aborts, so CI runs the suites on `jvm`,
`wasmJs`, `linuxX64`, `macosArm64`, `iosSimulatorArm64` and `mingwX64`, plus the
relabeled Catalyst binaries. The visionOS run and the XCFramework build happen in the
merge queue, not on pull requests. A pull request that changes only docs, the
changelog or a workflow other than `ci.yml` skips the macOS and Windows jobs, and
`main` reruns them only for a commit the merge queue did not test;
meshtastic/kmp-toolchain's `actions/ci-scope` has the rules.

## Environment

The build is the [Kotlin Toolchain](https://github.com/JetBrains/kotlin-toolchain):
the `./kotlin` wrapper (`kotlin.bat` on Windows) provisions the Toolchain and
its own JDK, so no JDK needs installing. Kotlin/Native targets need their host:
Apple targets build and test only on macOS, `mingwX64` tests on Windows, and
`linuxX64` tests on Linux. Packaging the XCFramework and setting the version
need [mikefarah/yq](https://github.com/mikefarah/yq) v4.

## Before opening a PR

```shell
./kotlin build
./kotlin test -m kp1812 -p jvm -p wasmJs -p linuxX64          # Linux host
./kotlin test -m kp1812 -p macosArm64 -p iosSimulatorArm64    # macOS host
./kotlin check detekt lint -m kp1812          # detekt, ktlint, license headers
./kotlin do lintFormat -m kp1812              # fixes formatting and stamps headers
./kotlin check abi -m kp1812                  # macOS host, after ./kotlin build
```

After a public-API change, run
`./kotlin do updateAbi -m kp1812` on a macOS host: Apple targets build nowhere else, and the abi plugin
refuses to dump without them. Commit both `api/kp1812.api` and `api/kp1812.klib.api`.

## Commits and PRs

- Sign off every commit (DCO): `git commit -s`.
- Conventional Commits, imperative mood, with a body that says what and why.
  ktlint and detekt gate CI, and `.editorconfig` is the single source of
  style.
- A change a consumer can notice adds a `changelog.d/<name>.<section>.md`
  fragment and never edits `CHANGELOG.md`: a new or changed public API, a
  behavior change, or a fix to something they could have hit. `<name>` is the PR
  number or a short slug and `<section>` is `breaking`, `added`, `changed`,
  `deprecated`, `removed`, `fixed` or `security`; `changelog.d/README.md` has the
  format. Anything that moves an `api/*.api` dump always needs one, `breaking` if
  the consumer has to change code rather than recompile. Refactors and test-only
  changes need none.
- `CHANGELOG.md` is hand-written and nothing generates it.
  `scripts/changelog.sh check` validates the fragments in CI and `preview` shows
  what the next release folds in. At release `scripts/changelog.sh cut` folds
  them into Unreleased and cuts it without re-rendering the file, and the
  GitHub Release body carries that section verbatim after the library summary.
- Releases are cut from `main` following [RELEASING.md](RELEASING.md), so don't
  bump versions in a feature PR.

## Equation numbers are part of the code

Each function carries the equation and section numbers it implements. Keep them
accurate, because they're how the next person localizes a defect. The model is
P.1812-8, the revision the pinned reference implements. The numbers follow the
reference's own annotations, which cite the P.1812-6 text. P.1812-8 didn't
renumber any equation this code cites.

## Regenerating the fixtures

`ReferenceFixtures.kt` and `E2EFixtures.kt` are generated. The pipeline lives in
`scripts/` and is pinned to one commit of the ITU reference, and
`scripts/README.md` has the four commands. Regenerating against a newer
reference is a deliberate bump of `PY1812_COMMIT` in `scripts/p1812_ref.py`, in
its own commit, with the regenerated files beside it.
