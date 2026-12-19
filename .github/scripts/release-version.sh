#!/usr/bin/env bash
#
# Prints the version a push of HEAD to the given branch releases, or nothing when it
# releases none. The release and testing workflows run it on the pushed commit; the pull
# request build runs it on the merge GitHub prepares, so both stamp the same number on
# the jars and the workflow can take the pull request's jars instead of building again.
#
#   release-version.sh main      -> X.Y.Z from next-version.sh, or nothing
#   release-version.sh develop   -> X.Y.Z-dev.N, N the number of commits in HEAD
#
# develop is only released for the testers, by a pull request labelled `testing` or
# `testing-ping` (testing.yml). N counts commits rather than runs: a pull request's
# prepared merge and the merge commit that lands it have the same history, so the same
# count, and develop only ever grows, so each build gets a higher number than the one before.
set -euo pipefail

here=$(dirname "$0")

case "${1:-}" in
    main)
        "$here/next-version.sh"
        ;;
    develop)
        # Always a version, even with nothing release-worthy since the last release.
        # The -dev. suffix sorts below the release it previews.
        base=$("$here/next-version.sh" --min-patch)
        echo "${base}-dev.$(git rev-list --count HEAD)"
        ;;
    *)
        echo "usage: $0 main|develop" >&2
        exit 2
        ;;
esac
