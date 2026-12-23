#!/usr/bin/env bash
#
# Prints the id of the pull request build run whose jars HEAD can publish as they are,
# or nothing. The build workflow leaves a marker once every target of a pull request is
# built at a stamped version (into main, or into develop with the `testing` or
# `testing-ping` label; never with a testing-pr one, whose jars are the testers' alone),
# named after the merged files and that version. Its jars are taken when both match HEAD's,
# and the run built the pull request HEAD merged: its head is one of HEAD's parents, so the
# workflow that made them is the reviewed one now on this branch. Anything else (a newer base, an expired artifact, a squash merge) prints
# nothing, and the caller builds.
#
#   prebuilt-run.sh <version>     GH_TOKEN and GITHUB_REPOSITORY set, as in a workflow
set -euo pipefail

version=${1:?usage: $0 <version>}
tree=$(git rev-parse 'HEAD^{tree}')
parents=$(git rev-parse 'HEAD^@')
# Newest first.
while read -r id head; do
    if grep -qxF "$head" <<<"$parents"; then
        echo "$id"
        exit 0
    fi
done < <(gh api "repos/${GITHUB_REPOSITORY}/actions/artifacts?name=prebuilt-${tree}-${version}&per_page=100" \
    --jq '.artifacts[] | select(.expired | not) | "\(.workflow_run.id) \(.workflow_run.head_sha)"')
