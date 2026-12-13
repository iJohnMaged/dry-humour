"""Download the raw OSRS Wiki data used to build sources.json.

Downloads, politely:
  - every row of the wiki's `dropsline` Bucket (each drop of each monster/chest with its rate)
  - the wikitext of the Collection log page (which items are in the log, per page)
  - name and page of every monster in the `infobox_monster` Bucket (to tell NPCs from chests)

Etiquette (wiki has no hard published limit; these follow MediaWiki API etiquette):
  - descriptive User-Agent, one request at a time, a pause between requests
  - maxlag=5 so the wiki can ask us to back off when its servers are busy
  - Retry-After / maxlag / 429 / 5xx answered with exponential backoff, then give up

Usage: python tools/fetch_wiki_data.py <output folder> [collectionlog] [dropsline] [monsters]
(no dataset names = all of them)
The output folder should be outside the project; nothing here is bundled with the plugin.
"""
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

API = "https://oldschool.runescape.wiki/api.php"
USER_AGENT = "DryBanterDataTool/0.1 (RuneLite plugin drop-rate data build; sequential requests)"
PAUSE_SECONDS = 3
PAGE_SIZE = 5000
MAX_TRIES = 6


def get(params):
    params = dict(params, format="json", maxlag="5")
    url = API + "?" + urllib.parse.urlencode(params)
    delay = 10
    for attempt in range(1, MAX_TRIES + 1):
        req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT, "Accept-Encoding": "identity"})
        try:
            with urllib.request.urlopen(req, timeout=60) as resp:
                body = json.loads(resp.read().decode("utf-8"))
            err = body.get("error")
            if isinstance(err, dict) and err.get("code") == "maxlag":
                wait = delay
                print(f"  wiki busy (maxlag), waiting {wait}s")
            else:
                return body
        except urllib.error.HTTPError as e:
            if e.code not in (429, 500, 502, 503, 504):
                raise
            wait = int(e.headers.get("Retry-After") or delay)
            print(f"  HTTP {e.code}, waiting {wait}s (try {attempt}/{MAX_TRIES})")
        except (urllib.error.URLError, TimeoutError) as e:
            wait = delay
            print(f"  {e}, waiting {wait}s (try {attempt}/{MAX_TRIES})")
        time.sleep(wait)
        delay *= 2
    raise SystemExit("Giving up: the wiki kept refusing. Try again later.")


def fetch_bucket(out_dir, bucket, fields):
    folder = os.path.join(out_dir, bucket)
    os.makedirs(folder, exist_ok=True)
    select = ",".join("'" + f + "'" for f in fields)
    offset = 0
    total = 0
    while True:
        query = f"bucket('{bucket}').select({select}).limit({PAGE_SIZE}).offset({offset}).run()"
        body = get({"action": "bucket", "query": query})
        if "error" in body:
            raise SystemExit(f"Bucket error at offset {offset}: {body['error']}")
        rows = body["bucket"]
        with open(os.path.join(folder, f"{offset:06d}.json"), "w", encoding="utf-8") as f:
            json.dump(rows, f, ensure_ascii=False)
        total += len(rows)
        print(f"{bucket} offset {offset}: {len(rows)} rows (total {total})")
        if len(rows) < PAGE_SIZE:
            return total
        offset += PAGE_SIZE
        time.sleep(PAUSE_SECONDS)


DATASETS = {
    "collectionlog": lambda out: fetch_wikitext(out, "Collection log"),
    "dropsline": lambda out: fetch_bucket(out, "dropsline",
                                          ["page_name", "page_name_sub", "item_name", "drop_json", "rare_drop_table"]),
    "monsters": lambda out: fetch_bucket(out, "infobox_monster", ["page_name", "page_name_sub", "name", "version_anchor", "id"]),
}


def fetch_wikitext(out_dir, title):
    body = get({"action": "query", "prop": "revisions", "rvprop": "content|timestamp", "rvslots": "main",
                "titles": title})
    page = next(iter(body["query"]["pages"].values()))
    rev = page["revisions"][0]
    path = os.path.join(out_dir, title.replace(" ", "_") + ".wikitext")
    with open(path, "w", encoding="utf-8") as f:
        f.write(rev["slots"]["main"]["*"])
    print(f"{title}: {len(rev['slots']['main']['*'])} chars (revision {rev['timestamp']})")


def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    out_dir = sys.argv[1]
    wanted = sys.argv[2:] or list(DATASETS)
    os.makedirs(out_dir, exist_ok=True)
    counts = {}
    for i, name in enumerate(wanted):
        if i:
            time.sleep(PAUSE_SECONDS)
        counts[name] = DATASETS[name](out_dir)
    with open(os.path.join(out_dir, "SOURCE.txt"), "a", encoding="utf-8") as f:
        f.write(time.strftime("%Y-%m-%d %H:%M UTC", time.gmtime()) + ": downloaded " + ", ".join(
            f"{k} ({v} rows)" if isinstance(v, int) else k for k, v in counts.items()) + "\n")
    print("done")


if __name__ == "__main__":
    main()
