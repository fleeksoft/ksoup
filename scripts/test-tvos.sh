#!/usr/bin/env bash
set -euo pipefail
build_dir=$(cd "$1" && pwd)
shift

# Prefer a running Apple TV. Only shut down a device we booted ourselves.
device=$(xcrun simctl list devices available -j | jq -r '
  [.devices | to_entries[] | select(.key | contains(".tvOS-")) | .value[]
   | select(.state == "Booted" or .state == "Shutdown")]
  | max_by(.state == "Booted") | select(.) | [.udid, .state] | @tsv')
if [[ -z $device ]]; then
  echo "No Apple TV simulator available. Install a tvOS runtime and create an Apple TV simulator in Xcode." >&2
  exit 1
fi
read -r udid state <<< "$device"
if [[ $state == Shutdown ]]; then
  xcrun simctl boot "$udid"
  trap 'xcrun simctl shutdown "$udid"' EXIT
fi
xcrun simctl bootstatus "$udid"

# Keep the timing-sensitive parser suites sequential and retain full logs for CI.
mkdir -p "$build_dir/logs"
for module in "$@"; do
  binary="$build_dir/tasks/_${module}_linkTvosSimulatorArm64TestDebug/${module}_test.kexe"
  report="$build_dir/logs/$module-tvosSimulatorArm64.log"
  echo "Running $module on tvOS ($udid)"
  xcrun simctl spawn "$udid" "$binary" 2>&1 | tee "$report" | sed '/^\[ RUN /d; /^\[       OK /d'
  if ! grep -Eq '^\[  PASSED  \] [1-9]' "$report"; then
    echo "No passing test summary for $module. See $report" >&2
    exit 1
  fi
done
