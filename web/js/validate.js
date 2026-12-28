/*
 * The traps the mod sets, said out loud before the pack is zipped.
 *
 * Gson drops a key it does not know without a word, and a datapack that loads is not a datapack
 * that works: most of what goes wrong in a trainer file goes wrong silently. Everything checked
 * here is a rule that exists in the mod, and each message says what the game will do rather
 * than that something is "invalid".
 *
 * Three levels: error is a file the mod will refuse or a field it will drop, warn is something
 * that loads and then does nothing, info is a consequence worth knowing.
 */

const Validate = (() => {
  const ID = /^[a-z0-9_.-]+$/;
  const PATH = /^[a-z0-9_.\-/]+$/;
  /** The labels Cobblemon 1.8.4 really gives a species or a form. A pack may add its own. */
  const COBBLEMON_LABELS = new Set(('legendary restricted mythical ultra_beast fossil powerhouse baby starter paradox '
    + 'mega primal gmax ultra_burst customized_official cobblemon '
    + 'gen1 gen2 gen3 gen4 gen5 gen6 gen7 gen7b gen8 gen8a gen9 '
    + 'kantonian_form johtonian_form hoennian_form sinnohan_form unovan_form '
    + 'kalosian_form alolan_form galarian_form hisuian_form paldean_form').split(' '));

  const NAMESPACED = /^[a-z0-9_.-]+:[a-z0-9_.\-/]+$/;
  const SHIPPED_INTROS = ['bw', 'rerebleue', 'kagumi', 'griff501', 'octavien29', 'theazertor',
                          'aeliothys', 'ultra_rerebleue'];
  const LAYER_TYPES = ['figure', 'text', 'image', 'fill', 'vs', 'team_balls', 'pokemon'];

  const say = (found, level, fr, en) => found.push({ level, fr, en });

  /** An id a pack wrote, either namespaced or resolved inside its own namespace. */
  const resolve = (id, namespace) => (id.includes(':') ? id : namespace + ':' + id);

  /* ---- a trainer ------------------------------------------------------- */

  const trainer = (doc, found, pack) => {
    const skin = doc.skin || {};
    if (skin.type && !skin.value) {
      say(found, 'error',
        'Le skin déclare un type sans valeur : le dresseur gardera le skin par défaut.',
        'The skin declares a type with no value: the trainer will keep the default skin.');
    }
    if (skin.type === 'texture' && skin.value) {
      if (!NAMESPACED.test(skin.value) || !skin.value.endsWith('.png')) {
        say(found, 'error',
          'Un skin texture s’écrit mon_pack:textures/trainers/red.png, namespace et .png compris.',
          'A texture skin is written my_pack:textures/trainers/red.png, namespace and .png included.');
      } else if (pack && pack.references && skin.value.startsWith(pack.namespace + ':')
                 && !pack.references('skin').includes(skin.value)) {
        say(found, 'warn',
          'Aucune image de ce nom dans le pack : ajoute le .png dans Ressources, ou le dresseur restera en Steve.',
          'No image of that name in the pack: add the .png under Assets, or the trainer stays a Steve.');
      }
      say(found, 'info',
        'Skin en image : l’image est lue par le serveur, donc le pack doit être posé dans mods/.',
        'Image skin: the image is read by the server, so the pack has to sit in mods/.');
    }
    if (skin.model && skin.type && skin.type !== 'texture') {
      say(found, 'info',
        'Le gabarit n’est lu que pour un skin texture ; un modèle personnalisé utilise son resolver.',
        'The rig is only read for a texture skin; a custom model uses its resolver.');
    }
    if (skin.type === 'model') {
      if (skin.value && !NAMESPACED.test(skin.value)) {
        say(found, 'error',
          'Un modèle NPC se nomme mon_pack:red : utilise le name du resolver, pas le chemin du .geo.json.',
          'An NPC model is named my_pack:red: use the resolver name, not the .geo.json path.');
      }
      if (!Array.isArray(skin.aspects || []) || (skin.aspects || []).some(aspect =>
          typeof aspect !== 'string' || !/^[a-z0-9][a-z0-9_-]*$/.test(aspect))) {
        say(found, 'error',
          'Les aspects sont une liste de mots en minuscules, chiffres, _ et - ; les tags internes avec : sont interdits.',
          'Aspects are a list of lowercase words, digits, _ and -; internal tags containing : are forbidden.');
      }
      say(found, 'info',
        'Modèle personnalisé : installe ses assets dans un resource pack côté client. L’aperçu 3D est disponible en jeu.',
        'Custom model: install its assets in a client resource pack. The 3D preview is available in game.');
    }

    const battle = doc.battle || {};
    (battle.gimmicks || []).forEach((gimmick) => {
      if (gimmick === 'dynamax') {
        say(found, 'error',
          'Le dynamax s’écrit "max" : "dynamax" n’est pas reconnu et le gimmick ne sortira jamais.',
          'Dynamax is written "max": "dynamax" is not recognised and the gimmick will never come out.');
      } else if (gimmick === 'ultra') {
        say(found, 'warn',
          '"ultra" est reconnu mais non supporté : l’ultra-explosion n’est pas jouée.',
          '"ultra" is recognised but unsupported: ultra burst is never played.');
      } else if (!['mega', 'zmove', 'max', 'terastal'].includes(gimmick)) {
        say(found, 'error',
          'Gimmick inconnu : ' + gimmick + '. Les mots sont mega, zmove, max, terastal.',
          'Unknown gimmick: ' + gimmick + '. The words are mega, zmove, max, terastal.');
      }
    });
    if ((battle.gimmicks || []).length && (battle.difficulty === 0 || battle.difficulty === 1)) {
      say(found, 'info',
        'À cette difficulté le dresseur joue presque au hasard : il aura rarement en main le coup qui vaut un gimmick.',
        'At this difficulty the trainer plays close to random: he will rarely hold the move a gimmick is worth spending on.');
    }
    if (String(battle.format || '').endsWith('_50') && battle.level) {
      say(found, 'info',
        'Le format met les deux équipes au niveau 50 : battle.level n’a plus d’effet visible.',
        'The format puts both teams at level 50: battle.level has no visible effect left.');
    }
    const block = battle.level && typeof battle.level === 'object' ? battle.level : null;
    const auto = block && block.auto === true ? block : null;
    if (block && !auto && (block.offset || block.min != null || block.max != null)) {
      say(found, 'warn',
        'Écart, minimum et maximum ne servent qu’avec "auto": true : ici ils sont ignorés.',
        'Offset, minimum and maximum only apply with "auto": true: here they are ignored.');
    }
    if (auto && auto.min != null && auto.max != null && auto.min > auto.max) {
      say(found, 'warn',
        'Le minimum du niveau automatique dépasse son maximum : l’équipe sera toujours au niveau ' + auto.max + '.',
        'The automatic level minimum is above its maximum: the team will always be level ' + auto.max + '.');
    }
    if (battle.music) {
      if (!NAMESPACED.test(battle.music)) {
        say(found, 'error',
          'La musique est une clé de sounds.json, namespace compris : mon_pack:battle_music.champion.',
          'The music is a sounds.json key, namespace included: my_pack:battle_music.champion.');
      } else if (pack && battle.music.startsWith(pack.namespace + ':')
                 && !(pack.references ? pack.references('music').concat(pack.references('sound')) : []).includes(battle.music)) {
        say(found, 'warn',
          'Aucune musique de ce nom dans le pack : ajoute le .ogg dans Ressources, ou le combat se fera en silence.',
          'No music of that name in the pack: add the .ogg under Assets, or the battle will run silent.');
      } else if (!battle.music.startsWith('cobblemon-trainers:')) {
        say(found, 'info',
          'Piste maison : le pack doit être posé dans mods/, la seule voie qui charge aussi assets/.',
          'Custom track: the pack has to sit in mods/, the one way that loads assets/ too.');
      }
    }
    if (battle.intro) {
      const bare = !battle.intro.includes(':');
      if (bare && !SHIPPED_INTROS.includes(battle.intro)) {
        say(found, 'warn',
          'Aucune intro du mod ne s’appelle ' + battle.intro + ' : sans namespace, l’id est cherché chez le mod. Le combat s’ouvrira sans écran.',
          'No intro of the mod is called ' + battle.intro + ': with no namespace the id is looked up in the mod. The battle will open with no screen.');
      }
      if (!bare && pack && battle.intro.startsWith(pack.namespace + ':')) {
        const path = battle.intro.slice(pack.namespace.length + 1);
        if (!pack.files.some((file) => file.kind === 'intro' && file.path === path)) {
          say(found, 'warn',
            'Ce pack ne contient pas l’intro ' + path + ' : le combat s’ouvrira sans écran.',
            'This pack has no intro named ' + path + ': the battle will open with no screen.');
        }
      }
    }

    (doc.rewards || []).forEach((reward, index) => {
      const hasCommand = typeof reward.command === 'string' && reward.command.trim() !== '';
      if (hasCommand) {
        if (typeof reward.item === 'string' && reward.item.trim() !== '') {
          say(found, 'error',
            'Récompense #' + (index + 1) + ' : un objet ou une commande, pas les deux - le mod ignore la ligne.',
            'Reward #' + (index + 1) + ': an item or a command, not both - the mod skips the line.');
        }
        return;
      }
      // Component values belong to Minecraft's parser; only check the item ID here.
      const itemId = typeof reward.item === 'string' ? reward.item.trim().split('[', 1)[0] : '';
      if (!NAMESPACED.test(itemId)) {
        say(found, 'error',
          'Récompense #' + (index + 1) + ' : il faut un ID complet, namespace obligatoire.',
          'Reward #' + (index + 1) + ': a full id is required, namespace included.');
      }
    });
    if ((doc.loseRewards || []).some((reward) => reward.firstWinOnly)) {
      say(found, 'warn',
        'loseRewards : firstWinOnly n’a aucun sens, chaque défaite paie.',
        'loseRewards: firstWinOnly means nothing, every loss pays.');
    }
    if ((doc.rewards || []).length && (doc.rewards || []).every((reward) => reward.hidden || (reward.command || '').trim())) {
      say(found, 'info',
        'Toutes les récompenses sont secrètes ou des commandes : la fiche du Battle Phone n’en montrera aucune.',
        'Every reward is hidden or a command: the Battle Phone card will show none of them.');
    }

    const requires = doc.requires || {};
    if (requires.victories && requires.victories.count !== undefined
        && requires.victories.count !== 'all'
        && (!Number.isInteger(requires.victories.count) || requires.victories.count < 1)) {
      say(found, 'error',
        'Condition victories : count doit être un nombre entier positif ou « all ».',
        'victories condition: count must be a positive whole number or “all”.');
    }
    (requires.items || []).forEach((entry) => {
      if (!entry.item || !NAMESPACED.test(entry.item)) {
        say(found, 'error',
          'Condition items : ID complet obligatoire. Un ID introuvable ferme le dresseur au lieu de l’ouvrir.',
          'items condition: a full id is required. An id that resolves to nothing closes the trainer rather than opening it.');
      }
    });
    (requires.scores || []).forEach((entry, index) => {
      if (!entry.objective || !String(entry.objective).trim()) {
        say(found, 'error',
          'Condition scores #' + (index + 1) + ' : il faut un objective. Un objectif introuvable ferme le dresseur.',
          'scores condition #' + (index + 1) + ': an objective is required. An unknown objective closes the trainer.');
      }
      if (Number.isInteger(entry.min) && Number.isInteger(entry.max) && entry.min > entry.max) {
        say(found, 'error',
          'Condition scores #' + (index + 1) + ' : min au-dessus de max, aucun score ne la remplit.',
          'scores condition #' + (index + 1) + ': min above max, no score meets it.');
      }
    });
    const rules = requires.team || {};
    const labels = (list) => (list || []).map((label) => String(label).trim().toLowerCase()).filter(Boolean);
    if (rules.maxLevel !== undefined && rules.maxLevel !== null
        && (!Number.isInteger(rules.maxLevel) || rules.maxLevel < 1)) {
      say(found, 'error',
        'requires.team.maxLevel doit être un nombre entier d’au moins 1.',
        'requires.team.maxLevel must be a whole number of at least 1.');
    }
    const torn = labels(rules.allowedLabels).filter((label) => labels(rules.bannedLabels).includes(label));
    if (torn.length) {
      say(found, 'warn',
        'requires.team autorise et interdit à la fois ' + torn.join(', ') + ' : l’interdiction l’emporte.',
        'requires.team both allows and bans ' + torn.join(', ') + ': banned wins.');
    }
    const strange = [...new Set(labels(rules.allowedLabels).concat(labels(rules.bannedLabels)))]
      .filter((label) => !COBBLEMON_LABELS.has(label));
    if (strange.length) {
      say(found, 'info',
        'requires.team : Cobblemon n’a pas de label ' + strange.join(', ') + '. Normal s’il vient d’un pack de Pokémon ; sinon, vérifie l’orthographe.',
        'requires.team: Cobblemon has no label ' + strange.join(', ') + '. Fine if it comes from a Pokémon pack; otherwise check the spelling.');
    }
    if (rules.heal && !['before', 'after', 'both'].includes(String(rules.heal).toLowerCase())) {
      say(found, 'warn',
        'requires.team.heal « ' + rules.heal + ' » inconnu : personne n’est soigné. Attendu : before, after ou both.',
        'Unknown requires.team.heal “' + rules.heal + '”: nobody is healed. Expected before, after or both.');
    }
    if (requires.hint && requires.details !== false) {
      say(found, 'warn',
        'requires.hint n’est montré que si details vaut false.',
        'requires.hint is only shown when details is false.');
    }
    if (requires.advancement && !NAMESPACED.test(requires.advancement)) {
      say(found, 'error',
        'Condition advancement : ID complet obligatoire.',
        'advancement condition: a full id is required.');
    }
    (requires.defeated || []).forEach((id) => {
      if (!pack) return;
      const full = resolve(id, pack.namespace);
      if (full.startsWith(pack.namespace + ':')
          && !pack.files.some((file) => file.kind === 'trainer' && pack.namespace + ':' + file.path === full)) {
        say(found, 'warn',
          'Condition defeated : ce pack ne contient aucun dresseur ' + full + '. Une faute de frappe ferme le dresseur pour tout le monde.',
          'defeated condition: this pack has no trainer ' + full + '. A typo closes the trainer for everyone.');
      }
    });

    const location = doc.location || {};
    const conditions = ['dimension', 'biome', 'structure', 'area', 'minY', 'maxY', 'time', 'weather']
      .filter((key) => location[key] !== undefined && location[key] !== '');
    if (doc.notCallable && (location.arrival || location.busy)) {
      say(found, 'warn',
        'notCallable bloque le Battle Phone : arrival et busy ne seront donc jamais affichés. Les commandes et le bloc de spawn restent utilisables.',
        'notCallable blocks the Battle Phone: arrival and busy will never be shown. Commands and the trainer spawner block remain available.');
    }
    if (location.label && conditions.length === 0) {
      say(found, 'info',
        doc.notCallable
          ? 'Un label seul affiche le lieu. notCallable bloque son appel depuis le Battle Phone ; la commande et le bloc de spawn restent utilisables.'
          : 'Un label seul affiche le lieu, mais ne restreint pas l’appel : le dresseur est appelable partout. Active notCallable pour bloquer le Battle Phone.',
        doc.notCallable
          ? 'A label alone shows the place. notCallable blocks Battle Phone calls; the command and trainer spawner block remain available.'
          : 'A label alone shows the place but does not restrict calls: the trainer can be called anywhere. Enable notCallable to block the Battle Phone.');
    }

    if ((doc.messages || {}).hit && !(doc.entity || {}).invulnerable) {
      say(found, 'warn',
        'messages.hit n’est dit que par un dresseur invulnérable : coche « Invulnérable » ou retire la réplique.',
        'messages.hit is only said by an invulnerable trainer: tick “Invulnerable” or remove the line.');
    }

    if ((doc.messages || {}).away && (doc.entity || {}).healAtMachine === false) {
      say(found, 'warn',
        'messages.away n’est dit que par un dresseur qui se soigne aux machines : coche « Se soigne aux machines » ou retire la réplique.',
        'messages.away is only said by a trainer who heals at machines: tick “Heals at machines” or remove the line.');
    }

    const progress = doc.progress || {};
    const oneShot = String(progress.rematch || '').toLowerCase() === 'never';
    const cooldown = String(progress.cooldown ?? '').trim();
    const timed = /^(\d+\s*[dhms]\s*)+$/i.test(cooldown) && /[1-9]/.test(cooldown);
    if (cooldown && !timed) {
      say(found, 'error',
        'progress.cooldown n’est pas une durée : un nombre et une unité (d, h, m, s), comme 24h ou 1d12h. La revanche restera sans délai.',
        'progress.cooldown is not a duration: a number and a unit (d, h, m, s), like 24h or 1d12h. Rematches will have no wait.');
    }
    if (timed && oneShot) {
      say(found, 'warn',
        'progress.cooldown ne sert à rien avec une revanche sur « never » : retire l’un des deux.',
        'progress.cooldown means nothing with rematches set to “never”: remove one of them.');
    }
    if ((doc.messages || {}).alreadyDefeated && !oneShot && !timed) {
      say(found, 'warn',
        'messages.alreadyDefeated n’est dit que par un dresseur sans revanche : mets progress.rematch à « never », donne un progress.cooldown, ou retire la réplique.',
        'messages.alreadyDefeated is only said by a trainer who takes no rematch: set progress.rematch to “never”, give a progress.cooldown, or remove the line.');
    }

    const cosmetics = doc.cosmetics || {};
    const worn ={ ...cosmetics, ...(cosmetics.trinkets || {}) };
    delete worn.trinkets;
    // These take a Pokémon, whose namespace may be left out.
    delete worn.leftShoulder;
    delete worn.rightShoulder;
    delete worn.mount;
    Object.entries(worn).forEach(([slot, item]) => {
      if (item && !NAMESPACED.test(item)) {
        say(found, 'error',
          'Tenue (' + slot + ') : ID complet obligatoire, sinon l’emplacement reste vide.',
          'Outfit (' + slot + '): a full id is required, otherwise the slot stays empty.');
      }
    });

    const tiers = Array.isArray(doc.teams) ? doc.teams : [];
    let highest = -Infinity;
    tiers.forEach((tier, index) => {
      const max = tier && Number.isInteger(tier.maxLevel) ? tier.maxLevel : Infinity;
      const name = 'teams[' + index + ']';
      if (max <= highest) {
        say(found, 'warn',
          name + ' (≤ ' + max + ') ne sert jamais : une tranche précédente couvre déjà jusqu’au niveau ' + highest + '. Les tranches sont essayées dans l’ordre.',
          name + ' (≤ ' + max + ') is never used: an earlier tier already covers up to level ' + highest + '. Tiers are tried in order.');
      }
      highest = Math.max(highest, max);
    });
    // The mod draws no more than there are, nor than the core leaves room for in a party of six.
    const drawnFrom = (holder) => {
      const pool = holder && holder.teamPool;
      if (!pool) return 0;
      const room = Math.max(0, 6 - (holder.team || []).length);
      const asked = Number.isInteger(pool.count) ? pool.count : room;
      return Math.max(0, Math.min(asked, room, (pool.pokemon || []).length));
    };
    const checkPool = (holder, name) => {
      const pool = holder && holder.teamPool;
      if (!pool) return;
      const size = (pool.pokemon || []).length;
      const room = Math.max(0, 6 - (holder.team || []).length);
      if (size === 0) {
        say(found, 'warn', name + ' n’a aucun Pokémon à tirer.', name + ' has no Pokémon to draw from.');
      } else if (Number.isInteger(pool.count) && pool.count < 1) {
        say(found, 'warn',
          name + ' ne tire personne : count doit valoir au moins 1.',
          name + ' draws nobody: count has to be at least 1.');
      } else if (room === 0) {
        say(found, 'warn',
          name + ' ne tire personne : l’équipe fixe remplit déjà les six places.',
          name + ' draws nobody: the fixed team already fills all six places.');
      } else if (Number.isInteger(pool.count) && pool.count > room) {
        say(found, 'warn',
          name + ' demande ' + pool.count + ' Pokémon, mais l’équipe fixe n’en laisse entrer que ' + room + '.',
          name + ' asks for ' + pool.count + ' Pokémon, but the fixed team only leaves room for ' + room + '.');
      } else if (drawnFrom(holder) === size) {
        say(found, 'warn',
          name + ' : tous ses Pokémon sont tirés à chaque fois, l’équipe ne change jamais. Ajoutes-en, ou baisse count.',
          name + ': all of its Pokémon are drawn every time, so the team never changes. Add some, or lower count.');
      }
    };
    const hasOwn = (doc.team || []).length > 0 || Boolean(doc.teamPool);
    if (tiers.length && !hasOwn && highest < Infinity) {
      say(found, 'warn',
        'team est vide : au-delà du niveau ' + highest + ', la dernière tranche, le dresseur n’a aucun Pokémon.',
        'team is empty: past level ' + highest + ', the last tier, the trainer has no Pokémon.');
    }

    const checkTeam = (holder, where) => {
      const team = (holder && holder.team) || [];
      const reserve = ((holder && holder.teamPool) || {}).pokemon || [];
      const size = team.length + drawnFrom(holder);
      const prefix = where ? where + ' · ' : '';
      if (size === 0) {
        say(found, 'warn',
          prefix + 'Aucun Pokémon : Cobblemon refusera le combat.',
          prefix + 'No Pokémon: Cobblemon will refuse the battle.');
      }
      const places = { doubles: 2, doubles_50: 2, triples: 3, triples_50: 3 }[battle.format] || 1;
      if (size && size < places) {
        say(found, 'error',
          prefix + 'Ce format demande au moins ' + places + ' Pokémon de chaque côté.',
          prefix + 'This format needs at least ' + places + ' Pokémon on each side.');
      }
      checkPool(holder, (where && where !== 'team' ? where + '.' : '') + 'teamPool');
      checkMembers(team, prefix);
      checkMembers(reserve, prefix + 'teamPool · ');
    };
    const checkMembers = (team, prefix) => {
      team.forEach((entry, index) => {
        const lines = String(entry).split('\n').map((line) => line.trim()).filter(Boolean);
        if (lines.length === 0) {
          say(found, 'error',
            prefix + 'Pokémon #' + (index + 1) + ' est vide.',
            prefix + 'Pokémon #' + (index + 1) + ' is empty.');
          return;
        }
        if (lines.filter((line) => line.startsWith('-')).length > 4) {
          say(found, 'warn',
            prefix + 'Pokémon #' + (index + 1) + ' : plus de quatre capacités, les suivantes sont ignorées.',
            prefix + 'Pokémon #' + (index + 1) + ': more than four moves, the extra ones are ignored.');
        }
        const species = lines[0].split('@')[0].trim();
        if (!species) {
          say(found, 'error',
            prefix + 'Pokémon #' + (index + 1) + ' : la première ligne doit nommer une espèce.',
            prefix + 'Pokémon #' + (index + 1) + ': the first line has to name a species.');
        }
        if (/-(Alola|Galar|Hisui|Paldea|Wash|Heat|Frost|Fan|Mow|Therian|Origin)\b/i.test(species)) {
          say(found, 'warn',
            prefix + 'Pokémon #' + (index + 1) + ' : le suffixe de forme d’un export Showdown n’est pas lu. Les formes passent par une ligne Aspects:.',
            prefix + 'Pokémon #' + (index + 1) + ': the form suffix of a Showdown export is not read. Forms go through an Aspects: line.');
        }
        if (/^Tera Type:/m.test(entry) === false && (battle.gimmicks || []).includes('terastal')) {
          say(found, 'info',
            prefix + 'Pokémon #' + (index + 1) + ' sans ligne Tera Type: téracristallisera dans son type primaire.',
            prefix + 'Pokémon #' + (index + 1) + ' has no Tera Type: line, so it will terastallize into its primary type.');
        }
      });
    };
    if (tiers.length && hasOwn && highest === Infinity) {
      say(found, 'warn',
        'team ne sert jamais : une tranche sans plafond couvre déjà tous les niveaux.',
        'team is never used: a tier with no cap already covers every level.');
    }
    // The plain team is only checked when a battle can reach it; empty past the tiers is said above.
    if (!tiers.length || (highest < Infinity && hasOwn)) checkTeam(doc, tiers.length ? 'team' : '');
    tiers.forEach((tier, index) => checkTeam(tier, 'teams[' + index + ']'));
  };

  /* ---- an intro -------------------------------------------------------- */

  const intro = (doc, found, pack) => {
    const owned = (kind, id) => !pack || !pack.references
      || !id.startsWith(pack.namespace + ':') || pack.references(kind).includes(id);

    const duration = doc.duration ?? 100;
    if (duration < 20 || duration > 200) {
      say(found, 'error',
        'La durée doit tenir entre 20 et 200 ticks.',
        'The duration has to sit between 20 and 200 ticks.');
    }
    const layers = doc.layers || [];
    if (layers.length === 0) {
      say(found, 'warn',
        'Aucun calque : l’écran s’ouvrirait sur du vide.',
        'No layer: the screen would open on nothing.');
    }
    let last = 0;
    layers.forEach((layer, index) => {
      const name = 'Calque #' + (index + 1);
      const label = 'Layer #' + (index + 1);
      if (!LAYER_TYPES.includes(layer.type)) {
        say(found, 'error',
          name + ' : type inconnu (' + layer.type + '). Il sera retiré au chargement.',
          label + ': unknown type (' + layer.type + '). It will be dropped at load.');
        return;
      }
      if (layer.type === 'image' && !layer.texture) {
        say(found, 'error',
          name + ' : une image sans texture est retirée au chargement.',
          label + ': an image with no texture is dropped at load.');
      }
      if (layer.type === 'image' && layer.texture && !NAMESPACED.test(layer.texture)) {
        say(found, 'error',
          name + ' : la texture s’écrit mon_pack:textures/gui/intro/logo_old.png.',
          label + ': the texture is written my_pack:textures/gui/intro/logo_old.png.');
      }
      if (layer.type === 'image' && layer.texture && NAMESPACED.test(layer.texture)
          && !owned('intro_texture', layer.texture)) {
        say(found, 'warn',
          name + ' : aucune image de ce nom dans le pack, le calque ne dessinera rien.',
          label + ': no image of that name in the pack, the layer will draw nothing.');
      }
      if (layer.type === 'pokemon' && layer.who !== 'player') {
        say(found, 'info',
          name + ' montre un Pokémon de l’équipe adverse avant le combat.',
          label + ' shows an opposing team Pokémon before the battle.');
      }
      const end = (layer.at ?? 0) + (layer.for ?? 12);
      last = Math.max(last, end);
      if (end > duration) {
        say(found, 'warn',
          name + ' entre encore quand l’écran se referme (' + end + ' > ' + duration + ').',
          label + ' is still entering when the screen closes (' + end + ' > ' + duration + ').');
      }
      if (layer.sound && !NAMESPACED.test(layer.sound)) {
        say(found, 'error',
          name + ' : le son est une clé de sounds.json, namespace compris.',
          label + ': the sound is a sounds.json key, namespace included.');
      } else if (layer.sound && !owned('sound', layer.sound) && !owned('music', layer.sound)) {
        say(found, 'warn',
          name + ' : aucun son de ce nom dans le pack, le calque entrera en silence.',
          label + ': no sound of that name in the pack, the layer will come in silent.');
      }
    });
    if (layers.length && duration - last < 10) {
      say(found, 'info',
        'La dernière entrée se termine juste avant la fin : le joueur ne peut passer l’écran qu’à ce moment-là.',
        'The last entrance lands right at the end: the player cannot skip the screen before that.');
    }
  };

  /* ---- the rest -------------------------------------------------------- */

  const advancement = (doc, found) => {
    const criteria = Object.values(doc.criteria || {});
    if (criteria.length === 0) {
      say(found, 'error', 'Aucun critère : l’advancement s’obtiendrait tout seul.',
          'No criteria: the advancement would be granted on its own.');
    }
    criteria.forEach((criterion) => {
      const conditions = criterion.conditions || {};
      if (conditions.trainer && !NAMESPACED.test(conditions.trainer)) {
        say(found, 'error',
          'Le dresseur d’un critère s’écrit avec son namespace : mon_pack:champions/pierre.',
          'A criterion’s trainer is written with its namespace: my_pack:champions/brock.');
      }
    });
  };

  const file = (entry, pack) => {
    const found = [];
    if (!PATH.test(entry.path)) {
      say(found, 'error',
        'Le chemin ne peut contenir que minuscules, chiffres, _ - . et /.',
        'The path may only hold lowercase letters, digits, _ - . and /.');
    }
    if (entry.kind === 'trainer' && entry.path === 'pack') {
      say(found, 'error',
        'pack est réservé au fichier d’ordre global, jamais à un dresseur.',
        'pack is reserved for the global order file, never for a trainer.');
    }
    if (entry.kind === 'trainer' && entry.path.split('/').pop() === 'category') {
      say(found, 'error',
        'category décrit son dossier et ne peut pas être un dresseur.',
        'category describes its folder and cannot be a trainer.');
    }
    if (entry.kind === 'trainer') trainer(entry.doc, found, pack);
    if (entry.kind === 'intro') intro(entry.doc, found, pack);
    if (entry.kind === 'advancement') advancement(entry.doc, found);
    return found;
  };

  const pack = (state) => {
    const found = [];
    if (!ID.test(state.namespace)) {
      say(found, 'error',
        'Le namespace ne peut contenir que minuscules, chiffres, _ - et .',
        'The namespace may only hold lowercase letters, digits, _ - and .');
    }
    const order = Number(state.packOrder);
    if (state.packOrder !== '' && (!Number.isInteger(order) || order < -2147483648 || order > 2147483647)) {
      say(found, 'error',
        'L’ordre du pack doit être un nombre entier, ou rester vide.',
        'Pack order must be a whole number, or left blank.');
    }
    const seen = new Set();
    state.files.forEach((entry) => {
      const key = entry.kind + '/' + entry.path;
      if (seen.has(key)) {
        say(found, 'error',
          'Deux fichiers portent le même chemin : ' + entry.path + '. Le second écrase le premier.',
          'Two files share the same path: ' + entry.path + '. The second one overwrites the first.');
      }
      seen.add(key);
    });

    const assets = state.assets || [];
    const languages = Object.keys(state.lang || {});
    const translated = languages.some((code) => Object.keys(state.lang[code] || {}).length > 0);

    if ((assets.length || translated) && state.archive !== 'jar') {
      say(found, 'info',
        'Ce pack porte des assets (musique, skin, traduction) : un asset ne se charge que depuis resourcepacks/ ou mods/, jamais depuis datapacks/.',
        'This pack carries assets (music, skin, translation): an asset only loads from resourcepacks/ or mods/, never from datapacks/.');
    }
    if (assets.length && state.archive === 'jar') {
      say(found, 'info',
        'Archive .jar : Fabric la charge comme un mod, donc elle va dans mods/ et nulle part ailleurs.',
        'A .jar archive: Fabric loads it as a mod, so it goes in mods/ and nowhere else.');
    }

    if (state.usedKeys) {
      const keys = state.usedKeys();
      const missing = keys.filter((key) =>
        languages.every((code) => !(state.lang[code] || {})[key]));
      if (missing.length) {
        say(found, 'warn',
          missing.length + ' clé(s) de traduction sans texte : Minecraft affichera la clé telle quelle.',
          missing.length + ' translation key(s) with no text: Minecraft will show the key as it is.');
      }
      languages.forEach((code) => {
        const done = keys.filter((key) => (state.lang[code] || {})[key]).length;
        const total = keys.length;
        if (total && done && done < total) {
          say(found, 'info',
            code + ' : ' + done + ' clé(s) sur ' + total + '. Une clé sans texte retombe sur la clé elle-même, pas sur une autre langue.',
            code + ': ' + done + ' key(s) out of ' + total + '. A key with no text falls back to the key itself, not to another language.');
        }
      });
    }

    const total = assets.reduce((sum, asset) => sum + (asset.size || 0), 0);
    if (total > 40 * 1024 * 1024) {
      say(found, 'warn',
        'Le pack pèse ' + Math.round(total / 1048576) + ' Mo : un serveur qui le distribue en resource-pack fera attendre ses joueurs.',
        'The pack weighs ' + Math.round(total / 1048576) + ' MB: a server handing it out as a resource pack will keep its players waiting.');
    }
    return found;
  };

  return { file, pack, SHIPPED_INTROS };
})();
