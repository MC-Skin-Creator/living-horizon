#!/usr/bin/env bash
#
# Prints the version a push of HEAD to the given branch releases, or nothing when it
# releases none. The release and testing workflows run it on the pushed commit; the pull
# request build runs it on the merge GitHub prepares, so both stamp the same number on
# the jars and the workflow can take the pull request's jars instead of building again.
#
#   release-version.sh main      -> X.Y.Z from next-version.sh, or nothing (a patch at most
#                                   without a merge of develop, or FROM_DEVELOP=true)
#   release-version.sh develop   -> X.Y.Z-dev.N, N the number of commits in HEAD
#   release-version.sh pr <n>    -> X.Y.Z-pr.<n>.B, B that pull request's build: 1 + the
#                                   highest of its tags, so each build of it is a new one
#
# develop is only released for the testers, by a pull request labelled `testing` or
# `testing-ping` (testing.yml). N counts commits rather than runs: a pull request's
# prepared merge and the merge commit that lands it have the same history, so the same
# count, and develop only ever grows, so each build gets a higher number than the one before.
# A pull request labelled `testing-pr` or `testing-pr-ping` is released for the testers as it
# stands, before it merges, into main too (build.yml, testing-pr.yml): a new push or a
# force-push may keep the count of commits, so its builds are counted by its own tags instead.
set -euo pipefail

here=$(dirname "$0")

case "${1:-}" in
    main)
        "$here/next-version.sh"
        ;;
    develop)
        # Always a version, even with nothing release-worthy since the last release.
        # The -dev. suffix sorts below the release it previews.
        base=$(FROM_DEVELOP=true "$here/next-version.sh" --min-patch)
        echo "${base}-dev.$(git rev-list --count HEAD)"
        ;;
    pr)
        number=${2:-}
        if ! [[ $number =~ ^[0-9]+$ ]]; then
            echo "usage: $0 pr <pull request number>" >&2
            exit 2
        fi
        base=$("$here/next-version.sh" --min-patch)
        last=$(git tag --list "v*-pr.${number}.*" | sed -n "s/^v.*-pr\.${number}\.\([0-9][0-9]*\)$/\1/p" \
            | sort -n | tail -n 1)
        echo "${base}-pr.${number}.$(( ${last:-0} + 1 ))"
        ;;
    *)
        echo "usage: $0 main|develop|pr <n>" >&2
        exit 2
        ;;
esac
