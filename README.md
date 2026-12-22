<img src="https://raw.githubusercontent.com/matheo-1712/cobblemon-trainers/refs/heads/master/assets/logo.png" alt="Logo Cobblemon Trainers"/>

Cobblemon Trainers est un mod Minecraft open source qui ajoute à Cobblemon de vrais dresseurs Pokémon, chacun écrit dans un simple fichier JSON de datapack.

Aucun dresseur n'apparaît tout seul : il est là parce qu'un administrateur l'a posé, ou parce qu'un joueur l'a appelé.

## Fonctionnalités

- **Vrais combats de dresseur** : clic droit, boîte de dialogue, puis combat en simple, double ou triple, avec sa musique de combat
- **Équipes Showdown** : colle un export de Pokémon Showdown, objets, talents, natures, EV/IV et chromatiques compris
- **Écran de versus** : annonce un champion avant le combat, façon Noir et Blanc, et se dessine calque par calque en datapack
- **Bloc de dresseur** : un bloc invisible qui garde un dresseur à son poste et le fait revenir s'il est battu ou s'éloigne, même dans une structure
- **Appel depuis le Battle Phone** : un dresseur ne vient que là où il l'a dit (biome, structure, heure, météo…)
- **Skins** : celui d'un compte Minecraft, une image livrée par le pack ou un modèle NPC personnalisé
- **Tenues** : armure, Poké Ball en main et objets clés portés sur sept endroits du corps
- **Progression** : catégories, conditions pour être défié, revanches, récompenses et advancements
- **IA réglable** : six niveaux de difficulté, du premier adversaire au champion qui joue pour gagner
- **Gimmicks** : méga-évolution, Z-Move, dynamax et téracristal
- **Dresseurs inclus** : des dresseurs iconiques prêts à combattre, et quelques secrets à débloquer
- Compatible avec **Cobblemon BattlePhone** et **Cobblemon: Mega Showdown** (optionnels)

## Prérequis

- Minecraft 1.21.1
- Java 21
- **Fabric** : Fabric Loader 0.19.5+, [Fabric API](https://modrinth.com/mod/fabric-api) et [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin)
- **NeoForge** : NeoForge 21.1.251+ et [Kotlin for Forge](https://modrinth.com/mod/kotlin-for-forge) 5.12+
- [Cobblemon](https://modrinth.com/mod/cobblemon) 1.8.0+
- Cobblemon BattlePhone (optionnel)
- [Cobblemon: Mega Showdown](https://modrinth.com/mod/cobblemon-mega-showdown) (optionnel, pour la méga-évolution, le Z-Move et le dynamax)

## Installation

Télécharge la dernière version depuis [Modrinth](https://modrinth.com/mod/khlinTrc) ou les [releases](https://github.com/matheo-1712/cobblemon-trainers/releases) et place le `.jar` de ton loader dans ton dossier `mods`.

En multijoueur, le mod doit être installé **sur le serveur et chez chaque joueur**.

## Commandes

```
/cobblemontrainers spawn <id> [<x> <y> <z>]
/cobblemontrainers list [<joueur>]
/cobblemontrainers defeat <id|all> [<joueurs>] [reset]
/cobblemontrainers debugai
/cobblemontrainers testintro <intro> [nombre_pokemon] [niveau]
```

Toutes demandent d'être opérateur. Le détail de chaque commande et du bloc de dresseur est dans [docs/COMMANDS.md](docs/COMMANDS.md).

## Le Battle Phone

Les joueurs n'ont pas de commande : ils ont le **Battle Phone**, livré par le mod compagnon **Cobblemon BattlePhone**. Il liste les dresseurs du monde, ce qu'ils rapportent, ceux déjà vaincus, et permet d'appeler ceux qui déclarent un lieu.

## Datapack

Chaque dresseur est un fichier JSON dans `data/<namespace>/cobblemontrainers/trainers/`. Le plus simple pour en écrire est l'**[éditeur en ligne](https://matheo-1712.github.io/cobblemon-trainers/)** : tous les champs avec leur aide, l'aperçu animé de l'écran de versus, tes musiques et tes skins, et le pack entier qui se télécharge en `.zip`.

Tout est expliqué dans la [documentation](docs/README.md), et le [guide des datapacks](docs/DATAPACK.md) en est la référence. Un pack d'exemple est joint à chaque [release](https://github.com/matheo-1712/cobblemon-trainers/releases) (`exemple_trainer_datapack.zip`), à poser tel quel dans `mods/`.

Ici sont listés les packs créés avec le mod, pour avoir des dresseurs à affronter sans rien écrire :

- [Cobblemon : Mega Trainers](https://modrinth.com/datapack/cobblemon-mega-trainers) : un dresseur par méga-évolution de Cobblemon: Mega Showdown, par [matheo-1712](https://github.com/matheo-1712)

Tu as créé un pack et tu veux qu'il soit dans la liste ? Ouvre une [issue sur GitHub](https://github.com/matheo-1712/cobblemon-trainers/issues) avec son lien.

## Développement

La structure du projet, les commandes Gradle et la publication d'une release sont dans [docs/DEVELOPPEMENT.md](docs/DEVELOPPEMENT.md).

## Licence

Ce projet est sous licence [CC0-1.0](LICENSE).

## Contributeurs

- [matheo-1712](https://github.com/matheo-1712)
- [Corentin-cott](https://github.com/Corentin-cott) : écran de versus et dialogues du dresseur TheAzertor
- [vaniron](https://github.com/vaniron) : corrections de bugs et améliorations de l'IA de combat, depuis le [fork de Pokeland-cz](https://github.com/Pokeland-cz/cobblemon-trainers)
