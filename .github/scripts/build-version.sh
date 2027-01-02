#!/usr/bin/env bash
#
# Decides what a pull request build stamps on its jars and whether it sends them to the
# testers, as `version=` and `pr=` lines for $GITHUB_OUTPUT (build.yml). What it says on the
# way goes to stderr. A run builds every target once, so at one version:
#
#   testing-pr label    -> X.Y.Z-pr.<n>.B and pr=true: published for the testers at once, into
#                          main too, and no marker is left for a release to take these jars
#   into main           -> the X.Y.Z its merge releases, or empty when it releases nothing
#   testing label       -> into develop, the X.Y.Z-dev.N its merge publishes for the testers
#   anything else       -> empty: the jars keep the version in the file
#
#   build-version.sh    BASE, NUMBER, ACTION, TESTING, TESTING_PR, OWN and FROM_DEVELOP set, as in
#                       build.yml (FROM_DEVELOP: see next-version.sh)
set -euo pipefail

here=$(dirname "$0")
version=''
pr=false

if [ "$TESTING_PR" = true ] && [ "$OWN" != true ]; then
    # A fork's run gets no secret and a read-only token: it cannot publish nor post.
    echo '::warning::A pull request from a fork cannot be sent to the testers: push its branch to this repository.' >&2
elif [ "$TESTING_PR" = true ] && [ "$ACTION" = unlabeled ]; then
    # Swapping `testing-pr-ping` for `testing-pr` must not call the testers again.
    echo 'A label was removed: built, not sent to the testers.' >&2
elif [ "$TESTING_PR" = true ]; then
    # Before main and `testing`: the jars are the pull request's own pre-release's, and its
    # merge then builds the release (or the testers' pre-release of develop) itself.
    version=$("$here/release-version.sh" pr "$NUMBER")
    pr=true
fi

if [ "$pr" = false ]; then
    if [ "$BASE" = main ]; then
        version=$("$here/release-version.sh" main)
    elif [ "$BASE" = develop ] && [ "$TESTING" = true ] && [ "$TESTING_PR" != true ]; then
        version=$("$here/release-version.sh" develop)
    fi
fi

echo "Version: ${version:-unchanged}" >&2
echo "version=${version}"
echo "pr=${pr}"
