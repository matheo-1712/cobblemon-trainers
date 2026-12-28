# The commands

Everything the mod does from the chat fits in one command, `/cobblemontrainers`, and a verb.

```
/cobblemontrainers help
/cobblemontrainers spawn <id> [<x> <y> <z>]
/cobblemontrainers list [<player>]
/cobblemontrainers defeat <id|all> [<players>] [reset]
/cobblemontrainers disable (trainer <id> | pack <namespace> | list)
/cobblemontrainers enable (trainer <id> | pack <namespace>)
/cobblemontrainers config reload
/cobblemontrainers debugai
/cobblemontrainers testintro <intro> [pokemon_count] [level]
```

*Cette page existe aussi [en français](../COMMANDS.md).*

**Permission level 2 (operator) is checked once, on the root**, and so covers all verbs.
An ordinary player sees none of them in the autocompletion: what is meant for them is the
Battle Phone, which reads the same progress without granting any power at all.

| Verb | What it does |
| --- | --- |
| `help` | Lists the commands in game and what they do; clicking a line types it in the chat. `/cobblemontrainers` alone does the same |
| [`spawn`](#spawn) | Spawns a trainer |
| [`list`](#list) | Reads a player's progress |
| [`defeat`](#defeat) | Records a win without a battle |
| [`disable`, `enable`](#disable-and-enable) | Turns a trainer, or a whole pack, off or on again |
| [`config reload`](CONFIGURATION.md#applying-a-change) | Reads the server settings again |
| [`debugai`](#debugai) | Shows in chat what the mod corrects in the AI |
| [`testintro`](INTROS.md#preview-in-game) | Plays an intro without a battle |
| [`league`](LEAGUES.md#the-host) | Places the host of a league, and sets [where its trainers appear](LEAGUES.md#the-arena) |

## A trainer's ID

`spawn` and `defeat` take the same argument. It accepts both forms:

| Written | Read as |
| --- | --- |
| `my_pack:champions/erika` | that exact trainer |
| `champions/erika` | the first loaded trainer with that path |
| `erika` | the same, the folder found on its own |

The autocompletion always offers the **full ID**: the namespace *is* the pack a trainer comes
from, so it is the only thing telling apart two packs shipping the same file name. The search
matches both halves - `jac` finds `my_pack:jasmine`.

A trainer missing from the autocompletion was not loaded: the reason is in the server log, and
[DATAPACK.md](DATAPACK.md#common-mistakes) lists the causes.

## `spawn`

```
/cobblemontrainers spawn <id>
/cobblemontrainers spawn <id> <x> <y> <z>
```

Spawns the trainer, at the caller's position if no coordinates are given. The coordinates take
vanilla syntax, `~` and `^` included.

- **The trainer does not come back** when killed: this is a testing and troubleshooting tool.
  For a trainer holding a post there is the [trainer spawner block](#the-trainer-spawner-block); for a trainer the player
  fetches themselves there is [calling one over](SPAWNING.md).
- **The trainer's location is not checked.** A trainer who only answers at midnight in the
  badlands still spawns in broad daylight: that is what lets you test their team without going
  to find their biome.
- A position outside the world is refused, as it is for `/summon`.

## `list`

```
/cobblemontrainers list
/cobblemontrainers list <player>
```

Lists trainers by category and ticks the ones the player has beaten. With no argument, it is
your own progress.

```
Trainers of RereBleue - 1 / 3 defeated
Champions - 1 / 2
✔ my_pack:champions/jasmine - Jasmine (no rematch)
✘ my_pack:champions/champion - The Champion (locked, 1 requirement(s) left)
Trainers - 0 / 1
✘ my_pack:rival - Rival
```

- **This is the operator's view**: a locked trainer always shows up here, with how many
  conditions are left, where the Battle Phone hides them by default. The conditions are
  evaluated against the **targeted player**, not against you.
- Only `"listed": true` trainers appear, in the exact order the Battle Phone shows them.
- The command returns how many trainers were beaten, readable with
  `execute store result score …` - enough to hang a scoreboard off a league.

## `defeat`

```
/cobblemontrainers defeat <id> [<players>] [reset]
/cobblemontrainers defeat all [<players>] [reset]
```

Records a win **without a battle**. The trainer counts as beaten, advancements are evaluated,
trainers locked behind them open up, and their Battle Phone page reveals their team - exactly
what a real win would have done.

| Form | Effect |
| --- | --- |
| `defeat <id>` | You have beaten that trainer |
| `defeat <id> <players>` | They have. Vanilla selectors work (`@a`, `@p[…]`) |
| `defeat all` | Every loaded trainer at once |
| `… reset` | The opposite: the win is forgotten |

- **No reward is handed out**, and the end-of-battle message is not sent: a testing tool has to
  be runnable a hundred times without burying the player in items.
- **`all` takes every loaded trainer**, not only the `listed` ones.
- **The trigger fires even when the win was already recorded.** That is what catches up an
  advancement added after the fact, without replaying the battle.
- **`reset` does not take back an advancement already earned.** Minecraft only does that with
  `/advancement revoke`.
- The command returns how many (trainer, player) records were touched.

## `disable` and `enable`

```
/cobblemontrainers disable trainer <id>
/cobblemontrainers disable pack <namespace>
/cobblemontrainers disable list
/cobblemontrainers enable trainer <id>
/cobblemontrainers enable pack <namespace>
```

Turns off a trainer, or all those of a pack, without touching the datapack. A pack is named by its
**namespace**, the first half of its trainers' IDs; `cobblemon-trainers` is the one of the trainers
shipped with the mod.

A disabled trainer:

- **is no longer spawned**: not by `spawn`, not by a call, not by a
  [trainer spawner block](#the-trainer-spawner-block). The block takes its own away, keeps its
  settings, and puts them back once the trainer is enabled again;
- **no longer shows in the Battle Phone**, nor in `list`;
- **refuses to battle** if they are still standing somewhere, placed by `spawn`. A battle already
  under way is played to the end;
- **closes the leagues they are in**, which could not be finished any more. The command names the
  ones it closes, and a tournament under way stops when the disabled trainer's turn comes.

Worth knowing:

- **Progress is kept**: the wins come back with the trainer.
- A `victories` requirement no longer counts them. But a trainer locked behind them by `defeated`
  stays locked for whoever has not beaten them.
- **A trainer and their pack are two switches**: enabling a trainer is not enough while their pack
  is off, and the command says so.
- `enable` suggests exactly what is disabled.
- **`disable list` shows everything that is disabled**: the packs that are off with their trainers,
  then the trainers turned off one by one. One that is off both ways is in both places, and counted
  once in the total, which the command returns.
- The choice is written to [`config/cobblemon-trainers.json`](CONFIGURATION.md#disabled): it
  survives a restart, and in single player it holds for every world.
- `disable` and `enable` return how many trainers changed state.

## `debugai`

```
/cobblemontrainers debugai
/cobblemontrainers testintro <intro> [pokemon_count] [level]
```

A switch. While it is on, every decision the mod turns down in a trainer's AI shows up in your
chat during the battle, with its reason and the numbers behind it - move refused, switch
refused, heal set aside. Run the command again to turn it off.

It is the only way to tell "the trainer did not want to switch" apart from "the trainer wanted
to switch and the mod stopped them". See [DIFFICULTY.md](DIFFICULTY.md) for what each level
corrects.

- **The setting is per player and lives in memory**: it is forgotten on disconnect.
- It shows the decisions of **any trainer in a battle you are in**, so watching someone else's
  fight is enough to read its AI.

## The trainer spawner block

A trainer summoned with `spawn` is gone once killed. For a trainer who must hold a post - a gym
champion, the spawn NPC - there is the **trainer spawner block**
(`cobblemon-trainers:trainer_spawner`): it remembers which trainer to summon, and always puts
them back.

```
/give @s cobblemon-trainers:trainer_spawner
```

The block is **invisible**, like a barrier: it only shows while you hold its item. It is an
operator block: **everything it does requires being an operator *and* in creative**. Otherwise
the item places nothing, and the block cannot be broken, seen or opened. The creative tab
itself is visible to everyone.

Place the block where the trainer should stand - it has no collision - then **right-click** it.
The screen needs the mod on the client.

| Field | What it does |
| --- | --- |
| **Trainer** | The trainer's ID, in the same forms `spawn` accepts. The list below shows loaded trainers and filters as you type. An empty field switches the block off. |
| **Return radius** | Distance past which the trainer is brought back to the block. 12 blocks by default, 1 to 64. |
| **Respawn delay** | Time before a killed trainer comes back. 30 seconds by default, 0 for an immediate return. |

From then on the block handles itself:

- it summons its trainer as soon as it is configured, and puts them back whenever they are missing;
- a killed trainer comes back after the delay;
- a trainer who wanders too far is brought back with full health - except mid-battle. Their
  team is left alone: carrying damage between battles is what `battle.healParty` decides;
- breaking the block takes its trainer with it;
- the trainer faces whoever placed the block, in four directions.

A trainer who refuses rematches, or whose requirements are not met, stays on their block and
declines: progress is kept per trainer ID, not per entity.

**Inside a structure**, a configured block keeps its settings: every copy placed by a structure
block, `/structure` or a worldgen datapack summons *its own* trainer, and the facing follows the
structure's rotation and mirroring.

## Common errors

| Message | Cause |
| --- | --- |
| `Unknown trainer` | The ID matches no loaded trainer - check the `data/<ns>/cobblemontrainers/trainers/` folder |
| `No trainer loaded` | No pack was read at all; the log says why |
| `Every loaded trainer is hidden from listings` | They are all `"listed": false` |
| `This trainer is disabled` | They were turned off, alone or with their pack - see [`enable`](#disable-and-enable) |
| `Invalid position` | Coordinates outside the world's bounds |
| `Could not spawn the trainer` | The server log has the detail - typically a team no Pokémon survives parsing |
| The command is not in the autocompletion | Permission below 2, or the mod is missing from the server |
