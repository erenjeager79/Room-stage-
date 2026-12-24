#!/usr/bin/env bash
# Safe sync before committing on this branch. Exists because of a REAL failure on 2026-12-24:
# the CI workflow commits ci-results/ and the built APK back to this same branch, so a plain
# "git add -A" sweeps in stale copies of those generated files and the next pull --rebase
# conflicts. That happened, the push was rejected, and it had to be untangled by hand.
#
# Rule this script enforces: ci-results/ and apk/ are owned by the CI run. Unless you pass
# --keep-apk, they are reset to the branch's own version before your commit, so only the files
# you actually edited are committed. Your source, tests, docs and agents/ work is never touched.
#
# SECOND BUG, fixed 2026-12-24, and it caused the SAME failure twice more:
# the first version of this script used
#     git checkout -q "origin/$BR" -- ci-results apk
# which LOOKS like "reset those files" but in fact also STAGES them, because checking a path out
# of a commit writes to the index as well as the working tree. So the script whose whole purpose
# was to keep CI-owned files out of my commit was the very thing putting them in the staging area.
# The rebase then refused to run ("Your index contains uncommitted changes"), the script bailed
# out leaving those files staged, and the next `git commit` swallowed CI's APK and results.
# It now uses `git restore --source=... --worktree`, which does not touch the index, and it
# explicitly unstages those two directories as well. Both halves matter.
set -euo pipefail
BR=$(git rev-parse --abbrev-ref HEAD)
git fetch -q origin "$BR"

if [ "${1:-}" != "--keep-apk" ]; then
  # 1. put CI-owned files back to the branch version, in the WORKTREE ONLY (never the index)
  git restore --source="origin/$BR" --worktree -- ci-results apk 2>/dev/null || true
  # 2. and make certain they are not left staged by anything that ran before this
  git restore --staged -- ci-results apk 2>/dev/null || true
fi

# 3. if the rebase still cannot run, say so WITHOUT having staged anything, and show what is dirty
if ! git rebase -q "origin/$BR" 2>/dev/null; then
  echo "REBASE NEEDS A HUMAN - nothing was staged by this script. Uncommitted paths:"
  git status --porcelain | sed 's/^/  /'
  exit 1
fi

# 4. prove the promise rather than assert it
STAGED_CI=$(git diff --cached --name-only -- ci-results apk | wc -l | tr -d ' ')
if [ "${1:-}" != "--keep-apk" ] && [ "$STAGED_CI" != "0" ]; then
  echo "REFUSING: $STAGED_CI CI-owned file(s) are staged and would be committed:"
  git diff --cached --name-only -- ci-results apk | sed 's/^/  /'
  exit 1
fi
echo "synced with origin/$BR at $(git rev-parse --short HEAD)"
echo "CI-owned files (ci-results/, apk/) are NOT staged. Now add ONLY the files you changed."
