#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

repository=mavenLocal
if [[ ${1:-} == --remote ]]; then
  repository=mavenCentral
  shift
fi

options=(--build-dir "${KSOUP_BUILD_DIR:-$PWD/build}")
for group in "$@"; do
  case "$group" in
    core)    options+=(-m ksoup) ;;
    io)      options+=(-m ksoup-io) ;;
    kotlinx) options+=(-m ksoup-kotlinx -m ksoup-network) ;;
    okio)    options+=(-m ksoup-okio) ;;
    *) echo "Usage: $0 [--remote] [core|io|kotlinx|okio]..." >&2; exit 2 ;;
  esac
done

# With no selection the CLI publishes all modules using the publishing template.
exec ./kotlin publish "${options[@]}" "$repository"
