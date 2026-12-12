"""Download the raw OSRS Wiki data used to build sources.json.

Downloads, politely:
  - every row of the wiki's `dropsline` Bucket (each drop of each monster/chest with its rate)
  - the wikitext of the Collection log page (which items are in the log, per page)

Etiquette (wiki has no hard published limit; these follow MediaWiki API etiquette):
  - descriptive User-Agent, one request at a time, a pause between requests
  - maxlag=5 so the wiki can ask us to back off when its servers are busy
  - Retry-After / maxlag / 429 / 5xx answered with exponential backoff, then give up

Usage: python tools/fetch_wiki_data.py <output folder>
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


def fetch_dropsline(out_dir):
    folder = os.path.join(out_dir, "dropsline")
    os.makedirs(folder, exist_ok=True)
    offset = 0
    total = 0
    while True:
        query = ("bucket('dropsline').select('page_name','page_name_sub','item_name','drop_json','rare_drop_table')"
                 f".limit({PAGE_SIZE}).offset({offset}).run()")
        body = get({"action": "bucket", "query": query})
        if "error" in body:
            raise SystemExit(f"Bucket error at offset {offset}: {body['error']}")
        rows = body["bucket"]
        path = os.path.join(folder, f"{offset:06d}.json")
        with open(path, "w", encoding="utf-8") as f:
            json.dump(rows, f, ensure_ascii=False)
        total += len(rows)
        print(f"dropsline offset {offset}: {len(rows)} rows (total {total})")
        if len(rows) < PAGE_SIZE:
            return total
        offset += PAGE_SIZE
        time.sleep(PAUSE_SECONDS)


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
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    out_dir = sys.argv[1]
    os.makedirs(out_dir, exist_ok=True)
    fetch_wikitext(out_dir, "Collection log")
    time.sleep(PAUSE_SECONDS)
    rows = fetch_dropsline(out_dir)
    with open(os.path.join(out_dir, "SOURCE.txt"), "w", encoding="utf-8") as f:
        f.write("Downloaded from the Old School RuneScape Wiki (https://oldschool.runescape.wiki)\n"
                "via api.php action=bucket and action=query on "
                + time.strftime("%Y-%m-%d %H:%M UTC", time.gmtime()) + ".\n"
                "Wiki content is licensed CC BY-NC-SA 3.0 (https://meta.weirdgloop.org/w/Meta:Copyrights).\n"
                f"dropsline rows: {rows}\n")
    print("done")


if __name__ == "__main__":
    main()
