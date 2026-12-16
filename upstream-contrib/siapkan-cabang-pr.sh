#!/usr/bin/env bash
# Buat cabang siap-PR di atas upstream/master, lalu terapkan patch fitur satu per satu.
#
# Pemakaian:  ./upstream-contrib/siapkan-cabang-pr.sh [nama-cabang]
# Berhenti di patch pertama yang butuh merge manual, lalu tunjukkan file konflik.
set -u

UPSTREAM_URL="${UPSTREAM_URL:-https://github.com/mas-elkhanza/SIMRS-Khanza.git}"
BRANCH="${1:-pr/permata}"
PATCH_DIR="$(cd "$(dirname "$0")" && pwd)/patches"
LOG=/tmp/khanza-am.log

cd "$(git rev-parse --show-toplevel)" || exit 1

if ! git remote get-url upstream >/dev/null 2>&1; then
  echo ">> menambah remote upstream"
  git remote add upstream "$UPSTREAM_URL"
fi

echo ">> fetch upstream master"
git fetch --quiet upstream master || { echo "gagal fetch upstream"; exit 1; }

if git rev-parse --verify --quiet "refs/heads/$BRANCH" >/dev/null; then
  echo "cabang '$BRANCH' sudah ada. Hapus dulu (git branch -D $BRANCH) atau pakai nama lain."
  exit 1
fi

if [ -n "$(git status --porcelain --untracked-files=no)" ]; then
  echo "worktree kotor. Commit/stash dulu agar aman:"; git status --short; exit 1
fi

git switch --quiet -c "$BRANCH" upstream/master || exit 1
echo ">> cabang $BRANCH dibuat dari upstream/master"

for p in "$PATCH_DIR"/*.patch; do
  name="$(basename "$p")"
  msg="$(sed -n 's/^Subject: \[PATCH[^]]*\] //p' "$p" | head -1)"
  if git am -3 --keep-non-patch "$p" >"$LOG" 2>&1; then
    echo "OK    $name  | $msg"
  else
    echo
    echo "======= BERHENTI: butuh merge manual ======="
    echo "patch : $name"
    echo "fitur : $msg"
    grep -E '^(CONFLICT|error:)' "$LOG" | sed 's/^/  /'
    echo
    echo "Selesaikan konflik, lalu:"
    echo "  git add <file> && git am --continue"
    echo "Lewati fitur ini (kirim terpisah nanti):"
    echo "  git am --abort && git switch $BRANCH"
    exit 2
  fi
done

echo
echo ">> semua patch masuk. Lanjut:"
echo "   git log --oneline upstream/master..$BRANCH"
echo "   git push fork $BRANCH   # lalu buka PR ke mas-elkhanza/SIMRS-Khanza:master"
