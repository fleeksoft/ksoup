#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
build_dir=${KSOUP_BUILD_DIR:-"$PWD/build"}

case ${1:-all} in
  all)     requested=(ksoup-test ksoup-test-kotlinx ksoup-test-okio ksoup-network ksoup-network-test) ;;
  core)    requested=(ksoup-test) ;;
  kotlinx) requested=(ksoup-test-kotlinx ksoup-network ksoup-network-test) ;;
  okio)    requested=(ksoup-test-okio) ;;
  *) echo "Usage: $0 [all|core|kotlinx|okio] [platform ...]" >&2; exit 2 ;;
esac
if (( $# )); then shift; fi
if (( $# == 0 )); then
  set -- jvm android androidRelease js wasmJs wasmWasi
  case "$(uname -sm)" in
    "Darwin arm64") set -- "$@" macosArm64 ;;
    "Darwin x86_64") set -- "$@" macosX64 ;;
    "Linux x86_64") set -- "$@" linuxX64 ;;
    "Linux aarch64") set -- "$@" linuxArm64 ;;
  esac
elif (( $# == 1 )); then
  # Older callers pass a space-separated list of tasks as a single argument.
  read -r -a targets <<< "$1"
  set -- "${targets[@]}"
fi

for target in "$@"; do
  case "$target" in
    testDebugUnitTest) target=android ;;
    testReleaseUnitTest) target=androidRelease ;;
    wasmJsNodeTest) target=wasmJs ;;
    *Test) target=${target%Test} ;;
  esac
  modules=()
  filter=(--build-dir "$build_dir")
  for module in "${requested[@]}"; do
    # Ktor's client and mock engine do not publish WASI variants.
    if [[ $target == wasmWasi && $module == ksoup-network* ]]; then continue; fi
    modules+=("$module")
    filter+=(-m "$module")
  done
  echo "Testing ${modules[*]} on $target"
  case "$target" in
    js|wasmJs|wasmWasi)
      variant=debug
      if [[ $target == js ]]; then variant=release; fi
      ./kotlin build "${filter[@]}" --platform "$target" --variant "$variant"
      for module in "${modules[@]}"; do
        echo "Running $module on $target"
        if [[ $target == wasmWasi ]]; then
          node --stack-size=4096 scripts/test-wasi.mjs "$module" "$build_dir"
        else
          node scripts/test-node.mjs "$target" "$module" "$build_dir"
        fi
      done
      ;;
    tvosSimulatorArm64)
      # Toolchain 0.15's test command launches tvOS binaries directly on macOS.
      ./kotlin build "${filter[@]}" --platform "$target" --variant debug
      bash scripts/test-tvos.sh "$build_dir" "${modules[@]}"
      ;;
    androidRelease)
      ./kotlin test "${filter[@]}" --platform android --variant release --include-classes '*' ;;
    jvm|android)
      # JUnit's default class name filter misses *IT, *TestJvm and nested suites.
      ./kotlin test "${filter[@]}" --platform "$target" --include-classes '*' ;;
    *)
      # The native regression tests include wall-clock limits on very large documents.
      # Run one backend at a time so the three parser suites don't compete for CPU.
      variant=debug
      if [[ $target == macosX64 && $(uname -m) == arm64 ]]; then
        variant=release  # Run optimized code under Rosetta.
      fi
      for module in "${modules[@]}"; do
        ./kotlin test --build-dir "$build_dir" -m "$module" --platform "$target" --variant "$variant"
      done
      ;;
  esac
done
