# Créer un datapack de dresseurs

Un dresseur tient dans un fichier JSON. Aucun code, aucune recompilation : un datapack
suffit, et `/reload` applique les changements sans redémarrer le serveur.

Pour l'installation du mod et les commandes, voir le [README](../README.md).

*This page is also available [in English](en/DATAPACK.md).*

**Pas envie d'écrire le JSON à la main ?** L'[éditeur en
ligne](https://matheo-1712.github.io/cobblemon-trainers/) pose les champs de cette page dans un
formulaire, signale les pièges au passage, et rend le **pack entier** en `.zip` - les musiques,
les skins et les fichiers de langue compris, avec le `sounds.json` écrit pour toi.

## Sommaire

- [Arborescence](#arborescence) · [Où poser le pack](#où-poser-le-pack)
- [Le premier dresseur](#le-premier-dresseur) · [Tous les champs](#tous-les-champs)
- [Catégories](#catégories) · [Conditions pour combattre](#conditions-pour-combattre) ·
  [Advancements](#advancements) · [Faire venir un dresseur](SPAWNING.md)
- [Revanches et récompenses](#revanches-et-récompenses) ·
  [Farmable ou pas](#farmable-ou-pas) · [Le suivi de progression](#le-suivi-de-progression)
- [Le format d'équipe](#le-format-déquipe) · [Équipe tirée au hasard](#équipe-tirée-au-hasard) · [La ligne `Aspects:`](#la-ligne-aspects) ·
  [La ligne `Fallback Item:`](#la-ligne-fallback-item)
- [Skins](#skins) · [Habiller un dresseur](COSMETIQUES.md) ·
  [Musique de combat](#musique-de-combat) ·
  [Écran de versus](INTROS.md) · [Gimmicks de combat](GIMMICKS.md) ·
  [Traduire les textes](#traduire-les-textes)
- [Tester son pack](#tester-son-pack) · [Erreurs fréquentes](#erreurs-fréquentes)

## Arborescence

```
mon_pack/
├── pack.mcmeta
└── data/mon_pack/                      ← ton namespace
    └── cobblemontrainers/
        ├── trainers/                   ← les dresseurs
        │   ├── pack.json               ← ordre du pack dans le Battle Phone (facultatif)
        │   ├── red.json                → mon_pack:red
        │   └── champions/              ← un dossier = une catégorie
        │       ├── category.json       ← présentation de la catégorie (facultatif)
        │       └── erika.json          → mon_pack:champions/erika
        ├── intro/                      ← les écrans de versus (voir INTROS.md)
        │   └── arene.json              → mon_pack:arene
        └── leagues/                    ← les ligues (voir LIGUES.md)
            └── conseil.json            → mon_pack:conseil
```

```json
{ "pack": { "pack_format": 48, "description": "Mes dresseurs" } }
```

`pack_format` vaut **48** pour un datapack Minecraft 1.21.1.

- Le dossier lu est `cobblemontrainers/`, directement sous ton namespace - au même niveau que
  les `species/` et `npcs/` de Cobblemon. Il porte le nom du mod plutôt qu'un `trainers/`
  générique, ce qui évite les collisions avec d'autres mods. Tout ce que le mod lit y est
  rangé, un sous-dossier par type : `trainers/`, [`intro/`](INTROS.md) et [`leagues/`](LIGUES.md).
- **L'ID est `<namespace>:<chemin>`, sous-dossiers compris**, `trainers/` non compté :
  `trainers/champions/erika.json` donne `mon_pack:champions/erika`. Le dossier est aussi la
  [catégorie](#catégories) du dresseur.
- `category.json` décrit son dossier et `pack.json`, à la racine de `trainers/`, règle l'ordre
  du pack ; aucun des deux n'est lu comme un dresseur.
- Un pack chargé plus tard écrase un dresseur de même ID, comme n'importe quelle ressource
  de datapack. Un fichier invalide est ignoré, l'erreur part dans les logs, et les autres
  dresseurs se chargent quand même.

### Où poser le pack

| Voie | Emplacement | Formats | Charge | Activation |
| --- | --- | --- | --- | --- |
| Dossier des mods | `mods/` | dossier, `.zip`, `.jar` | `data/` **et** `assets/` | automatique, tous les mondes |
| Datapack | `<monde>/datapacks/` | dossier, `.zip`, `.jar` | `data/` | par monde, à la découverte |
| Resource pack | `resourcepacks/` | dossier, `.zip`, `.jar` | `assets/` | à cocher dans les options |

Ce qui décide, c'est le contenu :

- **Que des dresseurs** (`data/` seul) - les deux premières voies conviennent.
- **Dresseurs + traductions ou musique** (`data/` et `assets/`) - `mods/` est la seule voie
  qui charge les deux moitiés en un fichier. Sinon il faut livrer la même archive deux fois,
  dans `datapacks/` **et** dans `resourcepacks/`.
- **Skin livré en image** (`skin.type: texture`) - `mods/` est obligatoire : l'image est lue
  par le serveur, qui ne regarde que là.

Un pack posé dans `mods/` n'a besoin **que de son `pack.mcmeta`**, à la racine de l'archive.
Ni `fabric.mod.json`, ni code : le mod ramasse tout dossier ou archive de `mods/` qui porte un
`pack.mcmeta` et l'expose comme datapack *et* comme resource pack, côté client comme côté
serveur. Il apparaît dans `/datapack list` sous l'ID `mods/<nom de fichier>`.

Ajouter un `fabric.mod.json` reste possible : Fabric prend alors le pack pour un mod et le
charge lui-même, ce qui permet de déclarer `"depends": { "cobblemon-trainers": "*" }` - donc
une erreur claire au démarrage plutôt qu'un pack chargé pour rien. En échange, un
`fabric.mod.json` mal formé fait échouer le démarrage du jeu.

Une archive qui sert **des deux côtés** déclare un intervalle, sinon l'écran des resource
packs l'affiche comme incompatible (`pack_format` vaut 48 côté données, 34 côté ressources) :

```json
{
  "pack": {
    "pack_format": 48,
    "supported_formats": { "min_inclusive": 34, "max_inclusive": 48 },
    "description": "Mes dresseurs"
  }
}
```

Enfin, `datapacks/` est déclaré en données et rien d'autre : un `assets/` posé là n'est
**jamais** lu, quel que soit le format de l'archive. C'est ce que la voie `mods/` contourne.

## Le premier dresseur

`data/mon_pack/cobblemontrainers/trainers/red.json` :

```json
{
  "name": "Red",
  "skin": { "type": "player_username", "value": "Red" },
  "battle": {
    "level": 88,
    "difficulty": 5,
    "music": "mon_pack:battle_music.finale"
  },
  "messages": {
    "greeting": "Tu es venu jusqu'ici. Voyons ce que tu vaux.",
    "start": "Prêt ?",
    "decline": "Une autre fois, alors.",
    "win": "Bien joué.",
    "lose": "Reviens quand tu seras prêt."
  },
  "progress": { "rematch": "never" },
  "rewards": [{ "item": "cobblemon:master_ball", "count": 1 }],
  "team": [
    "Pikachu (M) @ Light Ball\nAbility: Static\nLevel: 88\nShiny: Yes\nEVs: 252 SpA / 4 SpD / 252 Spe\nTimid Nature\n- Thunderbolt\n- Iron Tail",
    "Snorlax (M) @ Leftovers\nAbility: Thick Fat\nLevel: 88\n- Body Slam\n- Earthquake"
  ]
}
```

Puis, en jeu : `/reload` puis `/cobblemontrainers spawn mon_pack:red`.

## Tous les champs

Tout est facultatif : `{}` donne un dresseur valide, quoique peu intéressant.

### Racine

| Champ | Défaut | Rôle |
| --- | --- | --- |
| `name` | `Trainer` | Nom affiché au-dessus du dresseur |
| `skin` | Steve | [Skin](#skins) |
| `team` | `[]` | L'équipe, **un Pokémon par entrée**, au [format Showdown](#le-format-déquipe) |
| `teams` | `[]` | Équipes par tranche : `{"maxLevel": 15, "team": [...]}`. À l'ouverture du combat, la première dont `maxLevel` ≥ niveau du dresseur remplace `team` ; au-delà de toutes, `team` |
| `teamPool` | - | Pokémon [tirés avant chaque combat](#équipe-tirée-au-hasard) pour compléter `team` |
| `battle` | - | Le combat, ci-dessous |
| `messages` | - | [Ce que le dresseur dit](#messages) |
| `progress` | - | Ce que le battre change |
| `rewards` | `[]` | Objets remis et commandes lancées pour le vainqueur |
| `loseRewards` | `[]` | [Les mêmes, pour qui perd](#récompenses-de-défaite) |
| `requires` | - | [Conditions pour le combattre](#conditions-pour-combattre) |
| `notCallable` | `false` | `true` bloque l'appel depuis le Battle Phone ([détails](SPAWNING.md)) |
| `location` | - | [Où le trouver, et l'appeler depuis le Battle Phone](SPAWNING.md) |
| `cosmetics` | - | [Ce qu'il porte et ce qu'il tient](COSMETIQUES.md) |
| `entity` | - | Comment il encaisse coups et poussées, ci-dessous |

**➜ Le bloc `location` est décrit dans [SPAWNING.md](SPAWNING.md)**, avec ses conditions, ses
textes et tout ce que le mod fait autour d'un appel. Le déclarer suffit à rendre le dresseur
appelable partout par défaut ; `notCallable: true` le bloque depuis le Battle Phone seulement.

### `battle`

| Champ | Défaut | Rôle |
| --- | --- | --- |
| `level` | `1` | Niveau des Pokémon qui n'ont **pas** de ligne `Level:`, ou un bloc de niveau automatique |
| `format` | `singles` | `singles`, `doubles`, `triples` - alias `solo`, `duo`, `trio`, suffixe `_50` |
| `difficulty` | `5` | [Intelligence de l'IA](DIFFICULTE.md), de 0 (au hasard) à 5 (sérieux) |
| `healParty` | `true` | Soigne l'équipe du dresseur avant et après chaque combat |
| `music` | piste du mod | ID du son joué pendant le combat, `null` pour le silence |
| `gimmicks` | `[]` | [Gimmicks de combat](GIMMICKS.md) utilisés : `mega`, `zmove`, `max`, `terastal` |
| `intro` | - | [Écran de versus](INTROS.md) avant le combat : l'id d'une intro, ou absent pour aucun |
| `challengeRange` | `0` | Distance en blocs, jusqu'à `16`, d'où un clic droit défie le dresseur. `0` : portée normale |

Le suffixe `_50` (`singles_50`, `doubles_50`, `triples_50`) met **les deux équipes** au
niveau 50 le temps du combat. `level` n'a donc plus d'effet visible sur un dresseur en `_50`.

`level` s'écrit aussi en bloc :

| Champ | Défaut | Rôle |
| --- | --- | --- |
| `auto` | `false` | `true` : l'équipe suit le Pokémon le plus haut du joueur, K.O. compris |
| `value` | `1` | Niveau fixe ; avec `auto`, niveau d'apparition avant le premier combat |
| `offset` | `0` | Écart avec ce Pokémon : `5` au-dessus, `-5` en dessous |
| `min` / `max` | - | Bornes du niveau automatique |

En `auto`, le niveau est recalculé à chaque combat et remplace **aussi** les lignes `Level:`.
Le Battle Phone affiche celui que le joueur affronterait.

| Exemple | Effet |
| --- | --- |
| `"level": 50` | Niveau 50 |
| `"level": {"auto": true}` | Même niveau que le joueur |
| `"level": {"auto": true, "offset": 5}` | Toujours 5 niveaux au-dessus |
| `"level": {"auto": true, "offset": -5, "min": 10, "max": 60}` | 5 en dessous, entre 10 et 60 |

Le combat se joue sur des copies. Les deux équipes y entrent **automatiquement soignées** -
PV pleins, statuts effacés, PP refaits -, un Pokémon KO compris. Et rien n'en ressort : quel
que soit le résultat, victoire, défaite ou combat interrompu, l'équipe du joueur retrouve les
PV, les statuts et les PP qu'elle avait avant. Elle gagne quand même son expérience et ses EV.

Le soin ne vaut donc que pour la durée du combat : un Pokémon KO avant un `_50` l'est encore
après. Aucun objet de soin n'est nécessaire pour lancer le combat, et aucun n'est économisé.

`level` n'est pas `difficulty` : le premier est le niveau des Pokémon - et seulement un repli,
pour les entrées Showdown sans `Level:` -, le second est la qualité du jeu de l'IA. Un
dresseur niveau 100 en `difficulty: 0` reste facile.

`difficulty` décide aussi de ce que le mod corrige chez l'IA de Cobblemon : rien en dessous
de `3`, les erreurs impossibles à `3`, les pièges d'entrée et les écrans à `4`, la lecture complète du
combat à `5`.

**➜ Le détail exact de chaque niveau est dans [DIFFICULTE.md](DIFFICULTE.md)**, avec la
commande `/cobblemontrainers debugai` pour voir en combat ce que le mod a corrigé et pourquoi.

`healParty: false` fait persister dégâts et PP d'un combat à l'autre - pratique pour un boss
qu'on use en plusieurs tentatives. Ses Pokémon K.O. passent en fin d'équipe, pour qu'il ouvre
le combat suivant avec quelqu'un qui tient debout.

Avec une [machine de soin](#entity) près de son poste, le dresseur ne se soigne plus par magie :
il y va à pied après le combat. Avec `healParty`, il y va dès que son équipe est entamée ;
sans, seulement une fois toute son équipe K.O.

`challengeRange` laisse défier un dresseur de loin - un champion sur son estrade, un dresseur
derrière un comptoir. Il suffit de le viser et de faire un clic droit, sans mur entre les deux :
le même dialogue s'ouvre qu'au contact. Ce qui est à portée normale passe d'abord, bloc ou
entité. Il faut le mod côté client : c'est lui qui repère le dresseur visé.

**➜ `gimmicks` est décrit dans [GIMMICKS.md](GIMMICKS.md)** : la gemme, le cristal Z et le type
Tera à donner au Pokémon, quand le dresseur s'en sert, et ce qu'il faut installer pour chacun.

Un `doubles` exige au moins 2 Pokémon **de chaque côté**, un `triples` au moins 3. Si l'une
des équipes est trop courte, Cobblemon refuse le combat et l'explique dans le chat. Côté
joueur, il faut en plus 2 ou 3 Pokémon **en état de combattre**, où qu'ils soient placés dans
l'équipe : le mod le dit dans la boîte de dialogue, avant le combat, plutôt que de laisser
celui-ci se bloquer.

### `messages`

Ce que le dresseur dit passe par la boîte de dialogue de Cobblemon, celle de leurs propres
NPC : un portrait, un nom, la réplique, et une rangée de boutons. Rien n'est envoyé au chat.

| Champ | Quand |
| --- | --- |
| `greeting` | Au clic droit, au-dessus des boutons Combattre / Annuler |
| `start` | Après avoir accepté, juste avant que le combat s'ouvre |
| `decline` | Après avoir cliqué Annuler |
| `win` | Une fois le joueur vainqueur |
| `lose` | Une fois le joueur battu |
| `hit` | Quand un joueur frappe un dresseur [`invulnerable`](#entity) |
| `alreadyDefeated` | À la place de `greeting`, à un joueur qui a battu un dresseur en [`"rematch": "never"`](#progress), ou dont le `cooldown` court encore |
| `away` | À la place de `greeting`, pendant que le dresseur est parti se soigner à une [machine de soin](#entity) |

Chacun est facultatif. Sans `greeting`, le mod met une phrase à lui. Sans `start`, accepter
lance le combat directement. Sans `decline`, Annuler ferme simplement la boîte. Sans `win` ni
`lose`, rien ne s'ouvre après le combat. `hit` n'est dit que par un dresseur invulnérable, et
seulement à un coup au corps à corps ; ailleurs il est ignoré et le chargement le signale.
Sans `alreadyDefeated`, le mod répond par sa phrase à lui ; il n'est dit que par un dresseur en
`"rematch": "never"` ou avec un `cooldown`, et ailleurs le chargement le signale. C'est aussi la réponse
à un appel depuis le [Battle Phone](SPAWNING.md).

`decline` répond au **bouton** Annuler, pas à la touche Échap : échapper, c'est demander à
sortir de la conversation, et personne n'y est retenu pour se faire parler.

Un dresseur qui refuse le combat le dit dans la même boîte, à la place du `greeting` et sans
bouton Combattre : déjà battu et sans revanche - ou pas encore -, [condition](#conditions-pour-combattre) non
remplie, ou équipe du joueur K.O.
Tout est revérifié quand le joueur clique sur Combattre.

### `progress`

| Champ | Défaut | Valeurs | Rôle |
| --- | --- | --- | --- |
| `rematch` | `unlimited` | `unlimited`, `never` | Peut-on le redéfier une fois battu |
| `cooldown` | - | `24h`, `30m`, `1d12h`… | [Délai avant la revanche](#délai-avant-la-revanche), une fois battu |
| `listed` | `true` | booléen | Apparaît dans le Battle Phone et `/cobblemontrainers list` |
| `hideAfterDefeat` | `false` | booléen | Masque le dresseur dans le Battle Phone du joueur après sa victoire ; conserve les victoires, les règles de revanche et la liste opérateur |

### `entity`

| Champ | Défaut | Rôle |
| --- | --- | --- |
| `invulnerable` | `false` | Ni joueur, ni mob, ni le monde ne le blessent, donc il ne recule pas ; `/kill` et le vide passent toujours |
| `pushable` | `true` | `false` : les entités qui le heurtent ne le poussent plus |
| `healAtMachine` | `true` | Va soigner son équipe à une machine de soin Cobblemon proche de son poste, puis revient |
| `healingRange` | `12` | Distance (1 à 32 blocs) autour de son poste où il cherche une machine |

Le combat et le clic droit ne changent pas. Le tag vanilla `Invulnerable` n'a aucun effet sur un
dresseur : c'est ce bloc qu'il faut. Il s'applique à chaque chargement du dresseur, donc aussi
à ceux déjà posés et à ceux que le bloc de dresseur fait réapparaître.

**Machine de soin.** Une fois le combat fini et la boîte de dialogue fermée, un dresseur dont
l'équipe en a besoin marche jusqu'à la machine libre la plus proche, l'utilise vraiment (Poké
Balls sur le plateau, son, charge consommée), puis retourne à son poste et se remet face à la
direction d'origine. « En avoir besoin » suit [`battle.healParty`](#battle) : avec, la moindre
égratignure ; sans, l'équipe entière K.O. Pendant le trajet, il répond par `messages.away` au
lieu de proposer un combat. Sans machine à portée, rien ne change : `healParty` soigne sur place
comme avant. Une machine occupée ou vide est attendue ; un chemin bloqué n'abandonne jamais le
dresseur loin de son poste. Les dresseurs appelés au Battle Phone et ceux d'une ligue ne
bougent pas.

## Catégories

**Le dossier d'un dresseur est sa catégorie.** Rien à déclarer : ranger `erika.json` dans
`champions/` suffit à en faire un champion. Les catégories groupent la liste du Battle Phone
et de `/cobblemontrainers list`, et servent de cible aux
[conditions](#conditions-pour-combattre) et aux [advancements](#advancements).

Un `category.json` **dans le dossier** lui donne un nom et une place, les deux facultatifs :

```json
// cobblemontrainers/trainers/champions/category.json
{ "name": "category.mon_pack.champions", "order": 1 }
```

| Champ | Défaut | Rôle |
| --- | --- | --- |
| `name` | le nom du dossier | Nom affiché, [traduisible](#traduire-les-textes) comme celui d'un dresseur |
| `order` | après les autres | Place dans la page du pack, le plus petit en haut |

- Une catégorie sans fichier s'affiche sous le nom de son dossier et se range après celles qui
  ont un `order`, par ordre alphabétique.
- Les dresseurs posés à la racine forment un dernier groupe, sous un titre fourni par le mod
  (« Dresseurs »). Un pack qui n'utilise aucune catégorie n'affiche aucun titre : la liste est
  exactement celle d'avant.
- Un sous-dossier de sous-dossier est une catégorie à part entière (`champions/kanto`), avec
  son propre `category.json`.

Un `pack.json` **à la racine de `trainers/`** règle l'ordre global du pack dans le Battle Phone
et `/cobblemontrainers list` :

```json
{ "order": 1 }
```

Le plus petit `order` apparaît en premier. Les packs sans `order` viennent après ceux qui en
ont un, triés par namespace. Ce rang concerne les packs, tandis que `category.json` règle
l'ordre des catégories à l'intérieur d'un pack.

## Conditions pour combattre

Le bloc `requires` ferme un dresseur tant qu'un joueur n'a pas fait ce qu'il demande. Il le
refuse alors poliment, en listant ce qui manque - et par défaut, il n'apparaît même pas dans
le Battle Phone.

```json
"requires": {
  "defeated": ["champions/jacinthe", "champions/pierre"],
  "victories": { "count": 8, "category": "champions" },
  "items": [{ "item": "mon_pack:badge_roche", "count": 1 }],
  "party": [{ "pokemon": "staraptor", "count": 1 }],
  "advancement": "mon_pack:acces_ligue",
  "scores": [{ "objective": "quete_ligue", "min": 3, "label": "Étapes de la quête" }],
  "hidden": false,
  "message": "trainer.mon_pack.maitre.locked"
}
```

| Champ | Rôle |
| --- | --- |
| `defeated` | Dresseurs à avoir battus. Sans namespace, l'ID est lu dans le pack du dresseur qui l'exige - chemin compris (`champions/jacinthe`) |
| `victories` | Un nombre de dresseurs battus : `count`, restreint par `pack` et/ou `category`. `count: "all"` veut dire **tous ceux du groupe** ; sans `count`, une victoire suffit ; un objet vide ne crée aucune condition |
| `items` | Objets à avoir sur soi, ID complet. **Jamais consommés** |
| `party` | Pokémon à avoir dans son équipe : `pokemon` s'écrit comme pour `/pokespawn`, `count` dit combien. **Jamais pris** |
| `advancement` | Un advancement à avoir obtenu, vanilla ou d'un pack |
| `scores` | Scores du scoreboard : `objective`, `min` et/ou `max` (bornes incluses ; sans aucune, au moins 1), `label` pour remplacer le nom d'affichage de l'objectif |
| `team` | [Règles sur toute l'équipe du joueur](#règles-sur-léquipe-du-joueur) : niveau maximum, labels, soin |
| `hidden` | `true` par défaut : le dresseur est absent du Battle Phone tant qu'il est verrouillé. `false` l'y laisse, verrouillé et avec ses conditions affichées |
| `message` | Ce que le dresseur répond. Par défaut, une phrase du mod - la liste de ce qui manque est ajoutée dans les deux cas |
| `details` | `true` par défaut. `false` tait la liste de ce qui manque, dans le refus comme dans le Battle Phone |
| `hint` | Avec `details: false`, l'indice montré à la place de la liste. Sans lui, le Battle Phone dit seulement « pas encore » |

- **Toutes les conditions déclarées doivent être remplies.** Elles s'additionnent, ce ne sont
  jamais des alternatives.
- `victories` ne compte que les dresseurs `listed`, et **jamais le dresseur qui l'exige** :
  un champion peut donc demander « battre tous les champions ».
- Un ID d'objet, d'espèce, de dresseur ou d'advancement introuvable compte comme non rempli,
  avec un avertissement dans les logs : une faute de frappe ferme le dresseur, elle ne l'ouvre
  pas.
- `party` ne regarde que l'**équipe**, jamais le PC, et **seul ce qui est écrit est vérifié** :
  `staraptor` accepte n'importe quel niveau, sexe et forme, K.O. compris. Le reste de la
  syntaxe suit : `staraptor shiny=true` exige un chromatique, `rotom appliance=wash` une forme
  précise.
- Un joueur **sans score** sur l'objectif ne remplit pas la condition, quelles que soient les
  bornes ; un objectif inexistant non plus, avec un avertissement.
- Deux textes, deux situations : `message` répond au joueur refusé, `messages.greeting` à
  celui qui remplit tout.
- `details: false` ne cache que **le contenu** des conditions : `/cobblemontrainers list` les
  compte toujours, c'est la vue de l'opérateur.
- Le refus est renvoyé **avant** que le combat ne se construise : ni équipe soignée, ni
  musique.

### Règles sur l'équipe du joueur

`party` demande d'avoir un Pokémon précis ; `team` dit ce que **toute l'équipe** doit respecter.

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

| Champ | Défaut | Rôle |
| --- | --- | --- |
| `maxLevel` | - | Niveau maximum, inclus. C'est le vrai niveau du Pokémon, même dans un format qui l'ajuste |
| `allowedLabels` | `[]` | Chaque Pokémon doit avoir **au moins un** de ces labels |
| `bannedLabels` | `[]` | Aucun Pokémon ne doit en avoir. L'interdiction l'emporte sur l'autorisation |
| `heal` | - | Soigne l'équipe du joueur : `before` (avant), `after` (après, gagné ou perdu) ou `both` |

- **Les labels sont ceux des espèces de Cobblemon** : `gen1` à `gen9`, `legendary`, `mythical`,
  `restricted`, `ultra_beast`, `paradox`, `powerhouse`, `starter`, `baby`, `fossil`,
  `alolan_form`, `galarian_form`, `hisuian_form`... Ceux qu'un pack ajoute à ses espèces marchent
  aussi ; pour leur donner un nom, traduis `cobblemon-trainers.label.<label>`.
- **C'est la forme qui compte** : un Raichu d'Alola est `gen7`, pas `gen1`.
- Le refus nomme les Pokémon à retirer. Un Pokémon K.O. compte comme les autres.
- **Ces règles ne cachent jamais le dresseur**, même avec `hidden: true` : il disparaîtrait du
  Battle Phone pour un légendaire emporté, sans rien dire au joueur. `hidden` ne suit que les
  autres conditions.
- `heal` seul ne ferme rien. Avec `before` ou `both`, un joueur dont l'équipe est K.O. peut
  combattre ; le soin n'a lieu que si le combat s'ouvre.
- Un label qu'aucune espèce ne porte est signalé dans les logs quand un joueur se présente.
- Une [ligue](LIGUES.md) ne consulte rien de tout cela, soin compris.

## Advancements

Battre un dresseur déclenche le critère `cobblemon-trainers:trainer_defeated`. Tes
advancements sont alors des advancements ordinaires - titre, icône, arbre, toast, récompenses
sont ceux de Minecraft.

```json
// data/mon_pack/advancement/badge_roche.json
{
  "display": {
    "icon": { "id": "cobblemon:poke_ball" },
    "title": { "translate": "advancement.mon_pack.badge_roche.title" },
    "description": { "translate": "advancement.mon_pack.badge_roche.description" },
    "frame": "task"
  },
  "criteria": {
    "battu": {
      "trigger": "cobblemon-trainers:trainer_defeated",
      "conditions": { "trainer": "mon_pack:champions/pierre" }
    }
  }
}
```

| Condition | Rôle |
| --- | --- |
| `trainer` | Le dresseur battu |
| `category` | Sa catégorie |
| `pack` | Son namespace |
| `count` | Combien de dresseurs **différents** répondant aux filtres ci-dessus le joueur a battus |

Toutes facultatives et cumulatives ; sans aucune, le critère se valide au premier dresseur
battu. `trainer` et `category` acceptent un ID complet (`mon_pack:champions/pierre`) ou un
chemin nu (`champions/pierre`), qui vaut alors pour tous les namespaces.

« Battre les 8 champions » tient donc en un critère :

```json
"conditions": { "pack": "mon_pack", "category": "champions", "count": 8 }
```

Le compte est lu dans la progression enregistrée, celle-là même qu'affiche
`/cobblemontrainers list` : il survit à un redémarrage et n'est pas remis à zéro par `/reload`.

## Revanches et récompenses

`progress.rematch` décide si on peut redéfier le dresseur, `rewards` ce qu'on gagne, et chaque
récompense décide elle-même à quelle fréquence elle tombe.

Un dresseur rejouable est donc une **méthode de farm**, et c'est ton pack qui décide laquelle :
des baies à chaque victoire, un minerai, une ressource qu'on n'obtient pas autrement. Le mod ne
livre aucune de ces boucles, seulement de quoi les écrire.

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

**Ce qui est retenu, c'est l'ID du dresseur**, pas le PNJ posé dans le monde. Battre un
exemplaire les bat tous : en poser dix sur une carte ne donne pas dix combats, et tuer celui
qu'on a battu pour le réinvoquer ne remet pas le compteur à zéro.

- **Seule une victoire compte.** Une défaite, une fuite, un `/stopbattle` ou un dresseur qui
  disparaît en plein combat ne marquent rien.
- **C'est par joueur.** Un dresseur battu par l'un reste disponible pour les autres.
- **La mémoire vit dans le monde**, pas dans le datapack : `/reload` ne l'efface pas.
  Renommer ou déplacer un fichier change son ID, donc repart de zéro.

| Champ | Défaut | Rôle |
| --- | --- | --- |
| `item` | - | ID complet, avec composants facultatifs entre `[]` comme dans `/give` en 1.21.1 ; sans commande ni quantité |
| `command` | - | Commande lancée pour le vainqueur, à la place d'un `item` ; voir [ci-dessous](#une-commande-en-récompense) |
| `count` | `1` | Combien, ramené dans 1-6400 ; objets seulement |
| `hidden` | `false` | Ne pas l'annoncer dans le Battle Phone |
| `firstWinOnly` | `false` | Ne tomber qu'à la première victoire de ce joueur |

Les objets partent dans l'inventaire, ce qui n'y tient pas tombe aux pieds du joueur, et chaque
objet reçu est annoncé dans le chat. Un objet introuvable ou aux composants invalides est ignoré avec un avertissement, les
autres sont remis quand même.

Exemple de badge nommé ; les guillemets du nom sont échappés pour le JSON du dresseur :

```json
"rewards": [{
  "item": "minecraft:honeycomb[custom_name='{\"text\":\"Hive Badge\",\"color\":\"gold\",\"bold\":true}']",
  "count": 1,
  "firstWinOnly": true
}]
```

**Le Battle Phone affiche les récompenses sur la fiche du dresseur**, avant même de l'avoir
battu : contrairement à son équipe, une récompense est la raison d'essayer. `hidden` retire une
ligne de cet affichage sans rien changer à ce qui est remis - le joueur la découvre en gagnant.
Marquer toutes les lignes en `hidden` est la façon d'avoir un dresseur dont les récompenses sont
entièrement secrètes.

```json
"rewards": [
  { "item": "cobblemon:rare_candy", "count": 10 },
  { "item": "cobblemon:master_ball", "hidden": true }
]
```

### Une commande en récompense

Une ligne porte un `item` **ou** une `command`, jamais les deux - la ligne serait ignorée avec un
avertissement. `hidden` et `firstWinOnly` s'y appliquent pareil.

```json
"rewards": [
  { "command": "xp add @s 500 points" },
  { "command": "eco give {player} 1000", "firstWinOnly": true }
]
```

| Règle | Détail |
| --- | --- |
| Exécutant | Le vainqueur : `@s` et `~` le désignent, lui et sa position |
| `{player}` | Remplacé par son pseudo, pour les commandes qui prennent un nom plutôt qu'un sélecteur |
| Permission | Celle des fonctions de datapack (`function-permission-level`, 2 par défaut) |
| Sortie | Masquée au joueur ; un échec est écrit dans le log du serveur |
| `/` initial | Facultatif |
| Battle Phone | Jamais affichée : il n'y a rien à dessiner |

Chaque vainqueur d'un combat à plusieurs lance la commande pour lui-même.

### Farmable ou pas

`firstWinOnly` décide, **récompense par récompense**, si elle retombe aux victoires suivantes.
Par défaut non : une récompense se refarme tant que le dresseur accepte la revanche.

C'est ce qui permet à un même combat de donner un trophée une fois et du consommable à chaque
fois :

```json
"progress": { "rematch": "unlimited" },
"rewards": [
  { "item": "cobblemon:link_cable", "firstWinOnly": true },
  { "item": "cobblemon:exp_candy_l", "count": 5 }
]
```

Le Câble Liaison tombe une fois, les bonbons à chaque victoire. La fiche du Battle Phone le
signale : une récompense en `firstWinOnly` porte un marqueur, en contour tant qu'elle est à
gagner et plein une fois obtenue, et son icône est alors grisée. Le survol le dit en toutes
lettres.

`firstWinOnly` n'a aucun effet sur un dresseur en `"rematch": "never"` : il n'y a jamais de
deuxième victoire à distinguer.

### Délai avant la revanche

`progress.cooldown` fait patienter un joueur entre deux victoires : de quoi rendre un farm
quotidien plutôt qu'illimité.

```json
"progress": { "cooldown": "24h" }
```

- Un nombre et une unité - `d` (jours), `h`, `m`, `s` -, qui s'additionnent : `1d12h`. Un nombre
  seul ou une durée illisible est signalé au chargement, et la revanche reste alors sans délai.
- **En temps réel**, pas en temps de jeu : dormir n'avance rien, et le délai court aussi serveur
  éteint. Il survit à un redémarrage.
- **Il part de la victoire**, une victoire en [ligue](LIGUES.md) comprise. Après une défaite, on
  peut retenter tout de suite.
- **Il est par joueur et par dresseur.** Changer la durée puis `/reload` vaut aussi pour les délais
  en cours ; une victoire d'avant l'ajout du `cooldown` ne fait attendre personne.
- Le dresseur dit combien de temps il reste, sous `messages.alreadyDefeated` s'il est écrit.
  `/cobblemontrainers list` l'affiche aussi, et `/cobblemontrainers defeat <id> reset` le lève.
- Avec `"rematch": "never"`, il n'a pas de sens (signalé au chargement).

### Récompenses de défaite

`loseRewards` s'écrit comme `rewards` et sert le joueur qui **perd** contre le dresseur - le plus
souvent une commande, pour faire avancer une histoire même sur un échec.

```json
"loseRewards": [
  { "command": "tp @s 120 64 -340" },
  { "command": "scoreboard players add @s defaites_ligue 1" }
]
```

- **Chaque défaite paie** : rien ne l'enregistre, donc `firstWinOnly` n'a pas de sens ici
  (signalé au chargement).
- Une fuite, un `/stopbattle` ou un dresseur qui disparaît ne sont pas des défaites.
- Le Battle Phone ne les affiche jamais.

## Le suivi de progression

Deux entrées pour la même donnée.

`/cobblemontrainers list [<joueur>]` liste les dresseurs par catégorie et dit lesquels le
joueur a vaincus :

```
Dresseurs de RereBleue - 1 / 3 vaincus
Champions - 1 / 2
✔ mon_pack:champions/jacinthe - Jacinthe (plus de revanche)
✘ mon_pack:champions/maitre - Le Maître (verrouillé, 1 condition(s) restante(s))
Dresseurs - 0 / 1
✘ mon_pack:rival - Rival
```

L'objet **Battle Phone** (`cobblemon-trainers:battle_phone`) montre la même chose à un joueur
ordinaire, dans un écran : une page par datapack, un titre par catégorie, le skin de chaque
dresseur et son état, avec une recherche et des filtres. Il affiche aussi **l'équipe d'un
dresseur une fois celui-ci vaincu**, modèles à l'appui - avant, une Poké Ball par Pokémon dit
seulement combien ils sont, le serveur refusant d'envoyer l'équipe.

La fiche donne le reste avant le combat : les conditions qui manquent, les règles sur l'équipe et
si celle du joueur les respecte (sauf avec `requires.details: false`), le délai avant la revanche
et les soins offerts.

Après une victoire, le bouton musical permet d'écouter le thème du dresseur s'il en possède un. Un second clic, un changement de dresseur ou la fermeture du téléphone arrête la préécoute ; la musique d'un combat reste prioritaire.

Trois différences entre les deux :

- Le Battle Phone **cache** les dresseurs verrouillés en `hidden` ; `/cobblemontrainers list` les
  montre toujours, avec leur nombre de conditions restantes. C'est la vue de l'opérateur.
- `"listed": false` retire le dresseur des deux. C'est un réglage d'affichage, pas de mémoire :
  les victoires restent enregistrées, donc `rematch` et `firstWinOnly` continuent de
  fonctionner.
- Les dresseurs de démonstration livrés par le mod apparaissent dans les deux, dans leur
  propre page - ton namespace fait la sienne.

## Le format d'équipe

**Une entrée du tableau `team` = un Pokémon**, ses lignes séparées par `\n` : le bloc que
Showdown exporte, collé tel quel.

```json
"team": [
  "Gyarados (M) @ Leftovers\nAbility: Intimidate\nLevel: 64\n- Waterfall",
  "Vaporeon (F)\nLevel: 62\n- Surf"
]
```

Lignes reconnues, en plus de la première :

| Ligne | Exemple |
| --- | --- |
| Première ligne | `Surnom (Espèce) (M) @ Objet` - surnom, genre et objet facultatifs |
| Forme | `Aspects: rlm, poison` |
| Objet de repli | `Fallback Item: Life Orb` |
| Talent | `Ability: Static` |
| Niveau | `Level: 88` |
| Chromatique | `Shiny: Yes` |
| Alpha | `Alpha: Yes` - plus grand, marque Alpha ; capacités et stats inchangées |
| Type Tera | `Tera Type: Fairy` - voir [GIMMICKS.md](GIMMICKS.md) |
| Gimmicks permis | `Gimmicks: max` ou `Gimmicks: none` - voir [GIMMICKS.md](GIMMICKS.md#réserver-un-gimmick-à-certains-pokémon) |
| Genre | `Gender: M` |
| EV | `EVs: 252 SpA / 4 SpD / 252 Spe` - une stat absente vaut 0 |
| IV | `IVs: 0 Atk` - une stat absente vaut 31, comme sur Showdown |
| Nature | `Timid Nature` |
| Capacité | `- Thunderbolt`, ou `- Hidden Power [Fire]` : sans ligne `IVs:`, les IV sont ceux de ce type |

Toute autre ligne est ignorée en silence : un export Showdown se colle sans nettoyage.

Trois détails qui piègent :

- **Les noms s'écrivent comme sur Showdown**, ponctuation comprise : `U-turn`, `Will-O-Wisp`,
  `Farfetch'd`, `Flabébé`, `Mr. Mime` sont convertis en identifiants Cobblemon. Une capacité
  inexistante est ignorée avec un avertissement, le Pokémon apparaît avec les autres. Seule
  exception, le suffixe de forme (`Raichu-Alola`) : voir [`Aspects:`](#la-ligne-aspects).
- **Un objet tenu sans namespace est cherché chez `cobblemon:` d'abord** : `Light Ball`
  devient `cobblemon:light_ball`, `Heavy-Duty Boots` `cobblemon:heavy_duty_boots`. S'il n'y est
  pas, le même nom est cherché chez tous les mods chargés, et n'est accepté que s'il n'y en a
  qu'un - c'est ce qui fait marcher `@ Charizardite X` sans écrire le mod qui la fournit.
  Ambigu ou introuvable, l'objet est ignoré avec un avertissement et le Pokémon apparaît les
  mains vides, sauf s'il déclare un [objet de repli](#la-ligne-fallback-item). Pour lever un
  doute, écris l'ID en entier (`minecraft:stick`).
- **Les abréviations de stats sont traduites par le mod** : `HP`, `Atk`, `Def`, `SpA`, `SpD`,
  `Spe`, et les noms longs. Une abréviation hors de cette liste est ignorée en silence.

## Équipe tirée au hasard

`teamPool` complète `team` par des Pokémon **tirés avant chaque combat** : une revanche n'est plus
le même combat. `team` devient le noyau fixe, toujours là et toujours en premier.

```json
"team": ["Lapras\nLevel: 40\n- Surf"],
"teamPool": {
  "count": 2,
  "pokemon": ["Vaporeon\n- Surf", "Starmie\n- Psychic", "Gyarados\n- Waterfall", "Slowbro\n- Yawn"]
}
```

| Champ | Défaut | Rôle |
| --- | --- | --- |
| `count` | de quoi arriver à 6 | Combien sont tirés, sans doublon |
| `pokemon` | `[]` | La réserve, écrite comme `team` |

- **Sans `team`**, toute l'équipe est tirée.
- **L'ordre écrit est gardé** parmi les tirés : un as écrit en dernier reste dernier quand il sort.
- **Avec `teams`, chaque tranche a son propre `teamPool`**, à côté de son `team`. Celui de la racine
  ne sert qu'au-delà des tranches : une réserve de niveau 60 ne complète jamais une équipe de
  débutant.

  ```json
  "teams": [{ "maxLevel": 20, "team": ["Squirtle"], "teamPool": { "count": 1, "pokemon": ["Psyduck", "Poliwag"] } }]
  ```

- L'[écran de versus](INTROS.md) montre l'équipe tirée, celle qui va se battre.
- Avec `"healParty": false`, une équipe entamée est gardée : la retirer la soignerait. Le tirage
  suivant attend qu'elle soit de nouveau entière.
- Le Battle Phone montre **la dernière équipe que le joueur a battue**. Un `/reload` ou un nouveau
  tirage n'y change rien.
- Une réserve qui ne change rien - vide, trop petite, ou sans place dans l'équipe - est signalée
  au chargement.

## La ligne `Aspects:`

Une forme n'est pas une espèce à part chez Cobblemon : c'est la même espèce portant d'autres
**aspects**. Un Raichu d'Alola est un `raichu` avec l'aspect `alolan`. La ligne `Aspects:` les
liste, séparés par des virgules ou des espaces :

```json
"team": ["Haxorus @ Life Orb\nAspects: rlm, poison\nAbility: Venomedge\nLevel: 65\n- Poison Jab"]
```

| Type de caractéristique | Aspect | À écrire |
| --- | --- | --- |
| Drapeau (`"type": "flag"`) | `alolan`, `rlm` | `Aspects: alolan` |
| Choix (`"type": "choice"`) | `wash-appliance` | `Aspects: appliance=wash` |

Une caractéristique à choix ne se déclare pas par son aspect mais par son couple
`caractéristique=valeur` : l'aspect `wash-appliance` de Rotom-Lavage vient de la
caractéristique `appliance` réglée sur `wash`. Le nom de la caractéristique est celui du
fichier `data/<ns>/cobblemon/species_features/<nom>.json`.

- **Où les trouver** : dans le champ `aspects` de la forme, chez le pack qui l'ajoute
  (`data/<ns>/cobblemon/species/…` ou `species_additions/…`).
- **Comment vérifier** : la ligne reprend exactement la syntaxe de `/pokespawn`, donc
  `/pokespawn haxorus rlm=true poison=true` en jeu te le dit tout de suite.
- **Un aspect inconnu est ignoré** avec un avertissement : le dresseur reçoit le Pokémon dans
  sa forme de base. Typiquement, le pack qui définit la forme n'est pas chargé.
- **La forme n'a besoin de rien d'autre** : statistiques, types, talents et modèle suivent.

## La ligne `Fallback Item:`

Ce que le Pokémon tient si l'objet de sa première ligne n'existe pas - typiquement parce que le
mod qui le fournit n'est pas installé.

```json
"team": ["Charizard @ Charizardite X\nFallback Item: Life Orb\nLevel: 80\n- Flare Blitz"]
```

- **Le premier objet qui existe est porté**, les autres sont ignorés. Plusieurs lignes
  `Fallback Item:` sont essayées dans l'ordre écrit.
- **La règle vaut pour n'importe quel objet**, pas seulement les méga-gemmes : le mod ne
  regarde que ce qui est enregistré dans le jeu.
- **Si rien ne se résout**, le Pokémon apparaît les mains vides, comme sans la ligne.

## Skins

```json
"skin": { "type": "player_username", "value": "RereBleue" }
"skin": { "type": "player_uuid",     "value": "4199c666-1193-49b6-8986-099d872d5adf" }
"skin": { "type": "texture",         "value": "mon_pack:textures/trainers/red.png", "model": "slim" }
"skin": { "type": "model",           "value": "mon_pack:red", "aspects": ["winter"] }
```

Les deux premiers téléchargent le skin depuis l'API Mojang à l'apparition : il faut un accès
réseau et un compte existant. En cas d'échec de résolution d'une image, le dresseur garde le skin
par défaut et la raison est dans les logs.

`texture` prend le chemin complet sous `assets/`, namespace en tête et `.png` compris :
`mon_pack:textures/trainers/red.png` désigne `assets/mon_pack/textures/trainers/red.png`. Le
fichier est un **skin de joueur ordinaire**, PNG 64×64 avec transparence, rendu sur le gabarit
Steve ou sur celui d'Alex avec `"model": "slim"`.

Cette voie a trois particularités :

- **L'image est lue par le serveur**, qui l'envoie aux clients avec le dresseur : un joueur
  qui n'a pas ton pack voit quand même le bon skin.
- **Elle doit donc être dans `mods/`.** Un pack rangé dans `resourcepacks/` ou `datapacks/`
  est hors de portée du serveur ; le dresseur reste en skin par défaut, l'explication est dans
  les logs.
- **Un resource pack côté client fait foi.** Si le joueur a le **même chemin** dans ses propres
  resource packs, c'est son image qui est dessinée, dans le monde comme dans le Battle Phone.
  Le fichier et sa référence ne changent pas - seul le dossier change -, donc le même pack sert
  à habiller tout le monde depuis `mods/` ou à se re-skinner chez soi depuis `resourcepacks/`.
  Sans pack côté client, rien ne change. Seul `texture` est concerné : les autres types ne
  nomment aucun chemin.

Sans image à toi, le mod en fournit une pour essayer :
`cobblemon-trainers:textures/trainers/example.png`.

`model` choisit un **modèle NPC Cobblemon**, avec sa géométrie, sa texture et ses animations.
La hitbox reste celle d'un joueur.
`value` est le `name` de son resolver de variations, pas un fichier `.geo.json` ni une classe NPC.
Pour essayer avec un modèle déjà fourni par Cobblemon : `"skin": { "type": "model", "value": "cobblemon:sacchi" }`.
Un [pack d'exemple complet](../examples/custom_model/README.md) fournit un explorateur avec
son modèle, sa texture et ses animations ; `customModelExampleDatapack` en produit le ZIP.

| Champ pour `type: model` | Défaut | Rôle |
| --- | --- | --- |
| `value` | — | Identifiant complet du resolver, par exemple `mon_pack:red` |
| `aspects` | `[]` | Variantes du resolver ; mots en minuscules, chiffres, `_` et `-`, sans `:` |
| `model` | ignoré | `default` / `slim` ne sert qu'au type `texture` |

Les **assets doivent être installés chez chaque client**, dans un resource pack activé ou un pack
de `mods/` ; ils ne sont pas envoyés comme les PNG du type `texture`. Le serveur ne reçoit que
la définition du dresseur. Exemple de ressources pour `mon_pack:red` :

| Fichier sous `assets/mon_pack/` | Contenu |
| --- | --- |
| `bedrock/npcs/models/red.geo.json` | Géométrie exportée au format Bedrock depuis Blockbench |
| `textures/npcs/red.png` | Texture correspondant aux UV du modèle |
| `bedrock/npcs/variations/red/0_red.json` | Resolver ci-dessous |
| `bedrock/npcs/posers/red.json` | Poser Cobblemon personnalisé, si les animations standard ne conviennent pas |
| `bedrock/npcs/animations/red.animation.json` | Animations Bedrock référencées par ce poser, si nécessaire |

```json
{
  "name": "mon_pack:red",
  "order": 0,
  "variations": [{
    "aspects": [],
    "model": "mon_pack:red.geo",
    "poser": "cobblemon:standard",
    "texture": "mon_pack:textures/npcs/red.png"
  }]
}
```

Ce poser standard suppose les os du dresseur Cobblemon ; pour un autre squelette, utilise
`mon_pack:red` et fournis ton poser. Un projet `.bbmodel` ou un modèle GeckoLib seul ne suffit pas.
Les variantes ajoutent des entrées à `variations` avec leurs `aspects` et les propriétés à remplacer.
Un identifiant mal formé revient au skin par défaut avec un avertissement serveur ; des assets
absents ou incorrects côté client passent par le rendu de secours de Cobblemon.
Le choix est conservé au redémarrage ; après modification de la définition et `/reload`, refais
apparaître le dresseur. Le Battle Phone affiche le modèle dans sa fiche 3D, avec `?` dans la
petite vignette faute de visage de skin joueur. L'éditeur web conserve une silhouette et ne crée
pas les fichiers du modèle : fournis-les dans un resource pack séparé.
Pour les équipements et accessoires sur ce modèle, voir [Cosmétiques](COSMETIQUES.md#si-rien-ne-saffiche).

## Musique de combat

La musique est envoyée aux joueurs du combat, tourne en boucle, et s'arrête à la fin, quelle
qu'elle soit : victoire, défaite, fuite, `/stopbattle`, ou un dresseur qui disparaît. **Rien
d'autre ne joue en même temps** : ce qui passait en catégorie *Musique* est arrêté juste avant,
et le jeu garde la sienne pour lui jusqu'au bout du combat.

| `battle.music` | Effet |
| --- | --- |
| absent | la piste du mod |
| `null` ou `""` | aucune musique |
| un ID de son | cette piste-là |

Le son est joué par le client, donc **`data/` ne suffit pas** : le `.ogg` et son entrée
`sounds.json` vivent sous `assets/`.

```
mon_pack/
├── pack.mcmeta
└── assets/mon_pack/
    ├── sounds.json
    └── sounds/battle_music/champion.ogg
```

```json
// sounds.json
{
  "battle_music.champion": {
    "subtitle": "mon_pack.subtitles.champion",
    "sounds": [{ "name": "mon_pack:battle_music/champion", "stream": true }]
  }
}
```

Le dresseur référence la **clé** de `sounds.json`, jamais le chemin du fichier :
`"music": "mon_pack:battle_music.champion"`.

- **`"stream": true` est indispensable** sur un morceau long, sinon Minecraft charge tout le
  fichier en mémoire d'un coup.
- **La piste boucle** : elle repart aussitôt finie, sans blanc, jusqu'à la fin du combat.
  Choisis donc un morceau dont la fin enchaîne sur le début.
- **La piste est jouée sur le joueur**, sans atténuation : un fichier mono n'est pas spatialisé.
  Le stéréo reste préférable pour une musique.

## Écran de versus

Un dresseur qui déclare `battle.intro` est annoncé avant son combat : les deux combattants
entrent, un VS tombe entre eux, et **la musique de combat démarre là** plutôt qu'au premier
tour. C'est l'entrée d'un champion de Noir et Blanc.

```json
"battle": {
  "music": "mon_pack:battle_music.champion",
  "intro": "mon_pack:arene"
}
```

L'écran lui-même est un fichier du pack, écrit calque par calque : les figures sont les
**modèles 3D** du dresseur et du joueur, et le reste - fonds, bandes, textes, images, Poké
Balls, sons - est au choix de l'auteur. `"intro": "bw"` prend celle du mod, sans rien écrire.

**➜ Tout est dans [INTROS.md](INTROS.md)** : le catalogue des calques, le placement, les temps
et l'exemple complet.

## Traduire les textes

`name`, les `messages` et le `name` d'une catégorie sont envoyés comme textes
traduisibles. Deux usages, au choix :

- **Texte brut** - `"name": "Red"` s'affiche tel quel, dans toutes les langues.
- **Clé de traduction** - `"name": "trainer.mon_pack.red.name"`, définie sous `assets/`.

```json
// assets/mon_pack/lang/fr_fr.json
{
  "trainer.mon_pack.red.name": "Red",
  "category.mon_pack.champions": "Champions"
}
```

Chaque joueur voit alors le texte dans sa langue, **nom flottant du dresseur compris**. Sur un
serveur, `resource-pack` dans `server.properties` distribue le pack automatiquement.

C'est la seule voie de traduction : les clés sont résolues par le client, un fichier lang posé
dans le datapack ne servirait à rien. Si aucune traduction n'existe, Minecraft affiche la clé
telle quelle - un bon moyen de repérer une clé oubliée.

## Tester son pack

```
/reload
/cobblemontrainers spawn mon_pack:champions/erika
/cobblemontrainers list
/cobblemontrainers defeat mon_pack:champions/erika
```

**➜ Chaque commande est détaillée dans [COMMANDS.md](COMMANDS.md)**, arguments compris.

`/reload` recharge les dresseurs sans redémarrer. L'autocomplétion de `spawn` propose
les dresseurs effectivement chargés, sous leur ID complet : si le tien n'y est pas, il n'a pas
été lu - la raison est dans les logs. Un nom de fichier seul suffit à la commande
(`/cobblemontrainers spawn erika`), le mod retrouve le dossier.

Au chargement, le mod écrit une ligne récapitulative :

```
[cobblemon-trainers] Loaded 7 trainer(s) in 2 categor(y/ies): mon_pack:champions/erika, …
```

`/cobblemontrainers defeat <id|all> [<joueurs>] [reset]` inscrit une victoire sans combat : de
quoi vérifier un `requires`, un advancement ou une fiche du Battle Phone sans jouer toute la
ligue - `all` coche tous les dresseurs chargés d'un coup. Il ne remet pas les récompenses, et
`reset` oublie la victoire pour retester le verrou. Un advancement déjà obtenu, lui, ne se
retire qu'avec `/advancement revoke`.

Un resource pack, lui, ne se recharge pas avec `/reload` : c'est <kbd>F3</kbd>+<kbd>T</kbd>.

Pour poser un dresseur à demeure plutôt que de le faire apparaître, le mod fournit un **bloc
de dresseur** (`cobblemon-trainers:trainer_spawner`), qui retient un ID et remet le dresseur en
place quand il manque. Rien à déclarer dans le pack : il se règle en jeu, d'un clic droit.
Voir [Le bloc de dresseur](COMMANDS.md#le-bloc-de-dresseur).

## Erreurs fréquentes

| Symptôme | Cause probable |
| --- | --- |
| Le dresseur n'apparaît pas dans l'autocomplétion | Mauvais dossier : il faut `data/<ns>/cobblemontrainers/trainers/`, `<ns>` étant ton namespace |
| `Loaded 0 trainer(s)` depuis `datapacks/` | `pack.mcmeta` absent ou `pack_format` incorrect - Minecraft ignore le pack entier |
| Un pack dans `mods/` n'a aucun effet | `pack.mcmeta` absent de la **racine** de l'archive, ou dossier zippé au lieu de son contenu |
| Les dresseurs se chargent, pas la musique ni les traductions | L'archive est dans `datapacks/`, lu **uniquement** comme données. Pose-la dans `mods/` |
| Un fichier `category.json` ne fait rien | Il est à la racine de `cobblemontrainers/trainers/` : il décrit le dossier où il se trouve, il lui en faut un |
| Deux dresseurs de même nom s'écrasent | Ils étaient dans le même dossier : l'ID inclut le chemin, pas seulement le nom |
| Le clic droit répond « ne veut pas encore te combattre » | Un `requires` non rempli. `/cobblemontrainers list <joueur>` dit combien de conditions restent |
| Un dresseur `requires` n'apparaît pas dans le Battle Phone | C'est le comportement par défaut (`hidden: true`). Mets `"hidden": false` |
| Le clic droit répond « déjà battu » | `"rematch": "never"` et ce joueur l'a vaincu. Réinvoquer le dresseur n'y change rien |
| Le clic droit répond « pas encore de revanche » | Son `progress.cooldown` court encore. `/cobblemontrainers defeat <id> reset` le lève |
| L'advancement ne se déclenche pas | Dossier `data/<ns>/advancement/` (au singulier en 1.21), ou `trainer`/`category` qui ne correspond à aucun ID chargé. `/cobblemontrainers defeat <id>` le vérifie en une commande |
| Aucune récompense à la victoire | `rewards` absent, `"firstWinOnly": true` sur une victoire qui n'est pas la première, objet introuvable, ou commande en échec (voir le log) |
| Le dresseur manque dans `/cobblemontrainers list` | `"listed": false`, ou pas chargé du tout - `/cobblemontrainers spawn` le dira |
| Le combat en double est refusé | Moins de 2 Pokémon d'un des deux côtés, le tien compris |
| Une stat EV/IV semble ignorée | Nom de stat hors de la liste reconnue |
| Aucune musique | Piste absente du resource pack, ou ID qui ne correspond pas à la clé de `sounds.json` |
| Le skin reste Steve | Pseudo inexistant ou API Mojang injoignable - voir les logs |
| Le skin `texture` reste par défaut | Chemin qui ne correspond à aucun fichier (`.png` compris), ou pack hors de `mods/` |

## Un exemple complet

Le dépôt contient un pack couvrant chaque option, dresseur par dresseur :
[`examples/cobblemonrlm/`](../examples/cobblemonrlm). Zippe son contenu, renomme en `.jar`,
pose-le dans `mods/` : c'est tout.

Plus simple encore : il est **déjà zippé** en pièce jointe de chaque
[release](https://github.com/matheo-1712/cobblemon-trainers/releases), sous le nom
`exemple_trainer_datapack.zip`. Il se pose tel quel dans `mods/`, `datapacks/` ou
`resourcepacks/`.

Il montre entre autres une ligue complète : trois champions dans la catégorie `champions`,
dont un verrouillé derrière le premier et un objet, un dernier caché jusqu'à ce que les deux
autres soient tombés, et deux advancements branchés sur les victoires.
