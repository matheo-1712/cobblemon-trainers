# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Projet

Mod Fabric et NeoForge pour Minecraft 1.21.1 qui ajoute des dresseurs Pokémon configurables à
Cobblemon 1.8.4. Code principal en Kotlin (`matheo1712.cobbletrainers`), les mixins en Java.
L'essentiel du travail se fait côté serveur logique - les dresseurs viennent de datapacks et
combattent là-bas - mais **le mod a un côté client, requis, et c'est un endroit légitime pour
ce qui appartient au client** : un écran, un dessin, une instance sonore, un réglage que seul
le client connaît. Ne pas contorsionner le serveur pour éviter d'y toucher : c'est comme ça
qu'on a fini par envoyer une piste qui ne pouvait pas boucler et que le `MusicManager` ne
voyait pas (voir « Musique de combat »). La question à poser est « qui décide ? », pas « peut-on
rester côté serveur ? ».

Ce qui y vit aujourd'hui : `client.MinecraftMixin`, qui branche la lecture des `assets/` d'un
pack posé dans `mods/` (voir « Livrer un pack ») ; `client.ClientLevelMixin`, qui rend le bloc
de dresseur visible quand on tient son item ; l'entrypoint `CobblemonTrainersClient`, qui
ouvre l'écran du bloc de dresseur et reçoit ce qui alimente les écrans ; cet écran lui-même,
sous `client.gui` (voir « Le bloc de dresseur ») ;
`client.ClientPokemonSelection`, qui annonce au serveur le Pokémon sélectionné parce que
Cobblemon ne le lui dit jamais (voir « Le Pokémon qui ouvre le combat ») ; le couple
`client.ClientBattleMusic` / `client.MusicManagerMixin`, qui joue le thème de combat en boucle
et garde la musique du monde silencieuse pendant ce temps (voir « Musique de combat ») ; et
`client.gui.BattleIntroScreen`, l'écran de versus qui annonce un combat de champion (voir
« L'écran de versus ») ; et `client.render`, qui dessine ce qu'un dresseur porte et tient,
puisque Cobblemon n'en dessine rien (voir « La tenue d'un dresseur »).
Aucun renderer d'entité n'est enregistré : un skin dessiné dans un écran l'est à plat depuis
l'image (`TrainerSkinRenderer`). La tenue, elle, est dessinée dans le monde, mais depuis un
mixin plutôt qu'un renderer à nous.

Le code, les commentaires et les logs sont en **anglais**. Tout texte affiché au joueur
passe par `assets/cobblemon-trainers/lang/` - jamais de littéral en dur.

La doc utilisateur est en français : `README.md` (installation, commandes),
`docs/DATAPACK.md` (guide complet de création de datapack), `docs/DIFFICULTE.md` (ce que fait
chaque niveau de `battle.difficulty`), `docs/SPAWNING.md` (le bloc `location` et l'appel
depuis le Battle Phone), `docs/INTROS.md` (le format des écrans de versus) et
`docs/COSMETIQUES.md` (ce qu'un dresseur porte et tient). Ce qui touche au format des dresseurs - nouveau champ,
nouvelle règle de parsing - se répercute dans `docs/DATAPACK.md`, qui est la référence ; le
README n'en garde qu'un résumé. **Toute règle de l'IA va dans `docs/DIFFICULTE.md`**, **tout
ce qui touche aux gimmicks de combat dans `docs/GIMMICKS.md`**, **tout
ce qui touche à l'appel d'un dresseur dans `docs/SPAWNING.md`**, **tout ce qui touche à
l'écran de versus dans `docs/INTROS.md`** et **tout ce qui touche à la tenue d'un dresseur dans
`docs/COSMETIQUES.md`**, jamais
dans `docs/DATAPACK.md`, qui n'en garde qu'un renvoi : une règle décrite à deux endroits est une
règle qui finit fausse à l'un des deux. `docs/DATAPACK.md` est tenu **aussi
concis que possible** : une idée par phrase, un tableau plutôt qu'un paragraphe, et rien qui
soit déjà dit ailleurs dans le fichier. Ajouter un champ, c'est ajouter une ligne de tableau,
pas une section.

`docs/en/` est la **traduction anglaise** de ces pages plus leur index
(`DATAPACK.md`, `SPAWNING.md`, `DIFFICULTY.md`, `GIMMICKS.md`, `INTROS.md` et `COSMETICS.md`
- aux noms anglais -, `README.md`), destinée aux
joueurs qui arrivent par Modrinth. Le français reste la version de référence : **une règle se
change d'abord dans `docs/`, puis dans `docs/en/` dans le même commit**. Deux pages qui
divergent sont pires qu'une page absente, la seconde ayant l'air à jour. `MODRINTH.md`, à la
racine, est la présentation publiée sur la boutique et n'a pas d'équivalent français - c'est
une page de vente, pas une page du wiki.

`web/` est l'**éditeur en ligne** de ces mêmes fichiers, publié sur GitHub Pages (voir
« L'éditeur web »). Ce n'est pas de la doc : un champ ajouté au mod se décrit dans `docs/`
**et** s'ajoute à `web/js/schema.js`, qui est la seule description de champs que le site ait.

## Commandes

```bash
./gradlew build          # compile + remap + produit fabric/build/libs/*.jar
./gradlew runClient      # client de dev (tâche fournie par Fabric Loom)
./gradlew runServer      # serveur de dev
./gradlew genSources     # décompile Minecraft/Cobblemon pour la navigation IDE
./gradlew clean build
```

Sur Windows, utiliser `.\gradlew.bat`.

Le joueur de `runClient` s'appelle `dev_username` (`gradle.properties`), passé en `--username` aux
deux loaders. Le client reste hors ligne : c'est un nom, pas un compte, donc pas de skin.

Les tests unitaires vivent dans `common/src/test` (`.\gradlew.bat :common:test`) et ne couvrent
que ce qui tourne sans monde. Le reste de la vérification passe par `runClient`/`runServer`, dont les mondes vivent dans `fabric/run/`
(gitignoré). **Ne pas mettre de jar Cobblemon dans `fabric/run/mods/`** : il est déjà fourni par
`modImplementation`, et le doublon fait planter le client au démarrage. Mega Showdown et ses
dépendances, elles, y sont bien - c'est `copyDevMods` qui les y dépose avant chaque `runClient`,
et c'est voulu (voir « Les gimmicks de combat »).

`copyExamplePack` y dépose aussi le pack d'exemple, en dossier `fabric/run/mods/cobblemonrlm/`, pour que
tout monde de dev ait ses dresseurs sans rien installer. Un lien symbolique vers
`examples/cobblemonrlm` ne marcherait pas, pour deux raisons : il emporterait le `fabric.mod.json`
que `ModsFolderPackSource` refuse, alors que Fabric ne charge que des `.jar` du dossier - le pack
ne se chargerait de nulle part -, et le `DirectoryValidator` de vanilla écarte tout lien absent
d'`allowed_symlinks.txt`, qui est vide par défaut. D'où une copie, et un `Sync` plutôt qu'un
`Copy` : un dresseur retiré d'`examples/` doit disparaître du monde de dev aussi. Contrepartie
assumée : un `/reload` relit la copie, donc éditer un dresseur demande de relancer la tâche.

Le projet cible **Java 21**, imposé par les toolchains de `common/build.gradle.kts` et `fabric/build.gradle.kts`.
Cobblemon déclare `depends: java [21]`, une version exacte : sans le toolchain, `runClient`
hérite du JDK de Gradle et le loader refuse de démarrer. Le CI utilise le même JDK 21.

## Versions

Toutes les versions sont dans `gradle.properties`, jamais en dur dans `build.gradle.kts`.
Cobblemon et Architectury sont tirés du **Maven Modrinth** et référencés par **ID de
version Modrinth** (`cobblemon_version=PdOzYHKU`), pas par numéro sémantique : pour
changer de version, il faut récupérer le nouvel ID sur Modrinth.

**Un ID de version n'est pas l'ID du projet.** Les deux se ressemblent - huit caractères
alphanumériques - et celui du projet Cobblemon, `MdwFAVRL`, se lit partout : c'est lui que Mega
Showdown déclare en dépendance. Posé dans `cobblemon_version`, il fait échouer Gradle à la
**configuration** de `:common` (« Could not find maven.modrinth:cobblemon:MdwFAVRL »), donc avant
la moindre compilation. Et chaque version de Cobblemon porte **un ID par loader** - `PdOzYHKU`
pour le jar Fabric de 1.8.4, `xsVHrAsY` pour celui de NeoForge -, d'où les deux propriétés.
`/v2/project/<ID>` répond pour un ID de projet et `/v2/version/<ID>` pour un ID de version :
c'est ce qui les distingue en une requête.

**`:common` compile contre Fabric API, et ce n'est pas une entorse à l'indépendance de loader.**
Rien ne l'importe - `verifyLoaderIndependence` refuse tout `net.fabricmc` dans ses sources - et la
dépendance est `modCompileOnly`, donc elle ne part ni dans le jar ni à l'exécution. Elle est là
pour le **remapper**. Depuis 1.8.2, Cobblemon enregistre ses resource reloaders par une classe
anonyme qui implémente `IdentifiableResourceReloadListener`, une interface de Fabric API : sans
elle sur le classpath, tiny-remapper ne voit pas que la méthode surcharge
`PreparableReloadListener.reload` et la laisse sous son nom intermediary `method_25931`. Les
*types* sont bien remappés, le *nom de méthode* non - d'où un jar qui compile parfaitement et un
client de dev qui meurt dans `Minecraft.<init>` sur un `AbstractMethodError`, dans du code de
Cobblemon, avant que la moindre ligne du mod tourne. Loom ne garde **qu'une copie remappée par
mod**, partagée entre les projets : c'est donc le classpath le plus pauvre qui demande le
remapping qui décide pour tout le monde, et la poser dans `:fabric` seul ne change rien.

Mega Showdown, `accessories`, `owo` et `architectury` sont là aussi, dans la configuration
`devMods` : rien ne compile contre eux, ils ne servent qu'au jeu de dev (voir « Les gimmicks de
combat »). Ils ne sont pas non plus déclarés en dépendance Modrinth à la publication - le mod
tourne sans. **Architectury n'est plus une dépendance de compilation** : Cobblemon 1.8 ne le
mentionne ni dans son `fabric.mod.json` ni dans une seule de ses classes, et le mod n'en a
jamais eu besoin. Il reste parce que Mega Showdown, lui, le réclame en dur.

`copyDevMods` **supprime les jars périmés** avant de copier. Un `Copy` n'enlève jamais rien, et
ces jars portent leur ID de version Modrinth dans leur nom : bumper Mega Showdown laissait
l'ancien à côté du neuf, et Fabric s'arrête sur deux exemplaires du même mod. Le nettoyage ne
vise que les noms de module de `devMods`, donc un mod que l'auteur a posé lui-même dans
`fabric/run/mods` n'est pas touché.

`cobblemonLibs` **dépaquette les bibliothèques imbriquées dans le jar de Cobblemon** et les pose
sur le classpath de run via `localRuntime`. C'est la même faille que ci-dessus, mais côté
Cobblemon : 1.7.3 shadait GraalJS dans son propre jar, sous `com.cobblemon.mod.relocations`, donc
il arrivait avec le mod ; 1.8 le livre en JiJ sous ses vrais noms (`graal-sdk`, `js`,
`truffle-api`, `regex`, `icu4j`, les drivers Mongo), et **Loom met les classes d'un mod sur le
classpath de dev mais pas les jars imbriqués dedans**. Fabric les déballe chez un joueur, donc
seul le jeu de dev en manque : il démarre normalement, puis le thread Showdown meurt sur
`NoClassDefFoundError: org/graalvm/polyglot/HostAccess` et plus aucun combat n'est possible.
Symptôme trompeur - le jeu se lance, la faute n'apparaît qu'à l'ouverture du service Showdown.

Deux choix à ne pas défaire : les jars sont **tirés de l'archive** plutôt que nommés par
coordonnées Maven, pour qu'aucune seconde liste de versions ne dérive de `cobblemon_version` ; et
`fabric-language-kotlin` est **exclu** du lot, puisqu'il est déjà une vraie dépendance, en plus
récent, et qu'un second exemplaire sur le classpath serait le problème plutôt que le remède.

Un ID Modrinth ne dit rien de la version de jeu ni du loader qu'il cible - une erreur ici
passe la résolution Gradle et casse le build plus loin. Symptôme rencontré : Loom échoue en
phase de configuration avec `Cannot remap access widener from namespace 'official'` parce
que l'ID pointait vers un build pour une autre version de Minecraft. Pour vérifier un ID :

```bash
curl -s "https://api.modrinth.com/v2/version/<ID>" | python -c "import sys,json;v=json.load(sys.stdin);print(v['version_number'],v['loaders'],v['game_versions'])"
```

## Architecture

Flux complet : JSON de datapack → `TrainerDefinition` → `NPCEntity` Cobblemon →
messages, musique et récompenses de combat.

- **`CobblemonTrainers`** - `ModInitializer`. Enregistre `/cobblemontrainers` et ses verbes,
  branche `TrainerReloadListener` sur le gestionnaire de ressources `SERVER_DATA` (ce qui
  couvre à la fois le chargement initial et `/reload`), et enregistre les listeners de combat
  dans un `try/catch` car ils dépendent de la présence de Cobblemon.
- **`TrainerRegistry`** - deux maps en mémoire, `ResourceLocation -> TrainerDefinition` et
  `-> TrainerCategory`, alimentées uniquement par les datapacks
  (`data/<namespace>/cobblemontrainers/trainers/<chemin>.json`, y compris ceux du mod). La
  racine `cobblemontrainers/` est à un seul niveau sous le namespace, comme les `species/` et
  `npcs/` de Cobblemon, mais nommée d'après le mod plutôt que `trainers/` : un `trainers/`
  générique entrerait en collision avec un autre mod qui lirait le même dossier. Tout ce que
  le mod lit d'un pack y est rangé, un sous-dossier par type - `trainers/`, `intro/` et
  `leagues/` -, d'où `CobblemonTrainers.DATAPACK_ROOT`, que les trois registres composent, et
  `DatapackFiles`, la seule lecture de ces dossiers. Il n'y a volontairement
  pas de couche de config sur disque. **Contrairement aux registres de Cobblemon, le chemin
  complet fait l'ID**, le `trainers/` non compté : `trainers/champions/erika.json` donne
  `<ns>:champions/erika`, et ce dossier est la catégorie du dresseur (voir « Catégories »). Une erreur de parsing est loguée et le fichier ignoré, sans
  faire échouer les autres.
- **`TrainerDefinition` / `TrainerSkin` / `TrainerRequirements`** - data classes Gson,
  regroupées en blocs (`battle`, `messages`, `progress`, `requires`). Tous les champs ont une
  valeur par défaut, donc un JSON partiel reste valide - et c'est ce qui fait que Gson passe
  par le constructeur sans argument que Kotlin génère, sans quoi les blocs absents arriveraient
  nuls. Attention à ne pas confondre `battle.level` (niveau des Pokémon) et `battle.difficulty`
  (difficulté de l'IA, 0-5, passée à `StrongBattleAI`). **Un bloc, un fichier** :
  `TrainerBattleSettings`, `TrainerLevel`, `TrainerProgressRules`, `TrainerRequirements`,
  `TrainerLocation`, `TrainerCosmetics`, `TrainerEntitySettings`, chacun avec son `validate`.
- **`TrainerWarnings`** - `warnTrainer` et `warnUnknownWord`, la seule voie des avertissements
  de chargement d'un dresseur : chaque ligne commence par `Trainer <id>:`, et un mot inconnu se
  signale partout dans la même phrase.
- **`TrainerCategory`** - le `category.json` d'un dossier : nom affiché et ordre, les deux
  facultatifs.
- **`TrainerLock`** - évalue le `requires` d'un dresseur pour un joueur et rend la liste de ce
  qui manque. Voir « Conditions de combat ».
- **`TrainerPlace`** - évalue le `location` d'un dresseur et sait le formuler. Voir « Appeler un
  dresseur ».
- **`TrainerCalls`** - l'appel depuis le Battle Phone : les vérifications, la place où poser le
  dresseur, et sa fin de vie. Même section.
- **`TrainerSummons` / `OrphanSweeper`** - ce que l'appel et la ligue partagent pour poser un
  dresseur près d'un joueur, et le ramassage de ceux qu'un redémarrage a laissés. Même section.
- **`TrainerGaze`** - donne à chaque dresseur chargé un `LookAtPlayerGoal`, pour qu'il tourne la
  tête vers un joueur qui s'approche. Voir « Le regard des dresseurs ».
- **`TrainerEntityRules`** - pose le bloc `entity` d'un dresseur (`invulnerable`, `pushable`) sur
  les `isInvulnerable` / `isMovable` par entité de `NPCEntity`, à chaque chargement comme
  `TrainerGaze`, donc aussi sur les dresseurs déjà posés. Les deux valeurs sont toujours écrites :
  le fichier fait foi. Le tag vanilla `Invulnerable` ne fait rien sur un PNJ Cobblemon, son
  `isInvulnerableTo` ne lisant que son propre drapeau. Il répond aussi au coup porté à un dresseur
  invulnérable par `messages.hit`, via `onPlayerAttack` de la plateforme : le `hurt` d'une entité
  invulnérable rend la main avant tout, donc l'attaque du joueur est la seule trace du coup.
- **`battle.TrainerLead`** - lequel des Pokémon du joueur ouvre le combat, et la mémoire par
  joueur de ce que son client a annoncé. Voir « Le Pokémon qui ouvre le combat ».
- **`dialogue.TrainerDialogue`** - tout ce qu'un dresseur dit, monté en `Dialogue` Cobblemon.
  Voir « Les dialogues ». Les pièces de la boîte - page, rangée de boutons, libellés du mod -
  sont dans `dialogue.DialogueBox`, que `league.LeagueDialogue` partage.
- **`advancement.TrainerDefeatedTrigger`** - le critère `cobblemon-trainers:trainer_defeated`.
- **`ShowdownTeamParser`** - convertit du format Showdown en `PokemonProperties` en
  reconstruisant une chaîne de propriétés Cobblemon (`"pikachu level=88 ability=static …"`)
  passée à `PokemonProperties.parse`. Une entrée du tableau `team` est un Pokémon ; elle est
  quand même redécoupée sur les lignes vides, ce qui rend un export Showdown entier collé dans
  une seule entrée lisible sans code en plus.
- **`TrainerSpawner`** - construit et fait apparaître le `NPCEntity`.
- **`TrainerBattleEventHandler`** - s'abonne à `CobblemonEvents.BATTLE_STARTED_POST` pour la
  musique, et à `BATTLE_VICTORY` pour le mot de la fin, les
  récompenses et l'enregistrement de la victoire. Il surveille aussi la mort et la
  suppression des entités, pour arrêter le combat d'un dresseur qui quitte le monde (voir
  plus bas).
- **`battle.TrainerBattleRange`** - la distance au-delà de laquelle un combat de dresseur
  s'arrête, celle d'un combat contre un Pokémon sauvage. Même section.
- **`battle.TrainerBattleState`** - si un dresseur est vraiment en combat, les joueurs encore là
  d'un combat (`onlinePlayers`, lus sur les acteurs) et l'arrêt qui leur dit pourquoi
  (`stopWith`). Même section.
- **`battle.TrainerBattleFormats`** - les mots de `battle.format` et le `BattleFormat` de chacun.
  Muet à l'usage : un mot inconnu est signalé au chargement, comme une `battle.music` qui n'est
  pas un ID de son.
- **`trainers.TrainerTeams`** - l'équipe d'un dresseur selon le niveau du combat, depuis son
  `teams`. Voir « Les équipes par tranche ».
- **`battle.TrainerLevelScaling`** - le niveau d'un dresseur dont le `battle.level` est automatique. Voir
  « Le niveau automatique ».
- **`battle.TrainerBattleForms`** - remet l'équipe d'un dresseur dans les formes avec lesquelles
  elle est entrée en combat. Voir « Les gimmicks de combat ».
- **`battle.TrainerSendOut`** - l'endroit où le dresseur lance son Pokémon : devant lui. Voir
  « Le Pokémon lancé devant le dresseur ».
- **`battle.TrainerBattleIntro`** - l'écran de versus d'un dresseur qui en déclare un, et
  l'attente pendant laquelle le combat est retenu. Voir « L'écran de versus ».
- **`intro.TrainerIntro` / `intro.IntroLayer`** - le format d'une intro : la scène et ses
  calques, tels qu'un pack les écrit. Même section.
- **`intro.TrainerIntros`** - le registre qui les charge, depuis
  `data/<ns>/cobblemontrainers/intro/`. Même section.
- **`battle.ai.TrainerBattleAI`** - la couche qui refuse les décisions intenables du
  `StrongBattleAI` de Cobblemon. Elle ne tient que la mécanique d'une demande : interroger
  Cobblemon, rendre la même réponse à la même demande (`DecisionKey`), marquer le Pokémon qu'un
  switch appelle (`reserve`). Les règles sont dans `BattleCorrections`, qui lit le tour dans une
  `Situation` (chaque capacité notée en `ScoredMove`) et les tours d'avant dans une
  `BattleMemory` (`struck`, écrans posés, dernier Abri, entrée sur le terrain) ; les gimmicks
  dans `BattleGimmickPlay` ; le dosage dans `CorrectionLevel`. Épaulée par `BattleTypeChart`
  (efficacité des types, talents compris), `BattleDamage` (dégâts en points de vie),
  `BattleGuards` (ce qui encaisse un coup qu'on croyait décisif), `BattleSpeed` (qui frappe en
  premier), `BattleScreens` (les écrans et ce qui les rend utiles) et `TrainerAiDebug`
  (l'interrupteur de débogage, et `note`, la seule voie de ses lignes). Voir « L'IA de combat ».
- **`battle.ai.TrainerGimmicks`** - le vocabulaire de `battle.gimmicks` et ce que le combat
  offre ce tour-ci, épaulé par `BattleZMove`, `BattleDynamax` et `BattleTera` pour les trois
  gimmicks dont le moment se juge. Voir « Les gimmicks de combat ».
- **`TrainerProgress`** - `SavedData` du monde : qui a battu quel dresseur. Voir « Revanches
  et récompenses ».
- **`TrainerRewards`** - remet les objets au vainqueur.
- **`ListTrainersCommand`** - `/cobblemontrainers list [joueur]`, la lecture de `TrainerProgress`
  côté joueur, groupée par catégorie.
- **`TrainerCommands`** - la racine `/cobblemontrainers` et le seul `requires(hasPermission(2))`
  du mod. Les verbes ne s'enregistrent plus eux-mêmes : chacun expose un `node()` que la
  racine assemble, et ce qu'ils partagent - l'argument d'ID suggéré, le contrôle de position,
  les coordonnées d'un retour - est dans `command/CommandSupport.kt`. Un verbe qu'on voudrait ouvrir à tout le monde devrait donc sortir de cette
  racine plutôt que d'y poser son propre contrôle.
- **`DefeatTrainerCommand`** - `/cobblemontrainers defeat <id|all> [joueurs] [reset]`,
  l'écriture : une victoire inscrite sans combat, pour tester une progression sans la jouer. Elle enregistre et
  déclenche `TrainerDefeatedTrigger`, rien de plus - ni récompenses, ni message de fin de
  combat, parce qu'un outil de test doit pouvoir tourner cent fois. Le trigger part même quand
  la victoire était déjà là : c'est ce qui rattrape un advancement ajouté après coup.
- **`DebugAiCommand`** - `/cobblemontrainers debugai`, l'interrupteur qui montre en chat ce que
  la couche d'IA a refusé et pourquoi. Voir « L'IA de combat ». `all`
  prend tous les dresseurs chargés, pas seulement les `listed` : c'est un outil de test, pas
  une vue de joueur. Le mot-clé est un littéral Brigadier, donc il éclipse un dresseur qui
  s'appellerait `all` - les littéraux sont essayés avant les arguments.
- **`TrainerBattleMusic`** - nomme la piste de combat aux joueurs du combat ; c'est leur client
  qui la joue et la fait boucler.
- **`block.TrainerBlocks` / `TrainerSpawnerBlock` / `TrainerSpawnerBlockEntity` /
  `TrainerSpawnerItem`** - le bloc qui maintient un dresseur en place. Voir « Le bloc de
  dresseur ».
- **`network.TrainerSpawnerNetworking`** - les deux `CustomPacketPayload` de l'écran de ce
  bloc, et la validation côté serveur de ce qui revient.
- **`network.TrainerSkinNetworking`** - le skin d'un dresseur pour un écran sans entité :
  demandé par le client, ou poussé par le serveur avant l'écran de versus.
- **`trainers.TrainerTeamPreview`** - l'équipe d'un dresseur telle qu'un écran la dessine.
  Montrer ou non est la décision de l'appelant.
- **`network.BattleLeadNetworking`** - le Pokémon sélectionné, du client vers le serveur.
- **`network.TrainerSightingsNetworking` / `client.ClientTrainerSightings`** - les dresseurs que
  le client dessine, pour que le serveur retire ceux qu'il n'a plus. Voir « Le bloc de dresseur ».
- **`network.BattleMusicNetworking`** - l'autre paquet qui n'appartient pas à un écran : le
  thème de combat à jouer, ou son arrêt. Voir « Musique de combat ».
- **`network.BattleIntroNetworking`** - les deux paquets de l'écran de versus : celui qui le
  lève, et celui du joueur qui l'a assez vu. Même section.
- **`trainers.TrainerSkins`** - la résolution d'un `TrainerSkin` en image, hors thread serveur
  et avec cache. Voir « Skins ».
- **`trainers.TrainerOutfit`** - le bloc `cosmetics` d'un dresseur posé dans les six
  emplacements d'équipement de son entité. Voir « La tenue d'un dresseur ».
- **`client.CobblemonTrainersClient`** - l'entrypoint client du mod, à côté de celui du Battle
  Phone.
- **`client.ClientPokemonSelection`** - la sélection de l'overlay, poussée vers le serveur.
- **`client.ClientBattleMusic`** - le thème de combat, joué et tenu côté client, que lit aussi
  `client.MusicManagerMixin`. Son instance sort de `listenerSound`, comme les sons d'une intro.
- **`client.gui.TrainerSpawnerScreen`** - l'écran du bloc de dresseur.
- **`client.gui.BattleIntroScreen`** - le troisième, celui que personne n'ouvre : l'écran de
  versus, levé par le serveur avant le combat. C'est le seul moteur de rendu des intros, et le
  seul endroit du mod qui pose un modèle d'entité dans un écran. L'écran tient l'horloge et
  l'ordre des calques ; il est épaulé par `IntroMotion` (les courbes, que `web/js/preview.js`
  transcrit), `IntroModels` (l'entité et le Pokémon posés), `IntroModelOpacity` (le fondu d'un
  modèle ou de la scène entière), `IntroPokemonBounds` (la mesure d'un modèle) et
  `IntroDrawing` (couleurs, pose, tailles de texture).
- **`client.gui.TrainerSkinRenderer` / `client.cache.TrainerSkinCache`** - le dessin d'un skin
  à plat, et les textures reçues par `TrainerSkinNetworking`, que lisent le Battle Phone et
  l'écran de versus.
- **`client.cache.TrainerSkinOverrides`** - le seul endroit qui décide si un resource pack du
  client remplace le skin qu'un dresseur a reçu du serveur. Voir « Skins ».
- **`client.render.TrainerRig` / `client.render.TrainerOutfitRenderer`** - le mannequin humanoïde
  calé sur les os de Cobblemon, et ce qu'on y accroche. Même section.

### Les mods construits sur celui-ci

Le mod est une **API de dresseurs** que d'autres mods utilisent. Le premier est **Cobblemon
BattlePhone**, l'objet de suivi de progression, sorti dans son propre dépôt
(`cobblemon-battlephone`, à côté de celui-ci) : il lit tout ce qu'il affiche ici. Sa doc
interne, dont tout ce que ce fichier disait du Battle Phone, est dans son `CLAUDE.md`.

Points à ne pas redécouvrir :

- **Il compile contre les jars publiés**, `matheo1712.cobbletrainers:cobblemon-trainers-fabric`
  et `-neoforge`, pas contre ce dépôt. En développement : `./gradlew publishToMavenLocal` ici,
  puis le build là-bas. Une classe qu'il utilise ne peut donc pas être `internal` -
  `TrainerTeamCodec` l'était et ne l'est plus.
- **Ce qu'il lit ici** : `TrainerRegistry` (liste triée, catégories), `TrainerProgress`,
  `TrainerLock`, `TrainerRewards.preview`, `TrainerPlace`, `TrainerCalls`,
  `TrainerLevelScaling`, `ShowdownTeamParser.countPokemon`, le canal de skins
  (`TrainerSkinNetworking`, `TrainerSkinCache`), l'équipe dessinable (`TrainerTeamPreview`,
  `TrainerTeamCodec`, `TrainerTeamMember`), la plateforme (`Platform`, `ClientPlatform`) et
  `TrainerBlocks.addToTab`. Changer l'une de ces signatures casse un autre dépôt : c'est la
  surface publique de fait, en attendant un paquet `api` qui la nomme.
- **Il passe par notre plateforme pour s'enregistrer.** Sous NeoForge, ses enregistrements sont
  mis en file pendant le `RegisterEvent` des blocs et donnés au registre par notre propre
  listener ; le commentaire de `NeoForgeTrainerPlatform.attach` dit pourquoi l'ordre tient.
- **Ses objets gardent nos ID** (`cobblemon-trainers:battle_phone*`), pour que les téléphones
  déjà dans les inventaires survivent à la séparation. Il livre donc des fichiers sous notre
  namespace - modèles, textures d'objet, recettes et leurs advancements. **Ne rien créer ici
  sous ces chemins**, et `verify-release.py` refuse tout `battle_phone` dans notre jar : un
  doublon enregistrerait les objets deux fois.
- **Ses clés de traduction ne sont plus ici.** Seules `requirement.line` et
  `category.uncategorized` restent lues par lui, via `CobblemonTrainers.lang`.

### Musique de combat

Le serveur ne fait que **nommer** la piste : rien ne passe par
`BuiltInRegistries.SOUND_EVENT`, donc un datapack peut nommer n'importe quelle piste sans que
le mod la connaisse. C'est le client qui résout le nom, et qui la joue, il faut donc un
**resource pack** pour une piste maison - le jar du mod en est un, ce qui fait marcher
`TrainerBattleMusic.DEFAULT_TRACK` sans rien configurer.

Rien n'est mémorisé côté serveur : `stop` dit au client de lâcher le thème qu'il tient.
Conséquence assumée : une piste modifiée par `/reload` en plein combat continue jusqu'à la fin
du combat.

Points à ne pas redécouvrir :

- **Le `ClientboundSoundPacket` a été abandonné, et pour deux raisons qui sont toutes deux des
  décisions du client.** Il ne sait pas boucler - `isLooping` appartient à l'instance que le
  client construit, et celle d'un paquet de son joue une fois - et il n'apprend rien au
  `MusicManager`, qui continue son compte à rebours vers la prochaine musique d'ambiance. Ce
  compteur n'était jamais repoussé par notre coupure de catégorie : `MusicManager.tick` ne fait
  que le rabaisser (`Math.min`), et la branche qui le remet à dix ou vingt minutes ne tourne que
  si une piste à lui jouait. Un combat qui démarrait quelques secondes avant l'échéance recevait
  donc la musique de surface par-dessus - le bug #33.
- **La boucle est gratuite et sans blanc.** `SoundEngine.play` passe `isLooping()` à
  `SoundBufferLibrary.getStream(path, looping)`, qui rend un `LoopingAudioStream` : le `.ogg`
  est rouvert à la fin du flux, dans le pipeline audio. Rien à ticker côté mod. Pour un son
  **non** streamé c'est `Channel.setLooping` qui s'en charge - les deux cas sont couverts, mais
  nos pistes sont toutes en `"stream": true`.
- **Le constructeur complet de `SimpleSoundInstance` est public**, et prend un
  `ResourceLocation` plutôt qu'un `SoundEvent` : c'est ce qui garde les pistes inconnues du
  registre jouables. C'est celui dont vanilla se sert dans `forMusic`, avec `relative` et
  `Attenuation.NONE` - l'instance est posée sur l'auditeur, donc la position du joueur ne compte
  plus (un `.ogg` mono n'est plus spatialisé).
- **Le silence du monde est tenu par `client.MusicManagerMixin`**, qui annule `tick` tant que
  `ClientBattleMusic` tient un thème. Annuler le tick **gèle** le compteur au lieu de le laisser
  s'écouler dans le vide : le monde reprend où il en était. C'est exactement ce que fait
  Cobblemon pour sa propre musique de combat, et les deux mixins cohabitent - il suffit que l'un
  des deux tienne le tick. Comme la piste boucle, le garde tient tout le combat.
- **Le garde répond sur la référence, pas sur le moteur audio.** `ClientBattleMusic.isPlaying`
  regarde si un thème est chargé, pas `SoundManager.isActive` : un son streamé n'atteint son
  canal qu'un instant après `play`, et la question posée est « un combat est-il en cours ».
- **Le nettoyage est fait côté client, dans l'ordre**, par `ClientBattleMusic.play` :
  `musicManager.stopPlaying()` d'abord - pour que le manager lâche aussi sa référence - puis
  `soundManager.stop(null, MUSIC)` pour le reste. Le faire depuis le serveur avec un
  `ClientboundStopSoundPacket` emporterait notre propre piste selon l'ordre d'arrivée.
- **`stopPlaying()` est rappelé à l'arrêt** pour son effet de bord : il ajoute 100 ticks au
  compte à rebours, de quoi ne pas voir le monde attaquer un morceau à la seconde où le combat
  finit.
- **Un client sans le mod n'entend rien** (`ServerPlayNetworking.canSend`), et c'est la réponse
  supportée : le mod est requis des deux côtés, comme pour les deux écrans.
- **Ne pas passer par le `BattleMusicPacket` de Cobblemon.** Il existe, avec tout ce qu'il faut
  autour - `BattleMusicController`, une instance qui boucle et se fond, la mise en pause des
  catégories *Ambient*, *Music* et *Records* - mais **Cobblemon ne l'envoie nulle part** : il
  n'est référencé que par sa propre table d'enregistrement réseau. Branché dessus, le mod n'a
  plus eu de musique du tout. Du code mort qui compile n'est pas du code qui marche.
- **`sounds.json` n'a pas de champ `category`.** La catégorie est choisie à la construction de
  l'instance, ici `SoundSource.MUSIC` (curseur *Musique* du joueur).
- **`VOLUME` est volontairement bien en dessous de 1.** Une piste de combat tourne plusieurs
  minutes par dessus tout le reste ; à 1.0 elle couvre le combat qu'elle accompagne. Le curseur
  *Musique* du joueur s'applique par dessus. `PITCH`, lui, reste à 1.0 : c'est la vitesse de
  lecture, borné à `[0.5, 2.0]` par `SoundEngine.calculatePitch`, et il transposerait la piste
  entière - il n'a rien à voir avec le niveau sonore. Les deux voyagent dans le paquet plutôt
  que d'être écrits côté client : le réglage reste à côté de la piste par défaut.
- **`"stream": true` est obligatoire** sur un morceau long, sinon Minecraft charge tout le
  fichier en mémoire - et une piste qui boucle le reste tout le combat.
- **Une piste déjà jouée n'est pas rejouée.** `ClientBattleMusic.play` rend la main quand
  `playing.location` est déjà la piste demandée. C'est ce qui permet à l'écran de versus de
  lancer le thème quelques secondes avant le combat sans que `BATTLE_STARTED_POST`, qui demande
  la même piste, le fasse repartir de ses premières mesures (voir « L'écran de versus »). Le
  serveur n'a donc rien à mémoriser : les deux chemins appellent `start` de la même façon.

### L'écran de versus

Un dresseur qui déclare `battle.intro` est annoncé avant son combat : les deux modèles entrent
chacun d'un côté, un VS tombe entre eux, et le thème de combat part là. C'est l'entrée d'un
champion de Noir et Blanc, et c'est **facultatif, dresseur par dresseur** - un écran devant
chaque dresseur de route serait un écran de trop.

**L'écran est écrit en datapack**, pas en Kotlin. Une intro est une **scène en calques**
(`intro.TrainerIntro` / `intro.IntroLayer`), chargée par `intro.TrainerIntros` depuis
`data/<ns>/cobblemontrainers/intro/`, et `bw` - celle du mod - est un de ces fichiers et rien
d'autre. Le partage habituel : `TrainerBattleIntro` tient le séquencement serveur,
`BattleIntroNetworking` les deux paquets, `client.gui.BattleIntroScreen` le dessin. Toute la
doc du format est dans `docs/INTROS.md`, jamais dans `docs/DATAPACK.md`, qui n'en garde qu'une
ligne de tableau et un renvoi.

Points à ne pas redécouvrir :

- **Les intros du mod sont écrites dans le format des packs, et c'est ce qui le tient honnête.**
  Ce que nos propres intros ne sauraient pas dire est un trou du format, et il se voit tout de
  suite. Ne pas les réécrire en Kotlin « pour les sécuriser » : ça ferait deux moteurs de rendu
  dont un seul serait testé.
- **Il y en a huit, et sept portent le nom d'un dresseur** (`rerebleue`, `kagumi`, `griff501`,
  `octavien29`, `theazertor`, `aeliothys`, plus `ultra_rerebleue` pour la boss), `bw` restant la
  neutre. `ultra_rerebleue`, la boss, est bâtie sur les Ultra-Chimères et non sur
  RereBleue : pas d'emblème mais une brèche, dont elle sort, et quatre éclats qui tombent des
  quatre côtés à quatre moments différents. C'est **la seule des huit qui rompt la symétrie**, et
  c'est ce qu'elle raconte - une version antérieure reprenait le blason de `rerebleue` en
  négatif, ce qui était plus sage et disait moins. **Aucune des huit ne pose de calque `pokemon`** : le mod ne montre
  jamais une équipe avant le combat, Battle Phone compris, et une intro livrée qui ferait
  l'inverse contredirait cette règle chez tout le monde. Le calque reste au catalogue pour les
  packs, qui décident pour eux-mêmes - et c'est aussi ce qui fait que `TrainerIntro.needsTeam`
  répond faux partout, donc qu'aucune équipe ne part sur le réseau au lever d'un écran. Chacune est
  l'écran **de ce personnage** : son emblème, ses couleurs, sa façon d'entrer - tirés de son
  équipe et de sa musique, pas de son biome. Une première version les avait construites sur le
  biome ; c'était plus facile à justifier et plus fade, et six dresseurs qui partagent une
  plaine se seraient partagé un écran.
- **Trois règles les tiennent ensemble.** **La bande de gauche est du même bleu partout** - la
  gauche, c'est le joueur, et une couleur qui change de camp d'un écran à l'autre est un écran
  qu'il faut relire. **La géométrie ne bouge pas** d'une intro à l'autre : seuls la couleur, la
  texture, le sens d'entrée et le temps varient. Et **les textures sont blanches**, teintées par
  le `color` du calque, donc une seule image habille six écrans de six couleurs - c'est aussi ce
  qui fait que `crest_*`, `rays`, `burst`, `slash` et `banner` sont utilisables tels quels par un
  pack. Ajouter une intro maison, c'est ajouter un fichier et une ligne au tableau de
  `docs/INTROS.md`.
- **Les textures d'intro sont dessinées, pas peintes** : le script qui les produit est jetable,
  ce sont les PNG qui comptent. Une texture étant blanche et ne prenant qu'une teinte, un décor
  qui en demande deux se fait en **deux calques posés au même endroit, à la même taille et aux
  mêmes temps** - `scene_manor` et `scene_manor_lights` chez RereBleue, la maison et ses
  fenêtres. C'est la seule façon d'avoir deux couleurs dans une même image, et ça vaut pour un
  pack comme pour nous. Elles vivent sous
  `assets/cobblemon-trainers/textures/gui/intro/`, donc dans le jar, donc lisibles par tous les
  clients sans qu'un pack ait à les livrer.
- **La scène voyage dans le paquet, en JSON.** Pas de registre synchronisé à la connexion, donc
  rien à invalider, et ce que le client dessine est ce que le serveur vient de lire - un
  `/reload` s'applique au combat suivant. Le JSON plutôt qu'un codec explicite parce qu'un
  calque a une vingtaine de champs facultatifs : la data class est alors le codec entier, et
  aucun champ ne peut se désynchroniser entre l'écriture et la lecture.
- **Le serveur envoie aussi ce que les calques peuvent nommer** - nom, catégorie, niveau,
  taille d'équipe, id de l'entité - et **l'équipe seulement si un calque `pokemon` existe**
  (`TrainerIntro.needsTeam`). Une intro qui ne montre pas l'équipe ne l'envoie pas : c'est la
  même règle que le Battle Phone, qui ne la sert qu'après la victoire.
- **Une figure est un vrai modèle, posé puis remis en place.** `renderEntityInInventory` dessine
  la rotation que porte l'entité, donc le `yaw` d'un calque lui est écrit dessus le temps d'un
  appel. Le repli est le skin à plat que le serveur a poussé, puis une silhouette - et il est
  logué une fois, sans quoi les deux dessins se ressemblent trop pour qu'on sache lequel a
  tourné.
- **Le nom flottant du dresseur est coupé par `NPCEntity.hideNameTag`, pas par
  `isCustomNameVisible`.** `NPCRenderer.shouldShowName` ne regarde ce drapeau qu'en premier ;
  ensuite il retombe sur `LivingEntityRenderer`, qui affiche l'étiquette d'une entité **visée**
  quoi qu'en dise `customNameVisible` - et un joueur qui vient d'accepter un combat vise
  forcément le dresseur. D'où le gros nom qui atterrissait sur la figure, sans équivalent côté
  joueur. Le drapeau est tenu pour toute la vie de l'écran et rendu dans `removed()`, ce qui
  emporte au passage l'étiquette du dresseur qu'on voit à travers le fond. Nommer quelqu'un est
  le travail d'un calque `text`, des deux côtés.
- **Le combat est retenu, pas décalé.** `TrainerBattleInteraction.startBattle` s'arrête à
  l'intro, et c'est le tick de `TrainerBattleIntro` qui appelle `openBattle` quelques secondes
  plus tard - d'où la découpe en deux fonctions. Rien n'est redemandé de l'autre côté de
  l'attente : le joueur la passe dans un écran, donc rien de son équipe ne peut changer, et ce
  qui peut - le dresseur qui meurt, le joueur qui part - est justement ce que le tick surveille.
- **La musique part avec l'écran**, et c'est tout l'intérêt : `BATTLE_STARTED_POST` redemande la
  même piste ensuite, et le client laisse tourner celle qu'il tient déjà (voir « Musique de
  combat »). Rien n'est mémorisé côté serveur pour ça. Une intro annulée, elle, reprend sa
  musique en partant.
- **La durée appartient à l'intro, pas au dresseur.** Un `battle.introDuration` a existé une
  journée puis a été retiré : deux endroits qui décident de la même durée finissent par se
  contredire, et c'est la scène qui sait de combien de temps ses calques ont besoin.
- **Une intro s'écrit sur un écran de 640×360.** Tailles et décalages passent par `uiScale`,
  les ancres non - elles tombent sur les vrais bords, donc un coin reste un coin. Sans ça, une
  intro écrite sur une grande fenêtre serait deux fois trop petite sur une petite.
- **Un client sans le mod n'a pas d'écran, donc pas d'attente.** `begin` rend faux sur
  `canSend` et le combat s'ouvre comme avant - laisser l'attente sans l'écran ferait cinq
  secondes de monde immobile.
- **Passer l'écran ne fait qu'avancer l'échéance.** `skip` pose `ticksLeft` à 1 : la décision
  repasse par les mêmes gardes, donc un client ne peut pas ouvrir un combat qu'ils auraient
  refusé, ni en ouvrir un dont il n'est pas l'objet - le paquet ne porte rien, l'attente étant
  retrouvée par joueur. Et on ne peut passer qu'une fois la dernière entrée finie
  (`TrainerIntro.entranceEnd`) : une touche maintenue se répète, donc un joueur qui aborde un
  dresseur le doigt sur sa touche d'avance passerait l'écran à la frame où il s'ouvre.
- **Le skin du dresseur est poussé, jamais demandé.** `TrainerSkinCache.peek` existe pour ça :
  la demande normale du Battle Phone est refusée pour un dresseur `listed: false`, et sa réponse
  vide arriverait *après* la bonne et l'écraserait.
- **Un calque qu'on ne sait pas lire est retiré au chargement**, côté serveur, où l'auteur du
  pack lit son log - jamais en plein combat. Le client ne reçoit donc que des calques qui se
  dessinent. La même logique vaut pour le dresseur : `battle.intro` qui ne désigne rien est
  signalé au chargement, et le combat s'ouvre sans écran.
- **`isPauseScreen` doit rester à faux.** Un écran de pause arrête le serveur intégré, c'est-à-
  dire précisément ce qui compte les ticks jusqu'au combat : en solo, l'écran attendrait un tick
  qui ne vient pas.
- **Le son d'un calque est un son d'interface** (`SoundSource.MASTER`), pas de la musique : le
  thème de combat occupe déjà cette catégorie, et un impact qui baisserait avec elle
  disparaîtrait pour qui joue musique au minimum. Il part une fois, au tick `at`, d'où le
  tableau de drapeaux plutôt qu'un test sur le temps.
- **La couleur passe par `GuiGraphics.setColor`** (`tinted`), pas par `RenderSystem` : il règle
  le lot en cours avant de changer la couleur du shader, donc la teinte tombe sur le calque seul
  et pas sur ce qui partageait son batch.
- **Le fondu d'entrée et de sortie est posé sur la scène entière, une fois** (`sceneOpacity`) :
  la scène est dessinée à pleine force, puis remélangée au fond capturé avant elle. C'est ce qui
  fait tomber tous les calques sur la même courbe - le bug #47, où quatre calques sur sept
  manquaient la sortie et restaient à pleine force -, et ce qui empêche deux calques qui se
  chevauchent de se voir l'un à travers l'autre pendant qu'ils s'en vont. `preview.js` fait la
  même chose avec un tampon.
- **Une image ne prend l'`alpha` de son calque que si le blending est rallumé autour de son
  blit.** `GuiGraphics.blit` laisse cet état à son appelant, et le `flush` que `setColor` vient
  de faire l'a éteint : une image à `0.22` s'affichait opaque. Un objet ne prend l'alpha qu'à
  travers la couleur du shader, `renderItem` n'ayant pas de teinte à lui.
- **Un modèle posé ne lit pas l'alpha du shader, d'où `IntroModelOpacity`.** Cobblemon dessine
  ses `PosableModel` sur `RenderType.entityCutout`, sans blending, et le `discard` du fragment
  porte sur l'alpha de la texture. `IntroModelOpacity` capture donc le fond, laisse le modèle se
  dessiner normalement, puis remélange le fond par-dessus avec un alpha **constant** - celui du
  framebuffer, les matériaux d'entité peuvent l'écraser. C'est le même outil qui fond la scène
  entière, et chaque `figure` et chaque `pokemon` en a un à elle (`modelOpacity`) pour l'`alpha`
  de son calque et son entrée.

### Revanches et récompenses

`progress.rematch` et le `firstWinOnly` des récompenses ont besoin de savoir qui a déjà battu
quoi - un état
de monde, pas de datapack. Il vit donc dans un `SavedData` (`TrainerProgress`, fichier
`cobblemon_trainers_progress.dat` de l'overworld) et non dans `TrainerRegistry`, que `/reload`
vide entièrement.

Points à ne pas redécouvrir :

- **La clé est l'ID du dresseur, pas l'UUID de l'entité.** Battre un exemplaire de
  `mon_pack:champion` les bat tous, et tuer le PNJ ne remet rien à zéro. D'où
  `TrainerRegistry.idFromAspects`, qui rend l'ID sans exiger qu'une définition le porte
  encore : un dresseur retiré des datapacks garde son identité, et son entrée survit à un
  pack désactivé le temps d'une session.
- **Rien n'est oublié quand une entité disparaît**, contrairement à l'arrêt des combats. La
  taille est bornée par le nombre de dresseurs × joueurs.
- **La fréquence d'une récompense est portée par la récompense, pas par le dresseur.**
  `TrainerReward.firstWinOnly` a remplacé un `progress.rewards` qui valait pour toute la liste
  d'un coup et ne savait donc pas dire « un trophée une fois, du consommable à chaque fois ».
  Ce champ a été retiré sans transition, le mod étant encore en bêta ; un pack qui l'écrirait
  encore le verrait ignoré en silence, comme n'importe quelle clé inconnue de Gson. Ne pas le
  rebrancher : un régime décidé à deux endroits finirait par se contredire.
- **`TrainerRewards.isDue` est la règle partagée** par `grant` et `preview`. C'est ce qui fait
  qu'une fiche ne promet pas indéfiniment un trophée déjà réclamé - d'où le `firstWin` que le
  listing calcule depuis `TrainerProgress`.
- **Une récompense réclamée est marquée, pas retirée.** `preview` la renvoie avec `due` à faux
  plutôt que de la laisser tomber : la retirer était honnête sur ce que paie le prochain combat
  et ne disait rien au joueur, la ligne disparaissant de la fiche à l'instant où elle était
  gagnée. Le `once` qui l'accompagne vient du pack et ne bouge jamais - c'est ce qu'un joueur
  veut savoir *avant* le combat, et les deux répondent donc à deux questions différentes.
- **`progress.listed` masque, il n'empêche pas d'enregistrer.** Un dresseur masqué garde son
  entrée, sans quoi `rematch` et `rewards` cesseraient de marcher pour lui. Tout ce qui
  présente la progression à un joueur passe par `TrainerRegistry.listed()` plutôt que `allIds()`.
  Cette liste est aussi triée dans l'ordre d'affichage - pack, ordre de catégorie, ID - et
  mise en cache au reload : le Battle Phone la parcourt pour chaque ligne envoyée, et une
  condition `victories` la reparcourt pour chaque dresseur évalué.
- **`SavedData.Factory` n'accepte pas un `DataFixTypes` nul** : `DimensionDataStorage`
  le déréférence dès que le fichier existe. `DataFixTypes.LEVEL` fait l'affaire - le
  DataFixerUpper rend l'entrée telle quelle quand la version lue vaut la version courante,
  donc c'est un passe-plat.
- **Le refus de revanche est dans `TrainerBattleInteraction.refusal`, avant `BattleBuilder`**,
  pour que rien ne démarre : ni équipe soignée, ni musique. Le refus pour condition non remplie
  est au même endroit et pour la même raison, et la boîte de dialogue le montre à la place du
  `greeting` - voir « Les dialogues ».
- **Les vainqueurs viennent de l'événement, pas de `battle.players`** : dans un combat à
  plusieurs joueurs, seul le camp gagnant est récompensé. `PlayerBattleActor.entity` est nul
  pour un joueur déconnecté ; on ne lui donne rien et on n'enregistre rien, donc le dresseur
  l'attend toujours.
- **Une récompense peut être une `command` plutôt qu'un `item`**, jamais les deux (ligne
  refusée). Elle est lancée depuis la source du vainqueur (`@s`, `~`) élevée au
  `functionCompilationLevel` du serveur : un pack n'y gagne rien qu'une fonction ne lui donnait
  déjà. La sortie est supprimée pour ne pas montrer « Gave 1 … » au joueur, donc l'analyse est
  faite à part (`Commands.getParseException`) et l'échec passe par un `CommandResultCallback` -
  sans ces deux-là, une commande cassée ne laisserait aucune trace. `preview` l'écarte comme une
  `hidden` : rien à dessiner. Les ligues en profitent sans code, elles passent par `grant`.
- **`loseRewards` passe par le même `grant`, avec `firstWin` à vrai.** Aucune défaite n'est
  enregistrée - `TrainerProgress` ne connaît que les victoires -, donc chaque défaite paie et
  `firstWinOnly` y est signalé au chargement plutôt qu'honoré. Seul `BATTLE_VICTORY` les
  déclenche : une fuite ou un `/stopbattle` ne sont pas une défaite.
- **`Inventory.placeItemBackInInventory` fait tout le travail** de remise : il découpe en
  piles et jette au sol ce qui ne rentre pas. Mais il **vide l'`ItemStack` qu'on lui passe**,
  en le découpant jusqu'à zéro : lire son nom ou sa quantité après coup donne « Air » et 0.
  Le message de récompense est donc construit avant l'appel.

### Textes et traductions

Un seul logger, `CobblemonTrainers.LOGGER` (nommé d'après le mod id, donc les lignes
sortent en `(cobblemon-trainers)` dans le log Minecraft), avec des messages en anglais et
des paramètres SLF4J `{}` plutôt que de l'interpolation.

Côté joueur, `CobblemonTrainers.lang(key, vararg args)` construit un `Component.translatable`
préfixé par le mod id. Les clés vivent dans `assets/cobblemon-trainers/lang/en_us.json`
(référence) et `fr_fr.json`.

Le `name` d'un dresseur et ses quatre `messages` sont eux aussi passés à
`Component.translatable`. C'est volontaire et sans risque : Minecraft affiche la clé telle
quelle quand aucune traduction n'existe, donc du texte brut dans le JSON continue de
s'afficher normalement, tandis qu'un pack peut fournir une vraie clé. `rerebleue.json` est
l'exemple traduit, les `example_*.json` restent en texte brut.

**Une seule voie de traduction, côté client.** Un datapack qui veut traduire ses dresseurs
livre un resource pack à côté (`assets/<namespace>/lang/<code>.json`). Une résolution côté
serveur, lisant les lang depuis le datapack, a existé puis été retirée volontairement : elle
faisait deux chemins concurrents pour le même résultat, et ne savait de toute façon pas
traduire le nom flottant par joueur.

### Contraintes de l'API NPC de Cobblemon

Ces points ne se devinent pas depuis notre code seul et ont chacun causé un bug :

- **`NPCClass` est un singleton partagé.** `NPCClasses` est un `JsonDataRegistry` :
  `getByIdentifier` renvoie l'instance enregistrée. Écrire `npc.npc.party = …` remplace
  l'équipe pour **tous** les NPC de cette classe. L'équipe doit être posée sur
  `npc.party` (le `NPCPartyStore` de l'entité), et **après** `initialize()`, qui
  réassigne `party` depuis la classe.
- **`NPCBattleActor` n'hérite pas de `TrainerBattleActor`** - les deux dérivent
  séparément de `AIBattleActor`. Filtrer sur `TrainerBattleActor` ne matche jamais un
  NPC. `NPCBattleActor` expose directement `.npc`.
- **`canChallenge` et `healAfterwards` ne sont plus lus.** `healAfterwards` est
  `@Deprecated` ; `canChallenge` n'apparaît que dans du code commenté. Le combat est
  déclenché par l'`interaction` du NPC, et le soin par `autoHealParty` sur la classe.
  `NPCEntity.interaction` est surchargeable par entité, pas `autoHealParty`.
- **`adjustLevel` doit être accompagné de `cloneParties`.** `BattleBuilder.pvp1v1` et `pvp2v2`
  forcent le clonage dès que le format ajuste les niveaux ; `pvn`, le nôtre, transmet
  `cloneParties` tel quel. Sans clonage, le niveau 50 et le soin sont appliqués aux vrais
  Pokémon du joueur, puis `PokemonStore.set` réattache leurs `storeCoordinates` à un
  `PlayerPartyStore` jetable que Cobblemon abandonne aussitôt - l'équipe continue de les
  lister, eux se croient ailleurs, et le premier dépôt au PC en fait deux. C'est le bug de
  duplication de l'issue #22. `TrainerBattleInteraction` pose donc `cloneParties` lui-même.
  L'expérience et les EV ne changent pas : Cobblemon les attribue sur
  `BattlePokemon.originalPokemon`, qui reste le vrai Pokémon.
- **`pvn` compte désormais les Pokémon debout, des deux côtés.** En 1.7.3 il ne filtrait sur les
  PV que du côté du dresseur ; côté joueur il ne comptait que la taille de l'équipe, donc un
  joueur K.O. entrait en combat avec une équipe où personne ne peut être envoyé (issue #25).
  Cobblemon 1.8 a fermé ça : chaque camp est refusé par un `insufficientPokemon` dès que ses
  Pokémon valides sont moins nombreux que les places du format, et le compte est pris **après**
  le soin d'un format qui ajuste les niveaux. `TrainerBattleInteraction.partyRefusal` reste
  quand même, et reste **avant** `pvn`, pour deux raisons : un refus posé là ne coûte rien - ni
  équipe soignée, ni musique, ni combat à refermer - et la boîte de dialogue le montre à la
  place du `greeting` au lieu de lâcher une erreur en chat à un joueur qui vient de dire oui.
  Une seule divergence est voulue, l'équipe entièrement K.O. refusée **sans exception** - un
  format qui ajuste les niveaux soigne pourtant ses copies, mais laisser passer là revenait à
  offrir une équipe pleine à qui n'en a plus. L'exemption a été écrite puis retirée, ne pas la
  remettre. L'équipe vide, et toute équipe plus courte que les places à remplir, sont laissées à
  Cobblemon, qui les refuse aussi et dont l'erreur nomme le compte.
- **Un nom Cobblemon ne garde que `[a-z0-9]`.** Espèces, capacités, talents et natures sont
  nommés d'après leur nom affiché débarrassé de tout le reste, accents compris : `uturn`,
  `willowisp`, `kingsshield`, `hooh`, `porygonz`, `mrmime`, `farfetchd`, `flabebe`. D'où
  `normalizeName`, qui décompose en NFD, retire les marques et supprime tout ce qui n'est ni
  lettre ni chiffre. Retirer les seuls espaces laissait `u-turn`, que rien ne résout et que
  Cobblemon écarte sans un mot - le parseur vérifie donc aussi chaque capacité avec
  `Moves.getByName`. Les aspects sont l'exception (`normalizeAspect`, qui se contente de
  passer en minuscules) : ce sont déjà des identifiants, et `appliance=wash` perdrait sa
  paire.
- **Clés de stats.** `PokemonProperties` dérive ses clés des constantes de l'enum
  `Stats` : `hp`, `attack`, `defence`, `special_attack`, `special_defence`, `speed`,
  suffixées `_ev` / `_iv`. Les abréviations Showdown (`atk`, `spa`, …) ne veulent rien dire
  pour Cobblemon et seraient ignorées silencieusement, d'où la table `STAT_NAMES` de
  `ShowdownTeamParser` qui les traduit avant de construire la chaîne de propriétés.
- **`held_item` passe par le `ItemParser` vanilla**, qui préfixe `minecraft:` par défaut.
  Un objet Cobblemon sans namespace lève une `CommandSyntaxException` pendant la
  construction de l'équipe. Un nom d'objet Showdown est écrit pour un humain
  (`Heavy-Duty Boots`, `King's Rock`, `Exp. Share`, `Poké Ball`) là où un ID Cobblemon ne
  contient que `[a-z0-9_]` : `normalizeItem` ne se contente donc pas de traduire les
  espaces, il retire les accents, élide `'` et `.`, et rend tout le reste en `_`. La même
  `CommandSyntaxException` remontait jusqu'au tick qui demandait l'apparition, d'où deux
  filets : le parseur vérifie l'ID dans `BuiltInRegistries.ITEM` et retire l'objet inconnu
  en le loguant, et `TrainerSpawner.applyTeam` entoure `create()` - un Pokémon fautif coûte
  sa place dans l'équipe, pas le dresseur.
- **Le parseur de propriétés découpe sur les espaces.** Les valeurs qui peuvent en
  contenir (surnom, objet tenu) sont assignées directement sur l'objet `PokemonProperties`
  après `parse`, jamais via la chaîne.
- **`PokemonProperties.copy()` perd le surnom**, donc `SimplePartyProvider` aussi. `copy()`
  est un aller-retour `saveToJSON` → `loadFromJSON`, et ce couple ne connaît pas `nickname`
  (contrairement à `saveToNBT`/`loadFromNBT` et à `asString`) : le champ repart nul, sans un
  mot. `provide()` commence par ce `copy()`, d'où un surnom Showdown correctement parsé mais
  jamais visible en combat. `TrainerSpawner.applyTeam` remplit donc lui-même le
  `NPCPartyStore` - le reste de `provide()` n'est que le niveau par défaut et la création du
  store.
- **Il n'existe pas de classe `cobblemon:humanoid`.** Cobblemon ne livre toujours que
  `ai_test`, `kitchen_sink`, `sacchi` et `standard`.
- **`resourceIdentifier` pilote le rendu.** Laissé vide, `NPCClasses.reload` le remplace
  par l'ID de la classe - donc `cobblemon-trainers:trainer`, pour lequel aucun asset
  n'existe, et le skin de joueur n'apparaît jamais. Les variations qui associent
  `model-default` / `model-slim` aux modèles Steve/Alex avec `"texture": "variable"` sont
  déclarées sous le nom `cobblemon:standard`
  (`assets/cobblemon/bedrock/npcs/variations/standard/50_standard_player.json`) : notre
  classe doit donc pointer explicitement `"resourceIdentifier": "cobblemon:standard"`.

### Les NPCClass du mod

`data/cobblemon-trainers/npcs/` contient les classes NPC du mod, un détail
d'implémentation : les datapacks n'en déclarent jamais et `TrainerDefinition` n'a plus de
champ `npcClass`. Ces fichiers restent hors de `cobblemontrainers/` contrairement aux dresseurs
et aux intros : le dossier est imposé par le `resourcePath` de `NPCClasses`, le registre de
Cobblemon. Leur interaction est `cobblemon-trainers:battle`, implémentée par
`TrainerBattleInteraction` : un clic droit ouvre la boîte de dialogue du dresseur (voir « Les
dialogues »), et le combat qui s'ensuit renvoie au joueur les erreurs de `BattleBuilder`. Le
MoLang `q.npc.start_battle` faisait la même chose mais avalait les erreurs, d'où un clic droit
totalement muet quand le joueur n'avait pas de Pokémon.

Une seule instance d'interaction est partagée par tous les dresseurs, donc le format de
combat n'y est pas figé : `interact()` retrouve la définition via
`TrainerRegistry.findByAspects(npc.aspects)` et lit son `battle.format`. Le `skill` est lui
posé par entité (`NPCEntity.skill`, qui prime sur celui de la classe).

`autoHealParty` est le seul réglage qui ne peut pas être posé par entité : Cobblemon le lit
sur la classe, à deux endroits (`NPCBattleActor` avant le combat, `PokemonBattle` après).
Le mod livre donc **deux classes**, `trainer.json` et `trainer_no_heal.json`, identiques à ce
booléen près, et `TrainerSpawner` choisit selon le `battle.healParty` du dresseur. Si tu
modifies l'une, modifie l'autre.

Reste propre à ces JSON : `resourceIdentifier`.

### Liaison NPC → dresseur

L'ID du dresseur est stocké dans les **aspects** du NPC sous la forme
`trainer_id:<namespace>:<nom>` (`TrainerAspects.TRAINER`). Les aspects
appliqués sont sérialisés en NBT, donc le lien survit à un redémarrage.

Un dresseur posé par un bloc en porte un second, `trainer_spawner:<BlockPos.asLong()>`
(`TrainerAspects.SPAWNER`), pour la même raison : c'est ce qui permet à un bloc de reconnaître
ses propres restes. `TrainerSpawner.spawn` prend un `extraAspects` pour ça.

**Tous les aspects du mod sont déclarés dans `trainers.TrainerAspects`**, un `TrainerAspect` par
préfixe, qui sait l'écrire (`of`), le reconnaître (`matches`, `isIn`), le relire (`read`,
`parse`) et le remplacer (`set`). Ne plus écrire de `startsWith(préfixe)` à la main : c'est ce
qui garantit que l'endroit qui pose un aspect et celui qui le relit parlent du même format.
`CobblemonTrainers.TRAINER_ASPECT_PREFIX` ne reste qu'en alias déprécié, parce que le Battle
Phone le lit encore.

### Le bloc de dresseur

`cobblemon-trainers:trainer_spawner` retient un ID de dresseur et remet ce dresseur en place
chaque fois qu'il manque à l'appel. C'est la seule partie du mod qui a du code client.

**La visibilité façon barrière n'est pas du rendu.** Aucune classe client de vanilla ne
mentionne `BarrierBlock` : `getRenderShape()` renvoie `INVISIBLE` et le modèle de bloc n'a
qu'une texture `particle`. Ce qu'on voit est une **particule** `BLOCK_MARKER`, semée par
`ClientLevel.doAnimateTick` sur les positions au hasard dont le bloc est celui que renvoie
`ClientLevel.getMarkerParticleTarget()` - laquelle lit `MARKER_PARTICLE_ITEMS`, un
`Set.of(Items.BARRIER, Items.LIGHT)` privé et immuable. La seule entrée est donc cette
méthode, d'où `client.ClientLevelMixin` : un `@Inject(HEAD, cancellable)` qui répond notre
bloc quand la main principale tient son item, et laisse la réponse de vanilla intacte sinon.
Le modèle du bloc doit exister et ne déclarer qu'une `particle`, sinon la particule dessine la
texture manquante.

Points à ne pas redécouvrir :

- **Le bloc étend `Block` + `EntityBlock`, pas `BaseEntityBlock`.** `BaseEntityBlock` donnerait
  `INVISIBLE` gratuitement, mais il ré-abstrait `codec()`, dont les fabriques
  (`simpleCodec`, `propertiesCodec`) sont `protected static` sur `BlockBehaviour` et donc hors
  de portée d'une sous-classe Kotlin. `Block.codec()` est concret : le problème disparaît.
- **Pas de collision, contrairement à la barrière.** Le dresseur apparaît *dans* le bloc ; un
  bloc solide le repousserait. Le reste des propriétés copie la barrière : incassable hors
  créatif, `noLootTable`, immunisé aux pistons.
- **Une seule ligne du build fait du bruit** : `BlockEntityType.Builder.build(null)` avertit en
  Kotlin, le paramètre Java n'étant pas annoté. `FabricBlockEntityTypeBuilder`, qui évitait ça,
  est déprécié en faveur de ce même builder. L'avertissement est le moindre mal.
- **L'écran n'est pas un `MenuType`** : il n'y a pas d'inventaire. Deux `CustomPacketPayload`
  suffisent, l'un qui porte les réglages du bloc et la liste des dresseurs chargés, l'autre qui
  ramène ce que le joueur a tapé. Rien n'est mémorisé entre les deux : le bloc est retrouvé
  depuis la position du paquet de retour, et tout est revalidé là - permission, distance, ID.
  Un client peut renvoyer autre chose que ce qu'on lui a proposé.
- **La liste des dresseurs vient du serveur.** Les dresseurs sont des données de datapack : le
  client n'a pas de `TrainerRegistry` peuplé, même en solo il ne faut pas s'y fier.
- **Le retour se fait par téléport, la réapparition par spawn.** Un dresseur vivant qui s'est
  éloigné est ramené (il garde son identité et son UUID) ; un dresseur mort ou disparu est
  recréé après le délai. Un dresseur en plein combat (`battleIds` non vide) est laissé
  tranquille.
- **Le retour rend la vie de l'entité, pas celle de l'équipe.** `npc.health = npc.maxHealth`,
  parce qu'un dresseur recréé serait arrivé intact. L'équipe, elle, n'est pas touchée : le
  report des dégâts d'un combat au suivant est ce que règle `battle.healParty`, et un
  `PartyStore.heal()` ici l'écraserait en douce. Ça a été écrit puis retiré, ne pas le
  remettre.
- **`respawnAt` ne vide pas `spawnedTrainer`.** Un chunk qui vient de se charger peut ne pas
  encore avoir ses entités : le tick suivant retrouve le dresseur par UUID et annule la
  réapparition programmée. Vider l'UUID tout de suite ferait un doublon à chaque rechargement.
  `respawnAt` n'est pas sauvegardé - c'est un temps de jeu absolu, sans valeur dans un autre
  monde - et le transitoire `seenAlive` distingue le dresseur qu'on a vu mourir (délai complet)
  de celui qui n'est pas encore là (`RELOAD_GRACE_TICKS`).
- **Une structure emporte la configuration toute seule.** `StructureTemplate.fillFromWorld`
  appelle `saveWithId` et `placeInWorld` rappelle `loadWithComponents` : le NBT du block entity
  fait le voyage sans qu'on ait rien à écrire. Le piège est l'inverse - l'état d'exécution part
  avec, et une copie hérite de l'UUID du dresseur de l'original. D'où la règle : `spawnedTrainer`
  n'est cru que si l'entité porte le `spawnerAspect()` de *cette* position, sinon la copie
  adopterait le dresseur du bloc source et le téléporterait chez elle.
- **L'orientation est une propriété de blockstate, pas un champ du block entity.** C'est la
  seule raison d'être de `FACING` : `StructureTemplate` fait passer les états par `rotate` et
  `mirror` du bloc, alors qu'un float rangé dans le NBT du block entity serait recopié tel
  quel - une structure posée d'un quart de tour aurait ses dresseurs regardant de travers.
  Le prix est de descendre d'un angle libre à quatre directions, ce qui ne se voit pas.
  Le block entity lit `blockState.getValue(FACING).toYRot()` : `LevelChunk.setBlockState`
  appelle `blockEntity.setBlockState` quand seul l'état change, donc la valeur suit.
- **Le balayage par aspect est le filet de sécurité** : avant chaque spawn et à la casse du
  bloc, tout NPC portant `trainer_spawner:<pos>` dans la zone est supprimé. Il attrape le
  dresseur parti dans un chunk déchargé pendant que le bloc, lui, continuait de tourner.
- **Un dresseur fantôme est retiré par le client qui le voit, sur réponse du serveur.** Quitter un
  monde en plein combat contre le dresseur d'un bloc a laissé, à la réouverture, des dresseurs que
  seul le client dessinait : ni dialogue, ni combat, ni `/kill`, chaque interaction nommant un id
  que le serveur ne connaît pas. La cause n'est pas identifiée ; le filet, si. Toutes les cinq
  secondes `ClientTrainerSightings` liste les dresseurs qu'il dessine, et le serveur répond par le
  `ClientboundRemoveEntitiesPacket` de vanilla pour chaque id absent du niveau du joueur. Un id
  d'entité n'est jamais réutilisé dans une session, donc l'absence suffit à juger. Tout est relisté
  à chaque fois : un fantôme a d'abord été un vrai dresseur, vu et jugé sain. L'`OrphanSweeper` ne
  peut pas s'en charger, il ne voit que les entités du serveur.
- **Rien du bloc n'existe pour un non-opérateur**, et ça passe par quatre verrous distincts,
  tous accrochés à `Player.canUseGameMasterBlocks()` (créatif *et* niveau 2) : le bloc
  implémente `GameMasterBlock`, ce qui fait refuser la casse par `ServerPlayerGameMode`
  ; l'item est un `GameMasterBlockItem`, dont `getPlacementState` renvoie null ; `getShape`
  renvoie une forme vide quand le `EntityCollisionContext` porte un joueur sans droits, donc le
  rayon du curseur traverse le bloc au lieu d'afficher une boîte de sélection dans le vide ; et
  le mixin des particules refuse de répondre. L'écran, lui, revalide côté serveur.
  Ne pas retirer l'un en croyant les autres redondants : ils couvrent chacun un chemin
  différent (casser, poser, viser, voir).
- **L'onglet créatif du mod, lui, n'est pas verrouillé, et c'est délibéré.** On peut faire
  disparaître un onglet en ne remplissant son `displayItems` que si
  `parameters.hasPermissions()` : un `CATEGORY` vide n'est pas affiché
  (`CreativeModeTab.shouldDisplay()`). Ça a été essayé et retiré. Ce drapeau est le seul signal
  de permission qu'un onglet reçoit, et l'écran créatif le calcule comme
  `canUseGameMasterBlocks() && option operatorItemsTab` - or cette option vaut **false** par
  défaut, donc l'onglet restait invisible pour l'opérateur à qui il est destiné. Ne pas le
  remettre sans avoir résolu ça.

### Appeler un dresseur

Un joueur fait venir un dresseur depuis sa fiche du Battle Phone. Le mod ne fait **jamais**
apparaître un dresseur de lui-même : il y a le bloc, la commande, et cet appel.

Points à ne pas redécouvrir :

- **C'est le lieu nommé qui est l'interrupteur, pas la présence du bloc.** Il n'existe pas de
  champ `callable` à côté : nommer un lieu, c'est déclarer qu'on vient quand on est appelé, et
  deux réglages disant la même chose finiraient par se contredire. `TrainerLocation.isEmpty` est
  ce qui tranche, et il ne regarde que les conditions.
- **Un `label` seul est valide, et affiché.** Dire où l'on est et venir quand on appelle sont
  deux choses différentes : un champion pointe son arène sans s'en éloigner. D'où l'ordre dans
  `TrainerPlace.describe`, qui lit le `label` **avant** de tester `isEmpty` - inverser les deux
  ferait disparaître le lieu de tous les dresseurs non appelables. `arrival` et `busy`, eux, ne
  servent qu'à un appel : les écrire sans nommer de lieu est signalé au chargement.
- **Une condition et son libellé sont déclarés ensemble**, dans le `Check` de
  `TrainerPlace.checks`. C'est la seule garantie que le Battle Phone n'annonce pas un lieu autre
  que celui qui est testé. Ne pas séparer la description de l'évaluation.
- **Le client ne grise jamais sur le lieu.** Il sait comment une condition se lit, pas où le
  joueur se trouve par rapport à elle : le bouton reste actif et c'est le serveur qui refuse, en
  listant ce qui manque. Le grisé est réservé à ce que le client sait vraiment - un dresseur
  battu qui refuse la revanche.
- **La position est cherchée autour du Y du joueur, pas à la surface.** Un `getHeightmapPos`
  poserait le dresseur sur le toit d'un joueur en grotte, à trente blocs et un mur de là.
  Chercher dans la colonne autour de l'appelant répond à la grotte et à la plaine avec une seule
  règle. Et aucun chunk n'est chargé pour répondre à un clic de bouton - d'où `hasChunk`, en
  coordonnées de chunk, les deux `hasChunkAt` étant dépréciés en 1.21.1.
- **L'ordre des passes de `findSpot` est un ordre de préférence**, pas une optimisation :
  l'anneau voulu, puis **plus près**, puis plus loin. Rapprocher avant d'éloigner est ce qui
  répond à une clairière cernée d'eau ; `CLOSEST_DISTANCE` est ce qui empêche le dresseur
  d'arriver dans le joueur.
- **Trois tests de fluide, pas deux.** Les pieds et la tête sont les évidents ; le troisième est
  le bloc sur lequel on se tient. Une dalle immergée, une marche sous la surface et un bloc de
  glace dans un lac passent tous `isFaceSturdy` et mettraient le dresseur dans l'eau.
- **Rien n'est sauvegardé, et c'est l'aspect qui rattrape.** Un appel vit en mémoire, l'entité
  vit sur disque : un redémarrage les met en désaccord. L'aspect `trainer_call:<uuid>`
  (`TrainerAspects.CALL`) est ce qui permet à l'`OrphanSweeper` de reconnaître un dresseur appelé
  dont plus aucun appel ne se souvient.
- **L'orphelin est jugé un tick après son chargement, pas dans l'événement.** `ENTITY_LOAD` part
  depuis `addFreshEntity`, donc pendant `TrainerSummons.spawnFor`, avant que l'appel soit
  enregistré : jugé sur place, le dresseur qu'on est en train de poser serait supprimé.
- **Appel et ligue partagent `TrainerSummons`** - le sol où se tenir, l'orientation, l'apparition
  marquée pour un joueur - et un `OrphanSweeper` chacun, paramétré par son aspect. Chacun garde
  sa façon de chercher : l'appel vise un anneau loin du joueur, la ligue tout près et à l'opposé
  de l'hôte, sur le même étage (`maxRise`). Une règle de sol se change donc à un seul endroit.
- **`isRemoved` couvre le déchargement de chunk autant que le retrait.** Le tick lâche
  l'enregistrement dans les deux cas ; ce qui reste dans le chunk est ramassé par
  l'`OrphanSweeper` au rechargement. C'est voulu : le joueur était loin de toute façon.
- **Un dresseur en combat n'est jamais retiré**, quoi que fasse l'appelant. Retirer un acteur en
  plein combat est exactement ce que `TrainerBattleEventHandler` doit rattraper ensuite, et il
  n'y a aucune raison de le provoquer.
- **Le doublon ne regarde que les entités chargées**, volontairement. La règle porte sur deux
  exemplaires de la même personne visibles à la fois, pas sur un décompte mondial - qu'un
  exemplaire dorme dans un chunk déchargé à mille blocs ne regarde personne.
- **Le nom du dresseur ne voyage pas dans `arrival`.** Le message est enveloppé par
  `chat.trainer_message`, qui le nomme déjà, donc un pack écrit du dialogue pur et reçoit
  exactement trois arguments : `x`, `y`, `z`. Passer aussi le nom obligerait chaque pack à
  commencer par `%s`. C'est le seul texte de dresseur qui reste dans le chat : il répond à un
  bouton du Battle Phone, à distance, là où aucune boîte de dialogue ne peut s'ouvrir sur un
  dresseur que le joueur ne voit pas encore.
- **La mort passe par `AFTER_DEATH`**, le même événement que l'arrêt des combats, pour deux
  raisons différentes. Les deux abonnements coexistent sans se connaître.

### Le Pokémon qui ouvre le combat

`BattleBuilder.pvn` prend un `leadingPokemon` que `PartyStore.toBattleTeam` remonte en tête de
l'équipe. Personne ne le remplissait, donc un combat partait toujours sur le premier slot.
`TrainerLead` répond à sa place, en trois temps : le slot sélectionné dans l'overlay, sinon le
Pokémon sorti, sinon le premier de l'équipe qui tienne debout.

**Une règle tient les deux côtés du combat : un Pokémon K.O. n'ouvre jamais un combat.** En
1.7.3, rien dans Cobblemon ne la faisait respecter - `toBattleTeam` servait l'équipe dans
l'ordre des slots sans jamais lire une barre de vie -, et Showdown répondait à un combat qu'il
ne peut pas ouvrir par `Can't switch: You can't switch to a fainted Pokémon`, une erreur que
personne ne reçoit : le camp qui l'a envoyée ne peut plus jouer du tout. C'était le soft lock de
l'issue #32, et il frappait le joueur et le dresseur pour la même raison.

**Cobblemon 1.8 a fermé ce trou lui-même.** `toBattleTeam` se termine maintenant sur un
`sortedBy { it.health <= 0 }` stable, appliqué après le soin et après la remontée du
`leadingPokemon` : les K.O. passent derrière tous les valides, des deux côtés du combat. Ce qui
reste au mod est la moitié que Cobblemon ne peut pas connaître - **lequel** des Pokémon valides
du joueur il voulait envoyer.

Points à ne pas redécouvrir :

- **La sélection de l'overlay ne quitte jamais le client.** Elle vit dans
  `ClientStorageManager.selectedSlot`, que seuls les keybinds écrivent ; le serveur ne la reçoit
  dans aucun paquet de Cobblemon. C'est toute la raison d'être de `ClientPokemonSelection` et de
  son paquet, et donc de la cinquième responsabilité côté client.
- **Le Pokémon sorti est la même sélection, vue du serveur.** Sortir un Pokémon, c'est envoyer
  `SendOutPokemonPacket(selectedSlot)` : ce qui marche à côté du joueur *est* ce qu'il avait
  choisi. C'est ce repli qui fait que le cas courant marche déjà sans notre client.
- **Le test est `state is SentOutState`, pas `entity != null`.** `Pokemon.entity` répond aussi
  pour un `ShoulderedState`, et un Pokémon sur l'épaule n'est pas un Pokémon sorti.
- **Ce que le client annonce n'est jamais cru.** L'UUID est retrouvé dans la vraie équipe au
  moment du combat : un Pokémon qui n'est pas au joueur ne trouve rien et le repli joue. Le
  paquet est un indice, pas une instruction.
- **Un Pokémon K.O. n'est jamais choisi**, et le repli continue. Le tri de Cobblemon le
  repousserait de toute façon, mais choisir directement quelqu'un debout évite d'annoncer un
  lead que le tri va contredire. L'exception est un format qui ajuste les niveaux : il soigne
  l'équipe, donc une sélection K.O. y est honorée au lieu d'être sautée.
- **Le dernier repli nomme le premier Pokémon en état de combattre.** Rendre `null` voulait dire
  « garde le défaut de Cobblemon », et ce défaut *était* le premier slot quel que soit son état.
  `null` ne reste que pour l'équipe sans personne à envoyer, déjà refusée par
  `TrainerBattleInteraction.partyRefusal`, ou vide, ce que Cobblemon dit mieux que nous.
- **`orderTeam` a été retiré avec le passage à 1.8.** Il réordonnait le `NPCPartyStore` du
  dresseur sur place, parce que `pvn` n'offre pas de `leadingPokemon` pour ce camp et qu'un
  dresseur en `battle.healParty: false` garde ses dégâts d'un combat à l'autre. Le tri de
  Cobblemon couvre ce cas, et le couvre sans écrire dans un store qui survit au combat. Ne pas
  le remettre.
- **`teamOrder` est parti avec lui.** Il reconstituait la ligne d'ouverture pour que
  `partyRefusal` la regarde, et 1.8 en a fait la mauvaise forme : `pvn` refuse maintenant un
  camp dont les Pokémon debout sont moins nombreux que les places du format, donc ce qui décide
  est un **compte** - et un compte se moque de l'ordre de la liste. `partyRefusal` compte donc
  lui aussi, ce qui ne peut plus diverger si l'ordre rebouge.
- **Le cas doubles/triples n'est plus le nôtre à réparer, seulement à annoncer tôt.**
  `leadingPokemon` ne remplit toujours que la première place, mais le tri remplit le reste :
  une équipe qui a assez de Pokémon debout s'ouvre désormais quelles que soient les places des
  K.O. Il ne reste à refuser que le vrai manque, et `partyRefusal` le dit dans la boîte de
  dialogue avant que le joueur accepte, là où Cobblemon le dirait en chat après.
- **La sélection est de la session, pas du joueur.** Elle est oubliée à la déconnexion des deux
  côtés, plutôt que de survivre à une équipe réorganisée entre-temps.
- **Le client compare avant de parler.** Il n'existe aucun événement sur ce champ, d'où le tick ;
  ce qui est borné, c'est ce qui part sur le réseau, pas ce qui est lu.

### Le niveau automatique

`battle.level` s'écrit `50` ou `{"auto": true, "offset": 5, "min": 10, "max": 60}` (plus
`value`, le niveau fixe). En `auto`, toute l'équipe prend le niveau du Pokémon le plus haut du
joueur, décalé puis borné. `TrainerLevelScaling.levelFor` est la seule règle, et le combat, le
listing du Battle Phone, sa fiche d'équipe et l'écran de versus la lisent tous : ce qu'on
montre au joueur est ce qu'il affronte.

Points à ne pas redécouvrir :

- **Un seul champ, pas un `autoLevel` à côté de `level`.** Ça a été écrit une fois puis replié
  dans `level` : deux champs décidaient du même niveau, et `level` mourait sans un mot dès que
  l'autre était posé. D'où `TrainerLevel` et son `@JsonAdapter`, qui lit un nombre ou un bloc -
  la même idée que `requires.victories.count` - et rend un nombre à l'écriture tant que le
  niveau est fixe. Un mot à la place d'un nombre fait échouer le fichier, comme quand le champ
  était un `Int`, plutôt que de retomber en silence au niveau 1.
- **`auto` est un booléen explicite**, pas la seule présence du bloc : `{"auto": false,
  "value": 50}` vaut `50`, et un `offset` sans `auto` est signalé au chargement comme ignoré.
- **`value` reste lu en `auto`** : c'est le niveau d'apparition, celui que l'équipe garde
  jusqu'à son premier combat, faute de joueur à suivre.
- **Le niveau est posé dans `openBattle`, juste avant `pvn`**, pas au clic : une intro dure
  quelques secondes, et c'est l'équipe qui entre en combat qui compte. `pvn` se bat sur
  `npc.party` tel quel (`getPartyForChallenge` le rend dès qu'il est non nul), donc c'est ce
  store qui est modifié - le combat suivant le recalcule, pour qui le défie.
- **`Pokemon.setLevel` garde la part de PV** et borne au `maxPokemonLevel` de la config : un
  dresseur en `healParty: false` reste aussi usé qu'il l'était.
- **Les K.O. du joueur comptent.** Les exclure laisserait mettre K.O. son meilleur Pokémon,
  défier un dresseur calé sur le reste, et le ranimer en plein combat.
- **Il écrase aussi les lignes `Level:`.** Une équipe recalée dont l'as garderait son niveau
  écrit serait recalée à moitié.
- **Sans effet en `_50`**, où Cobblemon met les deux camps au niveau du format : signalé au
  chargement.
- **`min` au-dessus de `max` ne lève pas** : les bornes sont appliquées l'une après l'autre,
  `max` gagne, et le chargement l'a dit. Un `coerceIn` lèverait en plein combat.

### Les équipes par tranche

`teams` est une liste de `{maxLevel, team}` : la première tranche dont le plafond couvre le niveau
du combat remplace `team`, qui reste l'équipe au-delà de toutes. `TrainerTeams` est la seule règle,
lue par l'apparition, le combat, la fiche d'équipe et l'écran de versus.

Points à ne pas redécouvrir :

- **Le choix se fait dans `openBattle`, juste avant le niveau**, et sur le même niveau
  (`TrainerLevelScaling.battleLevel`) : l'équipe suit le joueur qui défie, pas celui qui a fait
  apparaître le dresseur. À l'apparition, faute de joueur, c'est `battle.level.value`. Un format
  `_50` choisit donc aussi sur `value`.
- **L'équipe n'est reconstruite que si la tranche change.** L'aspect `trainer_team:<maxLevel>`
  (`TrainerAspects.TEAM`) dit de quelle tranche vient `npc.party`, et voyage en NBT avec elle : un
  redémarrage ne reconstruit rien. La clé est le plafond, pas l'index, pour qu'un `/reload` qui
  insère une tranche devant ne fasse pas tout reconstruire.
- **Un dresseur en combat garde son équipe, mais `battleIds` ne suffit pas à le dire.** Cobblemon
  y laisse l'id d'un combat fermé quelques secondes après `end()` : un garde qui ne lisait que lui
  refusait de changer de tranche à un dresseur redéfié aussitôt, qui gardait alors l'équipe du
  combat précédent. `TrainerBattleState.inLiveBattle` demande au `BattleRegistry`, qui oublie un
  combat dès qu'il se ferme.
- **Changer de tranche perd l'usure d'un `healParty: false`.** C'est une autre équipe, il n'y a
  rien à quoi la reporter.
- **La rétrogradation automatique a été écartée.** Remonter une lignée d'évolution bute sur
  toutes les évolutions qui ne sont pas un niveau (pierre, bonheur, échange) et laisserait un
  Salamèche avec les capacités d'un Dracaufeu. Les espèces sont au pack.
- **Pas de `minLevel`** : la tranche d'avant le donne. Un plafond qui ne monte pas rend une
  tranche inatteignable, et le chargement le dit.

### Le regard des dresseurs

Un dresseur ne se déplace jamais. Sans rien de plus il fixerait la direction dans laquelle il a
été posé, et l'aborder reviendrait à aborder une statue. `TrainerGaze` lui donne un
`LookAtPlayerGoal` : il tourne la tête vers un joueur à moins de huit blocs.

Points à ne pas redécouvrir :

- **C'est un goal vanilla, pas un tick à nous.** Cobblemon fait tourner ses NPC sur le système
  de Brain, mais `NPCEntity` ne surcharge que `customServerAiStep` : le `serverAiStep` de
  vanilla continue de ticker le `goalSelector` et le `LookControl` en dessous. La portée, les
  coups d'œil ailleurs et l'enchaînement tête puis corps sont donc gratuits, et ça ne coûte rien
  par tick quand aucun joueur n'est à portée.
- **Le crochet est le chargement de l'entité, pas l'apparition.** Les goals ne sont pas
  sauvegardés : accroché à `TrainerSpawner`, le regard aurait disparu au premier redémarrage
  pour les dresseurs tenus par un bloc. `ServerEntityEvents.ENTITY_LOAD` couvre l'apparition et
  la relecture d'un chunk avec une seule règle.
- **`probability` vaut 1, pas les 0.02 de vanilla.** Ce nombre est ce qui fait qu'un villageois
  vous jette un regard de temps en temps ; un dresseur qui attend un défi regarde qui s'avance,
  à chaque fois.
- **`Mob.goalSelector` est `protected`**, d'où `MobAccessor` - le seul rôle de ce mixin. Et côté
  Kotlin, l'appel doit passer par `as Any as MobAccessor` : le compilateur ne voit pas
  l'interface sur `NPCEntity`, puisque le mixin ne la pose qu'à l'exécution, et refuse le cast
  direct. Ce n'est pas une maladresse à nettoyer.

### Le Pokémon lancé devant le dresseur

`ActiveBattlePokemon.getSendOutPosition` moyenne la position de départ de chaque camp et lance le
Pokémon à 30 % du trajet vers l'autre camp. Quand les deux camps sont à moins de
`4 + (largeurs des deux hitbox) / 2`, il étire l'écart **en reculant son propre point d'ancrage**.
Or un joueur parle à un dresseur à deux blocs - la boîte de dialogue s'ouvre au clic droit -, donc
le Pokémon du dresseur atterrissait loin, voire dans son dos. `TrainerSendOut`, branché par
`ActiveBattlePokemonMixin` sur le `RETURN` de cette méthode, remplace la composante avant par
`FRONT_DISTANCE` plus la demi-largeur du Pokémon.

Points à ne pas redécouvrir :

- **Une seule méthode à viser.** Le lancer de début de combat (`Pokemon.sendOut…`), le
  `SwitchInstruction` des simples et le `SwapInstruction` la lisent tous ; `setPosition`
  (`PokemonServerDelegate`) ne fait qu'enregistrer où le Pokémon est réellement tombé.
- **Le décalage latéral de Cobblemon est gardé**, seule la composante avant est remplacée : un
  double ou un triple s'étale toujours.
- **La portée est plafonnée pour ne pas tomber sur le joueur** (`PLAYER_CLEARANCE`), mais jamais
  sous un demi-bloc devant le bord du Pokémon - un joueur collé au dresseur prend un chevauchement
  plutôt qu'un Pokémon renvoyé en arrière.
- **Le test de mur est refait** : celui de Cobblemon vise sa position à lui, pas la nôtre.
- **Seul le camp du dresseur bouge.** Le Pokémon du joueur reste où Cobblemon le pose.
- **`BattleActor.getSide()` et `BattleSide.getOppositeSide()` sont des fonctions**, pas des
  propriétés : `side` et `oppositeSide` ne résolvent pas depuis Kotlin, alors que `actors`, oui.

### L'arborescence d'un pack

Un pack n'a qu'un dossier à nous, `data/<ns>/cobblemontrainers/`, et un sous-dossier par type
de fichier : `trainers/`, `intro/` et `leagues/`. Les trois registres composent le même
`CobblemonTrainers.DATAPACK_ROOT`, qui est aussi l'ID du listener de reload, et lisent leurs
fichiers par `DatapackFiles` : l'ID est le chemin sous le sous-dossier, et un fichier qui ne se
lit pas est logué et écarté sans coûter les autres.

Points à ne pas redécouvrir :

- **Le `trainers/` ne compte pas dans l'ID d'un dresseur**, ni le `intro/` dans celui d'une
  intro. C'est ce qui a permis de déplacer les fichiers sans toucher à une seule identité :
  `TrainerProgress` est clé sur l'ID, les advancements d'un pack le nomment, et l'aspect
  `trainer_id:` d'une entité déjà posée le porte en NBT.
- **Un pack resté à l'ancien emplacement ne charge rien, et le log le dit.**
  `TrainerReloadListener.warnAboutMisfiledJson` nomme les JSON trouvés ailleurs dans la racine
  et ceux de l'ancien `cobblemontrainers_intros/` - d'où `TrainerIntros.LEGACY_DIRECTORY`, qui
  n'existe que pour ça. Sans ce mot, la seule trace serait un compte de zéro dresseur, qui
  ressemble exactement à un pack non installé. Aucune compatibilité n'est offerte au-delà : le
  mod est en bêta, et lire les deux emplacements ferait deux vérités sur où vit un dresseur.
- **`intro/` est au singulier et `trainers/` au pluriel**, comme demandé à l'issue #46. Ce sont
  des noms de format, donc lus par des packs déjà écrits : ne pas les uniformiser après coup.

### Catégories

Le dossier d'un dresseur **est** sa catégorie : `champions/erika.json` porte l'ID
`<ns>:champions/erika` et la catégorie `<ns>:champions`. Rien n'est déclaré, donc rien ne peut
diverger entre le rangement et l'affichage.

Points à ne pas redécouvrir :

- **Un seul nom de fichier est réservé, `category.json`**, et il décrit le dossier où il se
  trouve. Un dossier `categories/` à la racine a été essayé puis retiré : il apparaissait dans
  l'arborescence au milieu des vraies catégories, et décrivait de loin ce qu'il ne contenait
  pas. Un `category.json` posé à la racine de `trainers/` ne décrit rien et est ignoré avec un
  avertissement.
- **`TrainerCategory.order` vaut `Int.MAX_VALUE` par défaut**, ce qui range les catégories
  sans fichier après les autres sans que le tri ait un cas particulier ; leur égalité est
  départagée par le nom.
- **Les dresseurs de la racine passent en dernier**, sous un titre du mod
  (`category.uncategorized`). C'est le seul groupe dont le nom ne vient pas d'un pack.
- **Le tri vit dans le registre, pas dans les écrans.** `TrainerRegistry.listed()` rend déjà
  l'ordre final ; le Battle Phone et `/cobblemontrainers list` ne font que le découper.

### Conditions de combat

`TrainerRequirements` (le bloc `requires`) ferme un dresseur, et `TrainerLock` est le seul
endroit qui l'évalue - pour l'interaction, pour le listing du Battle Phone, pour la commande.

Points à ne pas redécouvrir :

- **`unmet()` rend une liste de `Component`, pas un booléen.** La même liste sert de message de
  refus dans le chat et d'indice dans l'écran, et comme un `Component` traduisible est résolu
  côté client, elle traverse le réseau sans que le Battle Phone sache ce qu'est une condition.
  D'où `ComponentSerialization.STREAM_CODEC` dans le paquet du listing.
- **Un ID introuvable compte comme non rempli.** Objet, dresseur ou advancement : le compter
  comme rempli ouvrirait le dresseur à tout le monde sur une faute de frappe.
- **Rien n'est jamais consommé.** Un `items` est une clé que le joueur garde, sans quoi une
  revanche demanderait de refarmer l'objet. Ça a été posé comme règle, pas comme défaut.
- **`party` se répond avec `PokemonProperties.matches`**, pas avec une comparaison d'espèce.
  C'est le seul usage prévu du champ `aspects` (voir « Formes et aspects »), et c'est ce qui
  fait qu'un pack peut demander un chromatique ou une forme précise sans que le mod ait un
  champ pour chacun. La chaîne est mise en minuscules avant `parse` : tous les identifiants de
  Cobblemon le sont, donc `Staraptor` et `staraptor` demandent la même chose.
- **Une exigence que Cobblemon lit comme vide est refusée.** Son parseur laisse tomber sans un
  mot les clés qu'il ne connaît pas, donc une faute de frappe donnerait des propriétés qui
  matchent n'importe quel Pokémon - c'est-à-dire un dresseur ouvert à tout le monde, l'exact
  inverse de ce qu'une condition doit faire en échouant. D'où le test sur `asString`.
- **La condition et son libellé sont construits ensemble** (`PartyQuery`), pour la même raison
  que le `Check` de `TrainerPlace` : le nom affiché ne peut pas désigner autre chose que ce
  qui est testé. Le nom traduit de l'espèce n'est pris que pour une espèce nue ; dès qu'il y a
  une propriété en plus, c'est la chaîne du pack qui est montrée, faute de savoir la nommer.
- **Seule l'équipe est lue, jamais le PC, et un K.O. compte.** La question est qui voyage avec
  le joueur, pas qui peut se battre - et une condition qu'un joueur ne peut pas vérifier d'un
  coup d'œil serait une condition qu'il subit.
- **`victories` exclut le dresseur qui l'exige** de son propre pool, pour qu'un champion puisse
  demander « battre tous les champions ». Le pool ne contient que des dresseurs `listed`.
- **Le masquage est décidé côté serveur.** Un dresseur `hidden` et verrouillé n'est pas envoyé
  du tout, et sa demande de skin est refusée : le listing est la seule chose qui trahirait son
  existence.
- **`/cobblemontrainers list` ne masque rien**, volontairement : c'est la vue de l'opérateur,
  et elle évalue les conditions contre le joueur ciblé, pas contre l'appelant.
- **`requires.details: false` est appliqué dans `unmet`, pas par ses lecteurs.** Le Battle Phone
  vit dans un autre dépôt et affiche `unmet` tel quel : rendre la liste déjà caviardée - une
  seule ligne, le `hint` du pack ou `requirement.hidden` - est ce qui l'y fait marcher sans une
  ligne de son côté. La liste n'est **jamais vidée** par là, une liste vide voulant dire ouvert.
  `unmetDetails` est la liste complète, et seule la commande `list` la lit.
- **Un score absent n'est pas zéro.** Un joueur sans score sur l'objectif ne remplit rien, comme
  pour `execute if score`, et la ligne affiche `-` plutôt qu'un nombre inventé. L'objectif ne se
  vérifie qu'en jeu : le scoreboard appartient au monde, pas au datapack.

### Advancements

`TrainerDefeatedTrigger` enregistre `cobblemon-trainers:trainer_defeated` dans
`BuiltInRegistries.TRIGGER_TYPES`, depuis `onInitialize` - avant la lecture des datapacks, sans
quoi un advancement qui l'utilise échoue au parsing.

Le mod ne livre aucun advancement **de jeu** : ils vivraient dans tous les mondes et,
contrairement à un dresseur, un advancement n'a pas d'interrupteur `listed`. Les exemples sont
dans `examples/cobblemonrlm/data/cobblemonrlm/advancement/` (dossier au **singulier** depuis
1.21).

Points à ne pas redécouvrir :

- **`CriteriaTriggers.register` est privé** en 1.21.1 : passer par
  `Registry.register(BuiltInRegistries.TRIGGER_TYPES, …)` est la seule voie pour un ID qui ne
  soit pas dans le namespace `minecraft`.
- **`SimpleInstance.player()` est une méthode Java**, pas une propriété : une data class Kotlin
  générerait `getPlayer()` et n'implémenterait rien. D'où le champ privé et l'override.
- **Le trigger part après `TrainerProgress.recordVictory`**, jamais avant : la condition
  `count` se compte sur cet enregistrement, victoire courante comprise.
- **`count` se compte sur la progression, pas sur un compteur à part.** C'est ce qui survit à un
  redémarrage, et c'est ce que le joueur appellerait son score.

### Skins

`TrainerSkins` est le seul endroit qui transforme un `TrainerSkin` en image, pour ses deux
appelants : `TrainerSpawner`, qui habille un NPC, et le Battle Phone, qui dessine un dresseur
dans un écran. Tout ce qui bloque - recherche de profil, téléchargement, lecture de pack -
tourne sur son pool de threads daemon ; le rappel arrive donc *hors* du thread serveur, et
c'est à l'appelant de repasser par `server.execute` avant de toucher au monde.

Le résultat est mis en cache, échecs compris, et la clé est la déclaration de skin, pas le
dresseur : deux dresseurs qui portent le même skin partagent une entrée. Sans ce cache, une
ligne du Battle Phone coûterait un aller-retour Mojang. `/reload` le vide (dans
`CobblemonTrainers.TrainerReloadListener`) : c'est le moment où un pack peut avoir changé
l'image derrière un nom déjà résolu.

`applySkin` pose les aspects `model-default` / `model-slim` en même temps que
`NPC_PLAYER_TEXTURE` : ce sont eux qui déterminent le rig utilisé au rendu. Un échec est
silencieux, le NPC garde son skin par défaut.

`skin.type` accepte `player_username`, `player_uuid` (profil Mojang, téléchargement réseau),
`texture` (une image de pack, lue par `TrainerTextures`) et `model` (un modèle NPC Cobblemon,
résolu chez le client).

Points à ne pas redécouvrir sur `texture` :

- **`NPC_PLAYER_TEXTURE` transporte les octets du PNG**, pas un chemin : le client n'a rien à
  résoudre, donc un pack posé sur le serveur seul habille quand même les dresseurs de tout le
  monde. C'est la raison d'être de ce type de skin, et ce qui le rend indépendant du réseau
  Mojang.
- **L'image doit être lisible côté serveur**, ce qui exclut les gestionnaires de ressources :
  celui du serveur ne connaît que `data/`, celui du client n'existe pas sur un serveur dédié.
  `TrainerTextures` lit donc le classpath (assets du mod et de tout ce que Fabric a chargé),
  puis les packs de `mods/` via `ModsFolderPackSource.readResource`. Un pack rangé dans
  `resourcepacks/` ou `datapacks/` est hors de portée, et c'est irréductible **pour cette
  voie** : un pack qui veut livrer ses assets côté client passe par `model`, ci-dessous.
- **Un resource pack du client fait foi, et ça ne change rien au serveur.** Le chemin déclaré
  voyage à côté des octets - l'aspect `trainer_skin:` sur l'entité, `textureResource` dans le
  paquet du Battle Phone -, et le client dessine son propre fichier quand il l'a. Deux
  consommateurs appliquent la règle, chacun sur sa source : `client.NPCRendererMixin` pour le
  monde, `TrainerSkinCache` pour la fiche. Les séparer est voulu - il n'y a pas d'entité à
  interroger dans un écran -, et c'est `TrainerSkinOverrides` qui tranche pour les deux, pour
  qu'un dresseur n'ait pas deux visages. Un registre synchronisé à la connexion a été écarté,
  pour la même raison que l'écran de versus : rien à invalider. Seul `texture` est concerné,
  les autres types ne nommant aucun chemin - et `TrainerSkinOverrides` est vidé au rechargement
  des ressources, avec le cache de skins, parce qu'un pack qui vient d'arriver doit pouvoir
  gagner un dresseur qu'il ne tenait pas.
- **Le gabarit vient du JSON** (`skin.model`, `default` ou `slim`) : contrairement à un profil
  Mojang, une image seule ne dit pas sur quel rig la dessiner.
- Le mod livre `assets/cobblemon-trainers/textures/trainers/example.png` pour que la voie soit
  testable sans fabriquer un skin.

Points à ne pas redécouvrir sur `model` :

- **C'est la seule voie de skin que le serveur ne résout pas.** `resolveAsync` rend `null` dès
  que `skin.modelId()` répond, donc aucun octet ne part : la géométrie, le poser, les
  animations et la texture vivent dans les resource packs du **client**, lus par le
  `VaryingModelRepository` de Cobblemon. Conséquence assumée, et la seule du mod : le pack doit
  être installé des deux côtés. C'est ce que dit le README d'`examples/custom_model`, qui est la
  référence de la voie.
- **Ce qui voyage est le nom, pas le fichier.** `npc.forcedResourceIdentifier`, que Cobblemon
  synchronise et persiste en `ForcedResourceIdentifier`. Surtout **ne pas** écrire sur la
  `NPCClass` : c'est un singleton partagé par tous les dresseurs (voir « Contraintes de l'API NPC
  de Cobblemon »).
- **`skin.value` nomme un resolver de variation**, pas un fichier de géométrie ni une NPCClass :
  le `name` d'un `bedrock/npcs/variations/<dossier>/<n>_<nom>.json`. C'est lui qui désigne
  ensuite le modèle, le poser et la texture.
- **Aucun aspect de rig n'est imposé.** `TrainerSpawner` ne pose `model-default` que lorsque
  `modelId()` est nul : un resolver possède sa propre géométrie, et lui coller un aspect de
  joueur reviendrait à lui demander d'être Steve. `skin.aspects` est à lui, et les `:` y sont
  refusés pour que `trainer_id:` et les tags de trinket ne puissent pas s'y glisser.
- **Un resolver mal écrit est signalé au chargement** (`TrainerSkin.validate`), là où l'auteur du
  pack lit son log : sans ça le dresseur retomberait sur le skin par défaut sans un mot.
- **Le Battle Phone le sait par son listing**, qui porte `modelResource` et `aspects` à côté du
  reste - il n'a pas d'entité à interroger.
- Toute la doc joueur de cette voie est dans `docs/DATAPACK.md`, avec le tableau des fichiers
  qu'un pack doit livrer.

### La tenue d'un dresseur

Le bloc `cosmetics` habille un dresseur : une armure, une Poké Ball en main, et un bloc
`trinkets` de sept endroits du corps - visage, torse, poignet, avant-bras, main, ceinture,
cheville. C'est de l'apparence et rien d'autre - aucun point d'armure, aucun drop, aucun
effet en combat. Toute la doc joueur est dans `docs/COSMETIQUES.md`, jamais dans
`docs/DATAPACK.md`, qui n'en garde qu'une ligne de tableau et un renvoi.

Le partage : `TrainerOutfit` pose les six objets d'équipement et les aspects de trinket côté
serveur, `client.render.TrainerRig` cale un mannequin vanilla sur les os de Cobblemon,
`client.render.TrainerOutfitRenderer` décide quoi accrocher où, et `client.PosableModelMixin`
est le seul endroit d'où tout ça peut être dessiné.

**Cobblemon ne dessine rien de tout ça, et ça a été vérifié dans son jar.** `NPCRenderer`
n'enregistre aucun `RenderLayer` : son modèle est un `PosableEntityModel`, pas le
`HumanoidModel` contre lequel `HumanoidArmorLayer` et `ItemInHandLayer` sont écrits. Le seul
geste qu'il fait est un `HeldItemRenderer.renderOnModel` dont le locator par défaut s'appelle
`item` - or `steve.geo.json`, `alex.geo.json` et `trainer.geo.json` n'ont que `item_right`,
`item_left`, `beam` et `ball`, donc l'appel ne trouve rien et ne dessine rien.

**Accessories ne le dessine pas non plus.** Sa couche de rendu est accrochée par
`LivingEntityFeatureRendererRegistrationCallback`, sous la condition
`entityRenderer.getModel() instanceof HumanoidModel` - qu'un renderer Cobblemon ne remplit
jamais -, et son `entities.json` ne donne ses emplacements qu'à `minecraft:player`. Poser un
bracelet dans le vrai slot Accessories d'un PNJ ne l'afficherait donc sur personne, et ne
servirait à rien d'autre : `ShowdownActionRequest.sanitize` ne coupe un gimmick que pour un
acteur dont l'UUID est celui d'un **joueur** du combat (voir « Les gimmicks de combat »), donc
un dresseur n'a jamais eu besoin de l'objet clé. Le mod en garde le **vocabulaire** - les tags
`accessories:*_slot` - et dessine lui-même.

Points à ne pas redécouvrir :

- **Les six emplacements d'équipement sont ceux de vanilla, et c'est tout le gain.** `Mob` les
  synchronise déjà vers chaque client qui voit l'entité, les sauvegarde en NBT et les renvoie à
  un joueur qui arrive plus tard.
- **Les trinkets voyagent en aspects**, pour la même raison : un aspect est synchronisé et écrit
  en NBT tout seul. Vanilla n'a que six emplacements, donc il fallait un second chemin, et
  `trainer_trinket:<endroit>:<id d'objet>` en est un qui ne coûte ni paquet, ni
  `EntityTrackingEvents.START_TRACKING`, ni mémoire d'aucun côté - c'est le même choix que
  `trainer_id:` (voir « Liaison NPC → dresseur »), et c'est aussi la seule façon pour le client
  de savoir : il n'a pas de `TrainerRegistry` à interroger.
- **Les sept champs nomment un endroit du corps, pas un usage, et c'est la leçon centrale.**
  Un objet clé n'est pas toujours un bracelet : chez Mega Showdown, `maxie_glasses`,
  `lisia_mega_tiara`, `diantha_mega_charm`, `archie_anchor` et `zinnia_mega_anklet` sont tous
  dans le **même** `accessories:mega_slot` que `mega_bracelet`, et pourtant ce mod les dessine
  à cinq endroits différents. Une première version nommait les quatre emplacements d'après les
  gimmicks (`mega`, `zmove`, `max`, `terastal`) : ça voulait dire qu'un `mega` était forcément
  un poignet, ce qui est faux pour cinq de ses propres objets.
- **Et ça ne peut pas venir de l'objet.** Mega Showdown choisit l'endroit dans
  `AccessoriesRegisterRenderer`, en Java, objet par objet : aucun tag, aucun registre, aucune
  propriété d'objet ne le dit. Le seul qui sache est l'auteur du pack. C'est pour ça que
  `TrainerTrinketSlot` est un endroit et que n'importe quel objet peut y aller.
- **Les sept couvrent exactement les sept renderers de Mega Showdown** (`Head`, `Chest`, `Belt`,
  `LowOffHand`, `HighOffHand`, `Hand`, `RightLeg`), et aucun ne partage sa place avec un autre -
  c'est ce qui permet de tout porter en même temps.
- **Un endroit ne suffit pas : l'objet doit avoir un modèle pour le contexte de rendu qui va
  avec.** Mega Showdown remplace le modèle d'un objet par perspective, via son
  `ItemRendererMixin` et ses `assets/mega_showdown/item_rendering/*.json` : le charme de Diantha
  ne déclare son modèle en volume que pour `headLoc`, ses `hand`/`hand3rd` renvoyant à l'icône
  plate. Nos trois ancres de bras dessinent en `THIRD_PERSON_*_HAND` - comme son propre
  `LowOffHandRenderer` -, donc un objet de torse posé en `wrist` sort à plat et flottant. Rien
  à corriger côté mod, le modèle n'existe pas : c'est le tableau de `docs/COSMETIQUES.md` qui
  répond, et il est tiré de `AccessoriesRegisterRenderer`. Ne pas essayer de tout dessiner en
  `HEAD` pour forcer le volume - les décalages de bras sont écrits pour la transformation de
  main, et le bracelet, lui, serait cassé.
- **Les transformations sont copiées de Mega Showdown**, pour qu'un dresseur et un joueur portent
  la même chose de la même façon. Deux exceptions assumées : son `HandRenderer` passe
  `mainHandArm == RIGHT` comme drapeau `leftHand` à `renderStatic`, ce qui est inversé, et on
  passe le bon ; et la branche `isCrouching` de ses ancres de torse est laissée de côté, un
  dresseur ne s'accroupissant pas.
- **`chest` et `belt` sont posés en coordonnées de corps, pas sur un os**, comme chez lui : ils
  ne suivent donc pas une animation qui fait pivoter le torse. Les cinq autres suivent leur
  membre parce qu'ils partent d'un `translateAndRotate` du mannequin.
- **Rien ne lit les tags `accessories:*_slot`, et ça a été écrit puis retiré.** Faire dire à
  l'objet où il se porte marchait pour le bracelet et pour rien d'autre : le tag dit dans quel
  emplacement l'objet rentre, jamais où il se dessine. Ne pas rebrancher les tags.
- **Le dessin part d'un mixin sur `PosableModel.render`, et il ne peut pas partir d'ailleurs.**
  `PosableEntityModel.renderToBuffer` appelle `PosableModel.setDefault()` juste après avoir
  dessiné, ce qui remet **tous** les os à leur pose de repos - or un `RenderLayer` tourne après
  ça. Une armure accrochée à ces os-là serait au garde-à-vous pendant que le dresseur salue. La
  queue de `PosableModel.render` est le dernier instant où les os portent encore la pose
  dessinée.
- **Ce mixin vise une méthode de Cobblemon, mais son descripteur est quand même remappé.**
  `PoseStack` et `VertexConsumer` *sont* obfusqués (`class_4587`, `class_4588`), contrairement à
  `RenderSystem` et compagnie. Vérifié dans `fabric/build/libs/*.jar` : le descripteur du `@Inject` y
  est exactement celui de la méthode du jar de Cobblemon.
- **Le `MultiBufferSource` est celui du jeu**, faute d'en avoir un à cet endroit : Cobblemon ne
  reçoit qu'un `VertexConsumer`, et une armure en demande un par texture. C'est le même
  `bufferSource` que celui dans lequel l'entité était dessinée, donc le batch ne change pas ; ce
  qui est perdu, c'est la passe de contour d'un dresseur `glowing`.
- **La pile de matrices est déjà dans l'espace du modèle, et il y a 24 pixels d'écart avec
  vanilla.** `renderToBuffer` fait un `translate(0, 1.5, 0)` **qu'il ne dépile jamais** ; c'est
  ce qui met l'origine aux pieds au lieu du cou. Tout est calculé et dessiné dans cet espace-là,
  sauf l'ancre de ceinture, écrite en absolu chez Mega Showdown, qui remonte de 1.5 avant de
  s'appliquer.
- **Le mannequin est posé depuis les os, jamais depuis l'entité.** Un `HumanoidModel.setupAnim`
  ferait marcher l'armure sur son propre rythme à côté de l'animation bedrock, qui est ce qui
  bouge réellement. Lire les os suit l'idle, le `win`, le `send_out` et tout ce qu'un pack
  ajoute.
- **Les deux rigs sont le même corps**, et c'est la seule raison pour laquelle ça marche :
  `steve.geo.json` est le modèle de joueur vanilla ré-exporté, cube pour cube et pivot pour
  pivot. Six os tombent sur les sept parties de vanilla, et un seul demande une correction :
  `torso` pivote à la taille là où le `body` de vanilla pivote au cou, d'où les 12 pixels de
  `TrainerRig.BODY_OFFSET_Y`.
- **Les transformations d'os sont lues sur une pile à nous**, pas sur celle qu'on dessine :
  la position d'une partie est relative au modèle, pas à la caméra. C'est ce que fait
  `LocatorAccess.update` de Cobblemon, pour la même raison.
- **Une rotation est rendue en angles d'Euler ZYX**, ce qu'un `ModelPart` sait exprimer et rien
  de plus - `normalize3x3` avant, sans quoi un os qu'une animation a mis à l'échelle ferait
  basculer la pièce d'armure. L'échelle, elle, est perdue : l'armure suit un membre étiré, elle
  ne s'étire pas avec.
- **C'est `HumanoidArmorLayer` de vanilla qui dessine**, pas du code à nous : teintures,
  ornements, scintillement et les `ArmorRenderer` de Fabric API viennent avec. Il ne lui manque
  qu'un `RenderLayerParent`, que `TrainerRig.parent` lui fournit.
- **Le gabarit fin a sa propre armure.** `PLAYER_SLIM_*_ARMOR` quand le dresseur porte l'aspect
  `model-slim`, comme vanilla pour un joueur Alex - les bras d'`alex.geo.json` font bien trois
  pixels de large.
- **Ce qui est baké est jeté au rechargement des ressources.** Les couches de modèles viennent
  des resource packs ; celles bakées avant un F3+T sont périmées après.
- **Le filtre est l'aspect `trainer_id:`.** Un PNJ Cobblemon habillé autrement n'est pas repris,
  et le test passe avant tout le reste parce que ce mixin voit passer tous les Pokémon du jeu.
- **Un modèle dont les os ne portent pas ces noms n'est pas habillé du tout.** Une armure posée
  à des coordonnées devinées serait pire que pas d'armure.
- **La tenue est posée à l'apparition et nulle part ailleurs.** Un `/reload` change la
  définition, pas les entités déjà faites avec - comme le nom et le skin, et pour la même
  raison. Le retour d'un dresseur par son bloc ne la repose pas non plus : c'est un
  téléport, pas une naissance.
- **La chance de drop de chaque emplacement est mise à zéro.** Un mob laisse son équipement à la
  mort avec 8,5 % de chance par emplacement ; un cosmétique n'est pas du butin.
- **Un ID d'objet introuvable est signalé au chargement, pas à l'apparition.** C'est le moment
  où l'auteur du pack lit son log, et à l'apparition la seule réponse honnête est déjà de
  laisser l'emplacement vide.

### L'IA de combat

`battle.ai.TrainerBattleAI` enveloppe le `StrongBattleAI` de Cobblemon et refuse celles de ses
décisions qui ne peuvent pas être bonnes. Le raisonnement reste le sien : la couche dit non, et
propose autre chose. Trois défauts sont couverts, tous constatés en jeu à skill 5.

- **Un coup sur une cible immunisée.** `findAndUseMostDamagingMove` prend le `maxByOrNull` de ses
  estimations **sans plancher** : quand tout vaut 0, la première entrée de la map gagne. Et
  `choose()` se termine sur un `availableMoves.randomOrNull()` dès qu'aucune branche n'a décidé,
  immunités comprises.
- **Les immunités de talent et d'objet ne sont jamais lues.** La table existe pourtant dans
  Cobblemon (`AIUtility.typeImmuneAbilities`) ; `moveDamageMultiplier` ne la consulte pas. Un Sol
  sur un Lévitation passe donc pour neutre.
- **Les boucles de changement.** `checkSwitchOutSkill()` obéit à `shouldSwitchOut` avec une
  probabilité de `0, 0, 0, 0.2, 0.6, 1.0` pour les skills 0 à 5 - donc **toujours** à 5 - et
  `shouldSwitchOut` n'a aucune mémoire du tour précédent. Un mauvais matchup fuit vers un autre
  mauvais matchup, chaque tour, pendant que le joueur tape gratuitement. Les skills bas ne sont
  pas plus malins : c'est le dé qui casse la boucle. Cobblemon 1.8 a resserré `shouldSwitchOut`
  - il rend `false` au premier tour d'un Pokémon, et deux de ses seuils ont durci - mais la
  cause est intacte : la fonction ne sait toujours rien du tour précédent, et
  `checkSwitchOutSkill` garde exactement la même table de probabilités. La boucle est plus rare,
  pas fermée.
- **Le soin sur une règle plate.** Cobblemon joue le **premier** coup de soin de la liste dès que
  les PV passent sous la moitié, sans jamais demander ce que l'adversaire rend au tour suivant,
  ni si un KO était en main, ni combien le coup restaure vraiment.
- **Ce qui encaisse un coup décisif n'est jamais vu.** Frimousse et Ice Face annulent le premier
  coup entier, Baraka et la Ceinture Force laissent 1 PV. L'IA dépense son meilleur coup, la
  cible survit, et le tour suivant est offert.
- **La riposte n'entre dans aucun calcul.** Rien ne compare ce qu'on rend à ce qu'on prend, ni ne
  regarde qui frappe en premier : un dresseur sur le point de tomber pose tranquillement un boost
  qui ne se résoudra jamais.
- **Les écrans sont joués comme n'importe quelle capacité d'installation.** Ils sont dans les
  `setupMoves` de Cobblemon, donc tirés au sort, sans regarder ce qui est déjà posé, ce que
  l'adversaire frappe, ni si une Lumargile est en main. Les deux moitiés du défaut ont été vues
  en jeu : un dresseur bâti autour d'eux n'y venait quasiment jamais, et un dresseur qui en avait
  déjà un debout reposait le même pour un « Mais cela échoue ! ».

Points à ne pas redécouvrir :

- **La difficulté dose la correction, pas l'information.** Un wrapper ne peut pas rendre l'IA de
  Cobblemon *moins* informée : son `ActiveTracker` garde une référence sur les vrais objets
  `Pokemon` du joueur, et rien ne permet de s'interposer. `CorrectionLevel` traduit donc
  `battle.difficulty` en qualité de décision - rien en dessous de 3, immunités de type et
  discipline de changement à 3-4, tout le reste à 5. Qu'un dresseur de route se trompe encore est
  voulu, pas un oubli.
- **Les tables sont celles de Cobblemon.** `AIUtility` expose publiquement son chart de types,
  `typeImmuneAbilities`, `canAffectWithStatus` et ses listes d'intentions (statuts, boosts,
  pièges, soins, météo, protections). Les réutiliser plutôt que d'en écrire fait qu'une mise à
  jour de Cobblemon suit toute seule. `BattleTypeChart` n'y ajoute que trois correctifs :
  `immunity` est retiré (Vaccin bloque l'empoisonnement, pas les dégâts Poison, et l'honorer
  ferait refuser une attaque parfaitement valable), `lightningrod` est ajouté (Cobblemon écrit
  `lightingrod`, qui ne correspond à aucun talent), `dryskin` et `wellbakedbody` manquaient.
- **Le type d'une capacité se lit avec `MoveTemplate.getEffectiveElementalType(pokemon)`, jamais
  avec `Move.type` ni `MoveTemplate.elementalType`.** Ces deux-là rendent le type imprimé sur la
  capacité ; le premier applique Peau Féerique et ses trois sœurs, Normalisation et Puissance
  Cachée. Cobblemon lui-même s'en sert dans `moveDamageMultiplier`, donc une lecture brute d'un
  seul côté du mod suffit à ce que les deux ne parlent plus de la même capacité : c'était
  l'issue #50, où `BattleTypeChart.offence` notait le Mégaphone d'un Nymphali à Peau Féerique en
  Normal et faisait fuir un match-up gagné. Le corollaire est dans `BattleDamage.conversionBoost`
  - les cinq talents qui convertissent paient 20 % de puissance en plus, et c'est la seule lecture
  de talent au-delà des immunités que l'estimation de dégâts s'autorise, parce que c'est la seule
  qui ne demande aucun état de combat. Il est conditionné au type qui a **réellement** changé :
  Normalisation ne paie rien sur une capacité déjà Normal, et Puissance Cachée change de type sans
  talent derrière.
- **Un coup « intentionnel » n'est jamais échangé contre des dégâts.** Sans ça la correction
  aplatirait le jeu de Cobblemon en « tape toujours le plus fort » et ferait disparaître boosts,
  statuts, pièges et soins. C'est le seul rôle de `purposefulMoves`.
- **Le changement exige un gain de matchup réel** (`MATCHUP_GAIN_REQUIRED`, une demi-marche
  d'efficacité). C'est la seule règle anti-boucle : un cooldown ou un quota de changements par
  combat traitaient le symptôme, celle-ci traite la cause - fuir vers quelqu'un d'aussi mal loti
  n'est plus une option. Un demi-point, et pas un point entier, parce qu'un pivot défensif - un
  remplaçant qui résiste sans taper plus fort - ne gagne que ça et doit passer.
- **Trois des quatre raisons de changer de Cobblemon n'ont rien à voir avec les types**, et le
  test de gain les notait donc toutes à zéro : `shouldSwitchOut` part aussi sous 30 % de PV, à
  une stat tombée à -3 ou pire, et sur `truant` / `slowstart`. Un dresseur qui ne switchait plus
  du tout est le symptôme de ce test appliqué à tout. `nonTypeReason` rend ces cas à Cobblemon
  sans les juger, plus celui du dresseur muré (tout résisté), et seul le changement réellement
  motivé par le type passe par le seuil. Ne pas y remettre `slowstart` et `truant` sans le
  demander : c'est un choix, pas un oubli.
- **Le piège d'entrée et l'écran sont les deux seules règles qui *ajoutent* une décision**, tout
  le reste refuse. Elles s'allument à la difficulté 4 et non sur un `CorrectionLevel` entier,
  parce que c'est là qu'elles ont été demandées - d'où le `difficulty` brut gardé à côté du
  niveau. Pour le piège, aucun test « est-il déjà posé » n'est nécessaire : c'est le premier
  tour, rien n'a bougé. Et `openingPlayed` est porté par l'acteur, pas par le Pokémon, sinon les
  deux leads d'un combat double poseraient deux fois le même piège.
- **C'est la Lumargile qui autorise l'écran, pas l'IA.** Un objet qui ne fait rien tant qu'aucun
  écran n'est posé est une intention de pack, au même titre qu'une méga-gemme : la couche
  l'exécute au lieu de la juger. Sans lui, Cobblemon garde la main - il range les écrans dans
  ses `setupMoves`, joués au hasard et sans savoir si l'un est déjà en place.
- **Ce qui est déjà debout se lit à deux endroits, comme une Frimousse.** Les `BattleContext`
  d'abord - les écrans dans le `contextManager` du **côté** (`Type.SCREEN`), la météo dans celui
  du **combat** (`Type.WEATHER`) -, et notre propre `screensPlayed` ensuite, qui note le tour où
  un écran a été joué. Le second n'est pas une ceinture : en jeu, le contexte de camp n'est pas
  arrivé, et une règle qui ne lisait que lui reposait le Voile Aurore **à chaque tour**. Une
  mémoire est toujours là, donc le pire cas est un écran reposé huit tours trop tard.
  `ContextManager.get` peut rendre null, d'où le `orEmpty()`, et `BattleActor.getSide()` est une
  méthode Java : Kotlin ne l'expose pas en propriété.
- **Voile Aurore ferme la question.** Il vaut les deux autres écrans, donc tant qu'il est debout
  la règle rend la main - sans quoi le dresseur enchaînait trois tours d'installation pour un
  seul effet utile.
- **Poser un écran et en refuser un sont deux règles séparées, à deux niveaux.** `putUpScreen`
  *ajoute* une décision et attend la difficulté 4, comme le piège d'entrée ; `redundantScreen`
  refuse un écran qui ne peut rien faire et tourne dès 3, comme une attaque sur une immunité -
  c'est la même famille d'erreur. Les fusionner ferait attendre la 4 à un refus qui n'a rien
  d'un plan de jeu.
- **Le remplaçant d'un écran refusé est `bestAttack`, pas `best`.** La meilleure capacité tout
  court peut être l'autre écran, qui échouerait exactement pareil.
- **La mémoire n'est jamais effacée quand un écran saute** (Casse-Brique, Anti-Brume). Un écran
  reposé huit tours plus tard est une erreur bien plus petite qu'un écran reposé tous les tours,
  et c'est exactement ce dont on revient.
- **Les ids de contexte sont déjà normalisés à la Showdown** (`Effect.Companion` passe en
  minuscules et retire le reste), donc `auroraveil` et `lightscreen` tombent exactement sur les
  ids de capacité. Le `normalise` de `BattleScreens` est une ceinture, pas une traduction.
- **Voile Aurore hors neige n'est pas refusé par Showdown**, il échoue. D'où la lecture de la
  météo avant de le proposer, avec `hail` gardé à côté de `snow` : c'est le même écran, sous le
  nom que Showdown envoyait avant la génération 9.
- **Le soin est jugé, jamais ajouté.** `correctHeal` refuse le soin quand un coup met KO ce
  tour-ci, quand l'adversaire rend au moins autant que ce qui est restauré (le tour ne rachète
  rien), et quand la barre n'a pas assez descendu pour l'absorber (`MIN_HEAL_USED`). Un wrapper
  ne voit que ce que Cobblemon propose : il ne peut pas faire soigner un dresseur qui n'en avait
  pas l'intention, donc le seuil effectif ne peut que monter à l'intérieur des 50 % de Cobblemon,
  jamais descendre.
- **Les règles tactiques s'arrêtent à `FULL`, et c'est délibéré.** `tactics()` - soin jugé, garde
  cassée au moins cher, KO qui part en premier, boost abandonné quand on tombe ce tour-ci, Abri
  non répété - ne tourne qu'à la difficulté 5. Un dresseur de route qui ne se trompe jamais sur
  un KO et ne gaspille jamais un tour n'est plus un dresseur de route.
- **Une garde se casse avec le coup le moins cher, pas le plus fort.** C'est l'exact inverse de la
  règle « joue le plus fort » du même niveau, et l'ordre dans `tactics()` est ce qui fait gagner
  la bonne : la garde est traitée avant. `BattleGuards.guardIntact` croise deux sources - l'aspect
  de forme (`busted-form`, `noice_face`), exact mais qui suppose que Cobblemon répercute le
  changement de forme de Showdown, et notre propre mémoire `struck` des Pokémon déjà frappés,
  toujours disponible et au pire en retard d'un tour. La première des deux qui dit « cassée »
  l'emporte.
- **On ne peut compter que nos propres Abri.** Cobblemon tient un `protectCount` de l'adversaire
  dans son tracker privé ; nous ne voyons que nos propres décisions. La règle porte donc sur le
  dresseur - pas deux Abri d'affilée - et pas sur ce que fait le joueur.
- **Une égalité de vitesse est perdue, par convention.** `BattleSpeed.movesFirst` tranche en
  faveur de l'adversaire : en jeu c'est un pile ou face, et une IA qui suppose gagner tous ses
  pile ou face joue imprudemment, alors que l'inverse la rend seulement prudente. Distorsion,
  Vent Arrière et les objets de vitesse ne sont pas lus - se tromper d'ordre coûte un coup mal
  choisi, pas un combat cassé.
- **La priorité prêtée à l'adversaire est celle de sa capacité la plus dangereuse**, que
  `BattleDamage.strongestAgainst` rend avec ses dégâts. Prendre le maximum de son arsenal a été
  écrit puis retiré : une Vive-Attaque dans l'équipe du joueur suffisait à ce que le dresseur ne
  se croie jamais premier, et toutes les règles qui dépendent de l'ordre s'éteignaient.
- **Un dernier tour va à la capacité qui part encore.** La règle ne se limite pas aux boosts :
  face à un KO et en second, *toute* capacité non prioritaire est remplacée par la meilleure
  prioritaire. C'est le cas du Mimiqui sous Danse-Lames qui jouait Câlinerie au lieu d'Ombre
  Portée - la première version ne corrigeait que les coups non offensifs et le laissait passer.
- **`BattleDamage` existe parce qu'un classement ne suffit plus.** « Ce coup met-il KO » et « ce
  soin rachète-t-il le tour » se répondent en points de vie. Le `calculateDamage` de Cobblemon
  ferait l'affaire mais prend les `TrackerPokemon` de son `activeTracker` privé, sans getter :
  injoignable. La formule est donc réimplémentée, jet moyen et non maximal, pour qu'un KO annoncé
  soit un KO réel.
- **L'impasse est le seul cas où l'on change sans exiger de gain**, et le remplaçant doit quand
  même être *strictement* meilleur. Un remplaçant à égalité serait renvoyé au tour suivant, et la
  boucle reviendrait de notre fait.
- **Cobblemon demande sa décision plus d'une fois par tour.** `RequestInstruction` et
  `TurnInstruction` envoient chacune un `BattleMakeChoicePacket`, et `AIBattleActor.sendUpdate`
  en fait un `onChoiceRequested` à chaque fois ; Cobblemon écrase sa propre réponse, donc ça ne
  se voyait pas avant que la couche ne garde une mémoire entre les tours. `DecisionKey` rend la
  réponse déjà donnée tant qu'elle reste valide. Sans ça, la seconde passe lisait un `struck`
  que la première venait de remplir : une Frimousse intacte y paraissait cassée.
- **Une place sur le banc ne se promet qu'une fois, et c'est `willBeSwitchedIn` qui le tient.**
  `onChoiceRequested` demande une décision **par emplacement actif** puis ne remet ce drapeau à
  faux qu'une fois toute la requête répondue : c'est lui, et lui seul, qui empêche le second
  emplacement d'un combat double de rappeler le Pokémon que le premier vient de prendre.
  Cobblemon le pose dans `considerSwitching` et ne lit le banc qu'à travers `canBeSentOut()`,
  qui le consulte - d'où un `PassActionResponse` parfaitement légal pour un emplacement qu'il ne
  peut plus remplir. Le filet de sécurité de forced-switch, lui, choisissait à la main sur
  `health` et `isSentOut` : il offrait donc le même remplaçant aux deux emplacements vidés d'un
  même tour, Showdown répondait `Can't switch: The Pokémon in slot N can only switch in once`,
  et cette erreur n'atteint personne - le camp qui l'a envoyée ne peut plus jouer du tout.
  D'où deux règles : tout ce qui regarde le banc passe par `canBeSentOut()`, et **toute** réponse
  de switch qui sort de la couche repasse par `reserve` pour poser le drapeau - y compris une
  réponse rendue depuis le cache, les drapeaux étant effacés entre les deux passes d'un tour. Le
  `release` de `correctSwitch` est l'inverse : un switch que la couche refuse rend sa place, et
  s'en passer coûtait au voisin un remplaçant pourtant libre.
- **Rien de *nous* ne doit remonter de `choose()`.** Un combat attend cette réponse : une
  exception y laisserait le joueur enfermé dans un combat où personne ne peut jouer. D'où le
  `try/catch`, qui rend la décision de Cobblemon telle quelle. Il entoure nos corrections
  seulement : l'appel au délégué est **au-dessus**, délibérément. Cobblemon 1.8 y a ajouté un
  chemin qui lève - plus de coup jouable et pas de Lutte injectée, et c'est une
  `IllegalActionChoiceException` -, et cette exception est la sienne, à traiter comme si notre
  couche n'était pas là. L'avaler rendrait à sa place une décision qu'il vient de déclarer
  impossible.
- **Chaque substitution est loguée en `debug` avec sa raison**, et envoyée en chat aux joueurs
  qui ont activé `/cobblemontrainers debugai`. Sans ça un seuil est intuable : un changement
  refusé et un changement que personne n'a proposé se ressemblent exactement depuis l'autre côté
  du combat. `TrainerAiDebug.note` ne construit la ligne de chat que si quelqu'un écoute.

### Les gimmicks de combat

Un dresseur qui déclare `battle.gimmicks` méga-évolue, sort un Z-Move, dynamaxe ou
téracristallise en combat. `TrainerGimmicks` tient le vocabulaire, `BattleGimmickPlay.withGimmick`
la décision, et `BattleZMove`, `BattleDynamax` et `BattleTera` le moment de chacun des trois qui
se jugent. Toute la doc joueur est dans `docs/GIMMICKS.md`, jamais dans
`docs/DATAPACK.md`, qui n'en garde qu'une ligne de tableau et un renvoi.

**Cobblemon fait déjà tout.** `MoveActionResponse` porte un `gimmickID` à côté de son coup
et de sa cible, et le `ShowdownMoveset` que reçoit `choose()` dit ce que le simulateur offre ce
tour-ci : `canMegaEvo` et `canDynamax`, deux booléens ; `canTerastallize`, une **`String?`** qui
porte le type Tera offert ; et `canZMove` / `maxMoves`, deux **listes parallèles à
`moveset.moves`**, une entrée par slot. Répondre `mega`, `zmove`, `max` ou `terastal` à côté du
coup est tout ce qu'il y a à faire - `toShowdownString` écrit l'index du coup dans
`moveset.moves` puis le gimmick, donc le coup reste le coup de base et c'est Showdown qui le
transforme.

**Sans Mega Showdown, aucun gimmick ne part, téracristal compris.** `TrainerGimmicks.available()`
vide la liste du dresseur quand le mod n'est pas chargé, et `BattleGimmickPlay` la lit une fois.
Le téracristal pourrait s'en passer sur le papier - `TeraTypes`, `TerastallizeInstruction`,
`TerastallizationEvent` et l'Orbe Tera sont dans Cobblemon - mais le choix a été fait de ne rien
envoyer qu'une installation sans le mod d'intégration résoudrait à moitié. Ne pas l'exempter
sans l'avoir vu marcher en jeu, et sans reprendre `docs/GIMMICKS.md` avec.

**Le seul endroit du mod qui nomme Mega Showdown est ce garde**, par son id de mod ; rien ne
compile contre lui. Ce qu'il apporte : les gemmes, les cristaux Z, le dynamax, le patch du simulateur qui les lui fait voir,
et la forme à l'écran - via le `MegaEvolutionEvent` de Cobblemon, qui ne regarde pas à qui
appartient le Pokémon. Cobblemon a bien les instructions (`ZPowerInstruction`), les événements et
les boutons de combat des quatre, mais rien dans une installation nue n'offre les trois autres.

**Le jeu de dev le charge depuis `fabric/run/mods/`**, où `copyDevMods` copie la configuration
`devMods` (Mega Showdown, `accessories` dont il dépend en dur, `owo` dont accessories dépend).
Un `modRuntimeOnly` a été essayé et retiré : un jar de mod embarque ses bibliothèques en JiJ -
owo y range endec et jankson - et Loom ne les met pas sur le classpath de dev, donc le jeu
plantait sur un `NoClassDefFoundError: io/wispforest/endec/util/MapCarrier`. Fabric, lui, les
déballe comme chez un joueur et remappe les mods au passage.

Points à ne pas redécouvrir :

- **Rien ne filtre le côté PNJ.** `ShowdownActionRequest.sanitize` ne coupe un gimmick que pour
  un acteur dont l'UUID est celui d'un **joueur** du combat sans la key item qui va avec
  (`cobblemon:key_stone`, `cobblemon:z_ring`, `cobblemon:dynamax_band`, `cobblemon:tera_orb`). Un
  `NPCBattleActor` n'y correspond jamais, et le `ShowdownActionRequestMixin` de Mega Showdown fait
  exactement pareil pour le dynamax - il parcourt `battle.players`. Conséquence assumée : un
  dresseur se sert de son gimmick face à un joueur qui n'a pas l'objet, et c'est au pack de
  compenser.
- **Une forme de combat survit au combat d'un dresseur qui gagne.** Mega Showdown pose la méga
  sur le vrai Pokémon (`originalPokemon`), pas sur la copie d'un format `_50`, et ne la retire
  qu'à un Pokémon K.O. ou à l'équipe d'un **joueur** en fin de combat. Le Mysdibule d'un dresseur
  qui avait battu le joueur restait donc méga entre deux combats - il sortait déjà méga, et ne
  pouvait plus méga-évoluer. `TrainerBattleForms` note les *features* de l'équipe à
  `BATTLE_STARTED_POST` et les réécrit dans un `onEndHandlers`, seul point commun à toutes les
  fins de combat (voir « Fin de combat »). Rien d'autre n'est restauré : PV, PP et statut
  appartiennent à `healParty`. Une feature ajoutée en combat est retirée, et **ce retrait compte
  comme un changement** : c'est le cas de la méga elle-même - un Pokémon de dresseur naît sans
  `mega_evolution`, que Mega Showdown ajoute en le faisant évoluer -, et la première version, qui
  ne recalculait la forme que pour une feature réécrite, laissait le Mysdibule méga. Le code ne
  nomme ni gimmick ni mod - ce qu'un combat change est remis. Un dresseur déjà coincé dans sa méga avant ce
  correctif repart de cette forme ; le bouton **Réapparaître** de son bloc le remet d'aplomb.
- **Le gimmick est posé hors du garde `CorrectionLevel`.** `choose()` rendait la décision de
  Cobblemon telle quelle en dessous de la difficulté 3 ; un dresseur facile n'aurait donc jamais
  méga-évolué. C'est le pack qui a donné la gemme et écrit le mot, pas l'IA qui a eu une bonne
  idée. D'où la découpe en `decide()` (les corrections) puis `withGimmick()` (le gimmick).
- **La méga ne se juge pas, les trois autres si.** La méga ne coûte pas de tour et ne peut pas
  être un mauvais choix : première occasion. Les trois autres ne coûtent pas de tour non plus,
  mais un camp n'y a droit qu'une fois et les dépenser au tour 1 parce qu'ils étaient offerts,
  c'est les perdre. D'où un ou deux déclencheurs chacun, et rien d'autre : le coup **déjà choisi**
  devient létal (les trois), ou le coup adverse létal cesse de l'être - contre le type Tera pour
  `BattleTera`, contre une barre de vie doublée pour `BattleDynamax`.
- **Le Z-Move n'a pas de déclencheur défensif, et ce n'est pas un oubli.** Un Z-Move est un coup
  puis plus rien : il ne change pas ce que le Pokémon *est*, contrairement aux deux autres. Les Z
  de statut, qui seraient la seule lecture défensive possible, remplaceraient la capacité choisie
  par autre chose - exactement ce qu'un gimmick ne doit pas faire ici. `BattleZMove` rend donc la
  main sur toute capacité de statut. Même raison pour `BattleDynamax`, qui transforme *toutes* les
  capacités de statut en Draco-Barrière : le déclencheur défensif du dynamax existe, mais il
  n'attend qu'un tour où le dresseur attaque.
- **La question « ce coup devient-il létal » est écrite une fois**, dans
  `BattleDamage.securedKnockout` : les trois jugements ne diffèrent que par ce qui soulève le
  coup - un `stab` pour le téracristal, une `power` pour les deux autres. Les gardes (Frimousse,
  Baraka, Ceinture Force) et l'immunité de type y sont lus une fois pour les trois.
- **Le déclencheur offensif lit le coup déjà choisi, jamais le meilleur coup.** Un gimmick
  s'accroche à une décision, il n'en prend pas : réécrire le coup ici serait une correction
  déguisée. Effet de bord voulu - un `difficulty: 0` joue au hasard, il aura donc rarement en
  main le coup qui bascule, et se sert donc moins de ses gimmicks. C'est l'échelle qui fait son
  travail, pas un trou.
- **La puissance d'un Z-Move et d'une Capsule Max est calculée, pas lue.** Les entrées que
  Showdown livre sous ces noms portent une puissance de remplissage (1 et 10) ; la vraie se
  déduit de la capacité de base, par les tables de `BattleZMove.power` et `BattleDynamax.power` -
  celle du dynamax ayant une seconde colonne pour les capacités Combat et Poison. Une capacité à
  puissance variable n'a d'entrée dans aucune des deux et garde le gimmick en main, la même
  réponse que partout ailleurs quand on ne sait pas juger. Le prix est un gimmick sorti un tour
  trop tôt ou trop tard sur les rares capacités dont la puissance en Z est posée à la main, ce que
  `BattleDamage` tolère par construction.
- **`gimmickMove` lit `canZMove` et `maxMoves` directement**, pas l'`InBattleMove.gimmickMove` que
  `ShowdownMoveset.setGimmickMapping` remplit : ce mapping préfère `canZMove` dès que les deux
  listes sont là, donc un Pokémon qui porte un cristal *et* peut dynamaxer annoncerait son Z-Move
  comme sa Capsule Max. C'est aussi le seul vrai garde par slot : un cristal Z ne répond que pour
  les capacités de son type, alors que le dynamax soulève les quatre slots - d'où un `canZMove`
  offert au camp mais rien pour le coup choisi, un cas que les trois autres gimmicks n'ont pas.
- **Stellar n'a pas de type**, donc aucune lecture défensive ne veut dire quoi que ce soit pour
  lui : seul le déclencheur offensif tourne, avec son propre bonus (×2 sur un coup déjà STAB,
  ×1,2 sinon). C'est pour ça que le bonus voyage en `Double` dans `BattleDamage.estimate` plutôt
  qu'en type. Un nom de type Tera qui n'est ni Stellar ni un type élémentaire - une version
  future de Cobblemon - éteint les deux déclencheurs et garde le téracristal en main : ce qu'on
  ne sait pas juger ne se dépense pas, la même réponse que le `try/catch` de `reasonFor`.
- **Il y a deux mémoires, et elles répondent à deux questions.** `gimmickPlayedFor` retient sur
  quelle requête chaque gimmick a été dépensé : un camp n'y a droit qu'une fois, donc le second
  actif d'un double, interrogé le même tour, est refusé. `gimmickRequest` / `gimmickChosen`
  retiennent la réponse donnée à *cette* requête, parce que Cobblemon demande sa décision **deux
  fois par tour** (voir « L'IA de combat ») : répondre la seconde fois sans le `gimmickID`
  écraserait la première réponse et annulerait le gimmick. Les fusionner ne marche pas : la
  seconde passe lirait un `struck` que la première vient de remplir, donc une Frimousse intacte y
  paraîtrait cassée et un téracristal gardé en main partirait quand même. C'est exactement la
  raison qui fait mémoriser `decide()`.
- **Une réponse porte un seul `gimmickID`.** Le tour qui en offre plusieurs dépense donc le
  premier de `TrainerGimmicks.SUPPORTED` - la méga d'abord, la seule qui ne se *dépense* pas, puis
  les trois jugés du moins durable au plus durable : un Z-Move est un coup, un dynamax trois
  tours, un téracristal le reste du combat. Quand deux répondent à la même question, autant lâcher
  celui qui laisse le moins derrière lui. Cet ordre est celui de la liste, pas celui que le pack a
  écrit : deux packs qui déclarent les mêmes gimmicks jouent pareil.
- **`isValid` ne vérifie pas la disponibilité du gimmick.** Répondre `mega` quand le simulateur
  ne l'offre pas est une erreur Showdown en plein combat, pas un refus poli. `canMegaEvo`,
  `canZMove`, `canDynamax` et `canTerastallize` sont donc les seuls gardes qui comptent, et ils
  sont lus à chaque décision.
- **Le jugement ne doit jamais coûter la réponse.** `reasonFor` est entouré d'un `try/catch` pour
  la même raison que `decide()` : un combat attend cette décision, et un gimmick qu'on n'a pas su
  juger se garde en main plutôt que de bloquer le tour.
- **On copie la réponse, on ne la mute pas.** `gimmickID` est un `var`, mais l'objet vient du
  délégué.
- **Le mot du pack est l'id de Cobblemon** (`mega`, `zmove`, `max`, `terastal`, `ultra`). Le
  dynamax s'écrit donc **`max`** : c'est l'id de `ShowdownMoveset.Gimmick.DYNAMAX`, et un alias
  `dynamax` ferait un second vocabulaire pour une seule chose. `ultra`, le seul non supporté, est
  reconnu au chargement et signalé comme tel, pour qu'un pack qui l'écrit ne le confonde pas avec
  une faute de frappe.
- **`Gimmicks:` restreint par Pokémon, et ne fait que retirer.** C'est une liste blanche croisée
  avec `battle.gimmicks` (`PokemonGimmicks`), lue par `withGimmick` juste après `offered()`.
  Elle voyage dans les `persistentData` du Pokémon, posées par un `CustomPokemonProperty`
  ajouté aux `customProperties` du parseur - que `PokemonProperties.apply` exécute à la
  création - et **jamais enregistré** dans `CustomPokemonProperty.register`, qui l'offrirait à
  `/pokespawn`. Elle est lue sur `originalPokemon`, pas sur le clone d'un format `_50`. Une ligne
  sans aucun mot valable est ignorée plutôt que lue comme `none` : une faute de frappe sur `max`
  ne doit pas interdire le dynamax qu'elle voulait permettre.
- **Le type Tera se déclare dans l'équipe, pas dans le dresseur.** La ligne `Tera Type:` de
  `ShowdownTeamParser` - la vraie ligne de Showdown, contrairement à `Aspects:` et
  `Fallback Item:` - donne la propriété `tera_type=`. Elle est validée par `TeraTypes.getByName`
  pour la même raison que les capacités passent par `Moves.getByName` : le parseur de propriétés
  laisse tomber en silence ce qu'il ne connaît pas. Un champ `battle.teraType` au niveau du
  dresseur a été écarté : deux endroits qui décident du même réglage finissent par se contredire.
- **Sans la ligne, le type Tera est le type primaire du Pokémon**, posé par
  `ShowdownTeamParser.createPokemon`. Ce n'est pas cosmétique : livré à lui-même, Cobblemon tire
  un type Tera au hasard (`teraTypeRate`), donc le même dresseur téracristallisait dans un type
  différent à chaque apparition - constaté en jeu, un Élecsprint Tera Fée. Deux choses à ne pas
  intervertir : le défaut se pose **après** `create()`, parce que la forme peut changer le type
  primaire (un Goupix d'Alola est Glace), et il se décide sur `properties.teraType == null`,
  seul endroit qui distingue le silence d'un pack de son choix. Les deux appelants de `create()`
  passent par là, le Battle Phone compris, bien qu'il ne lise pas encore le type Tera.

### Les objets tenus d'une équipe

`ShowdownTeamParser` cherche un objet sans namespace chez `cobblemon:` d'abord, puis par chemin
dans **tous** les namespaces enregistrés, et n'accepte que s'il n'y en a qu'un. C'est ce qui fait
qu'un `@ Charizardite X` collé depuis Showdown trouve la gemme de Mega Showdown sans que le
parseur connaisse ce mod. Ambigu, c'est refusé plutôt que deviné.

La ligne `Fallback Item:` est à nous, écrite dans la forme de celles de Showdown comme
`Aspects:`. Le premier objet de la chaîne qui existe est porté ; plusieurs lignes sont essayées
dans l'ordre écrit. La règle ne connaît pas les gemmes : c'est la réponse générale à un objet
qu'un mod absent ne fournit pas, et elle évite qu'un Pokémon prévu avec un objet se batte les
mains vides. Toutes les raisons de refus sont loguées dans `resolveItem`, une par cas.

### Les Pokémon Alpha

La ligne `Alpha: Yes` d'une équipe fait de ce Pokémon un Alpha de Cobblemon 1.8. Elle est à
nous, écrite dans la forme de celles de Showdown comme `Aspects:` et `Fallback Item:`.

Points à ne pas redécouvrir :

- **`alpha` est une propriété de Cobblemon, pas un aspect.** `PokemonProperties.parse` connaît
  les clés `alpha` et `is_alpha` et les lit avec le même `parseBooleanProperty` que `shiny`. La
  ligne passe donc par la chaîne de propriétés ; l'écrire dans `Aspects:` ne marcherait pas,
  `appendAspect` refusant une clé qu'aucune caractéristique d'espèce ne déclare.
- **`Pokemon.setAlpha` ne touche ni aux capacités, ni aux stats, ni au niveau.** Il pose le
  drapeau, échange la marque `alpha`, règle le `scaleModifier` et rappelle `updateAspects()`.
  L'équipe qu'un pack a écrite lui survit intacte - ce qui compte, parce que le reste de ce que
  le changelog annonce pour un Alpha (« connaît toujours une capacité de CT », « s'adapte pour
  être plus fort que ton équipe ») appartient au chemin d'**apparition sauvage**, pas à ce
  setter. Un Alpha de dresseur est donc plus gros et marqué, rien de plus.
- **Le Battle Phone le montre sans rien coder.** La fiche d'équipe passe par `create()`, donc
  l'aspect et l'échelle arrivent avec, comme pour un chromatique ou une forme régionale.
- **`readFlag` avertit au lieu de laisser tomber.** `Shiny:` sort d'un export Showdown, qui
  n'écrit jamais que `Yes` ; `Alpha:` s'écrit à la main, sans export à copier, et un drapeau
  ignoré en silence est exactement ce que le reste du parseur passe sa longueur à éviter. `true`
  est accepté à côté de `yes` pour la même raison. Les deux lignes partagent le helper.

### Les dialogues

Un clic droit sur un dresseur n'ouvre plus le combat : il ouvre la boîte de dialogue de
Cobblemon, celle que leur NPC `standard` utilise via `cobblemon:npc-example`. Le dresseur
salue, le joueur choisit Combattre ou Annuler, et le dresseur dit son mot une fois le combat
fini. Les six `messages` d'un dresseur (`greeting`, `start`, `decline`, `win`, `lose`, `hit`)
passent tous par là ; plus rien de tout ça n'est envoyé au chat.

Le `Dialogue` est **monté en Kotlin, par joueur et par interaction**, pas lu depuis un
`data/<ns>/dialogues/`. Deux raisons, et aucune des deux ne se contourne en MoLang : les
répliques vivent dans le fichier du dresseur, à côté de son équipe, et les boutons dépendent
d'un état serveur - revanche, `requires`, équipe K.O. - qu'une expression de dialogue ne sait
pas interroger. Le mod ne livre donc **aucun asset de dialogue**.

Le partage est le même qu'avant : `TrainerBattleInteraction` garde les règles (`refusal`,
`startBattle`), `TrainerDialogue` ne fait que les mettre en scène. La boîte n'affiche jamais
autre chose que ce que `refusal` a déjà décidé.

Points à ne pas redécouvrir :

- **Rien n'a besoin d'être enregistré côté client.** `DialogueOpenedPacket` sérialise la *page*
  regardée - texte, options, portrait -, pas une référence vers un dialogue du registre. Une
  boîte montée sur le serveur arrive donc sur un client Cobblemon nu exactement comme les leurs.
- **`DialogueManager.startDialogue(player, npc, dialogue)`** est la bonne des trois surcharges :
  c'est elle qui pose `q.npc` dans le runtime et le `npc` sur l'`ActiveDialogue` - ce dernier
  étant ce que lit `isTalking`.
- **Le portrait est tiré de l'entité** (`ReferenceDialogueFaceProvider(npc.id, …)`), donc un
  dresseur supprimé pendant que la boîte est ouverte laisse un cadre vide. C'est toute la raison
  du `!TrainerDialogue.isTalking(...)` dans le tick de `TrainerCalls` : un dresseur appelé ne
  rentre pas tant que son appelant lit. Le garde ne fait que reporter - fermer la boîte, ou se
  déconnecter, le lève au passage suivant.
- **`PokemonBattle.end()` tourne avant que `BATTLE_VICTORY` soit émis.** Les `onEndHandlers`
  s'exécutent donc avant que la boîte d'adieu existe : inutile d'essayer de les enchaîner, c'est
  le garde ci-dessus qui répond, pas un `CompletableFuture` accroché à la fin de combat.
- **Les listes de Cobblemon sont des `MutableList`.** `DialoguePage.lines` et
  `DialogueOptionSetInput.options` refusent un `listOf` : `mapTo(mutableListOf<DialogueText>())`
  et `mutableListOf`. L'erreur du compilateur ne dit pas que c'est une question de variance.
- **Un message absent ne fait pas une page vide, il retire une étape.** Sans `start`, le
  bouton Combattre lance le combat lui-même ; sans `decline`, Annuler ferme la boîte. Une page
  n'existe que si un pack a quelque chose à y mettre.
- **Le mot de la fin est dit à chaque joueur, pas diffusé.** Une boîte appartient à qui la
  regarde, donc `win` va aux gagnants et `lose` aux autres, là où l'ancien message de chat
  disait la même chose à tout le monde.
- **La boîte d'adieu attend une seconde.** Sans ça elle s'ouvre par-dessus l'interface de combat
  qui affiche encore le résultat. Ce délai tient dans les cinq secondes que `TrainerCalls`
  laisse à un dresseur appelé avant de le renvoyer.
- **Un joueur déjà en combat ne reçoit pas de boîte** : `interact` va droit à `startBattle`, dont
  l'erreur Cobblemon dit mieux pourquoi rien ne se passe qu'un dialogue par-dessus le combat.
- **Échapper depuis la page `accept` lance quand même le combat.** Le défi est accepté à ce
  moment-là ; l'échappatoire, c'est le bouton Annuler de la page d'avant.
- **`decline` répond au bouton Annuler, pas à Échap.** Un pack qui écrit un mot pour qui
  refuse s'adresse à un joueur qui a répondu, pas à un joueur qui veut sortir de la boîte -
  retenir ce dernier une page de plus est exactement ce qu'Échap ne doit pas faire. La page
  `greeting` garde donc l'action d'échappement par défaut, qui ferme.
- **Les libellés des boutons sont au mod, jamais au pack** (`dialogue.option.*`). Un pack qui
  renommerait « Combattre » ferait un bouton dont personne ne peut deviner l'effet.

### Fin de combat

Cobblemon n'expose **aucun** événement « combat terminé » : `BATTLE_VICTORY` et
`BATTLE_FLED` ne couvrent que deux sorties sur quatre, et `/stopbattle` comme un abandon
n'en déclenchent aucune. Le seul point de passage commun est
`PokemonBattle.end()` → `BattleRegistry.closeBattle` → `battle.onEndHandlers`. C'est donc
là qu'est coupée la musique, via un handler ajouté à `BATTLE_STARTED_POST`. Ne pas revenir
à un abonnement par type de fin : c'est ce qui laissait la musique tourner après un
`/stopbattle`.

Un dresseur qui meurt ou disparaît pendant un combat laisserait le joueur enfermé face à un
acteur sans entité. `ServerLivingEntityEvents.AFTER_DEATH` et
`ServerEntityEvents.ENTITY_UNLOAD` (filtré sur `removalReason.shouldDestroy()`, pour qu'un
déchargement de chunk ne compte pas) appellent `battle.stop()` sur les `npc.battleIds`. Les
deux se déclenchent pour un même dresseur tué, c'est voulu : le combat déjà fermé n'est plus
dans le registre, donc l'opération est idempotente. Le filtre `TrainerRegistry.findByAspects`
évite de toucher aux NPC qui ne viennent pas du mod.

Un joueur qui s'éloigne, lui, n'était rattrapé par personne : `PokemonBattle.tick` n'appelle
son `checkFlee` que `if (isPvW)`, donc **un combat contre un NPC n'est jamais mesuré** et le
joueur restait enfermé dedans à l'autre bout du monde - le bug #36. `TrainerBattleRange`
transcrit ce `checkFlee` pour nos combats : la distance est le `defaultFleeDistance` de la
config Cobblemon, celle-là même que `BattleBuilder.pve` donne à un Pokémon sauvage, et elle
se mesure du dresseur au joueur le plus proche.

**Cobblemon 1.8 n'y a rien changé** : `checkFlee` est identique au bytecode près, et son appel
dans `tick` est toujours sous le `isPvW`. Le `BattleFleeAttemptEvent` que la version ajoute part
de `checkFleeAttempt`, qui concerne la fuite d'un combat sauvage, pas la distance - il ne
remplace pas `TrainerBattleRange`, et s'abonner dessus ne donnerait rien pour un combat de
dresseur, qui ne l'atteint jamais.

Points à ne pas redécouvrir :

- **Le tick est celui du serveur, pas celui du combat**, et il est conditionné aux
  `dispatches` comme celui de Cobblemon : couper un combat au milieu de sa file d'actions,
  c'est poser un `>forcetie` sur un combat qui parlait encore.
- **Un joueur dans une autre dimension compte comme parti**, faute d'être à une distance
  quelconque du dresseur. C'est le comportement de `checkFlee`, dont le filtre de niveau
  élimine simplement l'entité.
- **La position du dresseur est lue même une fois l'entité retirée**, et c'est justement le
  cas que ça répare : un chunk déchargé ne passe pas le `removalReason.shouldDestroy()`
  ci-dessus, donc un dresseur déchargé n'arrêtait pas son propre combat. Sa dernière
  position connue est la bonne : la question est de savoir si le joueur est loin de là où le
  dresseur se tenait.
- **Les joueurs sont relus sur les acteurs, pas sur `battle.players`.** Cette liste est figée
  à la construction du combat, donc elle garde le `ServerPlayer` qu'une reconnexion a
  remplacé ; `PlayerBattleActor.entity` refait la recherche par UUID à chaque appel.
- **Les combats sont arrêtés hors de l'itération** : `stop()` déclenche les `onEndHandlers`,
  dont l'un revient effacer l'entrée de la map qu'on est en train de parcourir.

### Livrer un pack

Trois voies, toutes prises en charge et **laissées au choix de l'auteur du pack** - ne pas en
privilégier une dans la doc, sauf à dire que `mods/` est la seule qui charge les deux moitiés.

| Voie | Emplacement | Formats | Charge | Fichier requis |
| --- | --- | --- | --- | --- |
| Dossier des mods | `mods/` | dossier, `.zip`, `.jar` | `data/` et `assets/` | `pack.mcmeta` |
| Datapack | `<monde>/datapacks/` | dossier, `.zip`, `.jar` | `data/` | `pack.mcmeta` |
| Resource pack | `resourcepacks/` | dossier, `.zip`, `.jar` | `assets/` | `pack.mcmeta` |

`ModsFolderPackSource` est ce qui rend la première ligne vraie **sans `fabric.mod.json`** :
une `RepositorySource` qui balaie le dossier des mods et expose ce qu'elle y trouve sous les
deux `PackType`. Sans elle, Fabric ne regarde que les jars portant un `fabric.mod.json` et
saute les autres en silence (`ModDiscoverer$ModScanTask.computeJarFile` renvoie `null`, rien
n'est logué) - c'était la cause d'un pack « qui ne se charge pas » sans le moindre message.

Elle est branchée par deux mixins, parce qu'il n'existe aucune API pour ajouter une source
après construction :

- `PackRepositoryMixin` (commun) - `@Inject` en fin de `<init>`, réécrit le champ `sources`.
  Un `ServerPacksSource` dans la liste identifie un dépôt de données ; couvrir le constructeur
  plutôt que ses appelants attrape d'un coup le serveur dédié, le serveur intégré et l'écran
  de création de monde.
- `client.MinecraftMixin` (client) - `@ModifyArg` sur le tableau varargs du constructeur de
  `Minecraft`. Déclaré dans le tableau `client` du mixins.json, pas dans `mixins` : il cible
  une classe client et ferait échouer le chargement sur un serveur dédié. Le dépôt client est
  identifié par construction, ce qui évite de nommer `ClientPackSource` dans un mixin commun.

Points à ne pas redécouvrir :

- **`PackSelectionConfig.required` doit être `true` côté ressources, `false` côté données.**
  `Minecraft.reloadResourcePacks` passe par `PackRepository.reload()`, dont `rebuildSelected`
  ne réinsère que les packs *required* : un pack seulement « ajoutable automatiquement » y
  serait découvert puis retiré de la sélection au premier F3+T. Côté données au contraire,
  `MinecraftServer.configurePackRepository` lit `PackSource.shouldAddAutomatically`, ce qui
  active le pack tout en laissant `/datapack disable` utilisable.
- **Les archives portant un `fabric.mod.json` sont ignorées** par cette source : Fabric les
  charge lui-même et les expose déjà sous les deux types (`ModResourcePackCreator` de
  `fabric-resource-loader-v0`). Les ramasser ici les enregistrerait deux fois.
- **Un pack sans contenu pour le type demandé est écarté** (`getNamespaces(packType)` vide),
  pour qu'un pack de données seules n'apparaisse pas dans l'écran des resource packs.
- Le dossier des mods vient de `-Dfabric.modsFolder` sinon de `gameDir/mods`, et le
  `DirectoryValidator` de `allowed_symlinks.txt`, comme vanilla.

**Le format d'archive n'élargit pas ce qu'un *emplacement* charge.** Le dossier `datapacks/`
d'un monde est un `FolderRepositorySource` en `PackType.SERVER_DATA` uniquement : un `assets/`
posé là n'est jamais lu, `.jar` ou pas. `PackDetectorMixin` fait accepter le `.jar` comme
conteneur, il ne change pas le `PackType` de la source.

Ne pas essayer de brancher le dossier d'un monde sur le gestionnaire de ressources client :
ça a été écrit une fois puis retiré. C'était faisable (une `RepositorySource` alimentée par
`ServerLifecycleEvents`), mais ça ne marche qu'en solo - sur un serveur le client n'a pas le
fichier - donc un pack se comporterait différemment en solo et en multi. `mods/` n'a pas ce
défaut : chaque côté lit son propre dossier.

`pack_format` diffère par type en 1.21.1 : 48 côté données, 34 côté ressources. Une archive
qui sert des deux côtés déclare `supported_formats` en intervalle, sinon l'écran des resource
packs l'affiche comme incompatible. C'est ce que fait `examples/cobblemonrlm/pack.mcmeta`.

### Mixins

`ExampleMixin` est le stub du template Fabric, sans effet.

`client.ClientLevelMixin` rend le bloc de dresseur visible quand on tient son item ; il est
décrit sous « Le bloc de dresseur ». `client.MusicManagerMixin` retient la musique de fond du
jeu pendant un combat ; il est décrit sous « Musique de combat », n'a aucun `@Shadow` et tient
en un `@Inject(HEAD, cancellable)`. Comme `client.MinecraftMixin` les deux sont déclarés dans
le tableau `client` du mixins.json : une classe client dans `mixins` ferait échouer le
chargement sur un serveur dédié.

`client.PosableModelMixin` dessine la tenue d'un dresseur à la queue de `PosableModel.render`,
seul instant où les os portent encore la pose dessinée ; il est décrit sous « La tenue d'un
dresseur ». Comme les trois ci-dessus il est déclaré dans le tableau `client` du mixins.json.

`client.PosableStateMixin` fait gagner le gabarit qu'un skin `texture` déclare (aspect
`trainer_rig:`) sur les `model-*` arrivés avec l'entité, pour qu'un skin fin ne soit jamais
dessiné sur la géométrie de Steve. `client.BattleMusicHandlerMixin` ignore un `BattleMusicPacket`
tant qu'un thème de dresseur joue. Cobblemon 1.8.4 n'envoie toujours ce paquet nulle part (voir
« Musique de combat ») : c'est un garde contre ce qui l'enverrait d'ailleurs. Les deux sont
déclarés dans le tableau `client`.

`client.NPCRendererMixin` laisse un resource pack du client surcharger le skin d'un dresseur,
sur `NPCRenderer.getTextureLocation` ; il est décrit sous « Skins ». C'est la seule couture
nécessaire pour le monde : `NPCRenderer.scale` rappelle cette méthode et pose sa réponse dans
le `RenderContext`. Déclaré dans le tableau `client` comme les quatre ci-dessus. Contrairement
à `AIBattleActorMixin`, son descripteur nomme `ResourceLocation`, que Loom remappe - à
revérifier dans le jar construit après un changement.

`AIBattleActorMixin` remplace l'IA de combat des dresseurs du mod par `TrainerBattleAI` (voir
« L'IA de combat »). Le constructeur de `NPCBattleActor` prend pourtant l'IA en paramètre -
`StrongBattleAI(skill)` n'en est que la valeur par défaut - mais `BattleBuilder.pvn` ne l'expose
pas, et bâtir le combat nous-mêmes voudrait dire réécrire toutes les vérifications et tous les
messages d'erreur que `pvn` renvoie au joueur. Le remplacement se fait à la première demande de
décision plutôt que dans un constructeur : le champ vit sur `AIBattleActor` alors que l'identité
du dresseur vit sur le `NPCBattleActor` en dessous, et à `AIBattleActor.<init>` la sous-classe
n'a pas encore posé son `npc`. Le filtre est l'aspect `trainer_id:`, donc un pack tiers qui
utilise le mod comme API en profite sans rien déclarer. Comme il vise une classe Cobblemon et non
une classe Minecraft, Loom ne remappe rien : la cible reste `onChoiceRequested` dans le jar.

`MobAccessor` ouvre `Mob.goalSelector`, `protected` et donc hors de portée de qui n'est pas un
mob. Son unique client est `TrainerGaze` (voir « Le regard des dresseurs »). Vérifié dans le jar
construit : la cible est bien passée en intermediary (`Mob` → `class_1308`, `goalSelector` →
`field_6201`).

`PackDetectorMixin` fait accepter les archives `.jar` à
`PackDetector.detectPackResources`, unique endroit où Minecraft filtre sur `.zip` - tout le
reste de la chaîne marche déjà, `FilePackResources` ouvrant le fichier avec `ZipFile`, qui se
moque de l'extension. `PackDetector` étant partagé par toutes les sources sur dossier, ça
vaut pour `datapacks/` comme pour `resourcepacks/`, ce qui est le but : un auteur qui a
construit un `.jar` pour `mods/` peut le déposer tel quel aux deux autres emplacements sans
réempaqueter en `.zip`.

**Pas de `@Redirect` dans le mod**, `PackDetectorMixin` est un `@WrapOperation`. Compilé contre
Mixin 0.17, un `@Redirect` écrit son `at` en tableau, et MixinExtras jusqu'à 0.5.4 (Fabric
Loader 0.19.3) le lit comme une annotation seule : `ClassCastException` au chargement de la
classe visée, donc crash au démarrage (issue #107). D'où aussi `fabricloader >=0.19.5`.
MixinExtras n'est qu'en `compileOnly` dans `common` : les deux loaders le fournissent.

Loom remappe les mixins statiquement (pas de refmap dans le jar) : après un changement,
vérifier dans `fabric/build/libs/*.jar` que la cible est bien passée en intermediary
(`detectPackResources` → `method_52441`, `PackDetector` → `class_8621` ;
`getMarkerParticleTarget` → `method_35752` ; `MusicManager` → `class_1142`, `tick` →
`method_18669`).

### Formes et aspects

Une forme Cobblemon n'est pas une espèce : c'est la même espèce portant d'autres **aspects**,
et `Pokemon.updateForm()` choisit la forme via `Species.getForm(aspects)`. La ligne
`Aspects:` du format d'équipe les déclare, et `ShowdownTeamParser` les réinjecte dans la
chaîne de propriétés (`rlm=true`, ou `appliance=wash` tel quel pour une caractéristique à
choix) - la même syntaxe que `/pokespawn`, donc testable en jeu.

Points à ne pas redécouvrir :

- **Passer par les propriétés est la seule voie qui tient.** `PokemonProperties.form` est
  écrasé : `commonApply` pose la forme puis appelle `updateAspects()`, qui la recalcule
  depuis les aspects. Et `PokemonProperties.aspects` n'est jamais appliqué, il ne sert qu'à
  `matches`. Seules les caractéristiques d'espèce produisent des aspects durables.
- **L'aspect d'une forme n'est pas toujours le nom de sa propriété.** Rotom-Lavage a
  l'aspect `wash-appliance`, produit par la caractéristique à choix `appliance` réglée sur
  `wash` : impossible de dériver la propriété depuis l'aspect sans lire l'`aspectFormat` du
  fournisseur. D'où le passe-plat pour les valeurs contenant `=`.
- **Un aspect inconnu est validé ici, pas par Cobblemon.** `PokemonProperties.parse` jette
  sans un mot une clé qu'aucune caractéristique ne déclare. La liste vient de
  `CustomPokemonProperty.properties`, que `SpeciesFeatures.reload` alimente avec chaque
  fournisseur qui est un `CustomPokemonPropertyType` - donc peuplée par les datapacks, et
  seulement consultable une fois le serveur chargé (l'équipe est construite à l'apparition
  du dresseur, c'est bon).

## L'éditeur web

`web/` est un **site statique** publié sur GitHub Pages par `.github/workflows/pages.yml` :
on y écrit un dresseur, une intro, un `category.json` et un advancement, on y dépose les
musiques, les skins et les images d'intro, on y traduit les textes, et on télécharge le pack
entier. Aucun build, aucun `package.json` - des `<script>` dans l'ordre, ce qui rend
`web/index.html` ouvrable directement depuis le disque. Sa propre doc est dans
`web/README.md` ; celle destinée aux joueurs reste `docs/`, que l'éditeur ne remplace pas.

Points à ne pas redécouvrir :

- **`web/js/schema.js` est la seule description des champs**, labels FR et EN compris.
  `LAYER_COMMON` y est la concaténation de `LAYER_PLACE`, `LAYER_TIME` et `LAYER_SOUND` : les
  mêmes champs, découpés pour qu'une carte de calque se lise où / quoi / quand plutôt que de
  poser neuf lignes sans rapport à la suite.
  Ajouter un champ au mod, c'est ajouter une ligne au tableau de `docs/DATAPACK.md` et une
  entrée ici - jamais un formulaire écrit à la main quelque part. Les libellés vivent à côté
  du champ qu'ils décrivent pour la même raison que le `Check` de `TrainerPlace` : un nom
  affiché rangé ailleurs finit par désigner autre chose.
- **`web/js/preview.js` est `BattleIntroScreen.kt` transcrit**, courbes (`IntroMotion.kt`) et
  entrées comprises,
  et dessine sur un canvas de 640 × 360 - la taille de référence, donc `uiScale` vaut 1 et les
  ancres tombent où le jeu les met. Toucher au séquencement de l'écran, c'est toucher aux
  deux. Ce qui ne peut pas suivre est le modèle 3D : une `figure` y est le skin à plat, comme
  le repli du mod lui-même, et un calque `pokemon` une case marquée.
- **`web/js/stage.js` rend cet aperçu manipulable** - on clique un calque, on le glisse, on
  tire un coin - et c'est la seule chose de l'éditeur que le mod n'a pas. Trois points s'y
  décident :
  - **On ne place que dans la vue « mise en page »**, qui dessine chaque calque là où il se
    pose, à pleine force, quel que soit le tick (`Preview.frame`, option `layout`). L'autre vue
    est l'animation, et elle est en lecture seule : une entrée **interpole** la position d'un
    calque, donc un pixel de souris n'y serait pas un pixel de décalage, mais un pixel
    multiplié par l'avancement de l'entrée.
  - **Ce qu'on saisit vient de `Preview.extent`**, qui répond la vraie boîte d'un calque et
    n'est pas `span`, lequel répond à une autre question - de combien un calque part hors de
    l'écran. Les fusionner ferait manquer les poignées d'un calque sur deux.
  - **Changer d'ancre ne déplace pas le calque** : `reanchor` re-base le décalage sur le
    nouveau coin, et le trait pointillé de l'ancre au calque est ce qui rend la notion visible.
    Une ancre qui téléporterait serait un piège plutôt qu'un réglage.
  - **Rien de la sélection ne fait bouger la page.** Les cartes de calque défilent dans leur
    propre panneau (`.layer-list`), et c'est ce qui permet d'amener la carte choisie sous les
    yeux sans emporter le reste : `scrollIntoView` fait défiler **tous** les ancêtres
    scrollables, document compris, donc choisir un calque sur le canvas envoyait la page vers
    sa carte et sortait le canvas de l'écran - au moment précis où on le regarde. Même piège
    avec `focus()`, qui fait défiler jusqu'à l'élément visé si on ne lui passe pas
    `preventScroll`. L'aperçu et la chronologie sont `sticky` à côté, et c'est tout l'intérêt.
- **Rien de `web/assets/` n'est commité.** `web/sync-assets.sh` va chercher dans le dépôt les
  logo et l'icône du mod (`assets/logo_old.png` et l'icône de `fabric.mod.json`, donc la page ne
  peut pas porter un logo périmé), les
  textures d'intro, les huit intros livrées et les dresseurs d'exemple ; le workflow rejoue le
  script à la publication. C'est ce qui fait qu'un modèle de l'éditeur ne peut pas décrire une
  version du mod qui n'existe plus, et pourquoi le menu des modèles est la seule chose qui ne
  marche pas en `file://` - un `fetch` y est refusé.
- **Les musiques proposées sortent du `sounds.json` du mod**, jamais d'une liste écrite dans
  `app.js` : une seule des cinq pistes livrées était offerte, précisément parce qu'une telle
  liste existait et n'avait pas suivi. Le même script en écrit `web/js/shipped.js`, et **ce
  fichier-là est commité**, contrairement à tout `web/assets/` : un `<script>` se charge depuis
  le disque, là où un `fetch` est refusé, et une première version passée par `fetch` laissait
  le menu vide chez qui ouvre `index.html` sans serveur - c'est-à-dire le montage qu'un auteur
  essaie en premier. Le script échoue bruyamment s'il ne lit aucune clé, plutôt que d'écrire
  une liste vide.
- **L'éditeur n'écrit que ce qui diffère du défaut.** Le mod remplit les siens ; les réécrire
  ferait du bruit dans le fichier d'un auteur et un second endroit où le défaut vit. `null`
  est l'exception, c'est un choix (`battle.music` muet), pas une absence.
- **La catégorie d'un dresseur est un menu sur son chemin, pas un champ à lui.** Le dossier
  *est* la catégorie (voir « Catégories »), donc le menu et le champ de chemin éditent une
  seule chaîne et restent d'accord : un second champ `category` dans le fichier serait une
  deuxième vérité sur où vit un dresseur, exactement ce que le format évite. La liste vient de
  l'arborescence - les `category.json` du pack et les dossiers que ses dresseurs occupent -,
  jamais d'une déclaration, et on n'y crée pas de catégorie : un dossier vide n'en est pas une
  tant que rien n'y est rangé.
- **Un champ qui nomme une ressource en propose un menu, alimenté par `SOURCES`.** Une seule
  liste par type d'ID, lue par les deux consommateurs - la datalist derrière le champ et le
  menu devant lui : un menu qui connaîtrait une musique dont les suggestions n'ont jamais
  entendu parler ferait deux réponses à une question, et c'est comme ça que l'une des deux
  finit fausse. Le menu et le champ éditent la même valeur ; un ID que le menu ne connaît pas
  sélectionne « saisi à la main » au lieu d'être réécrit. Un menu vide n'est pas dessiné - la
  `value` d'un skin ne propose les images du pack que si le `type` à côté dit `texture`, et
  changer ce type redessine le champ.
- **Une ressource n'est jamais nommée à la main.** `web/js/assets.js` tient les quatre types de
  fichiers d'un pack (musique, son d'intro, skin, texture d'intro) et, pour chacun, **sa place
  dans l'archive et la référence qu'un dresseur écrit sortent du même endroit** - c'est la seule
  façon qu'ils ne se contredisent pas, comme le `Check` de `TrainerPlace`. Le `sounds.json` est
  donc **écrit**, jamais saisi, avec `stream` vrai pour une musique et faux pour un impact.
- **Importer une archive remplace le pack en cours, importer un `.json` ne le remplace pas.**
  Un `.zip` ou un `.jar` est un pack entier : fondu dans celui qui est ouvert, les deux
  partageraient un namespace et leurs fichiers répondraient à des ID qu'aucun des deux auteurs
  n'a écrits. Un `.json` seul est un fichier, donc il entre dans le pack ouvert. Le
  remplacement est confirmé avant que quoi que ce soit soit effacé, et la question dit ce qui
  est en jeu - les octets ne vivent que dans ce navigateur. Une sélection multiple n'est
  demandée qu'**une fois** : vider entre deux archives d'un même import ferait manger la
  première par la seconde.
- **L'éditeur ne crée rien à l'arrivée, et ne perd rien à un rafraîchissement.** Un pack neuf
  est vide - un dresseur d'exemple posé d'office est un fichier à supprimer avant de
  commencer, et il apprend le contraire de ce qu'un pack neuf contient. Ce qui est gardé l'est
  sous **deux clés** : `ct-pack` pour le document, `ct-view` pour l'endroit où on en était -
  fichier ouvert, onglet, calque sélectionné, vue de l'aperçu. Une vue n'appartient pas à un
  pack et ne doit jamais voyager dedans, d'où la seconde clé. Seul `hidden` n'est pas gardé :
  un calque invisible pour une raison que personne ne se rappelle est un piège, pas une
  session restaurée.
- **Les octets vivent dans IndexedDB, les métadonnées dans le `localStorage`.** Une piste de
  trois mégaoctets ne tient pas dans le second, et le pack a besoin de savoir ce qu'il porte
  sans ouvrir le premier. Un `Pack.clear()` vide bien les deux.
- **`.zip` et `.jar` ne sont pas deux emballages du même pack.** Le `.jar` porte un
  `fabric.mod.json`, donc Fabric le charge lui-même et refuse de démarrer sans le mod - et il ne
  va que dans `mods/`. Le `.zip` n'en porte pas, donc `ModsFolderPackSource` le ramasse et il se
  charge aussi depuis `datapacks/` et `resourcepacks/`. Les mélanger - un `.zip` avec un
  `fabric.mod.json` - fait un pack que **personne** ne charge (voir « Livrer un pack »), d'où un
  seul réglage qui décide des deux.
- **Les traductions sont une table, pas un fichier.** L'éditeur relève les clés que les fichiers
  du pack nomment vraiment, et « Clés de traduction » fait le mouvement inverse : les phrases
  d'un dresseur deviennent des clés `trainer.<ns>.<chemin>.<champ>` et les phrases partent dans
  la première langue. Une clé sans texte est signalée, parce que Minecraft l'affiche telle
  quelle.
- **Il ne valide ni espèce, ni capacité, ni objet** : ces registres sont dans le jeu, pas dans
  un navigateur. `web/js/validate.js` ne dit que ce qui se vérifie sans eux - et surtout ce
  que Gson laisse tomber en silence, d'où son existence : un `dynamax` écrit à la place de
  `max`, une récompense sans namespace, un `arrival` sans condition de lieu.
- **Deux services extérieurs, et un seul compte** : `crafthead.net` pour l'image d'un skin -
  l'API Mojang refuse le navigateur (CORS) - et `cdnjs` pour JSZip. Les deux sont des aperçus
  ou de l'emballage : l'éditeur reste utilisable sans, le skin devenant une silhouette.
- **Pages doit être réglé sur « GitHub Actions »** dans les paramètres du dépôt, sinon le
  workflow se termine vert sans rien publier.
- **L'URL du site est écrite dans six pages** - `README.md`, `MODRINTH.md`, `docs/README.md`,
  `docs/DATAPACK.md`, `docs/INTROS.md` et leurs versions anglaises. La déplacer, c'est les
  reprendre toutes.

## Publication

`.github/workflows/release.yml` se déclenche à la **publication d'une release GitHub** :
il construit les jars Fabric et NeoForge, puis lance les publications indépendantes pour
Modrinth, CurseForge et les assets GitHub. Modrinth passe par les tâches `publishMods` propres
à chaque loader (`me.modmuss50.mod-publish-plugin`).
CurseForge passe par `.github/scripts/publish-curseforge.sh`, qui envoie le jar à l'API d'upload
avec `gameVersionNames` (`1.21.1`, `Fabric`) et les trois dépendances requises. L'ancien essai
par le plugin a été retiré après `Invalid game version ID: 11779 belongs to an invalid
dependency` : au moins un des tags numériques ajoutés par le plugin était refusé. Les jobs ne
dépendent que du build : l'échec d'une plateforme n'empêche pas l'autre ni les assets GitHub.
`CURSEFORGE_TOKEN` et `MODRINTH_TOKEN` sont deux secrets distincts ; `curseforge_id` est l'ID
numérique du projet. Pour une publication partiellement échouée, relancer seulement les jobs
échoués évite de créer un doublon sur la plateforme où la version existe déjà.

Le jar remappé Fabric vient de `fabric/build/libs/`, celui de NeoForge de
`neoforge/build/libs/`. `verify-release.py` vérifie leurs versions,
ses points d'entrée, ses services, ses mixins et les ressources partagées avant publication.
Ils sont placés avec le pack dans `build/release/` : chaque job télécharge cet artefact
unique et vérifie `SHA256SUMS`. Modrinth reçoit `-Prelease_file=<chemin>` pour éviter une
seconde compilation ; CurseForge reçoit `RELEASE_FILE` et `LOADER`. Son mode `DRY_RUN=true`
écrit les métadonnées dans `build/mod-publish/curseforge-<loader>.json` sans jeton ni envoi.

Pour couper une release : publier une release GitHub dont le tag est `v<version>`. Rien à
bumper avant. Le corps de la release devient le changelog partout, et la case *pre-release*
choisit entre `stable` et `beta` (`alpha` si le tag contient `alpha`).

**Le tag fait foi pour la version.** Le workflow le passe en `-Pversion`, ce qui alimente
`project.version`, donc le nom du jar, le `${version}` que `processResources` injecte dans
`fabric.mod.json`, et le numéro de version publié. Le `version=` de
`gradle.properties` n'est plus qu'un défaut pour les builds locaux : il n'a pas besoin de
suivre, et rien ne le vérifie. Le seul garde-fou est que le tag doit ressembler à un numéro
(`1.2.3`, avec ou sans `v`), sinon le jar s'appellerait d'après une étiquette du genre
`latest`.

Points à ne pas redécouvrir :

- **La description Modrinth est `MODRINTH.md`**, poussée par le workflow à chaque release :
  la page ne peut donc pas décrire un build antérieur, et elle se relit en pull request comme
  le reste. `mod-publish-plugin` ne sait que créer des *versions* - le projet lui-même se
  modifie par `PATCH /v2/project/<id>`, avec le jeton en `Authorization` **sans** `Bearer`, et
  une réussite répond `204` sans corps. L'étape est **la dernière** du workflow : une
  description refusée ne doit pas coûter à la release ses assets, et le run rouge dit quoi
  rejouer. Un lien relatif dans ce fichier serait mort sur Modrinth - tout y est en URL
  absolue.
- **La version publiée déclare son environnement**, `environment = CLIENT_AND_SERVER` dans le
  bloc `modrinth`. Modrinth exige une métadonnée d'environnement exacte (règle 5.1 des Content
  Rules) et rejette le projet en modération sans elle ; depuis mod-publish-plugin 2.1.0 ça se
  règle dans le build, plus dans les réglages de version du site. Le mod est requis des deux
  côtés : les garde-fous `ServerPlayNetworking.canSend` des deux écrans sont un message poli
  pour un client qui ne l'a pas, pas une configuration supportée.
- **Le slug Modrinth est `cobblemon-trainers-rerebleue`.** `cobblemon-trainers` appartient déjà
  à un autre projet, et la modération refuse un slug qui ne correspond pas au nom du projet.
  Le `modrinth_id` de `gradle.properties` est l'ID du projet, immuable : il ne suit pas le slug.
  Le seul endroit du dépôt qui nomme le slug est le lien de `MODRINTH.md`.
- **Le job Modrinth exige `MODRINTH_TOKEN` avant d'appeler `publishMods`.** Sans jeton,
  `publishMods` bascule en `dryRun` et le job finirait vert sans rien publier. Le job CurseForge
  exige `CURSEFORGE_TOKEN` séparément.
- **Un numéro de version déjà publié sur Modrinth est refusé (409).** Une release qui échoue
  après l'upload Modrinth ne se rejoue pas sur le même tag : reprendre sur le suivant, ou
  supprimer la version depuis le tableau de bord.
- **Les dépendances Modrinth sont épinglées à la version exacte du build**, lue depuis
  `gradle.properties` (`cobblemon_version`, `fabric_api_version`, `fabric_kotlin_version`) :
  changer une version de build déplace la contrainte publiée avec elle. Modrinth accepte un ID
  de version ou un numéro, et refuse la publication si le motif ne correspond pas à exactement
  une version - une faute de frappe échoue bruyamment.
- **La release GitHub existe déjà** quand le workflow tourne. Le publisher `github` du plugin
  ne sait que *créer* une release, jamais alimenter une release existante (sauf via l'option
  `parent`, réservée aux sous-projets) : les assets passent donc par `gh release upload`.
- **Par défaut, `file` pointe sur `remapJar`, pas `jar`.** En CI, `release_file` désigne sa copie
  déjà construite et vérifiée. Le second garde les mappings nommés et planterait
  hors environnement de développement. `RemapJarTask` dérive de `org.gradle.jvm.tasks.Jar`, pas
  de `org.gradle.api.tasks.bundling.Jar` - `tasks.named<Jar>(…)` échoue avec l'import par défaut
  du Kotlin DSL.
- **Dans le bloc `publishMods`, `version` est la propriété de l'extension**, pas celle du projet :
  l'interpoler donne sa description Gradle. D'où le `modVersion` capturé au-dessus.
- Sans jeton, `publishMods` bascule en `dryRun` et écrit dans `fabric/build/mod-publish/` - c'est ce qui
  rend `./gradlew publishMods` sûr en local.

### Le pack d'exemple dans la release

`exampleDatapack` zippe `examples/cobblemonrlm` en `exemple_trainer_datapack.zip`, publié à côté
du jar. Il reste **hors du jar** : tout ce qui est sous `data/` dans le jar est un datapack que le
jeu charge pour tout le monde, donc l'embarquer ferait apparaître les dresseurs `cobblemonrlm:`
dans des mondes qui n'ont rien demandé.

Le zip **exclut `fabric.mod.json`**. Ce fichier n'existe que pour permettre de construire le
dossier en `.jar` que Fabric charge, et il nuit à un `.zip` : Fabric ignore les archives qui ne
sont pas des `.jar`, tandis que `ModsFolderPackSource` saute tout ce qui porte des métadonnées de
mod - le pack ne se chargerait donc de nulle part. Sans lui, le même zip marche dans `mods/`,
`datapacks/` et `resourcepacks/`. `copyExamplePack` retire le même fichier pour la même raison
(voir « Commandes ») : c'est la seule exclusion que les deux tâches partagent, et la seule qui
décide si le pack se charge.

## Limites connues

`ShowdownTeamParser` ne traduit pas le suffixe de forme des exports Showdown
(`Raichu-Alola`, `Rotom-Wash`) : rien ne le distingue d'une espèce dont le nom contient un
tiret (`Ho-Oh`, `Porygon-Z`, `Jangmo-o`) sans interroger le registre des espèces, et le
suffixe ne donne de toute façon pas la propriété d'une caractéristique à choix. Les formes
passent par `Aspects:`.
