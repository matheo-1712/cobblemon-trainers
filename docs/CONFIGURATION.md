# Configurer le serveur

Ce que règle l'admin d'un serveur, pour tous les packs à la fois, tient dans un seul fichier :
`config/cobblemon-trainers.json`. Le mod le crée au premier lancement, avec ses valeurs par
défaut.

*This page is also available [in English](en/CONFIGURATION.md).*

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

**C'est le fichier du serveur qui compte.** En solo, c'est celui du jeu, et il vaut pour tous les
mondes. Celui d'un joueur ne change rien sur le serveur d'un autre.

## Appliquer une modification

```
/cobblemontrainers config reload
```

Pas besoin de redémarrer. `/reload`, lui, relit les datapacks et ne touche pas à ce fichier.

- **Une valeur inutilisable** - hors bornes, du mauvais type - est remplacée par son défaut, elle
  seule. La commande dit combien il y en a, le log dit lesquelles.
- **Un fichier qui n'est pas du JSON** est refusé en entier : les réglages en cours restent. Au
  démarrage, ce sont les valeurs par défaut qui s'appliquent, donc rien n'est désactivé.
- **Une valeur absente** vaut son défaut, sans avertissement.

## `calls`

L'[appel d'un dresseur](SPAWNING.md) depuis le Battle Phone.

| Champ | Défaut | Bornes | Rôle |
| --- | --- | --- | --- |
| `enabled` | `true` | `true`, `false` | `false` : plus aucun dresseur ne vient quand on l'appelle. Le téléphone reste utilisable pour le reste |
| `minDistance` | `10` | 3 à 64 | Distance d'arrivée la plus courte visée, en blocs |
| `maxDistance` | `20` | 3 à 64 | Distance d'arrivée la plus longue visée, en blocs |
| `leashDistance` | `128` | 72 à 512 | Au-delà, le dresseur n'attend plus le joueur et repart |
| `sulkSeconds` | `300` | 0 à 86400 | Temps pendant lequel un dresseur tué refuse de revenir. `0` : aucun |

Si `minDistance` dépasse `maxDistance`, les deux reviennent à leur défaut.

## `disabled`

Les dresseurs éteints, un par un (`trainers`, des ID complets) ou par pack entier (`packs`, des
namespaces). Il se remplit avec les commandes [`disable` et `enable`](COMMANDS.md#disable-et-enable),
ou à la main : un modpack peut ainsi livrer sa propre sélection.

```json
"disabled": {
  "trainers": ["mon_pack:champions/erika"],
  "packs": ["cobblemon-trainers"]
}
```

`cobblemon-trainers` est le namespace des dresseurs livrés avec le mod.
