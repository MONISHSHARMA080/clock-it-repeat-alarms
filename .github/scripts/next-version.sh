#!/usr/bin/env bash
# Next semver from conventional commits since the last merged v*.*.* tag; writes version_name, version_code, changelog to $GITHUB_OUTPUT.
set -euo pipefail

last_tag=$(git tag --list 'v*.*.*' --merged HEAD --sort=-version:refname | awk '/^v[0-9]+\.[0-9]+\.[0-9]+$/ && !found { print; found=1 }')
if [ -n "$last_tag" ]; then
  range="$last_tag..HEAD"
else
  last_tag="v0.0.0"
  range="HEAD"
fi

commit_count=$(git rev-list --count HEAD)
version_code=$((3000 + commit_count))

if [ "$range" != "HEAD" ] && [ "$(git rev-list --count "$range")" -eq 0 ] && [ "${GITHUB_REF:-}" = "refs/heads/main" ]; then
  echo "::error::HEAD is already tagged ($last_tag); refusing to publish duplicate versionCode $version_code" >&2
  exit 1
fi

IFS=. read -r major minor patch <<< "${last_tag#v}"
subjects=$(git log "$range" --pretty=format:'%s')
bodies=$(git log "$range" --pretty=format:'%b')

if grep -qiE '^[a-z]+(\([^)]+\))?!:' <<< "$subjects" || grep -qE '^BREAKING[- ]CHANGE:' <<< "$bodies"; then
  major=$((10#$major + 1)); minor=0; patch=0
elif grep -qiE '^feat(\([^)]+\))?:' <<< "$subjects"; then
  minor=$((10#$minor + 1)); patch=0
else
  patch=$((10#$patch + 1))
fi

version_name="v$major.$minor.$patch"
token=$(cat /proc/sys/kernel/random/uuid 2>/dev/null || openssl rand -hex 8)
delim="CHANGELOG_EOF_${token}"

{
  echo "version_name=$version_name"
  echo "version_code=$version_code"
  echo "changelog<<$delim"
  git log "$range" --pretty=format:'- %s'
  echo
  echo "$delim"
} >> "$GITHUB_OUTPUT"

echo "Last tag $last_tag -> $version_name (code $version_code)"
