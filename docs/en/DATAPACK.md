# Making a trainer datapack

One trainer is one JSON file. No code, no recompiling: a datapack is enough, and `/reload`
applies your changes without restarting the server.

For installing the mod and for the commands, see the [README](../../README.md).

*Cette page existe aussi [en français](../DATAPACK.md).*

**Would rather not write the JSON by hand?** The [online
editor](https://matheo-1712.github.io/cobblemon-trainers/) lays out the fields of this page as a
form, names the traps as you go, and hands you the **whole pack** as a `.zip` - music, skins and
language files included, with the `sounds.json` written for you.

## Contents

- [Layout](#layout) · [Where to put the pack](#where-to-put-the-pack)
- [Your first trainer](#your-first-trainer) · [Field reference](#field-reference)
- [Categories](#categories) · [Locking a trainer](#locking-a-trainer) ·
  [Advancements](#advancements) · [Calling a trainer over](SPAWNING.md)
- [Rematches and rewards](#rematches-and-rewards) ·
  [Farmable or not](#farmable-or-not) · [Progress tracking](#progress-tracking)
- [The team format](#the-team-format) · [Randomly drawn team](#randomly-drawn-team) · [The `Aspects:` line](#the-aspects-line) ·
  [The `Fallback Item:` line](#the-fallback-item-line)
- [Skins](#skins) · [Dressing a trainer](COSMETICS.md) ·
  [Battle music](#battle-music) ·
  [Versus screen](INTROS.md) · [Battle gimmicks](GIMMICKS.md) ·
  [Translating your text](#translating-your-text)
- [Testing your pack](#testing-your-pack) · [Common mistakes](#common-mistakes)

## Layout

```
my_pack/
├── pack.mcmeta
└── data/my_pack/                       ← your namespace
    └── cobblemontrainers/
        ├── trainers/                   ← the trainers
        │   ├── pack.json               ← pack order in the Battle Phone (optional)
        │   ├── red.json                → my_pack:red
        │   └── champions/              ← a folder is a category
        │       ├── category.json       ← how the category shows up (optional)
        │       └── erika.json          → my_pack:champions/erika
        ├── intro/                      ← the versus screens (see INTROS.md)
        │   └── gym.json                → my_pack:gym
        └── leagues/                    ← the leagues (see LEAGUES.md)
            └── council.json            → my_pack:council
```

```json
{ "pack": { "pack_format": 48, "description": "My trainers" } }
```

`pack_format` is **48** for a Minecraft 1.21.1 datapack.

- The folder being read is `cobblemontrainers/`, straight under your namespace - the same
  level as Cobblemon's own `species/` and `npcs/`. It is named after the mod rather than a
  generic `trainers/`, which keeps it from colliding with other mods. Everything the mod reads
  sits in it, one sub-folder per kind: `trainers/`, [`intro/`](INTROS.md) and [`leagues/`](LEAGUES.md).
- **The ID is `<namespace>:<path>`, subfolders included**, `trainers/` left out:
  `trainers/champions/erika.json` gives `my_pack:champions/erika`. That folder is also the
  trainer's [category](#categories).
- `category.json` describes its folder, and `pack.json` at the root of `trainers/` sets the
  pack's order; neither is read as a trainer.
- A pack loaded later overrides a trainer with the same ID, like any other datapack resource.
  An invalid file is skipped, the error goes to the log, and the other trainers still load.

### Where to put the pack

| Route | Location | Formats | Loads | Enabled |
| --- | --- | --- | --- | --- |
| Mods folder | `mods/` | folder, `.zip`, `.jar` | `data/` **and** `assets/` | automatically, every world |
| Datapack | `<world>/datapacks/` | folder, `.zip`, `.jar` | `data/` | per world, on discovery |
| Resource pack | `resourcepacks/` | folder, `.zip`, `.jar` | `assets/` | ticked in the options |

What decides is what your pack contains:

- **Trainers only** (`data/` alone) - either of the first two routes works.
- **Trainers plus translations or music** (`data/` and `assets/`) - `mods/` is the only route
  that loads both halves from one file. Otherwise you have to ship the same archive twice,
  in `datapacks/` **and** in `resourcepacks/`.
- **A skin shipped as an image** (`skin.type: texture`) - `mods/` is mandatory: the image is
  read by the server, and that is the only place it looks.

A pack dropped in `mods/` needs **nothing but its `pack.mcmeta`**, at the root of the archive.
No `fabric.mod.json`, no code: the mod picks up any folder or archive in `mods/` carrying a
`pack.mcmeta` and exposes it as a datapack *and* as a resource pack, client-side and
server-side alike. It shows up in `/datapack list` under the ID `mods/<file name>`.

Adding a `fabric.mod.json` is still allowed: Fabric then takes the pack for a mod and loads it
itself, which lets you declare `"depends": { "cobblemon-trainers": "*" }` - so a clear error at
startup rather than a pack loading for nothing. In exchange, a malformed `fabric.mod.json`
stops the game from starting.

An archive serving **both sides** declares a range, otherwise the resource pack screen calls it
incompatible (`pack_format` is 48 for data, 34 for resources):

```json
{
  "pack": {
    "pack_format": 48,
    "supported_formats": { "min_inclusive": 34, "max_inclusive": 48 },
    "description": "My trainers"
  }
}
```

Finally, `datapacks/` is declared as data and nothing else: an `assets/` folder put there is
**never** read, whatever the archive format. That is exactly what the `mods/` route works
around.

## Your first trainer

`data/my_pack/cobblemontrainers/trainers/red.json`:

```json
{
  "name": "Red",
  "skin": { "type": "player_username", "value": "Red" },
  "battle": {
    "level": 88,
    "difficulty": 5,
    "music": "my_pack:battle_music.finale"
  },
  "messages": {
    "start": "Ready?",
    "win": "Well played.",
    "lose": "Come back when you are ready."
  },
  "progress": { "rematch": "never" },
  "rewards": [{ "item": "cobblemon:master_ball", "count": 1 }],
  "team": [
    "Pikachu (M) @ Light Ball\nAbility: Static\nLevel: 88\nShiny: Yes\nEVs: 252 SpA / 4 SpD / 252 Spe\nTimid Nature\n- Thunderbolt\n- Iron Tail",
    "Snorlax (M) @ Leftovers\nAbility: Thick Fat\nLevel: 88\n- Body Slam\n- Earthquake"
  ]
}
```

Then, in game: `/reload`, followed by `/cobblemontrainers spawn my_pack:red`.

## Field reference

Everything is optional: `{}` is a valid trainer, if not a very interesting one.

### Root

| Field | Default | What it does |
| --- | --- | --- |
| `name` | `Trainer` | The name shown above the trainer |
| `skin` | Steve | [Skin](#skins) |
| `team` | `[]` | The team, **one Pokémon per entry**, in [Showdown format](#the-team-format) |
| `teams` | `[]` | Teams by level tier: `{"maxLevel": 15, "team": [...]}`. When the battle opens, the first whose `maxLevel` ≥ the trainer's level replaces `team`; past all of them, `team` |
| `teamPool` | - | Pokémon [drawn before each battle](#randomly-drawn-team) to complete `team` |
| `battle` | - | The battle itself, below |
| `messages` | - | What the trainer says |
| `progress` | - | What beating them changes |
| `rewards` | `[]` | Items handed to and commands run for the winner |
| `loseRewards` | `[]` | [The same, for whoever loses](#lose-rewards) |
| `requires` | - | [What it takes to battle them](#locking-a-trainer) |
| `notCallable` | `false` | `true` blocks Battle Phone calls ([details](SPAWNING.md)) |
| `location` | - | [Where to find them, and calling them from the Battle Phone](SPAWNING.md) |
| `cosmetics` | - | [What they wear and what they hold](COSMETICS.md) |
| `entity` | - | How they take blows and shoves, below |

**➜ The `location` block is covered in [SPAWNING.md](SPAWNING.md)**, with its conditions, its
text and everything the mod does around a call. Declaring it is what makes a trainer callable;
leaving it out makes a trainer you have to go and find.

### `battle`

| Field | Default | What it does |
| --- | --- | --- |
| `level` | `1` | Level of the Pokémon that have **no** `Level:` line, or an automatic level block |
| `format` | `singles` | `singles`, `doubles`, `triples` - aliases `solo`, `duo`, `trio`, suffix `_50` |
| `difficulty` | `5` | [How well the AI plays](DIFFICULTY.md), from 0 (at random) to 5 (playing to win) |
| `healParty` | `true` | Heals the trainer's team before and after every battle |
| `music` | the mod's track | Sound ID played during the battle, `null` for silence |
| `gimmicks` | `[]` | [Battle gimmicks](GIMMICKS.md) the trainer uses: `mega`, `zmove`, `max`, `terastal` |
| `intro` | - | [Versus screen](INTROS.md) before the battle: an intro's id, or absent for none |
| `challengeRange` | `0` | How far away, in blocks and up to `16`, a right-click challenges the trainer. `0`: normal reach |

The `_50` suffix (`singles_50`, `doubles_50`, `triples_50`) puts **both teams** at level 50 for
the battle. `level` therefore has no visible effect on a `_50` trainer.

`level` can also be written as a block:

| Field | Default | What it does |
| --- | --- | --- |
| `auto` | `false` | `true`: the team follows the player's highest Pokémon, fainted included |
| `value` | `1` | Fixed level; with `auto`, the spawn level before the first battle |
| `offset` | `0` | Gap with that Pokémon: `5` above, `-5` below |
| `min` / `max` | - | Bounds of the automatic level |

With `auto`, the level is recomputed for every battle and **also** replaces the `Level:` lines.
The Battle Phone shows the one the player would face.

| Example | Effect |
| --- | --- |
| `"level": 50` | Level 50 |
| `"level": {"auto": true}` | Same level as the player |
| `"level": {"auto": true, "offset": 5}` | Always 5 levels above |
| `"level": {"auto": true, "offset": -5, "min": 10, "max": 60}` | 5 below, between 10 and 60 |

The battle is fought on copies. Both teams enter it **automatically healed** - full HP, statuses
cleared, PP restored -, a fainted Pokémon included. And nothing comes back out: whatever the
outcome, win, loss or interrupted battle, the player's team gets back the HP, statuses and PP it
had before. It still earns its experience and EVs.

So the healing only lasts as long as the battle: a Pokémon fainted before a `_50` is still
fainted after it. No healing item is needed to start a battle, and none is saved either.

`level` is not `difficulty`: the first is the Pokémon's level - and only a fallback, for
Showdown entries with no `Level:` line -, the second is how well the AI plays. A level 100
trainer at `difficulty: 0` is still easy.

`difficulty` also decides what the mod corrects in Cobblemon's AI: nothing below `3`, the
impossible mistakes at `3`, entry hazards and screens at `4`, and reading the battle in full at `5`.

**➜ Exactly what each level does is in [DIFFICULTY.md](DIFFICULTY.md)**, together with the
`/cobblemontrainers debugai` command, which shows you in battle what the mod corrected and why.

`healParty: false` carries damage and PP from one battle to the next - handy for a boss you
wear down over several attempts. Its fainted Pokémon move to the back of the team, so that it
opens the next battle with one still standing.

With a [healing machine](#entity) near their post, the trainer no longer heals by magic: they
walk to it after the battle. With `healParty` they go as soon as their team is scratched;
without it, only once their whole team has fainted.

`challengeRange` lets a trainer be challenged from afar - a champion up on their stage, a
trainer behind a counter. Aim at them and right-click, with no wall in between: the same
dialogue opens as up close. Whatever is within normal reach comes first, block or entity. The
client needs the mod: it is what spots the trainer being aimed at.

**➜ `gimmicks` is covered in [GIMMICKS.md](GIMMICKS.md)**: the stone, the Z-Crystal and the Tera
type to hand the Pokémon, when the trainer uses them, and what has to be installed for each.

A `doubles` battle needs at least 2 Pokémon **on each side**, a `triples` at least 3. If either
team is too short, Cobblemon refuses the battle and says so in the chat. On the player's side
you also need 2 or 3 Pokémon **able to fight**, wherever they sit in the team: the mod says so
in the dialogue box, before the battle, rather than let it lock up.

### `messages`

| Field | What it does |
| --- | --- |
| `greeting` | On right click, above the Battle / Cancel buttons |
| `start` | After accepting, just before the battle opens |
| `decline` | After pressing Cancel |
| `win` | If the player wins |
| `lose` | If the player loses |
| `hit` | When a player strikes an [`invulnerable`](#entity) trainer |
| `alreadyDefeated` | In place of `greeting`, to a player who has beaten a [`"rematch": "never"`](#progress) trainer, or one whose `cooldown` is still running |
| `away` | In place of `greeting`, while the trainer is off healing at a [healing machine](#entity) |

All of them go through Cobblemon's dialogue box, never the chat. `hit` is only said by an
invulnerable trainer, and only to a melee blow; anywhere else it is ignored and the load says so.
Without `alreadyDefeated`, the mod answers with its own line; it is only said by a
`"rematch": "never"` trainer or one with a `cooldown`, and anywhere else the load says so. It is also the answer to a
call from the [Battle Phone](SPAWNING.md).

A trainer who refuses the battle says so in the same box, in place of `greeting` and without the
Battle button: already beaten with no rematch - or not yet -, a requirement not met, or the player's team
fainted. All of it is checked again when the player clicks Battle.

### `progress`

| Field | Default | Values | What it does |
| --- | --- | --- | --- |
| `rematch` | `unlimited` | `unlimited`, `never` | Whether they can be challenged again once beaten |
| `cooldown` | - | `24h`, `30m`, `1d12h`… | [Wait before a rematch](#wait-before-a-rematch), once beaten |
| `listed` | `true` | boolean | Shows up in the Battle Phone and `/cobblemontrainers list` |
| `hideAfterDefeat` | `false` | boolean | Hides the trainer in the player's Battle Phone after their victory; keeps victories, rematch rules and the operator listing |

### `entity`

| Field | Default | What it does |
| --- | --- | --- |
| `invulnerable` | `false` | No player, mob or the world hurts them, so they are not knocked back either; `/kill` and the void still go through |
| `pushable` | `true` | `false`: entities that bump into them no longer push them |
| `healAtMachine` | `true` | Heals their team at a Cobblemon healing machine near their post, then walks back |
| `healingRange` | `12` | How far (1 to 32 blocks) around their post they look for a machine |

Battles and the right click are unchanged. Vanilla's `Invulnerable` tag does nothing on a
trainer: this block is what does it. It is applied every time the trainer loads, so it also
reaches trainers already placed and those a trainer spawner block brings back.

**Healing machine.** Once the battle is over and the dialogue box closed, a trainer whose team
needs it walks to the nearest free machine, really uses it (Poké Balls on the tray, sound,
charge spent), then walks back to their post and turns to face their original direction.
"Needs it" follows [`battle.healParty`](#battle): with it, the slightest scratch; without it,
the whole team fainted. On the way, they answer with `messages.away` instead of offering a
battle. With no machine in range nothing changes: `healParty` heals on the spot as before. A busy
or empty machine is waited for; a blocked path never leaves the trainer stranded away from their
post. Trainers called from the Battle Phone and league opponents stay put.

## Categories

**A trainer's folder is their category.** Nothing to declare: putting `erika.json` in
`champions/` is what makes her a champion. Categories group the Battle Phone list and
`/cobblemontrainers list`, and they are what [locks](#locking-a-trainer) and
[advancements](#advancements) can point at.

A `category.json` **inside the folder** gives it a name and a place, both optional:

```json
// cobblemontrainers/trainers/champions/category.json
{ "name": "category.my_pack.champions", "order": 1 }
```

| Field | Default | What it does |
| --- | --- | --- |
| `name` | the folder name | Display name, [translatable](#translating-your-text) like a trainer's |
| `order` | after the others | Place in the pack's page, smallest at the top |

- A category with no file shows up under its folder name and is sorted after the ones carrying
  an `order`, alphabetically.
- Trainers sitting at the root form one last group, under a heading supplied by the mod
  ("Trainers"). A pack that uses no category at all shows no heading: the list is exactly what
  it used to be.
- A subfolder of a subfolder is a category in its own right (`champions/kanto`), with its own
  `category.json`.

A `pack.json` **at the root of `trainers/`** sets the pack's global order in the Battle Phone
and `/cobblemontrainers list`:

```json
{ "order": 1 }
```

The smallest `order` comes first. Packs without one follow, sorted by namespace. This ranks
packs; `category.json` ranks categories within a pack.

## Locking a trainer

The `requires` block closes a trainer off until a player has done what it asks. They then turn
the challenge down politely, listing what is missing - and by default they do not even show up
in the Battle Phone.

```json
"requires": {
  "defeated": ["champions/jasmine", "champions/brock"],
  "victories": { "count": 8, "category": "champions" },
  "items": [{ "item": "my_pack:boulder_badge", "count": 1 }],
  "party": [{ "pokemon": "staraptor", "count": 1 }],
  "advancement": "my_pack:league_access",
  "scores": [{ "objective": "league_quest", "min": 3, "label": "Quest steps" }],
  "hidden": false,
  "message": "trainer.my_pack.champion.locked"
}
```

| Field | What it does |
| --- | --- |
| `defeated` | Trainers that must have been beaten. Without a namespace, the ID is read inside the pack of the trainer requiring it - path included (`champions/jasmine`) |
| `victories` | A number of trainers beaten: `count`, narrowed by `pack` and/or `category`. `count: "all"` means **every trainer in the group**; leaving `count` out requires one victory; an empty object adds no condition |
| `items` | Items the player has to be carrying, full ID. **Never consumed** |
| `party` | Pokémon the player has to have with them: `pokemon` is written the way `/pokespawn` takes it, `count` says how many. **Never taken** |
| `advancement` | An advancement that must have been earned, vanilla or from a pack |
| `scores` | Scoreboard scores: `objective`, `min` and/or `max` (inclusive; with neither, at least 1), `label` to replace the objective's display name |
| `team` | [Rules on the player's whole party](#rules-on-the-players-team): maximum level, labels, healing |
| `hidden` | `true` by default: the trainer is absent from the Battle Phone while locked. `false` keeps them there, locked and with their conditions shown |
| `message` | What the trainer answers. By default, a line from the mod - the list of what is missing is appended either way |
| `details` | `true` by default. `false` keeps the list of what is missing quiet, in the refusal as in the Battle Phone |
| `hint` | With `details: false`, the clue shown in place of the list. Without one, the Battle Phone only says "not yet" |

- **Every declared condition has to be met.** They add up, they are never alternatives.
- `victories` only counts `listed` trainers, and **never the trainer requiring it**: a champion
  can therefore ask for "beat every champion".
- An item, species, trainer or advancement ID that cannot be found counts as unmet, with a
  warning in the log: a typo closes a trainer off, it never opens them up.
- `party` reads the **party** only, never the PC, and **only what is written is checked**:
  `staraptor` accepts any level, gender and form, fainted included. The rest of the syntax
  follows: `staraptor shiny=true` asks for a shiny, `rotom appliance=wash` for one form.
- A player with **no score** on the objective does not meet it, whatever the bounds; nor does
  anyone when the objective does not exist, with a warning.
- Two texts, two situations: `message` answers the player turned down, `messages.greeting` the
  one who meets everything.
- `details: false` only hides **what** the conditions are: `/cobblemontrainers list` still
  counts them, being the operator's view.
- The refusal is returned **before** the battle is built: no healed team, no music.

### Rules on the player's team

`party` asks for one given Pokémon; `team` says what **the whole party** has to respect.

```json
"requires": {
  "team": {
    "maxLevel": 50,
    "allowedLabels": ["gen1", "gen2"],
    "bannedLabels": ["legendary", "mythical"],
    "heal": "before"
  }
}
```

| Field | Default | What it does |
| --- | --- | --- |
| `maxLevel` | - | Maximum level, inclusive. The Pokémon's real level, even in a format that adjusts it |
| `allowedLabels` | `[]` | Every Pokémon needs **at least one** of these labels |
| `bannedLabels` | `[]` | No Pokémon may have any. Banned wins over allowed |
| `heal` | - | Heals the player's party: `before`, `after` (won or lost) or `both` |

- **Labels are those of Cobblemon's species**: `gen1` to `gen9`, `legendary`, `mythical`,
  `restricted`, `ultra_beast`, `paradox`, `powerhouse`, `starter`, `baby`, `fossil`,
  `alolan_form`, `galarian_form`, `hisuian_form`... Those a pack adds to its species work too; to
  name them, translate `cobblemon-trainers.label.<label>`.
- **The form is what counts**: an Alolan Raichu is `gen7`, not `gen1`.
- The refusal names the Pokémon to leave behind. A fainted one counts like the others.
- **These rules never hide the trainer**, even with `hidden: true`: they would vanish from the
  Battle Phone for a legendary taken along, without a word to the player. `hidden` only follows
  the other conditions.
- `heal` alone locks nothing. With `before` or `both`, a player whose party is wiped out may
  battle; the healing only happens if the battle opens.
- A label no species has is reported in the log when a player shows up.
- A [league](LEAGUES.md) looks at none of this, healing included.

## Advancements

Beating a trainer fires the `cobblemon-trainers:trainer_defeated` criterion. Your advancements
are then ordinary advancements - title, icon, tree, toast and rewards are Minecraft's.

```json
// data/my_pack/advancement/boulder_badge.json
{
  "display": {
    "icon": { "id": "cobblemon:poke_ball" },
    "title": { "translate": "advancement.my_pack.boulder_badge.title" },
    "description": { "translate": "advancement.my_pack.boulder_badge.description" },
    "frame": "task"
  },
  "criteria": {
    "beaten": {
      "trigger": "cobblemon-trainers:trainer_defeated",
      "conditions": { "trainer": "my_pack:champions/brock" }
    }
  }
}
```

| Condition | What it matches |
| --- | --- |
| `trainer` | The trainer beaten |
| `category` | Their category |
| `pack` | Their namespace |
| `count` | How many **different** trainers matching the filters above the player has beaten |

All optional and cumulative; with none of them, the criterion is met on the first trainer
beaten. `trainer` and `category` accept a full ID (`my_pack:champions/brock`) or a bare path
(`champions/brock`), which then matches in every namespace.

"Beat all 8 champions" therefore fits in one criterion:

```json
"conditions": { "pack": "my_pack", "category": "champions", "count": 8 }
```

The count is read from the saved progress, the very same one `/cobblemontrainers list` shows:
it survives a restart and is not wiped by `/reload`.

## Rematches and rewards

`progress.rematch` decides whether the trainer can be challenged again, `rewards` decides what
you get, and each reward decides for itself how often it drops.

A rematchable trainer is therefore a **way to farm**, and your pack decides which one: berries
on every win, an ore, a resource you get no other way. The mod ships none of those loops, only
what it takes to write them.

```json
{
  "progress": { "rematch": "never" },
  "rewards": [
    { "item": "cobblemon:master_ball", "count": 1 },
    { "item": "cobblemon:rare_candy", "count": 10 },
    { "item": "minecraft:diamond" }
  ]
}
```

**What is remembered is the trainer's ID**, not the NPC standing in the world. Beating one copy
beats them all: putting ten of them on a map does not give ten battles, and killing the one you
beat to spawn them again does not reset anything.

- **Only a win counts.** A loss, a flee, a `/stopbattle` or a trainer vanishing mid-battle
  record nothing.
- **It is per player.** A trainer beaten by one player is still there for the others.
- **The memory lives in the world**, not in the datapack: `/reload` does not clear it. Renaming
  or moving a file changes its ID, so it starts over.

| Field | Default | What it does |
| --- | --- | --- |
| `item` | - | Full ID, with optional components in `[]` as in `/give` in 1.21.1; without the command or count |
| `command` | - | Command run for the winner, instead of an `item`; see [below](#a-command-as-a-reward) |
| `count` | `1` | How many, clamped to 1-6400; items only |
| `hidden` | `false` | Keep it off the Battle Phone |
| `firstWinOnly` | `false` | Only drop on this player's first win |

Items go to the inventory, whatever does not fit drops at the player's feet, and every item
received is announced in the chat. An unknown item or invalid components are skipped with a warning, the
others are handed over all the same.

Example of a named badge; the name's quotes are escaped for the trainer JSON:

```json
"rewards": [{
  "item": "minecraft:honeycomb[custom_name='{\"text\":\"Hive Badge\",\"color\":\"gold\",\"bold\":true}']",
  "count": 1,
  "firstWinOnly": true
}]
```

**The Battle Phone shows the rewards on a trainer's page**, even before they have been beaten:
unlike their team, a reward is the reason to try. `hidden` takes a line off that display without
changing anything about what is handed over - the player finds out by winning. Marking every
line `hidden` is how you get a trainer whose rewards are a complete surprise.

```json
"rewards": [
  { "item": "cobblemon:rare_candy", "count": 10 },
  { "item": "cobblemon:master_ball", "hidden": true }
]
```

### A command as a reward

A line carries an `item` **or** a `command`, never both - the line would be skipped with a
warning. `hidden` and `firstWinOnly` apply to it the same way.

```json
"rewards": [
  { "command": "xp add @s 500 points" },
  { "command": "eco give {player} 1000", "firstWinOnly": true }
]
```

| Rule | Detail |
| --- | --- |
| Executor | The winner: `@s` and `~` are them and their position |
| `{player}` | Replaced by their name, for commands that take a name rather than a selector |
| Permission | That of datapack functions (`function-permission-level`, 2 by default) |
| Output | Hidden from the player; a failure is written to the server log |
| Leading `/` | Optional |
| Battle Phone | Never shown: there is nothing to draw |

Each winner of a multi-player battle runs the command for themselves.

### Farmable or not

`firstWinOnly` decides, **reward by reward**, whether it drops again on later wins. By default
it does: a reward can be farmed for as long as the trainer accepts a rematch.

That is what lets one battle give a trophy once and consumables every time:

```json
"progress": { "rematch": "unlimited" },
"rewards": [
  { "item": "cobblemon:link_cable", "firstWinOnly": true },
  { "item": "cobblemon:exp_candy_l", "count": 5 }
]
```

The Link Cable drops once, the candies on every win. The Battle Phone page says so: a
`firstWinOnly` reward carries a marker, an outline while it is still to be won and filled once
it has been, and its icon is greyed out from then on. The tooltip spells it out.

`firstWinOnly` does nothing on a `"rematch": "never"` trainer: there is never a second win to
tell apart.

### Wait before a rematch

`progress.cooldown` makes a player wait between two wins: a daily farm rather than an endless one.

```json
"progress": { "cooldown": "24h" }
```

- A number and a unit - `d` (days), `h`, `m`, `s` -, which add up: `1d12h`. A bare number or an
  unreadable duration is reported at load, and rematches then have no delay.
- **In real time**, not game time: sleeping skips nothing, and the wait runs while the server is
  off. It survives a restart.
- **It starts at the win**, a win in a [league](LEAGUES.md) included. After a loss, the player can
  try again at once.
- **It is per player and per trainer.** Changing the duration then `/reload` also applies to waits
  already running; a win from before the `cooldown` was added holds nobody back.
- The trainer says how long is left, under `messages.alreadyDefeated` when there is one.
  `/cobblemontrainers list` shows it too, and `/cobblemontrainers defeat <id> reset` lifts it.
- With `"rematch": "never"` it means nothing (reported at load).

### Lose rewards

`loseRewards` is written like `rewards` and serves the player who **loses** to the trainer -
most often a command, to move a story forward even on a failure.

```json
"loseRewards": [
  { "command": "tp @s 120 64 -340" },
  { "command": "scoreboard players add @s league_losses 1" }
]
```

- **Every loss pays**: nothing records it, so `firstWinOnly` means nothing here (flagged at
  load).
- Fleeing, a `/stopbattle` or a trainer who disappears are not losses.
- The Battle Phone never shows them.

## Progress tracking

Two ways into the same data.

`/cobblemontrainers list [<player>]` lists trainers by category and says which ones the player
has beaten:

```
Trainers of RereBleue - 1 / 3 defeated
Champions - 1 / 2
✔ my_pack:champions/jasmine - Jasmine (no rematch)
✘ my_pack:champions/champion - The Champion (locked, 1 requirement(s) left)
Trainers - 0 / 1
✘ my_pack:rival - Rival
```

The **Battle Phone** item (`cobblemon-trainers:battle_phone`) shows an ordinary player the same
thing, in a screen: one page per datapack, a heading per category, each trainer's skin and their
state, with a search field and filters. It also shows **a trainer's team once they have been
beaten**, models and all - before that, one Poké Ball per Pokémon only says how many there are,
the server refusing to send the team.

The trainer's page tells the rest before the battle: the conditions still missing, the rules on
the team and whether the player's own follows them (unless `requires.details` is `false`), the
wait before a rematch, and the free healing.

After a victory, the music button plays the trainer's theme if they have one. Clicking again, selecting another trainer or closing the phone stops the preview; battle music takes priority.

Three differences between the two:

- The Battle Phone **hides** trainers locked with `hidden`; `/cobblemontrainers list` always
  shows them, along with how many conditions are left. That is the operator's view.
- `"listed": false` takes the trainer out of both. It is a display setting, not a memory one:
  wins are still recorded, so `rematch` and `firstWinOnly` keep working.
- The demo trainers shipped with the mod appear in both, on their own page - your namespace
  makes yours.

## The team format

**One entry in the `team` array = one Pokémon**, its lines separated by `\n`: the block Showdown
exports, pasted as is.

```json
"team": [
  "Gyarados (M) @ Leftovers\nAbility: Intimidate\nLevel: 64\n- Waterfall",
  "Vaporeon (F)\nLevel: 62\n- Surf"
]
```

Lines that are recognised, on top of the first one:

| Line | Example |
| --- | --- |
| First line | `Nickname (Species) (M) @ Item` - nickname, gender and item optional |
| Form | `Aspects: rlm, poison` |
| Fallback item | `Fallback Item: Life Orb` |
| Ability | `Ability: Static` |
| Level | `Level: 88` |
| Shiny | `Shiny: Yes` |
| Alpha | `Alpha: Yes` - bigger, Alpha mark; moves and stats untouched |
| Tera type | `Tera Type: Fairy` - see [GIMMICKS.md](GIMMICKS.md) |
| Allowed gimmicks | `Gimmicks: max` or `Gimmicks: none` - see [GIMMICKS.md](GIMMICKS.md#keeping-a-gimmick-to-some-pokémon) |
| Gender | `Gender: M` |
| EVs | `EVs: 252 SpA / 4 SpD / 252 Spe` - a stat left out is 0 |
| IVs | `IVs: 0 Atk` - a stat left out is 31, as on Showdown |
| Nature | `Timid Nature` |
| Move | `- Thunderbolt`, or `- Hidden Power [Fire]`: without an `IVs:` line, the IVs are the ones for that type |

Any other line is ignored silently: a Showdown export pastes in without cleaning up.

Three details that catch people out:

- **Names are written the way Showdown writes them**, punctuation included: `U-turn`,
  `Will-O-Wisp`, `Farfetch'd`, `Flabébé`, `Mr. Mime` are converted to Cobblemon identifiers.
  A move that does not exist is skipped with a warning, and the Pokémon shows up with the rest.
  The one exception is the form suffix (`Raichu-Alola`): see [`Aspects:`](#the-aspects-line).
- **A held item with no namespace is looked up in `cobblemon:` first**: `Light Ball` becomes
  `cobblemon:light_ball`, `Heavy-Duty Boots` becomes `cobblemon:heavy_duty_boots`. Failing that,
  the same name is looked up across every loaded mod, and is only accepted when exactly one
  matches - which is what makes `@ Charizardite X` work without naming the mod providing it.
  Ambiguous or not found, the item is skipped with a warning and the Pokémon shows up
  empty-handed, unless it declares a [fallback item](#the-fallback-item-line). Write the ID out
  in full (`minecraft:stick`) to settle any doubt.
- **Stat abbreviations are translated by the mod**: `HP`, `Atk`, `Def`, `SpA`, `SpD`, `Spe`, and
  the long names. An abbreviation outside that list is ignored silently.

## Randomly drawn team

`teamPool` completes `team` with Pokémon **drawn before each battle**: a rematch is no longer the
same fight. `team` becomes the fixed core, always there and always first.

```json
"team": ["Lapras\nLevel: 40\n- Surf"],
"teamPool": {
  "count": 2,
  "pokemon": ["Vaporeon\n- Surf", "Starmie\n- Psychic", "Gyarados\n- Waterfall", "Slowbro\n- Yawn"]
}
```

| Field | Default | What it does |
| --- | --- | --- |
| `count` | enough to reach 6 | How many are drawn, never the same one twice |
| `pokemon` | `[]` | The pool, written like `team` |

- **Without `team`**, the whole team is drawn.
- **The written order is kept** among those drawn: an ace written last stays last when it comes out.
- **With `teams`, each tier has its own `teamPool`**, beside its `team`. The one at the root only
  serves past the tiers: a level 60 pool never completes a beginner's team.

  ```json
  "teams": [{ "maxLevel": 20, "team": ["Squirtle"], "teamPool": { "count": 1, "pokemon": ["Psyduck", "Poliwag"] } }]
  ```

- The [versus screen](INTROS.md) shows the team drawn, the one about to fight.
- With `"healParty": false`, a worn team is kept: drawing again would heal it. The next draw waits
  until it is whole again.
- The Battle Phone shows **the last team the player beat**. Neither a `/reload` nor a new draw
  changes it.
- A pool that changes nothing - empty, too small, or with no room left in the team - is reported
  at load.

## The `Aspects:` line

A form is not a separate species in Cobblemon: it is the same species carrying different
**aspects**. An Alolan Raichu is a `raichu` with the `alolan` aspect. The `Aspects:` line lists
them, separated by commas or spaces:

```json
"team": ["Haxorus @ Life Orb\nAspects: rlm, poison\nAbility: Venomedge\nLevel: 65\n- Poison Jab"]
```

| Feature type | Aspect | What to write |
| --- | --- | --- |
| Flag (`"type": "flag"`) | `alolan`, `rlm` | `Aspects: alolan` |
| Choice (`"type": "choice"`) | `wash-appliance` | `Aspects: appliance=wash` |

A choice feature is not declared by its aspect but by its `feature=value` pair: Rotom-Wash's
`wash-appliance` aspect comes from the `appliance` feature set to `wash`. The feature's name is
the name of the `data/<ns>/cobblemon/species_features/<name>.json` file.

- **Where to find them**: in the `aspects` field of the form, in the pack that adds it
  (`data/<ns>/cobblemon/species/…` or `species_additions/…`).
- **How to check**: the line uses exactly the same syntax as `/pokespawn`, so
  `/pokespawn haxorus rlm=true poison=true` in game tells you straight away.
- **An unknown aspect is ignored** with a warning: the trainer gets the Pokémon in its base
  form. Typically, the pack defining the form is not loaded.
- **The form needs nothing else**: stats, types, abilities and model all follow.

## The `Fallback Item:` line

What the Pokémon holds when the item on its first line does not exist - typically because the
mod providing it is not installed.

```json
"team": ["Charizard @ Charizardite X
Fallback Item: Life Orb
Level: 80
- Flare Blitz"]
```

- **The first item that exists is the one held**, the rest are ignored. Several
  `Fallback Item:` lines are tried in the order they are written.
- **The rule covers any item**, not just Mega Stones: the mod only looks at what the game has
  registered.
- **When nothing resolves**, the Pokémon shows up empty-handed, exactly as without the line.

## Skins

```json
"skin": { "type": "player_username", "value": "RereBleue" }
"skin": { "type": "player_uuid",     "value": "4199c666-1193-49b6-8986-099d872d5adf" }
"skin": { "type": "texture",         "value": "my_pack:textures/trainers/red.png", "model": "slim" }
"skin": { "type": "model",           "value": "my_pack:red", "aspects": ["winter"] }
```

The first two download the skin from the Mojang API when the trainer spawns: they need network
access and an account that exists. If an image cannot be resolved, the trainer keeps the
default skin and the reason is in the log.

`texture` takes the full path under `assets/`, namespace first and `.png` included:
`my_pack:textures/trainers/red.png` points at `assets/my_pack/textures/trainers/red.png`. The
file is an **ordinary player skin**, a 64×64 PNG with transparency, rendered on the Steve rig or
on Alex's with `"model": "slim"`.

That route has three particularities:

- **The image is read by the server**, which sends it to the clients along with the trainer: a
  player who does not have your pack still sees the right skin.
- **So it has to be in `mods/`.** A pack sitting in `resourcepacks/` or `datapacks/` is out of
  the server's reach; the trainer stays on the default skin, and the log explains why.
- **A resource pack on the client wins.** If the player holds the **same path** in their own
  resource packs, their image is drawn instead, in the world and in the Battle Phone alike. The
  file and the reference to it do not change - only the folder does - so one pack either dresses
  everyone from `mods/` or re-skins a single client from `resourcepacks/`. With no pack on the
  client, nothing changes. Only `texture` is concerned: the other types name no path.

If you have no image of your own, the mod ships one to try it with:
`cobblemon-trainers:textures/trainers/example.png`.

`model` selects a **Cobblemon NPC model**, including its geometry, texture and animations.
The hitbox remains player-sized.
`value` is the `name` of its variation resolver, not a `.geo.json` file or an NPC class.
To try a model already supplied by Cobblemon: `"skin": { "type": "model", "value": "cobblemon:sacchi" }`.
A [complete example pack](../../examples/custom_model/README.en.md) supplies an explorer with
its model, texture and animations; `customModelExampleDatapack` produces its ZIP.

| Field for `type: model` | Default | Role |
| --- | --- | --- |
| `value` | — | Full resolver ID, such as `my_pack:red` |
| `aspects` | `[]` | Resolver variants; lowercase words, digits, `_` and `-`, without `:` |
| `model` | ignored | `default` / `slim` only applies to the `texture` type |

The **assets must be installed on every client**, in an enabled resource pack or a pack in
`mods/`; they are not sent like the PNGs of the `texture` type. The server only needs the
trainer definition. Example resources for `my_pack:red`:

| File under `assets/my_pack/` | Contents |
| --- | --- |
| `bedrock/npcs/models/red.geo.json` | Geometry exported in Bedrock format from Blockbench |
| `textures/npcs/red.png` | Texture matching the model's UVs |
| `bedrock/npcs/variations/red/0_red.json` | Resolver below |
| `bedrock/npcs/posers/red.json` | Custom Cobblemon poser, if the standard animations do not fit |
| `bedrock/npcs/animations/red.animation.json` | Bedrock animations referenced by that poser, if needed |

```json
{
  "name": "my_pack:red",
  "order": 0,
  "variations": [{
    "aspects": [],
    "model": "my_pack:red.geo",
    "poser": "cobblemon:standard",
    "texture": "my_pack:textures/npcs/red.png"
  }]
}
```

The standard poser expects Cobblemon trainer bones; for a different skeleton, use `my_pack:red`
and provide your own poser. A `.bbmodel` project or a GeckoLib model alone is not enough.
Variants add entries to `variations` with their `aspects` and the properties to replace.
A malformed ID uses the default skin with a server warning; missing or incorrect client assets
use Cobblemon's fallback rendering.
The choice survives restarts; after editing the definition and running `/reload`, spawn the
trainer again. The Battle Phone shows the model in its 3D detail view, with `?` in the small
thumbnail because there is no player skin face. The web editor keeps a silhouette and does not
create model files: supply them in a separate resource pack.
For equipment and accessories on this model, see [Cosmetics](COSMETICS.md#if-nothing-shows-up).

## Battle music

The music is sent to the players in the battle, loops, and stops when the battle ends, however
it ends: win, loss, flee, `/stopbattle`, or a trainer vanishing. **Nothing else plays alongside
it**: whatever was playing in the *Music* category is stopped just before, and the game keeps
its own music to itself until the battle is over.

| `battle.music` | Result |
| --- | --- |
| absent | the mod's track |
| `null` or `""` | no music |
| a sound ID | that track |

The sound is played by the client, so **`data/` is not enough**: the `.ogg` and its `sounds.json`
entry live under `assets/`.

```
my_pack/
├── pack.mcmeta
└── assets/my_pack/
    ├── sounds.json
    └── sounds/battle_music/champion.ogg
```

```json
// sounds.json
{
  "battle_music.champion": {
    "subtitle": "my_pack.subtitles.champion",
    "sounds": [{ "name": "my_pack:battle_music/champion", "stream": true }]
  }
}
```

The trainer references the **key** in `sounds.json`, never the file path:
`"music": "my_pack:battle_music.champion"`.

- **`"stream": true` is essential** on a long track, otherwise Minecraft loads the whole file
  into memory at once.
- **The track loops**: it starts over the moment it ends, with no gap, until the battle is
  over. So pick one whose end runs into its beginning.
- **The track is played on the player**, with no falloff: a mono file is not positioned in the
  world. Stereo is still the better choice for music.

## Versus screen

A trainer declaring `battle.intro` is announced before their battle: both fighters walk on, a
VS drops between them, and **the battle music starts there** rather than on the first turn. It
is how a gym leader walks on in Black and White.

```json
"battle": {
  "music": "my_pack:battle_music.champion",
  "intro": "my_pack:gym"
}
```

The screen itself is a file in your pack, written one layer at a time: the figures are the
**3D models** of the trainer and of the player, and everything else - backdrops, bands, text,
images, Poké Balls, sounds - is yours to choose. `"intro": "bw"` takes the mod's own, with
nothing to write.

**➜ It is all in [INTROS.md](INTROS.md)**: the layer catalogue, placing, timing and the full
example.

## Translating your text

`name`, the three `messages` and a category's `name` are sent as translatable text. Two ways to
use that, your choice:

- **Plain text** - `"name": "Red"` shows up as is, in every language.
- **A translation key** - `"name": "trainer.my_pack.red.name"`, defined under `assets/`.

```json
// assets/my_pack/lang/en_us.json
{
  "trainer.my_pack.red.name": "Red",
  "category.my_pack.champions": "Champions"
}
```

Every player then reads the text in their own language, **the trainer's floating nameplate
included**. On a server, `resource-pack` in `server.properties` hands the pack out
automatically.

This is the only translation route: keys are resolved by the client, so a lang file put in the
datapack would do nothing. If no translation exists, Minecraft shows the key as is - a good way
to spot a key you forgot.

## Testing your pack

```
/reload
/cobblemontrainers spawn my_pack:champions/erika
/cobblemontrainers list
/cobblemontrainers defeat my_pack:champions/erika
```

**➜ Every command is detailed in [COMMANDS.md](COMMANDS.md)**, arguments included.

`/reload` reloads the trainers without a restart. The autocompletion on `spawn` offers the
trainers that actually loaded, under their full ID: if yours is not there, it was not read - the
reason is in the log. A bare file name is enough for the command
(`/cobblemontrainers spawn erika`), the mod finds the folder.

On load, the mod writes one summary line:

```
[cobblemon-trainers] Loaded 7 trainer(s) in 2 categor(y/ies): my_pack:champions/erika, …
```

`/cobblemontrainers defeat <id|all> [<players>] [reset]` records a win without a battle: enough
to check a `requires`, an advancement or a Battle Phone page without playing the whole league -
`all` ticks off every loaded trainer at once. It hands out no rewards, and `reset` forgets the
win so you can test the lock again. An advancement already earned, on the other hand, only comes
off with `/advancement revoke`.

A resource pack does not reload with `/reload`: that is <kbd>F3</kbd>+<kbd>T</kbd>.

To put a trainer somewhere for good rather than spawning them by hand, the mod provides a
**trainer spawner block** (`cobblemon-trainers:trainer_spawner`), which holds an ID and puts the
trainer back whenever they are missing. Nothing to declare in the pack: it is configured in
game, by right-clicking it. See [The trainer spawner block](COMMANDS.md#the-trainer-spawner-block).

## Common mistakes

| Symptom | Likely cause |
| --- | --- |
| The trainer is not in the autocompletion | Wrong folder: it has to be `data/<ns>/cobblemontrainers/trainers/`, `<ns>` being your namespace |
| `Loaded 0 trainer(s)` from `datapacks/` | `pack.mcmeta` missing or the wrong `pack_format` - Minecraft skips the whole pack |
| A pack in `mods/` does nothing | `pack.mcmeta` is not at the **root** of the archive, or you zipped the folder instead of its contents |
| Trainers load, music and translations do not | The archive is in `datapacks/`, which is read **only** as data. Put it in `mods/` |
| A `category.json` does nothing | It is at the root of `cobblemontrainers/trainers/`: it describes the folder it sits in, so it needs one |
| Two trainers with the same name override each other | They were in the same folder: the ID includes the path, not just the name |
| Right-clicking answers "does not want to battle you yet" | An unmet `requires`. `/cobblemontrainers list <player>` says how many conditions are left |
| A `requires` trainer is missing from the Battle Phone | That is the default (`hidden: true`). Set `"hidden": false` |
| Right-clicking answers "already beaten" | `"rematch": "never"` and that player has won. Spawning the trainer again changes nothing |
| Right-clicking answers "not up for a rematch yet" | Their `progress.cooldown` is still running. `/cobblemontrainers defeat <id> reset` lifts it |
| The advancement never fires | Folder `data/<ns>/advancement/` (singular since 1.21), or a `trainer`/`category` matching no loaded ID. `/cobblemontrainers defeat <id>` checks it in one command |
| No reward on a win | No `rewards`, `"firstWinOnly": true` on a win that is not the first, an item that cannot be found, or a failing command (see the log) |
| The trainer is missing from `/cobblemontrainers list` | `"listed": false`, or not loaded at all - `/cobblemontrainers spawn` will tell you |
| The doubles battle is refused | Fewer than 2 Pokémon on one of the two sides, yours included |
| An EV/IV stat looks ignored | A stat name outside the recognised list |
| No music | The track is missing from the resource pack, or the ID does not match the `sounds.json` key |
| The skin stays Steve | The username does not exist, or the Mojang API is unreachable - check the log |
| A `texture` skin stays on the default | A path matching no file (`.png` included), or a pack outside `mods/` |

## A complete example

The repository ships a pack covering every option, trainer by trainer:
[`examples/cobblemonrlm/`](../../examples/cobblemonrlm). Zip its contents, rename to `.jar`, drop
it in `mods/`: that is all.

Easier still: it comes **already zipped** as an asset on every
[release](https://github.com/matheo-1712/cobblemon-trainers/releases), under the name
`exemple_trainer_datapack.zip`. It goes as is into `mods/`, `datapacks/` or `resourcepacks/`.

Among other things it shows a full league: three champions in the `champions` category, one of
them locked behind the first and an item, a last one hidden until the other two have fallen, and
two advancements hooked onto the wins.
