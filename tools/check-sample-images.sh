#!/usr/bin/env bash
# Lists the built-in TMDB image links that no longer load. Run from the repository root.
set -u
urls=$(grep -rhoE 'https://image\.tmdb\.org/t/p/[A-Za-z0-9]+/[^"$ ]+\.(jpg|png)' app/src/main/java | sort -u)
total=0
broken=0
for url in $urls; do
  total=$((total + 1))
  code=$(curl -s -o /dev/null -I -m 20 --retry 2 -w '%{http_code}' "$url")
  if [ "$code" != "200" ]; then
    broken=$((broken + 1))
    echo "BROKEN $code $url $(grep -rlF "$url" app/src/main/java | xargs -n1 basename | tr '\n' ' ')"
  fi
done
echo "Checked $total image links, $broken broken."
[ "$broken" -eq 0 ]
