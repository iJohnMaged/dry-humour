"""Build src/main/resources/com/drybanter/sources.json from downloaded wiki data.

Usage: python tools/build_sources.py <wiki data folder> [output json]
(download the data first with tools/fetch_wiki_data.py)

A source is a wiki drop page (a monster, chest or casket) that drops collection log items.
Its uniques are the log items it drops with a known rate of 1 in MIN_ONE_IN or rarer.
Monsters are detected in game by NPC name; chests and caskets by the Loot Tracker's event name
(EVENTS below); anything else is skipped because the plugin has no way to see it.
"""
import collections
import glob
import json
import os
import re
import sys

# Items commoner than this are not worth being dry on (tablets, orbs, Vorkath's head...).
MIN_ONE_IN = 100

# Log items found on this many drop pages or more are shared tables (rare drop table, long and
# curved bones...), not something a player is grinding that monster for.
MAX_PAGES = 40
# Only dropped in the Catacombs of Kourend, but listed on the plain monster pages too.
# Skilling pets (Heron, Tangleroot) also come from plain Fishing/Farming, where no loot event fires,
# so they can't be pinned on the one source the wiki lists them under.
EXCLUDE_ITEMS = {"ancient shard", "dark totem base", "dark totem middle", "dark totem top", "heron", "tangleroot"}

# Dropped item name -> its collection log name, where the wiki uses different names.
LOG_NAMES = {"imcando hammer (broken)": "Imcando hammer"}

# Monster pages whose loot comes from a differently named NPC.
NPC_OVERRIDES = {"Grotesque Guardians": ["Dusk"]}

# Wiki drop page -> Loot Tracker event name (strings from RuneLite's LootTrackerPlugin).
EVENTS = {
    "Chest (Barrows)": "Barrows",
    "Reward casket (beginner)": "Clue Scroll (Beginner)",
    "Reward casket (easy)": "Clue Scroll (Easy)",
    "Reward casket (medium)": "Clue Scroll (Medium)",
    "Reward casket (hard)": "Clue Scroll (Hard)",
    "Reward casket (elite)": "Clue Scroll (Elite)",
    "Reward casket (master)": "Clue Scroll (Master)",
    "Reward pool": "Reward pool (Tempoross)",
    "Reward Cart": "Reward cart (Wintertodt)",
    "Lunar Chest": "Lunar Chest",
    "Rewards Chest (Fortis Colosseum)": "Fortis Colosseum",
    "Rewards Guardian": "Guardians of the Rift",
    "Fishing Trawler": "Fishing Trawler",
    "Spoils of War": "Spoils of war",
    "Ore pack (Volcanic Mine)": "Ore Pack (Volcanic Mine)",
    # The Loot Tracker reports this boss as an event, not as NPC loot
    "Doom of Mokhaiotl": "Doom of Mokhaiotl",
    "Brimstone chest": "Brimstone Chest",
    "Elven Crystal Chest": "Elven Crystal Chest",
}
# Shades of Mort'ton chests: "Gold Chest (red)" is the event "Gold key red".
METAL_CHEST = re.compile(r"^(Bronze|Steel|Black|Silver|Gold) Chest \((\w+)\)$")

# Raid chests: the wiki gives each unique's share of a unique roll ("2/60"), not a chance per raid.
# The plugin scales the shares by your chance of a unique in each raid. Only the unique table is
# used (rows out of these totals; Normal Mode where there are modes).
RAIDS = {
    "Ancient chest": ("cox", "Chambers of Xeric", "COX", "Chambers of Xeric", {60}),
    "Monumental chest": ("tob", "Theatre of Blood", "TOB", "Theatre of Blood", {19}),
    "Chest (Tombs of Amascut)": ("toa", "Tombs of Amascut", "TOA", "Tombs of Amascut", {24}),
}
SKIP_PAGES = set(RAIDS) | {"Chest (The Fractured Archive)"}
SHARE = re.compile(r"^(\d+)/(\d+)$")

# Sources with their own detection in the plugin.
SPECIAL = {"Barronite deposit": "barronite"}

# Friendlier names and units for non-monster pages.
NAMES = {
    "Chest (Barrows)": ("Barrows", "chests", "barrows"),
    "Reward casket (beginner)": ("beginner clues", "caskets", None),
    "Reward casket (easy)": ("easy clues", "caskets", None),
    "Reward casket (medium)": ("medium clues", "caskets", None),
    "Reward casket (hard)": ("hard clues", "caskets", None),
    "Reward casket (elite)": ("elite clues", "caskets", None),
    "Reward casket (master)": ("master clues", "caskets", None),
    "Reward pool": ("Tempoross", "games", "tempoross"),
    "Reward Cart": ("Wintertodt", "games", "wintertodt"),
    "Lunar Chest": ("Moons of Peril", "chests", "moons-of-peril"),
    "Rewards Chest (Fortis Colosseum)": ("the Colosseum", "runs", "fortis-colosseum"),
    "Rewards Guardian": ("Guardians of the Rift", "searches", "guardians-of-the-rift"),
    "Fishing Trawler": ("Fishing Trawler", "trips", None),
    "Spoils of War": ("Soul Wars", "spoils", "soul-wars"),
    "Ore pack (Volcanic Mine)": ("Volcanic Mine", "packs", "volcanic-mine"),
    "Barronite deposit": ("Barronite deposits", "deposits", "barronite"),
}

TAB_CATEGORY = {"Bosses": "BOSS", "Clues": "CLUE", "Minigames": "MINIGAME", "Other": "MONSTER"}
RATE = re.compile(r"^~?\s*([\d,.]+)\s*/\s*([\d,.]+)$")


def load_rows(folder):
    rows = []
    for f in sorted(glob.glob(os.path.join(folder, "*.json"))):
        with open(f, encoding="utf-8") as fh:
            rows += json.load(fh)
    return rows


def parse_log(path):
    """Collection log items -> (tab, section), plus the set of pets."""
    with open(path, encoding="utf-8") as fh:
        text = fh.read()
    items = {}
    pets = set()
    tab = section = None
    for line in text.split("\n"):
        m = re.match(r"^==([^=].*?)==\s*$", line)
        if m:
            tab, section = m.group(1).strip(), None
            continue
        m = re.match(r"^===([^=].*?)===\s*$", line)
        if m:
            section = m.group(1).strip()
            continue
        if tab not in ("Bosses", "Raids", "Clues", "Minigames", "Other") or not section:
            continue
        for name in re.findall(r"\{\{plinkp?\|([^|}]+)", line):
            name = name.strip()
            if section == "All Pets":
                pets.add(name.lower())
            items.setdefault(name.lower(), (name, tab, section))
    return items, pets


def one_in(rarity):
    m = RATE.match(rarity.replace(" ", ""))
    if not m:
        return None
    num = float(m.group(1).replace(",", ""))
    den = float(m.group(2).replace(",", ""))
    if num <= 0 or den <= 0 or num > den:
        return None
    return den / num


def slug(name):
    return re.sub(r"[^a-z0-9]+", "-", name.lower().replace("'", "")).strip("-")


def best_rate(per_variant):
    """One rate per item: the 'Normal' variant if there is one, else the rarest variant."""
    for variant, chance in per_variant.items():
        if variant.lower() == "normal":
            return 1 / chance
    return 1 / min(per_variant.values())


def build(data):
    log, pets = parse_log(os.path.join(data, "Collection_log.wikitext"))
    monsters = collections.defaultdict(list, {k: list(v) for k, v in NPC_OVERRIDES.items()})
    npc_ids = collections.defaultdict(set)
    infobox = load_rows(os.path.join(data, "infobox_monster"))
    for r in infobox:
        name = r.get("name")
        if name and name not in monsters[r["page_name"]]:
            monsters[r["page_name"]].append(name)
        npc_ids[r["page_name"]].update(int(i) for i in r.get("id") or [] if str(i).strip().isdigit())
    for page, names in NPC_OVERRIDES.items():
        for r in infobox:
            if r.get("name") in names:
                npc_ids[page].update(int(i) for i in r.get("id") or [] if str(i).strip().isdigit())

    # page -> item -> variant -> summed chance per attempt
    rows = load_rows(os.path.join(data, "dropsline"))
    pages_per_item = collections.defaultdict(set)
    for r in rows:
        pages_per_item[r["item_name"].lower()].add(r["page_name"])
    drops = collections.defaultdict(lambda: collections.defaultdict(lambda: collections.defaultdict(float)))
    log_name = {}
    for r in rows:
        dropped = r["item_name"]
        key = LOG_NAMES.get(dropped.lower(), dropped).lower()
        entry = log.get(key)
        page = r["page_name"]
        if (not entry or entry[1] == "Raids" or page in SKIP_PAGES or key in EXCLUDE_ITEMS
                or len(pages_per_item[dropped.lower()]) >= MAX_PAGES):
            continue
        if key != dropped.lower():
            log_name[dropped] = entry[0]
        entry = (dropped,) + entry[1:]
        d = json.loads(r["drop_json"])
        n = one_in(str(d.get("Rarity", "")))
        if n is None:
            continue
        dropped_from = d.get("Dropped from", page)
        variant = dropped_from.split("#", 1)[1] if "#" in dropped_from else ""
        # A table rolled several times (Barrows: one roll per brother) gives more chances
        rolls = d.get("Rolls") or 1
        drops[page][entry[0]][variant] += 1 - (1 - 1 / n) ** int(rolls)

    sources = []
    skipped = collections.Counter()
    for page in sorted(drops):
        uniques = []
        tabs = collections.Counter()
        for item, per_variant in sorted(drops[page].items()):
            n = best_rate(per_variant)
            if n < MIN_ONE_IN:
                continue
            u = {"name": item, "oneIn": round(n, 2)}
            if item in log_name:
                u["logName"] = log_name[item]
            log_key = log_name.get(item, item).lower()
            if log_key in pets:
                u["pet"] = True
            uniques.append(u)
            tabs[log[log_key][1]] += 1
        if not uniques:
            continue
        name, unit, sid = NAMES.get(page, (page, "kills", None))
        source = {"id": sid or slug(page), "name": name, "unit": unit}
        if page in SPECIAL:
            source["id"] = SPECIAL[page]
            source["category"] = "SKILLING"
        elif page in EVENTS or METAL_CHEST.match(page):
            m = METAL_CHEST.match(page)
            source["event"] = EVENTS[page] if page in EVENTS else f"{m.group(1)} key {m.group(2)}"
            source["unit"] = "chests" if page not in NAMES else unit
            source["category"] = TAB_CATEGORY.get(tabs.most_common(1)[0][0], "MINIGAME")
        elif page in monsters:
            source["npcs"] = monsters[page]
            if npc_ids[page]:
                source["npcIds"] = sorted(npc_ids[page])
            tab = tabs.most_common(1)[0][0]
            source["category"] = "BOSS" if tab == "Bosses" else "MONSTER"
        else:
            skipped[page] += len(uniques)
            continue
        source["uniques"] = uniques
        sources.append(source)

    sources += raid_sources(rows, log, pets)

    # Pages differing only in case or punctuation get -2, -3... so ids stay unique
    seen = collections.Counter()
    for s in sources:
        seen[s["id"]] += 1
        if seen[s["id"]] > 1:
            s["id"] = f"{s['id']}-{seen[s['id']]}"
    return sources, skipped, log


def raid_sources(rows, log, pets):
    out = []
    for page, (sid, name, raid, event, totals) in RAIDS.items():
        uniques = {}
        for r in rows:
            if r["page_name"] != page:
                continue
            d = json.loads(r["drop_json"])
            m = SHARE.match(str(d.get("Rarity", "")).replace(",", ""))
            variant = d.get("Dropped from", "").partition("#")[2]
            if not m or int(m.group(2)) not in totals or variant not in ("", "Normal Mode"):
                continue
            item = r["item_name"]
            if item.lower() not in log:
                continue
            uniques[item] = {"name": item, "oneIn": round(int(m.group(2)) / int(m.group(1)), 2)}
        share = sum(1 / u["oneIn"] for u in uniques.values())
        assert abs(share - 1) < 0.01, (page, share)
        out.append({"id": sid, "name": name, "unit": "raids", "category": "RAID", "event": event, "raid": raid,
                    "uniques": sorted(uniques.values(), key=lambda u: u["name"])})
    return out


def main():
    if len(sys.argv) not in (2, 3):
        raise SystemExit(__doc__)
    data = sys.argv[1]
    out = sys.argv[2] if len(sys.argv) == 3 else os.path.join(
        os.path.dirname(__file__), "..", "src", "main", "resources", "com", "drybanter", "sources.json")
    sources, skipped, log = build(data)
    with open(out, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(sources, fh, ensure_ascii=False, indent="\t")
        fh.write("\n")

    covered = {u.get("logName", u["name"]).lower() for s in sources for u in s["uniques"]}
    by_cat = collections.Counter(s["category"] for s in sources)
    print(f"{len(sources)} sources: " + ", ".join(f"{k} {v}" for k, v in sorted(by_cat.items())))
    print(f"collection log items covered: {len(covered)} of {len(log)} ({100 * len(covered) / len(log):.0f}%)")
    print("biggest skipped pages (no way to detect in game):")
    for page, n in skipped.most_common(15):
        print(f"  {page}: {n} items")


if __name__ == "__main__":
    main()
