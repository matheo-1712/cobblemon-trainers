<img src="https://raw.githubusercontent.com/matheo-1712/cobblemon-trainers/refs/heads/master/assets/logo.png" alt="Cobblemon Trainers logo"/>

Cobblemon Trainers is an open source Minecraft mod that adds real Pokémon trainers to Cobblemon, each one written as a single datapack JSON file.

No trainer ever spawns on its own: a trainer is there because an admin placed them, or because a player called them over.

## Features

- **Real trainer battles**: right-click, a dialogue box, then a singles, doubles or triples battle with its own battle music
- **Showdown teams**: paste a Pokémon Showdown export, items, abilities, natures, EVs/IVs and shinies included
- **Versus screen**: announce a champion before the battle, Black-and-White style, drawn layer by layer in a datapack
- **Trainer spawner block**: an invisible block that keeps a trainer at their post and brings them back if beaten or wandering off, even inside a structure
- **Battle Phone**: the item that lists the world's trainers and leagues, and calls a trainer over where they said they would be (biome, structure, time, weather…)
- **Skins**: a Minecraft account's skin, an image shipped in the pack, or a custom NPC model
- **Outfits**: armour, a Poké Ball in hand, and key items worn on seven places of the body
- **Progression**: categories, requirements to be challenged, rematches, rewards and advancements
- **Adjustable AI**: six difficulty levels, from a first opponent to a champion who plays to win
- **Gimmicks**: Mega Evolution, Z-Moves, Dynamax and Terastallization
- **Included trainers**: iconic trainers ready to fight, and a few secret ones to unlock
- Compatible with **Cobblemon: Mega Showdown** (optional)

## Requirements

- Minecraft 1.21.1
- Java 21
- **Fabric**: Fabric Loader 0.19.5+, [Fabric API](https://modrinth.com/mod/fabric-api) and [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin)
- **NeoForge**: NeoForge 21.1.251+ and [Kotlin for Forge](https://modrinth.com/mod/kotlin-for-forge) 5.12+
- [Cobblemon](https://modrinth.com/mod/cobblemon) 1.8.0+
- [Cobblemon: Mega Showdown](https://modrinth.com/mod/cobblemon-mega-showdown) (optional, for Mega Evolution, Z-Moves and Dynamax)

## Installation

Download the latest version from this page or from the [releases](https://github.com/matheo-1712/cobblemon-trainers/releases) and put the `.jar` for your loader in your `mods` folder.

In multiplayer, the mod must be installed **on the server and for every player**.

## Commands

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

They all require operator permission. Every command and the trainer spawner block are detailed in the [commands page](https://github.com/matheo-1712/cobblemon-trainers/blob/master/docs/en/COMMANDS.md).

## The Battle Phone

Players get no commands: they get the **Battle Phone**. Right-click to open it, or press **B** (configurable) with the phone anywhere in the inventory. It opens again where you left it.

It has two screens: you act on the lower one, and the upper one shows what helps you decide - your progress and who can be called in your biome, a preview of the trainer or league you hover, your own team with its levels and HP when facing an opponent, and the trainer in person during a call. The two keys on the left switch tabs, the two on the right go to the previous and next trainer or pack, as the arrow keys do.

- **Trainers**: the list by pack and category, with a search field and filters (to beat, callable here, rematch, locked). A trainer's page shows their team once beaten, their rewards, their place, what is missing before you can challenge them and the wait before a rematch.
- **Leagues**: the host, the trainers to beat in order, and the rewards. Entering one still means going to see the host.
- **Calling**: the trainer answers in the phone, and says where they will be or why they are not coming.

It comes in blue, black, green, pink, red, white and yellow, crafted with an apricorn of that colour:

<p align="center"><img src="https://raw.githubusercontent.com/matheo-1712/cobblemon-trainers/refs/heads/master/assets/battle_phone_craft.png" alt="Battle Phone recipe"></p>

> **Cobblemon BattlePhone**, the separate mod that used to ship the phone, is no longer needed and is not compatible: remove it. Phones already in a world are kept.

## Datapack

Each trainer is a JSON file in `data/<namespace>/cobblemontrainers/trainers/`. The easiest way to write one is the **[online editor](https://matheo-1712.github.io/cobblemon-trainers/)**: every field with its help, an animated preview of the versus screen, your own music and skins, and the whole pack downloaded as a `.zip`.

Everything is explained in the [documentation](https://github.com/matheo-1712/cobblemon-trainers/blob/master/docs/en/README.md), and the [datapack guide](https://github.com/matheo-1712/cobblemon-trainers/blob/master/docs/en/DATAPACK.md) is its reference. An example pack is attached to every [release](https://github.com/matheo-1712/cobblemon-trainers/releases) (`exemple_trainer_datapack.zip`), ready to drop into `mods/` as is.

Packs built with the mod are listed here, so you have trainers to fight without writing any:

- [Cobblemon : Mega Trainers](https://modrinth.com/datapack/cobblemon-mega-trainers): one trainer per Mega Evolution from Cobblemon: Mega Showdown, by [matheo-1712](https://github.com/matheo-1712)

Made a pack and want it listed? Open an [issue on GitHub](https://github.com/matheo-1712/cobblemon-trainers/issues) with its link.

## License

This project is licensed under [CC0-1.0](https://github.com/matheo-1712/cobblemon-trainers/blob/master/LICENSE).

## Contributors

- [matheo-1712](https://github.com/matheo-1712)
- [Corentin-cott](https://github.com/Corentin-cott): versus screen and dialogue of the trainer TheAzertor
- [vaniron](https://github.com/vaniron): bug fixes and battle AI improvements, from the [Pokeland-cz fork](https://github.com/Pokeland-cz/cobblemon-trainers)
