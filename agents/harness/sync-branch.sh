#!/usr/bin/env bash
# Safe sync before committing on this branch. Exists because of a REAL failure on 2026-12-24:
# the CI workflow commits ci-results/ and the built APK back to this same branch, so a plain
# "git add -A" sweeps in stale copies of those generated files and the next pull --rebase
# conflicts. That happened, the push was rejected, and it had to be untangled by hand.
#
# Rule this script enforces: ci-results/ and apk/ are owned by the CI run. Unless you pass
# --keep-apk, they are reset to the branch's own version before your commit, so only the files
# you actually edited are committed. Your source, tests, docs and agents/ work is never touched.
set -euo pipefail
BR=$(git rev-parse --abbrev-ref HEAD)
git fetch -q origin "$BR"
if [ "${1:-}" != "--keep-apk" ]; then
  git checkout -q "origin/$BR" -- ci-results apk 2>/dev/null || true
fi
git rebase -q "origin/$BR" 2>/dev/null || { echo "REBASE NEEDS A HUMAN: run 'git status' - do not force anything"; exit 1; }
echo "synced with origin/$BR at $(git rev-parse --short HEAD)"
echo "you have not committed anything yet; now add ONLY the files you changed."
