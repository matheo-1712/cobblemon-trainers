# Configuring the server

What a server admin sets, for every pack at once, fits in a single file:
`config/cobblemon-trainers.json`. The mod creates it on first launch, with its default values.

*Cette page existe aussi [en français](../CONFIGURATION.md).*

```json
{
  "calls": {
    "enabled": true,
    "minDistance": 10,
    "maxDistance": 20,
    "leashDistance": 128,
    "sulkSeconds": 300
  },
  "disabled": {
    "trainers": [],
    "packs": []
  }
}
```

**The server's file is the one that counts.** In single player that is the game's own, and it
holds for every world. A player's copy changes nothing on somebody else's server.

## Applying a change

```
/cobblemontrainers config reload
```

No restart needed. `/reload` reads the datapacks again and leaves this file alone.

- **A value that cannot be used** - out of bounds, of the wrong type - is replaced by its default,
  and only that one. The command says how many there are, the log says which.
- **A file that is not JSON** is refused whole: the settings in force stay. On startup the
  defaults apply instead, so nothing is disabled.
- **A missing value** is its default, without a warning.

## `calls`

[Calling a trainer](SPAWNING.md) from the Battle Phone.

| Field | Default | Bounds | What it does |
| --- | --- | --- | --- |
| `enabled` | `true` | `true`, `false` | `false`: no trainer comes when called any more. The phone still works for everything else |
| `minDistance` | `10` | 3 to 64 | Closest arrival distance aimed for, in blocks |
| `maxDistance` | `20` | 3 to 64 | Furthest arrival distance aimed for, in blocks |
| `leashDistance` | `128` | 72 to 512 | Past it, the trainer stops waiting for the player and leaves |
| `sulkSeconds` | `300` | 0 to 86400 | How long a trainer who was killed refuses to come back. `0`: not at all |

If `minDistance` is more than `maxDistance`, both go back to their default.

## `disabled`

The trainers turned off, one by one (`trainers`, full IDs) or a whole pack at a time (`packs`,
namespaces). The [`disable` and `enable`](COMMANDS.md#disable-and-enable) commands fill it in, or
you can by hand: a modpack can ship its own selection that way.

```json
"disabled": {
  "trainers": ["my_pack:champions/erika"],
  "packs": ["cobblemon-trainers"]
}
```

`cobblemon-trainers` is the namespace of the trainers shipped with the mod.
