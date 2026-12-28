# Dressing a trainer

A trainer can wear armour, hold a Poké Ball, have a Mega Bracelet on their wrist, a Pokémon on
their shoulder, and ride another. That is the `cosmetics` block.

To put the block in a trainer, see [DATAPACK.md](DATAPACK.md#field-reference).

*Cette page existe aussi [en français](../COSMETIQUES.md).*

## In a minute

```json
{
  "name": "Hiker",
  "cosmetics": {
    "head": "minecraft:leather_helmet",
    "chest": "minecraft:leather_chestplate",
    "legs": "minecraft:leather_leggings",
    "feet": "minecraft:leather_boots",
    "mainHand": "cobblemon:poke_ball",
    "trinkets": {
      "wrist": "mega_showdown:mega_bracelet",
      "face": "mega_showdown:maxie_glasses",
      "belt": "mega_showdown:tera_orb"
    },
    "leftShoulder": "mimikyu"
  }
}
```

Six equipment slots and seven places on the body, one full item ID in each, plus two shoulders
and a mount that take a Pokémon. All of them are optional.
**None of it changes a battle**: no armour points, no weapon, nothing dropped on death. It is
appearance, and nothing else.

## The six equipment slots

| Field | Where it is worn |
| --- | --- |
| `head` | On the head |
| `chest` | On the body |
| `legs` | On the legs |
| `feet` | On the feet |
| `mainHand` | In the main hand |
| `offHand` | In the other hand |

These are the six equipment slots of a Minecraft mob, on purpose: the game already sends them
to every client that can see the trainer. A trainer dressed here is dressed for everyone,
including a player who turns up ten minutes later, and stays dressed across a restart.

Any item works, not only armour. An item that is not armour in an armour slot simply does not
show: Minecraft only knows how to draw armour on a body, and it has no model for anything
else.

An ID nothing provides is **logged once at load**, and the slot is left empty. A pack that
dresses its champion in an item from a mod the server does not have still loads.

## The `trinkets` block: what is worn

A Mega Bracelet, a pair of glasses, a pendant, an anklet are neither held nor armour: they are
worn somewhere on the body. That is the `trinkets` block, **one field per place**, and no two
of them share a spot - so a trainer may wear all seven at once.

| Field | Where it is drawn | Examples |
| --- | --- | --- |
| `face` | On the head | Maxie's Glasses, Lisia's Tiara |
| `chest` | Round the neck / on the chest | Diantha's Charm, Archie's Anchor, a pendant |
| `wrist` | On the wrist of the free arm | Mega Bracelet, Korrina's Glove |
| `forearm` | On the same arm, a little higher | Z-Ring |
| `hand` | Across the back of the main hand | Dynamax Band, Omni Ring |
| `belt` | Hooked on the belt | Tera Orb |
| `ankle` | On the right ankle | Zinnia's Anklet |

**The names say the place, not the purpose, and that is deliberate.** A key item is not always
a wrist band: in Mega Showdown, Maxie's Glasses, Lisia's Tiara, Diantha's Charm, Archie's Anchor
and Zinnia's Anklet all sit in **the same mega slot** as the bracelet, yet are worn in five
different places. Nothing in the game's data says which is which - that mod picks the spot in
its own code, item by item - so no tag and no registry can be asked. The pack is the one who
knows, so the pack is the one who writes it.

Which means **any item goes anywhere**. Nothing requires a real key item, and a pack is free to
hang a trinket of its own on its champion's belt.

### But the item needs a model for that place

The mod says **where** to put the item; the mod that provides the item decides what it looks
like once there. And Mega Showdown only ships the solid model of each of its key items for the
places it draws them itself: Diantha's Charm has a model for the chest, none for a wrist. Put
on a wrist, it falls back to its inventory icon and floats flat beside the arm.

Nothing on our side can make up for that - the model does not exist - so **every Mega Showdown
item has its place, and this is it**:

| Place | Mega Showdown items |
| --- | --- |
| `face` | Maxie's Glasses, Lisia's Tiara |
| `chest` | Diantha's Charm, Archie's Anchor, Liko's Pendant |
| `wrist` | Mega Bracelets (every colour), May's Bracelet, Mega Ring, Lysandre's Ring, Brendan's Mega Cuff, Korrina's Glove |
| `forearm` | Z-Rings and Z-Power Rings (every variant) |
| `hand` | Dynamax Band, Omni Ring |
| `belt` | Tera Orb |
| `ankle` | Zinnia's Anklet |

An item from another mod, or from vanilla, draws anywhere: it only has the one model.

> **It grants no gimmick.** A trainer Mega Evolves because its
> [`battle.gimmicks`](GIMMICKS.md) says so, never because it wears the bracelet - it never
> needed the item for that anyway. The bracelet is there so that it shows.

The key items named above come from Mega Showdown. Without that mod the IDs resolve to nothing:
it is logged once and the trainer wears nothing there.

Two of the places - `chest` and `belt` - are placed in plain body coordinates rather than off a
bone, as that mod places them too: they do not follow an animation that turns the torso. The
other five follow their limb.

## A Pokémon on the shoulder

| Field | Where it sits |
| --- | --- |
| `leftShoulder` | On the left shoulder |
| `rightShoulder` | On the right shoulder |

```json
"cosmetics": { "leftShoulder": "mimikyu shiny=true" }
```

The Pokémon is written **as for `/pokespawn`**: a species, then whatever changes its looks -
`shiny=true`, `gender=female`, a form. A level or moves would change nothing here.

- **It is a picture, not a team member.** It is not added to `team`, and it may sit on the
  shoulder without being in it.
- **If it is sent into battle, it leaves the shoulder**, and comes back a few seconds after
  the end. The mod recognises it by its species.
- **It sits the way it does on a player**, with Cobblemon's own poses. Any species is accepted,
  but those Cobblemon does not let onto a shoulder have no pose for it: they stand there, at
  their normal size.
- **An unknown species is logged** when the trainer spawns, and the shoulder stays empty.

## A trainer on a Pokémon

```json
"cosmetics": { "mount": "arcanine" }
```

`mount` is written like a shoulder: a species, then whatever changes its looks. The trainer sits
on it, with their clothes and their shoulder Pokémon.

- **The mount is drawn, it does not exist in the world**: nobody can catch it, battle it or lead
  it away. It bumps into nothing either: leave it some room, or it goes through the walls.
- **It has to be a species Cobblemon lets players ride** - about a hundred, such as Arcanine,
  Charizard or Lapras. For any other, or an unknown one, the log says so when the trainer spawns,
  and they stay on foot.
- **If they send that Pokémon into battle, the trainer gets off**, and back on a few seconds after
  the end.
- **They are challenged as before**, by clicking them or their mount - the mount,
  rather, when it is a very large one. They also ride it to the
  [healing machine](DATAPACK.md#entity).
- **On the versus screen they are on foot**: those pictures are framed on someone standing.

## What it does not do

- **It grants no gimmick.** See above.
- **It does not protect.** A trainer never fights hand to hand; the armour has no armour points
  to give.
- **It cannot be picked up.** The drop chance of every slot is set to zero: an operator killing
  a trainer to move it does not hand out its hat.
- **It does not follow a `/reload`.** A trainer already standing keeps the outfit it arrived
  in, exactly like its name and its skin: what a `/reload` changes is the definition, not the
  entities already made from it. Break and replace the trainer spawner, or call the trainer
  again from the Battle Phone.

## If nothing shows up

- **The mod has to be on the client too.** It is what draws all of this; Cobblemon draws
  neither armour nor a held item on its NPCs.
- **The trainer has to come from this mod.** A Cobblemon NPC dressed by other means is left
  alone.
- **The model must retain the player's bones and proportions** for this mod's outfit:
  `head`, `torso`, `arm_right`, `arm_left`, `leg_right`, `leg_left`. With `skin.type: model`,
  a different skeleton does not display this outfit; custom proportions and pivots may
  misalign it. Cobblemon can still draw the main-hand item if the model provides an `item`
  locator.
- **A trinket added after the fact needs the trainer spawned again**, like the rest of the
  outfit: see the `/reload` rule above.
- **Read the load log.** An item ID that resolves to nothing is named there, with the trainer
  and the slot.
