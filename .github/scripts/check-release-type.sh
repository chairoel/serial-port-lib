#!/usr/bin/env bash
# README.md dan LICENSE tidak bisa dikecualikan lewat exclude-paths release-please.
# Perubahan yang mengenai keduanya tanpa menyentuh library harus bertipe docs atau chore.
set -euo pipefail

: "${BASE_SHA:?}" "${HEAD_SHA:?}" "${PR_TITLE:?}"

allowed='^(docs|chore)(\([^)]*\))?: '

# stdin: daftar file. Sukses jika ada README.md/LICENSE dan tidak ada file library.
needs_docs_or_chore() {
  local file found=1
  while IFS= read -r file; do
    case "$file" in
      README.md | LICENSE) found=0 ;;
      docs/* | sample-app/* | .github/*) ;;
      ?*) return 1 ;;
    esac
  done
  return "$found"
}

failed=0

files=$(git diff --name-only --no-renames "$BASE_SHA...$HEAD_SHA")
if needs_docs_or_chore <<<"$files" && ! [[ $PR_TITLE =~ $allowed ]]; then
  echo "::error::Judul PR harus bertipe docs atau chore: $PR_TITLE"
  failed=1
fi

commits=$(git rev-list --no-merges "$BASE_SHA..$HEAD_SHA")
for sha in $commits; do
  files=$(git diff-tree --no-commit-id --name-only -r --no-renames "$sha")
  needs_docs_or_chore <<<"$files" || continue

  subject=$(git log -1 --format=%s "$sha")
  body=$(git log -1 --format=%b "$sha")
  if ! [[ $subject =~ $allowed ]] || grep -qE '^BREAKING[ -]CHANGE:' <<<"$body"; then
    echo "::error::Commit ${sha:0:7} harus bertipe docs atau chore, tanpa breaking change: $subject"
    failed=1
  fi
done

exit "$failed"
