#!/bin/bash
# Legt die gebauten Module in einen Zweig. Alte Staende bleiben erhalten, damit laufende Downloads nicht abbrechen.
# Aufruf: module_hochladen.sh <ordner> <zweig>
set -euo pipefail
quelle=$(realpath "$1"); zweig=$2
git config user.name "github-actions"
git config user.email "github-actions@users.noreply.github.com"
ziel=$(mktemp -d)
if git fetch -q --depth 1 origin "refs/heads/$zweig"; then
  git worktree add -q --detach "$ziel" FETCH_HEAD
else
  git worktree add -q --detach "$ziel"
  git -C "$ziel" checkout -q --orphan "neu-$zweig"
fi
git -C "$ziel" rm -rqf --ignore-unmatch .
cp -r "$quelle"/. "$ziel"/
git -C "$ziel" add -A
if git -C "$ziel" diff --cached --quiet; then
  echo "Nichts Neues"
else
  git -C "$ziel" commit -q -m "Module ${GITHUB_RUN_ID:-lokal}"
  git -C "$ziel" push -q origin "HEAD:refs/heads/$zweig"
fi
