#!/usr/bin/env python3
"""Lists built-in TMDB image links that no longer load and suggests the current ones.

Run from the repository root. Suggestions come from the TMDB API, using the same key the
app builds with (TMDB_API_KEY from the environment, .env or .env.example). The key is
never printed.
"""
import glob
import json
import os
import re
import sys
import urllib.parse
import urllib.request

URL = re.compile(r'https://image\.tmdb\.org/t/p/(\w+)/[^"$ ]+\.(?:jpg|png)')
SOURCES = glob.glob("app/src/main/java/**/*.kt", recursive=True)


def api_key():
    if os.environ.get("TMDB_API_KEY"):
        return os.environ["TMDB_API_KEY"]
    for name in (".env", ".env.example"):
        if os.path.exists(name):
            for line in open(name):
                if line.startswith("TMDB_API_KEY="):
                    return line.split("=", 1)[1].strip().strip('"')
    return ""


def loads(url):
    for _ in range(3):
        try:
            urllib.request.urlopen(urllib.request.Request(url, method="HEAD"), timeout=20)
            return True
        except urllib.error.HTTPError as error:
            if error.code == 404:
                return False
        except Exception:
            pass
    return False


def owner(lines, index):
    """The title or person a link belongs to: (name, year, is_tv, is_person)."""
    for start in range(index, max(-1, index - 40), -1):
        match = re.search(r'\b(title|name|mediaTitle) = "([^"]+)"', lines[start])
        if match:
            block = "\n".join(lines[max(0, start - 3): index + 15])
            year = re.search(r"releaseYear = (\d{4})", block)
            is_tv = "TV_SHOW" in block or re.search(r'id = "(tv_|tmdb_tv_|trailer_tv)', block)
            return match.group(2), year and year.group(1), bool(is_tv), "profileUrl" in lines[index]
    return None, None, False, False


def suggest(key, name, year, is_tv, is_person, field):
    kind = "person" if is_person else ("tv" if is_tv else "movie")
    query = urllib.parse.urlencode({"api_key": key, "query": name})
    with urllib.request.urlopen(f"https://api.themoviedb.org/3/search/{kind}?{query}", timeout=20) as reply:
        results = json.load(reply)["results"]
    same = [r for r in results if (r.get("title") or r.get("name", "")).lower() == name.lower()]
    if year:
        dated = [r for r in same if (r.get("release_date") or r.get("first_air_date") or "").startswith(year)]
        same = dated or same
    for result in sorted(same, key=lambda r: -r.get("popularity", 0)):
        if result.get(field):
            date = result.get("release_date") or result.get("first_air_date") or ""
            return result[field], f'{kind} {result["id"]} {date[:4]}'
    return None, "no exact match"


def main():
    key = api_key()
    seen, broken = {}, 0
    for path in SOURCES:
        lines = open(path).read().split("\n")
        for index, line in enumerate(lines):
            for match in URL.finditer(line):
                url = match.group(0)
                if url not in seen:
                    seen[url] = loads(url)
                    broken += not seen[url]
                if seen[url]:
                    continue
                name, year, is_tv, is_person = owner(lines, index)
                field = "profile_path" if is_person else ("backdrop_path" if "backdrop" in line else "poster_path")
                found, note = None, "no key or title"
                if key and name:
                    try:
                        found, note = suggest(key, name, year, is_tv, is_person, field)
                    except Exception as error:  # never include the request URL: it has the key
                        note = type(error).__name__
                new = f"https://image.tmdb.org/t/p/{match.group(1)}{found}" if found else "-"
                print(f"BROKEN|{path}|{index + 1}|{url}|{new}|{name} ({note})")
    print(f"Checked {len(seen)} image links, {broken} broken.")
    return 1 if broken else 0


if __name__ == "__main__":
    sys.exit(main())
