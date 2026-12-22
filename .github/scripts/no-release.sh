#!/usr/bin/env bash
#
# Prints the number of the pull request the given commit of main merged when it carries the
# `no-release` label, or nothing. The release workflow then releases nothing for that push:
# no version, tag, changelog date, GitHub release, platform or announcement. Its commits stay
# unreleased, so the next release holds them. A push no pull request made prints nothing; a
# failed request fails the script, so that a release is never cut for want of an answer.
#
#   no-release.sh <commit>     GH_TOKEN and GITHUB_REPOSITORY set, as in a workflow
set -euo pipefail

sha=${1:?usage: $0 <commit>}
# The merge, squash or last rebased commit is the pull request's merge_commit_sha.
gh api "repos/${GITHUB_REPOSITORY}/pulls?state=closed&base=main&sort=updated&direction=desc&per_page=100" \
    | jq -r --arg sha "$sha" '.[] | select(.merged_at != null and .merge_commit_sha == $sha
        and any(.labels[]; .name == "no-release")) | .number'
