# Les commandes

Tout ce que le mod fait depuis le chat tient dans une seule commande, `/cobblemontrainers`, et
un verbe.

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

*This page is also available [in English](en/COMMANDS.md).*

**Le niveau de permission 2 (opérateur) est vérifié une seule fois, sur la racine**, et couvre
donc tous les verbes. Un joueur ordinaire ne voit aucun d'eux dans l'autocomplétion : ce qui
lui est destiné, c'est le [Battle Phone](../README.md#le-battle-phone), qui lit la même
progression sans donner le moindre pouvoir.

| Verbe | Ce qu'il fait |
| --- | --- |
| `help` | Liste les commandes en jeu, avec leur rôle ; un clic sur une ligne l'écrit dans le chat. `/cobblemontrainers` seul fait pareil |
| [`spawn`](#spawn) | Fait apparaître un dresseur |
| [`list`](#list) | Lit la progression d'un joueur |
| [`defeat`](#defeat) | Écrit une victoire sans combat |
| [`disable`, `enable`](#disable-et-enable) | Éteint ou rallume un dresseur, ou tout un pack |
| [`config reload`](CONFIGURATION.md#appliquer-une-modification) | Relit les réglages du serveur |
| [`debugai`](#debugai) | Montre en chat ce que le mod corrige chez l'IA |
| [`testintro`](INTROS.md#tester-en-jeu) | Joue une intro sans combat |
| [`league`](LIGUES.md#lhôte) | Pose l'hôte d'une ligue, et fixe [où ses dresseurs apparaissent](LIGUES.md#larène) |

## L'ID d'un dresseur

`spawn` et `defeat` prennent le même argument. Il accepte les deux formes :

| Écrit | Lu comme |
| --- | --- |
| `mon_pack:champions/erika` | ce dresseur-là |
| `champions/erika` | le premier dresseur chargé qui porte ce chemin |
| `erika` | idem, le dossier retrouvé tout seul |

L'autocomplétion, elle, propose toujours l'**ID complet** : le namespace *est* le pack d'où
vient le dresseur, donc c'est la seule chose qui distingue deux packs livrant le même nom de
fichier. La recherche porte sur les deux moitiés - `jac` retrouve `mon_pack:jacinthe`.

Un dresseur absent de l'autocomplétion n'a pas été chargé : la raison est dans le log du
serveur, et [DATAPACK.md](DATAPACK.md#erreurs-fréquentes) en liste les causes.

## `spawn`

```
/cobblemontrainers spawn <id>
/cobblemontrainers spawn <id> <x> <y> <z>
```

Fait apparaître le dresseur, à la position de l'appelant si aucune coordonnée n'est donnée.
Les coordonnées acceptent la syntaxe vanilla, `~` et `^` compris.

- **Le dresseur ne revient pas** si on le tue : c'est un outil de test et de dépannage. Pour un
  dresseur qui tient un poste, il y a le [bloc de dresseur](#le-bloc-de-dresseur) ;
  pour un dresseur que le joueur fait venir lui-même, il y a
  [l'appel depuis le Battle Phone](SPAWNING.md).
- **Le lieu du dresseur n'est pas vérifié.** Un dresseur qui ne répond qu'à minuit dans les
  mesas apparaît quand même en plein jour : c'est ce qui permet de tester son équipe sans aller
  chercher son biome.
- Une position hors du monde est refusée, comme pour `/summon`.

## `list`

```
/cobblemontrainers list
/cobblemontrainers list <joueur>
```

Liste les dresseurs par catégorie et coche ceux que le joueur a battus. Sans argument, c'est
votre propre progression.

```
Dresseurs de RereBleue - 1 / 3 vaincus
Champions - 1 / 2
✔ mon_pack:champions/jacinthe - Jacinthe (plus de revanche)
✘ mon_pack:champions/maitre - Le Maître (verrouillé, 1 condition(s) restante(s))
Dresseurs - 0 / 1
✘ mon_pack:rival - Rival
```

- **C'est la vue de l'opérateur** : un dresseur verrouillé y figure toujours, avec le nombre de
  conditions qui lui restent, là où le Battle Phone le cache par défaut. Les conditions sont
  évaluées contre le **joueur ciblé**, pas contre vous.
- Seuls les dresseurs `"listed": true` apparaissent, dans l'ordre exact du Battle Phone.
- La commande rend le nombre de dresseurs vaincus, lisible avec
  `execute store result score …` - de quoi brancher un système de score sur une ligue.

## `defeat`

```
/cobblemontrainers defeat <id> [<joueurs>] [reset]
/cobblemontrainers defeat all [<joueurs>] [reset]
```

Inscrit une victoire **sans combat**. Le dresseur compte comme vaincu, les advancements sont
évalués, les dresseurs verrouillés derrière lui s'ouvrent, et sa fiche du Battle Phone révèle
son équipe - exactement ce qu'aurait fait une vraie victoire.

| Forme | Effet |
| --- | --- |
| `defeat <id>` | Vous avez battu ce dresseur |
| `defeat <id> <joueurs>` | Eux l'ont battu. Sélecteurs vanilla acceptés (`@a`, `@p[…]`) |
| `defeat all` | Tous les dresseurs chargés d'un coup |
| `… reset` | L'inverse : la victoire est oubliée |

- **Aucune récompense n'est remise**, et le message de fin de combat n'est pas envoyé : un
  outil de test doit pouvoir tourner cent fois sans enterrer le joueur sous les objets.
- **`all` prend tous les dresseurs chargés**, pas seulement les `listed`.
- **Le trigger part même si la victoire était déjà inscrite.** C'est ce qui rattrape un
  advancement ajouté après coup, sans avoir à rejouer le combat.
- **`reset` ne retire pas un advancement déjà obtenu.** Minecraft ne le fait qu'avec
  `/advancement revoke`.
- La commande rend le nombre de couples (dresseur, joueur) touchés.

## `disable` et `enable`

```
/cobblemontrainers disable trainer <id>
/cobblemontrainers disable pack <namespace>
/cobblemontrainers disable list
/cobblemontrainers enable trainer <id>
/cobblemontrainers enable pack <namespace>
```

Éteint un dresseur, ou tous ceux d'un pack, sans toucher au datapack. Un pack est désigné par son
**namespace**, la première moitié de l'ID de ses dresseurs ; `cobblemon-trainers` est celui des
dresseurs livrés avec le mod.

Un dresseur désactivé :

- **n'est plus invoqué** : ni par `spawn`, ni par un appel, ni par un
  [bloc de dresseur](#le-bloc-de-dresseur). Le bloc retire le sien, garde ses réglages, et le
  remet en place une fois le dresseur réactivé ;
- **n'apparaît plus dans le Battle Phone**, ni dans `list` ;
- **refuse le combat** s'il est encore debout quelque part, posé par `spawn`. Un combat déjà
  commencé va jusqu'au bout ;
- **ferme les ligues où il figure**, qu'on ne pourrait plus finir. La commande nomme celles
  qu'elle ferme, et un tournoi en cours s'arrête à l'arrivée du dresseur désactivé.

À savoir :

- **La progression est conservée** : les victoires reviennent avec le dresseur.
- Une condition `victories` ne le compte plus. Mais un dresseur verrouillé derrière lui par
  `defeated` reste verrouillé pour qui ne l'a pas battu.
- **Un dresseur et son pack sont deux interrupteurs** : réactiver un dresseur ne suffit pas si son
  pack est éteint, et la commande le dit.
- `enable` propose en autocomplétion exactement ce qui est désactivé.
- **`disable list` affiche tout ce qui est désactivé** : les packs éteints avec leurs dresseurs, puis
  les dresseurs éteints un par un. Celui qui l'est des deux façons figure aux deux endroits, et n'est
  compté qu'une fois dans le total, que la commande rend.
- Le choix est écrit dans [`config/cobblemon-trainers.json`](CONFIGURATION.md#disabled) : il
  survit au redémarrage, et en solo il vaut pour tous les mondes.
- `disable` et `enable` rendent le nombre de dresseurs qui ont changé d'état.

## `debugai`

```
/cobblemontrainers debugai
/cobblemontrainers testintro <intro> [nombre_pokemon] [niveau]
```

Un interrupteur. Tant qu'il est actif, chaque décision que le mod refuse à l'IA d'un dresseur
s'affiche dans votre chat pendant le combat, avec sa raison et les chiffres qui l'ont motivée -
coup refusé, changement refusé, soin écarté. Relancez la commande pour l'éteindre.

C'est le seul moyen de distinguer « le dresseur n'a pas voulu changer » de « le dresseur a
voulu changer et le mod l'en a empêché ». Voir [DIFFICULTE.md](DIFFICULTE.md) pour ce que
chaque niveau corrige.

- **Le réglage est par joueur et vit en mémoire** : il est oublié à la déconnexion.
- Il montre les décisions de **n'importe quel dresseur d'un combat où vous êtes**, donc
  regarder le combat d'un autre suffit à en lire l'IA.

## Le bloc de dresseur

Un dresseur invoqué par `spawn` disparaît quand on le tue. Pour un dresseur qui doit tenir un
poste - un champion d'arène, le PNJ du spawn -, il y a le **bloc de dresseur**
(`cobblemon-trainers:trainer_spawner`) : il retient quel dresseur invoquer, et le remet
toujours en place.

```
/give @s cobblemon-trainers:trainer_spawner
```

Le bloc est **invisible**, comme une barrière : il n'apparaît que si on tient son item en main.
C'est un bloc d'opérateur : **tout ce qu'il fait demande d'être opérateur *et* en créatif**.
Sans ça, l'item ne pose rien, le bloc ne se casse pas, ne se voit pas et ne s'ouvre pas.
L'onglet créatif, lui, est visible par tous.

Pose le bloc là où le dresseur doit se tenir - il n'a pas de collision -, puis fais un **clic
droit** dessus. Il faut le mod côté client pour que l'écran s'ouvre.

| Champ | Ce qu'il fait |
| --- | --- |
| **Dresseur** | L'ID du dresseur, sous la même forme que pour `spawn`. La liste en dessous montre les dresseurs chargés et se filtre à la frappe. Un champ vide éteint le bloc. |
| **Rayon de retour** | Distance au-delà de laquelle le dresseur est ramené sur son bloc. 12 blocs par défaut, de 1 à 64. |
| **Délai de réapparition** | Temps avant qu'un dresseur tué revienne. 30 secondes par défaut, 0 pour un retour immédiat. |

Ensuite le bloc se débrouille :

- il invoque son dresseur dès qu'il est réglé, et le remet en place chaque fois qu'il manque ;
- un dresseur tué revient après le délai ;
- un dresseur trop éloigné est ramené, sa vie remise au maximum - sauf en plein combat. Son
  équipe n'est pas touchée : c'est `battle.healParty` qui règle le report des dégâts ;
- casser le bloc emporte son dresseur ;
- le dresseur regarde vers celui qui a posé le bloc, sur quatre directions.

Un dresseur qui refuse la revanche ou dont les conditions ne sont pas remplies reste sur son
bloc et décline : la progression est retenue par ID de dresseur, pas par entité.

**Dans une structure**, un bloc configuré garde ses réglages : chaque copie posée par le bloc
de structure, `/structure` ou un datapack de génération invoque *son* dresseur, et
l'orientation suit la rotation et le miroir de la structure.

## Erreurs fréquentes

| Message | Cause |
| --- | --- |
| `Dresseur introuvable` | L'ID ne correspond à aucun dresseur chargé - vérifie le dossier `data/<ns>/cobblemontrainers/trainers/` |
| `Aucun dresseur chargé` | Aucun pack n'a été lu du tout ; le log dit pourquoi |
| `Tous les dresseurs chargés sont masqués des listes` | Ils sont tous en `"listed": false` |
| `Ce dresseur est désactivé` | Il a été éteint, seul ou avec son pack - voir [`enable`](#disable-et-enable) |
| `Position invalide` | Coordonnées hors des limites du monde |
| `Le dresseur n'a pas pu être invoqué` | Le log du serveur donne le détail - typiquement une équipe qu'aucun Pokémon ne survit à parser |
| La commande n'existe pas dans l'autocomplétion | Permission inférieure à 2, ou mod absent du serveur |
