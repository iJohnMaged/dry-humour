# Dry Banter

Your character comments, over their own head, on how dry you are going for a drop.

> 412 kills and no Skeletal visage. This is fine.

It runs on autopilot. It knows each content's unique drops and their rates, works out which
ones you are still missing from your collection log, and gets chattier the drier you get. When
the drop finally lands, you'll hear about it. Everything is client-side: only you see the text.

## Supported content

About 350 sources covering roughly 1,030 collection log items (about 60% of the log):

- **Bosses**: every boss that drops its loot on death, plus Barrows, Tempoross, Wintertodt,
  Moons of Peril, the Colosseum and Doom of Mokhaiotl.
- **Raids**: Chambers of Xeric, Theatre of Blood and Tombs of Amascut. Your chance of a
  unique is worked out per raid from your points (CoX, ToA), raid level (ToA), party size and
  mode (ToB), using the OSRS Wiki's formulas.
- **Clue scrolls**: every casket tier.
- **Minigames & chests**: Guardians of the Rift, Soul Wars, Fishing Trawler, Shades of
  Mort'ton, Brimstone and Elven crystal chests.
- **Other monsters**: slayer and other monsters with rare log drops (champion scrolls,
  revenant loot, giant keys...).
- **Skilling**: barronite deposits in Camdozaal.

Raids, chests, caskets and minigame rewards need RuneLite's Loot Tracker plugin to be on.
Not yet supported: raid pets and kits, the Gauntlet, Sailing salvage and anything bought
from a shop.

## How it knows what you're missing

Open your collection log once (any page, or search it) and Dry Banter remembers which items
you have. New items are picked up from the "New item added to your collection log" message
(turn on the game's collection log notification). Until then every unique counts as missing.

## Options

- **Chattiness**: Quiet, Normal or Chatty. Drops, duplicates and milestones (2x, 3x, 5x the
  rate) always get a line.
- **Overhead text** / **Chatbox**: where lines appear. Neither is sent to the server.
- **Content**: switch bosses, raids, clues, minigames, other monsters or skilling on and off.

## Drop data

Drop rates and collection log items come from the
[Old School RuneScape Wiki](https://oldschool.runescape.wiki) (CC BY-NC-SA 3.0).
`sources.json` is generated; to refresh it after a game update:

```
python tools/fetch_wiki_data.py <data folder>
python tools/build_sources.py <data folder>
```

The first script downloads the wiki's drop data politely (one request at a time, with
pauses); keep the data folder outside the repository.
