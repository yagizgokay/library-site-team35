#!/usr/bin/env bash
# Writes the release notes for a release tag to stdout (LIB-45).
# Usage: release-notes.sh <tag> <ci-run-url>
# Lists the work items (LIB-n) named in the commit subjects since the previous release tag,
# with links to the board, and links the release to its source revision and CI run.
set -euo pipefail

tag="$1"
run_url="$2"
board="https://cengyagiz.atlassian.net/browse"

sha="$(git rev-list -n 1 "$tag")"
# Latest earlier release tag (vMAJOR.MINOR.PATCH only) reachable from the commit before this one.
previous="$(git tag --merged "${sha}^" --sort=-v:refname | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | head -n 1 || true)"
if [[ -n "$previous" ]]; then
  range="${previous}..${tag}"
  since="since ${previous}"
else
  range="$tag"
  since="since the start of the project"
fi

echo "Release ${tag}"
echo
echo "- Source revision: \`${sha}\`"
echo "- CI run that built and tested it: ${run_url}"
echo
echo "## Work items ${since}"
echo
items="$(git log --format=%s "$range" | grep -oE 'LIB-[0-9]+' | sort -t- -k2,2n -u || true)"
if [[ -z "$items" ]]; then
  echo "None named in the commit messages."
else
  while read -r key; do
    echo "- [${key}](${board}/${key})"
  done <<< "$items"
fi
