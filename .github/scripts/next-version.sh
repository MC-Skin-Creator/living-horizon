#!/usr/bin/env bash
#
# Prints the next mod version, derived from the conventional-commit subjects since
# the last stable tag. Prints nothing and exits 0 when no commit earns a release,
# which is how the release workflow decides to stay quiet.
#
#   feat!: / BREAKING CHANGE:  -> minor while below 1.0.0, major above
#   feat:                      -> minor
#   fix: / perf:               -> patch
#   anything else              -> no release
#
# Only develop raises the minor (or the major): a release that holds no merge of develop
# since the last tag, a hotfix, is a patch whatever its commits say. Such a merge is known by
# the subject GitHub gives it on main. Before it exists (a pull request's build), and on
# develop itself, FROM_DEVELOP=true says so.
#
# A minor is for what players get: a feature (an optimisation such as the octahedral
# pictures), another mod's support (`feat(compat)`) or a new Minecraft version
# (`feat(targets): support Minecraft X`). So a feat whose subject says "debug", in its
# scope or its text, counts for nothing: a tool to look and measure is none of those,
# and one such commit made the fixes of v0.21.0 a minor.
#
# With --min-patch, a patch bump is produced even when nothing earns a release: a
# pre-release of develop for the testers always previews a version above the last one.
#
# The Minecraft version is deliberately absent: game compatibility is carried by
# the artifact name, never by the mod version.
set -euo pipefail

min_patch=false
case "${1:-}" in
    --min-patch) min_patch=true ;;
    "") ;;
    *) echo "usage: $0 [--min-patch]" >&2; exit 2 ;;
esac

# Stable tags only: a pre-release (-dev. for develop, -pr. for a pull request) is never a
# baseline.
last_tag=$(git tag --list 'v*' --sort=-v:refname | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | head -n 1 || true)

if [ -n "$last_tag" ]; then
    base=${last_tag#v}
    range="${last_tag}..HEAD"
else
    # No release has been cut yet, so the baseline is the version the repository
    # already claims. Starting from 0.0.0 here would let the first release land
    # *below* the version sitting in the file.
    root=$(git rev-parse --show-toplevel)
    base=$(sed -n 's/^mod\.version = "\(.*\)"/\1/p' "$root/stonecutter.properties.toml" 2>/dev/null || true)
    base=${base:-0.0.0}
    range=""
fi

if ! [[ $base =~ ^([0-9]+)\.([0-9]+)\.([0-9]+)$ ]]; then
    echo "last stable tag '$last_tag' is not a plain version" >&2
    exit 1
fi
major=${BASH_REMATCH[1]}
minor=${BASH_REMATCH[2]}
patch=${BASH_REMATCH[3]}

if [ -n "$range" ]; then
    subjects=$(git log --format='%s' "$range")
    bodies=$(git log --format='%b' "$range")
else
    subjects=$(git log --format='%s')
    bodies=$(git log --format='%b')
fi

# The debug features are left out before anything else is read.
subjects=$(grep -viE '^feat(\(|!|:).*debug' <<<"$subjects" || true)

# Whether what is released comes from develop. Never asked of the develop branch itself, which
# sync-develop brings up to main, hotfix included, as soon as it is pushed.
from_develop() {
    [ "${FROM_DEVELOP:-false}" = true ] && return 0
    local merges
    merges=$(git log --first-parent --merges --format='%s' ${range:+"$range"})
    grep -qE "^Merge pull request #[0-9]+ from ${GITHUB_REPOSITORY_OWNER:-[^/]+}/develop\$" <<<"$merges"
}

bump=none
if grep -qE '^[a-zA-Z]+(\([^)]*\))?!:' <<<"$subjects" \
    || grep -qE '^BREAKING[ -]CHANGE:' <<<"$bodies"; then
    bump=breaking
elif grep -qE '^feat(\([^)]*\))?:' <<<"$subjects"; then
    bump=minor
elif grep -qE '^(fix|perf)(\([^)]*\))?:' <<<"$subjects"; then
    bump=patch
elif [ "$min_patch" = true ]; then
    bump=patch
fi

if [[ $bump = breaking || $bump = minor ]] && ! from_develop; then
    bump=patch
fi

case $bump in
    breaking)
        # Below 1.0.0 there is no major to bump: 1.0.0 is cut by hand, when the mod
        # actually does what it promises, not by a commit message.
        if [ "$major" -eq 0 ]; then
            minor=$((minor + 1)); patch=0
        else
            major=$((major + 1)); minor=0; patch=0
        fi
        ;;
    minor) minor=$((minor + 1)); patch=0 ;;
    patch) patch=$((patch + 1)) ;;
    none) exit 0 ;;
esac

echo "${major}.${minor}.${patch}"
