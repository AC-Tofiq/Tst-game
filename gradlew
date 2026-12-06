#!/usr/bin/env sh
# Cloud-friendly launcher. GitHub Actions installs Gradle with gradle/actions/setup-gradle.
# For local use, install Gradle 8.9+ and run this script.
set -eu
if ! command -v gradle >/dev/null 2>&1; then
  echo "Gradle is not installed. In GitHub Actions, the workflow installs it automatically." >&2
  echo "For local builds, install Gradle 8.9+ or use the GitHub Actions workflow." >&2
  exit 1
fi
exec gradle "$@"
