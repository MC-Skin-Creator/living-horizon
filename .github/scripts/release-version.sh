#!/usr/bin/env bash
#
# Prints the version a push of HEAD to main releases, or nothing when it releases
# none. develop releases nothing: a merge into it publishes no pre-release. The release workflow runs it on the pushed commit; the pull request
# build runs it on the merge GitHub prepares, so both stamp the same number on the
# jars and the release can take the pull request's jars instead of building again.
#
#   release-version.sh main      -> X.Y.Z from next-version.sh, or nothing
set -euo pipefail

here=$(dirname "$0")

case "${1:-}" in
    main)
        "$here/next-version.sh"
        ;;
    *)
        echo "usage: $0 main" >&2
        exit 2
        ;;
esac
