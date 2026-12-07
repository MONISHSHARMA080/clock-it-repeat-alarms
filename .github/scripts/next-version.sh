#!/usr/bin/env bash
# Next semver from conventional commits since the last v*.*.* tag; writes version_name, version_code, changelog to $GITHUB_OUTPUT.
set -eu

last_tag=$(git tag --list 'v*.*.*' --sort=-version:refname | awk '/^v[0-9]+\.[0-9]+\.[0-9]+$/ { print; exit }')
if [ -n "$last_tag" ]; then
  range="$last_tag..HEAD"
else
  last_tag="v0.0.0"
  range="HEAD"
fi

IFS=. read -r major minor patch <<< "${last_tag#v}"
commits=$(git log "$range" --pretty=format:'%s %b')

if grep -qiE 'BREAKING CHANGE:|^.+!:' <<< "$commits"; then
  major=$((major + 1)); minor=0; patch=0
elif grep -qiE '^feat(\(.+\))?:' <<< "$commits"; then
  minor=$((minor + 1)); patch=0
else
  patch=$((patch + 1))
fi

version_name="v$major.$minor.$patch"
version_code=$((3000 + $(git rev-list --count HEAD)))

delim="CHANGELOG_EOF_$$"
{
  echo "version_name=$version_name"
  echo "version_code=$version_code"
  echo "changelog<<$delim"
  git log "$range" --pretty=format:'- %s'
  echo
  echo "$delim"
} >> "$GITHUB_OUTPUT"

echo "Last tag $last_tag -> $version_name (code $version_code)"
