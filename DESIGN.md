# Dry Humour (Dry Banter) — design

Working name; hub name `dry-banter` is free (checked against all hub plugin names, 2026-12-13).

## Goal

Your character comments, over their own head, on how dry you are going for a drop.
"412 Vorkath and no visage. Cool. Cool cool cool." Runs on autopilot: no item setup,
no target picking. Purely client-side banter that only you see.

## Why

Dryness plugins exist (collection-log-dryness, drop-luck-ledger, dry-streak-tracker, ...)
but they show numbers in a panel. Banter plugins exist (pet-banter, npc-overhead-dialogue)
but they don't know about drops. Nothing combines the two.

## Constraints

- Plugin Hub compliant, small code.
- Read-only: events, chat messages, inventory, collection log widgets. No input, no menu
  changes, no network (drop rates are bundled).
- Overhead text is local only (`Actor.setOverheadText`); nothing is sent to the server.
- Unit + integration tests for detection, dryness maths and line picking.

## Core loop

1. An **attempt** happens at a tracked source (a kill, a crushed deposit, an opened reward).
2. Count it for that source (per account).
3. If a tracked unique arrived: reset its streak and say a relief or duplicate line.
4. Otherwise work out how dry you are against your **targets** and maybe say a line.

## Sources

Each source is a bundled JSON entry: id, name, attempt type, and uniques with drop rates.
Adding a source is a data change only.

| Attempt type | Counted from | Drops from | Examples |
|---|---|---|---|
| Kill count | Game message "Your X kill count is: N." | `NpcLootReceived` / `LootReceived` | Vorkath, Zulrah, GWD, DT2 bosses |
| Completion | Raid / minigame completion message | `LootReceived` (raid chest) | CoX, ToB, ToA, Barrows |
| Action | Inventory change + XP drop at a location | Inventory diff after the action | Barronite deposits, skilling pets |
| Reward opened | Casket / crate opened | `LootReceived` | Clues, Tempoross, Wintertodt (games counted from the Wintertodt kill count, since one cart holds several games) |

### Example: barronite deposits (Camdozaal)

No loot event exists. One attempt = one barronite deposit leaving the inventory near the
Barronite Crusher (cross-checked with the +30 Smithing XP drop via `StatChanged`). New items
are read from the inventory diff (`ItemContainerChanged`).

Rates (OSRS Wiki, Drop Rate Project, per deposit):

| Item | Rate |
|---|---|
| Imcando hammer (broken) | ~1/300 |
| Barronite head | ~1/200 |
| Ancient globe / ledger / astroscope / treatise / carcanet | ~1/350 each |

## Targets (autopilot)

No setup. A source's **targets** are its uniques not in your collection log.

- Collection log is read when the player opens it (any page, or the search, which loads
  everything), cached per account in RuneLite profile config.
- "New item added to your collection log: X" keeps the cache current (needs the in-game
  collection log notification on).
- Unknown log (never opened): every unique counts as a target.
- Everything obtained: "why are we still here" lines instead.
- Dryness is measured against **any missing unique** (combined rate), with item lines
  picking the rarest missing one as {item}.

## Dryness

For n attempts at combined rate p:

- `x = n · p` — how many times over the rate ({x}).
- `chance = (1 − p)^n` — how many players would be this dry or drier ({pct}).

| Tier | Condition | Behaviour |
|---|---|---|
| Fresh | x < 1 | Silent (rare "warming up" line) |
| Dry | 1 ≤ x < 2 | Occasional lines |
| Very dry | 2 ≤ x < 3 | More often |
| Cursed | x ≥ 3 (or chance < 5%) | Often, best lines |
| Spooned | Drop at x < 0.25 | Smug line |
| Relief | Target drops | Always speaks |
| Duplicate | Already-owned unique drops, target still missing | Always speaks |

Milestones (first time past 2×, 3×, 5×) always speak.

## Lines

Three pools, each split by tier, in bundled JSON:

1. **Generic** — any source. "{kc} {boss} and still nothing. This is fine."
2. **Source** — "Ramarno is lying to me." / "Vorkath has seen me more than my family."
3. **Item** — "Another globe. I have a globe collection now."

Placeholders: `{kc}`, `{boss}`, `{item}`, `{x}`, `{pct}`.

Picking:

- Weighted between pools that have lines for the tier: generic 40, source 30, item 30.
  Empty pools drop out, so any new source works with generic lines from day one.
- Skip the last ~20 lines said.
- Cooldown between lines (scaled by the chattiness setting); relief, duplicate and
  milestone lines ignore it.

## Output

- Overhead text on the local player for ~4 seconds (`setOverheadText` / `setOverheadCycle`).
- Optional chatbox copy: a game message "Name: line", never public chat, so plugins that relay
  or log your chat don't treat it as something you said.

## Config

- Chattiness: Quiet / Normal / Chatty.
- Overhead text, chat message (on/off each).
- Content types: bosses, raids, skilling, clues & rewards (on/off each).

No per-item settings.

## Data

- Per account (RuneLite profile config): attempts since last unique per source and item,
  cached collection log obtained items.
- Bundled: `sources.json` (sources, uniques, rates), `lines.json` (pools by tier).

## Not in v1

- Side panel, chat commands, manual target pin.
- Sharing lines with other players.
- Every source in the game; v1 ships a handful.

## v1 sources

Vorkath, Zulrah, GWD (4), DT2 bosses, CoX, ToB, ToA, Barrows, barronite deposits.

## Open questions

- Name.
- Final v1 source list and how many lines per pool/tier.

## Testing

- Unit: dryness maths and tiers, line picking (weights, no repeats, placeholders),
  attempt detection from chat messages / inventory diffs, collection log cache.
- Integration: mocked Client and events through a full loop (kills → dry line → drop →
  relief line, barronite crush → inventory diff).
- Manual: a few kills and deposits on the dev client.
