<img src="https://raw.githubusercontent.com/matheo-1712/cobblemon-trainers/refs/heads/master/assets/logo.png" alt="Logo Cobblemon Trainers"/>

Cobblemon Trainers est un mod Minecraft open source qui ajoute à Cobblemon de vrais dresseurs Pokémon, chacun écrit dans un simple fichier JSON de datapack.

Aucun dresseur n'apparaît tout seul : il est là parce qu'un administrateur l'a posé, ou parce qu'un joueur l'a appelé.

## Fonctionnalités

- **Vrais combats de dresseur** : clic droit, boîte de dialogue, puis combat en simple, double ou triple, avec sa musique de combat
- **Équipes Showdown** : colle un export de Pokémon Showdown, objets, talents, natures, EV/IV et chromatiques compris
- **Écran de versus** : annonce un champion avant le combat, façon Noir et Blanc, et se dessine calque par calque en datapack
- **Bloc de dresseur** : un bloc invisible qui garde un dresseur à son poste et le fait revenir s'il est battu ou s'éloigne, même dans une structure
- **Battle Phone** : l'objet qui liste les dresseurs et les ligues du monde, et qui appelle un dresseur là où il l'a dit (biome, structure, heure, météo…)
- **Skins** : celui d'un compte Minecraft, une image livrée par le pack ou un modèle NPC personnalisé
- **Tenues** : armure, Poké Ball en main et objets clés portés sur sept endroits du corps
- **Progression** : catégories, conditions pour être défié, revanches, récompenses et advancements
- **IA réglable** : six niveaux de difficulté, du premier adversaire au champion qui joue pour gagner
- **Gimmicks** : méga-évolution, Z-Move, dynamax et téracristal
- **Dresseurs inclus** : des dresseurs iconiques prêts à combattre, et quelques secrets à débloquer
- Compatible avec **Cobblemon: Mega Showdown** (optionnel)

## Prérequis

- Minecraft 1.21.1
- Java 21
- **Fabric** : Fabric Loader 0.19.5+, [Fabric API](https://modrinth.com/mod/fabric-api) et [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin)
- **NeoForge** : NeoForge 21.1.251+ et [Kotlin for Forge](https://modrinth.com/mod/kotlin-for-forge) 5.12+
- [Cobblemon](https://modrinth.com/mod/cobblemon) 1.8.0+
- [Cobblemon: Mega Showdown](https://modrinth.com/mod/cobblemon-mega-showdown) (optionnel, pour la méga-évolution, le Z-Move et le dynamax)

## Installation

Télécharge la dernière version depuis [Modrinth](https://modrinth.com/mod/khlinTrc) ou les [releases](https://github.com/matheo-1712/cobblemon-trainers/releases) et place le `.jar` de ton loader dans ton dossier `mods`.

En multijoueur, le mod doit être installé **sur le serveur et chez chaque joueur**.

## Commandes

```
/cobblemontrainers help
/cobblemontrainers spawn <id> [<x> <y> <z>]
/cobblemontrainers list [<joueur>]
/cobblemontrainers defeat <id|all> [<joueurs>] [reset]
/cobblemontrainers disable (trainer <id> | pack <namespace> | list)
/cobblemontrainers enable (trainer <id> | pack <namespace>)
/cobblemontrainers config reload
/cobblemontrainers debugai
/cobblemontrainers testintro <intro> [nombre_pokemon] [niveau]
```

Toutes demandent d'être opérateur. Le détail de chaque commande et du bloc de dresseur est dans [docs/COMMANDS.md](docs/COMMANDS.md), et les réglages du serveur dans [docs/CONFIGURATION.md](docs/CONFIGURATION.md).

## Le Battle Phone

Les joueurs n'ont pas de commande : ils ont le **Battle Phone**. Clic droit pour l'ouvrir, ou la touche **B** (réglable) quand il est n'importe où dans l'inventaire. Il se rouvre là où on l'a laissé.

Il a deux écrans : on agit sur celui du bas, et celui du haut montre ce qui aide à décider - ta progression et qui est appelable dans ton biome, l'aperçu du dresseur ou de la ligue que tu survoles, ta propre équipe avec ses niveaux et ses PV face à un adversaire, et le dresseur en personne pendant un appel. Les deux touches de gauche changent d'onglet, celles de droite passent au dresseur ou au pack précédent et suivant, comme les flèches du clavier.

- **Dresseurs** : la liste par pack et par catégorie, avec une recherche et des filtres (à battre, appelables ici, revanche, verrouillés). La fiche d'un dresseur montre son équipe une fois vaincu, ses récompenses, son lieu, ce qu'il manque pour le défier et le délai avant la revanche.
- **Ligues** : l'hôte, les dresseurs à battre dans l'ordre et les récompenses. Pour s'inscrire, il faut toujours aller voir l'hôte.
- **Appeler** : le dresseur répond dans le téléphone, et dit où il arrive ou pourquoi il ne vient pas.

Il existe en bleu, noir, vert, rose, rouge, blanc et jaune, et se fabrique avec un noigrume de sa couleur :

<p align="center"><img src="https://raw.githubusercontent.com/matheo-1712/cobblemon-trainers/refs/heads/master/assets/battle_phone_craft.png" alt="Battle Phone recipe"></p>

> **Cobblemon BattlePhone**, le mod à part qui livrait le téléphone, ne sert plus et n'est pas compatible : retire-le. Les téléphones déjà dans un monde sont conservés.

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
