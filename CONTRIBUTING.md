# Contributing Guidelines

You can contribute to this project by reporting issues or submitting changes via a pull request.

## Reporting issues

For filing feature requests and bug reports, please use our [GitHub issues](https://github.com/fleeksoft/ksoup/issues).

For questions about usage and general inquiries, consider asking on StackOverflow or participating in
our [GitHub Discussions](https://github.com/fleeksoft/ksoup/discussions).

## Submitting changes

To submit pull requests, please visit [this page](https://github.com/fleeksoft/ksoup/pulls).
Keep in mind that maintainers will have to support the code resulting from your contribution. Therefore, please
familiarize yourself with the following guidelines:

* All development (both new features and bug fixes) should be performed in the `develop` branch.
    * The `release-*` branch hosts the sources of the most recently released version.
    * Base your pull requests against the `release` branch.
    * Ensure to [Build the project](#building) to verify that everything works and passes the tests.
* If you are fixing a bug:
    * Write the test that reproduces the bug.
    * Fixes without tests are accepted only under exceptional circumstances, such as when writing a corresponding test
      is too hard or impractical.
    * Follow the project's style for writing tests: name test functions as testXxx. Avoid using backticks in test names.
* If you wish to work on an existing issue, comment on it first. Ensure that the issue clearly describes a problem and a
  solution that has received positive feedback. Propose a solution if none is suggested.

## Building

Use the checked-in Kotlin Toolchain 0.15.0 wrapper with Kotlin 2.4.21. Run the commands
from the repository root. Use `kotlin.bat` on Windows. The full build needs macOS with
Xcode for Apple targets and Android SDK 36 for Android. The web tests use Node.js 26.

```sh
./kotlin build
./runTests.sh
./publishToMaven.sh
ruby scripts/verify-maven-local.rb
```

The build compiles the modules in [project.yaml](project.yaml). Run the tests separately.
`./runTests.sh` runs the parser suite with core, kotlinx-io and Okio, plus the network
suite, on the JVM, Android (debug and release unit tests), JS, Wasm/JS and the host
native platform. It also runs the three parser suites on Wasm/WASI. Ktor's client
and mock engine do not publish WASI variants. Node runs all three JavaScript and
WebAssembly targets. The WASI runner preopens the test resources and the directory
of unpacked fixtures for each suite.
For simulator tests, install the corresponding simulator runtime in Xcode.
The tvOS runner uses `jq` to select an available Apple TV simulator. It reuses
a running simulator or boots one and shuts it down when the tests finish.

Use `--include-classes '*'` when invoking the JVM or Android test runner directly.
The default JUnit name filter misses integration tests and platform-specific classes.
`runTests.sh` includes them automatically and runs native suites one at a time to keep
the large-document timing checks independent.

```sh
./runTests.sh all jvm
./runTests.sh all wasmWasi
./runTests.sh kotlinx js wasmJs
./runTests.sh okio macosArm64 iosSimulatorArm64
./runTests.sh all tvosSimulatorArm64
./kotlin test -m ksoup-network-test -p jvm --include-classes '*'
./kotlin run -m ksoup-benchmark-runner -- -l
```

Edit the shared parser tests in `ksoup-test/test` and `ksoup-test/test@jvmAndAndroid`.
The test fixture plugin prepares them for each I/O backend and expands compressed
fixtures in the build directory. The three test modules have isolated classpaths.

Local publication installs the five public libraries under
`~/.m2/repository/com/fleeksoft/ksoup/`. The verifier checks the published platforms
and artifact checksums against each module's configuration.

To keep separate build outputs, pass `--build-dir` to `./kotlin build` and set
`KSOUP_BUILD_DIR` to the same directory for the test and publish scripts.

### Sample applications

The [sample project](sample/project.yaml) consumes `ksoup-network` from Maven Local.
After publishing, run `./kotlin build --project-dir sample` to build the shared UI
and the Android, desktop and iOS apps. The Android app needs compile SDK 37.
The iOS build can run unsigned. Set the development team in Xcode to install on a device.
Keep [the sample dependency](sample/libs.versions.toml) in sync with the published version.
