#!/usr/bin/env bash
# Runs a Gradle invocation up to 4 times, 60s apart. Used only for the step
# that downloads dependencies: maven.neoforged.net answers with short-lived
# 502s and Maven Central limits shared runners with 429s, and one bad response
# must not fail a release. After a failure Central is read through a mirror,
# which stays on for the later steps of the job because Gradle caches
# dependencies per repository. Real build or test failures happen in the next
# step, which is not retried.
set -u
for attempt in 1 2 3 4; do
  ./gradlew "$@" && exit 0
  echo "::warning::gradle $* failed (attempt $attempt of 4), retrying in 60s"
  init_dir="${GRADLE_USER_HOME:-$HOME/.gradle}/init.d"
  mkdir -p "$init_dir"
  cp "$(dirname "$0")/central-mirror.gradle" "$init_dir/"
  sleep 60
done
exit 1
