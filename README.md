# Dry Streak Banter

**Your character roasts your dry streak, out loud, over their own head.**

![Your character at 3x the drop rate at Vorkath](docs/screenshots/hero.png)

Every dry streak tracker gives you a number. This one gives your character something to say.
Dry Streak Banter tracks how dry you are on the collection log items you're still missing,
and your character comments on it, getting more desperate the drier you get. When the drop
finally lands, you'll hear about that too.

> 1214 kills. Only 4.7% of people are this dry. Lucky me.

- **No setup.** It already knows the uniques and drop rates of about 350 bosses, raids, clues,
  minigames and monsters. It reads your collection log to work out what you're still missing.
- **Real maths.** "3x the rate" and "only 4.7% of people are this dry" come from the real drop
  rates, counting only the items you don't have yet.
- **Client-side only.** Nothing is sent to the game server or anywhere else. Only you see the
  lines.

## What it says

Lines get more dramatic as you get drier. "Dry" means past the drop rate, "very dry" 2x past
it, and "cursed" 3x past it, or drier than 95% of players.

| When | For example |
|---|---|
| Going dry | *"I'm not dry, I'm building suspense."* |
| Very dry | *"Dry? I'm a raisin."* |
| Cursed | *"No Skeletal visage. No hope. No thoughts. Only kills."* |
| The drop lands | *"IT EXISTS. Skeletal visage EXISTS."* |
| Spooned | *"Skeletal visage at 12 kills? Skill issue, everyone else."* |
| A duplicate | *"Another Bandos boots. I wanted Bandos chestplate."* |
| Log complete | *"Log's done. I just like it here now."* |

Besides the general lines, some content has lines of its own: Vorkath, Zulrah, the God Wars
generals, the Desert Treasure II bosses, Barrows, the three raids and Barronite deposits.
Passing 2x, 3x and 5x the rate always gets a line. In between, how often your character
speaks depends on the Chattiness setting.

![A relief line when the drop finally lands](docs/screenshots/relief.png)

## Supported content

About 350 sources, covering roughly 1,030 collection log items (about 60% of the log):

- **Bosses**: every boss that drops loot on death, plus Barrows, Tempoross, Wintertodt,
  Moons of Peril, the Fortis Colosseum and the Doom of Mokhaiotl.
- **Raids**: Chambers of Xeric, Theatre of Blood and Tombs of Amascut. Your chance of a unique
  is worked out for each raid from your points, party size, raid level and mode, using the
  OSRS Wiki's formulas.
- **Clue scrolls**: every casket tier.
- **Minigames & chests**: Guardians of the Rift, Soul Wars, Fishing Trawler, Shades of
  Mort'ton, Brimstone chest and Elven crystal chest.
- **Monsters**: slayer and other monsters with rare collection log drops (champion scrolls,
  revenant loot, giant keys...).
- **Skilling**: Barronite deposits in Camdozaal (the Imcando hammer).
- **Pets** from all of the above.

Raids, chests, caskets and minigame rewards need RuneLite's **Loot Tracker** plugin to be on.

Not supported yet: raid pets and kits, the Gauntlet, Sailing salvage, skilling pets and
anything bought from a shop.

## Getting started

1. Install **Dry Streak Banter** from the Plugin Hub.
2. Open your collection log once (any page, or the search) so the plugin learns what you have.
   Until then, every unique counts as missing.
3. Turn on the game's collection log notification for new items. New items are then picked up
   automatically, including pets.
4. Go kill something.

Dry streaks are saved per account and carry over between sessions.

## Settings

![The settings panel](docs/screenshots/settings.png)

| Setting | What it does |
|---|---|
| **Chattiness** | Quiet, Normal or Chatty: how often your character speaks while going dry. |
| **Overhead text** | Show the line above your character's head. |
| **Chatbox** | Also show it in your chatbox, as *YourName: line*. |
| **Bosses / Raids / Clues / Minigames / Monsters / Skilling** | Choose which content your character comments on. |

Drops, duplicates and milestones always get a line, whatever the chattiness.

![The line in the chatbox](docs/screenshots/chatbox.png)

## FAQ

**Can other players see it?** No. Overhead text and chat lines exist only in your client.
Nothing is sent to the game server or to any other service.

**Does it automate anything?** No. It only shows text in your own client. It doesn't click,
type or act for you.

**It says I'm dry on something I already have.** Open that collection log page once, and the
plugin will update.

**How is "x times the rate" worked out?** For every kill or chest, it adds that attempt's
chance of one of the items you're missing. Items you get drop out of the sum, and raids use
your personal chance for that raid. "This dry" is the chance of getting none of them in all
those attempts.

## Drop data

Drop rates and collection log items come from the
[Old School RuneScape Wiki](https://oldschool.runescape.wiki), used under
[CC BY-NC-SA 3.0](https://creativecommons.org/licenses/by-nc-sa/3.0/). `sources.json` is
generated from it. To refresh it after a game update:

```
python tools/fetch_wiki_data.py <data folder>
python tools/build_sources.py <data folder>
```

The first script downloads the wiki's drop data politely (one request at a time, with pauses).
Keep the data folder outside the repository.
