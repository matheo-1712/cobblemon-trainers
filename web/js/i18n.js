/*
 * The chrome of the editor, in both languages.
 *
 * Field labels are not here: they live next to the field they describe, in schema.js, so that
 * adding a field means touching one place rather than three. This file is everything else -
 * buttons, panels, warnings.
 *
 * French is the reference, as it is for docs/. English is the translation.
 */

const I18N = (() => {
  const STRINGS = {
    'categories.title': ['Catégories et progression', 'Categories and progression'],
    'categories.help': ['Crée tes groupes, puis ouvre un dresseur pour choisir la catégorie et le nombre de victoires nécessaires à son déblocage. Les conditions se règlent sur chaque dresseur.', 'Create your groups, then open a trainer to choose the category and number of victories needed to unlock them. Requirements are set on each trainer.'],
    'categories.empty': ['Commence par créer une catégorie : leaders, élite, champions…', 'Start by creating a category: leaders, elite, champions…'],
    'categories.count': ['%s dresseur(s) · %s comptent pour les victoires', '%s trainer(s) · %s count towards victories'],
    'categories.free': ['Aucune condition de progression', 'No progression requirement'],
    'categories.rule': ['Victoires requises : %s · %s', 'Required victories: %s · %s'],
    'categories.any': ['Tous les packs', 'All packs'],
    'categories.other': ['Conditions supplémentaires à consulter', 'View additional requirements'],
    'categories.edit': ['Modifier le nom et l’ordre', 'Edit name and order'],
    'categories.members': ['Dresseurs de cette catégorie', 'Trainers in this category'],
    'app.title': ['Éditeur de dresseurs', 'Trainer editor'],
    'app.subtitle': ['Cobblemon Trainers', 'Cobblemon Trainers'],
    'app.docs': ['Documentation', 'Documentation'],
    'app.source': ['Le mod', 'The mod'],
    'app.offline': ['Tout se passe dans ton navigateur : rien n’est envoyé nulle part.',
                    'Everything happens in your browser: nothing is sent anywhere.'],

    'pack.title': ['Le pack', 'The pack'],
    'pack.namespace': ['Namespace', 'Namespace'],
    'pack.namespace.hint': ['Le dossier sous data/ et le début de chaque ID. Minuscules, chiffres, _ - . uniquement.',
                            'The folder under data/ and the start of every id. Lowercase, digits, _ - . only.'],
    'pack.description': ['Description du pack', 'Pack description'],
    'pack.order': ['Ordre dans le Battle Phone', 'Battle Phone order'],
    'pack.order.hint': ['Le plus petit apparaît en premier. Vide : après les packs classés.',
                        'Smallest comes first. Leave blank to follow ranked packs.'],
    'pack.files': ['Fichiers', 'Files'],
    'pack.empty': ['Aucun fichier. Commence par un dresseur, ou charge un modèle.',
                   'No file yet. Start with a trainer, or load a template.'],
    'pack.add.trainer': ['Dresseur', 'Trainer'],
    'pack.add.intro': ['Intro', 'Intro'],
    'pack.add.category': ['Catégorie', 'Category'],
    'pack.add.advancement': ['Advancement', 'Advancement'],
    'pack.add': ['Ajouter', 'Add'],
    'pack.import': ['Importer', 'Import'],
    'pack.import.hint': ['Un .json entre dans le pack en cours. Un .zip ou un .jar le remplace.',
                         'A .json joins the current pack. A .zip or a .jar replaces it.'],
    'pack.import.replace': [
      'Importer une archive remplace le pack en cours : ses %s et %s seront effacés, et rien n’en est récupérable si tu ne l’as pas téléchargé. Continuer ?',
      'Importing an archive replaces the current pack: its %s and %s will be erased, and none of it is recoverable unless you downloaded it. Continue?'],
    'count.file': ['fichier', 'file'],
    'count.files': ['fichiers', 'files'],
    'count.asset': ['ressource', 'asset'],
    'count.assets': ['ressources', 'assets'],
    'pack.export': ['Télécharger le pack (.zip)', 'Download the pack (.zip)'],
    'pack.export.one': ['Ce fichier seul (.json)', 'This file alone (.json)'],
    'pack.reset': ['Tout effacer', 'Clear everything'],
    'pack.reset.confirm': ['Effacer le pack en cours ? Rien n’est récupérable.',
                           'Clear the current pack? Nothing is recoverable.'],
    'pack.saved': ['Enregistré dans ce navigateur', 'Saved in this browser'],
    'pack.templates': ['Modèles', 'Templates'],
    'pack.template.pick': ['Partir d’un modèle…', 'Start from a template…'],

    'file.path': ['Chemin', 'Path'],
    'file.path.hint': ['Le dossier est la catégorie, le nom du fichier fait l’ID.',
                       'The folder is the category, the file name makes the id.'],
    'file.id': ['ID', 'Id'],
    'file.rename': ['Renommer', 'Rename'],
    'file.delete': ['Supprimer', 'Delete'],
    'file.duplicate': ['Dupliquer', 'Duplicate'],
    'file.delete.confirm': ['Supprimer ce fichier ?', 'Delete this file?'],

    'kind.trainer': ['Dresseur', 'Trainer'],
    'kind.intro': ['Intro', 'Intro'],
    'kind.category': ['Catégorie', 'Category'],
    'kind.advancement': ['Advancement', 'Advancement'],

    'tab.form': ['Formulaire', 'Form'],
    'tab.team': ['Équipe', 'Team'],
    'tab.layers': ['Calques', 'Layers'],
    'tab.json': ['JSON', 'JSON'],
    'tab.preview': ['Aperçu', 'Preview'],

    'team.title': ['Équipe', 'Team'],
    'team.hint': ['Un Pokémon par entrée, au format Showdown. Un export entier collé ici est découpé tout seul.',
                  'One Pokémon per entry, in Showdown format. A whole export pasted here is split on its own.'],
    'team.add': ['Ajouter un Pokémon', 'Add a Pokémon'],
    'team.paste': ['Coller un export entier', 'Paste a whole export'],
    'team.empty': ['Aucun Pokémon. Un dresseur sans équipe ne peut pas se battre.',
                   'No Pokémon. A trainer with no team cannot battle.'],
    'team.extra': ['Lignes maison : Aspects:, Fallback Item:, Alpha: Yes, Tera Type:, Gimmicks:',
                   'Lines of our own: Aspects:, Fallback Item:, Alpha: Yes, Tera Type:, Gimmicks:'],
    'team.count': ['%s Pokémon', '%s Pokémon'],
    'team.tier.hint': ['Équipes par tranche : au combat, la première tranche dont le plafond couvre le niveau du dresseur remplace l’équipe de base.',
      'Teams by level tier: in battle, the first tier whose cap covers the trainer’s level replaces the base team.'],
    'team.tier.default': ['Équipe', 'Team'],
    'team.tier.beyond': ['Au-delà', 'Beyond'],
    'team.tier.upto': ['≤ niv. %s', '≤ lv. %s'],
    'team.tier.open': ['Sans plafond', 'No cap'],
    'team.tier.add': ['Tranche', 'Tier'],
    'team.tier.max': ['Niveau maximum', 'Max level'],
    'team.tier.remove': ['Supprimer la tranche', 'Remove the tier'],
    'team.tier.count': ['+ %s tranches de niveau', '+ %s level tiers'],

    'team.pool.title': ['Tirés au hasard', 'Drawn at random'],
    'team.pool.hint': ['Avant chaque combat, des Pokémon tirés ici complètent l’équipe ci-dessus, qui devient le noyau fixe. L’ordre écrit est gardé.',
      'Before each battle, Pokémon drawn from here complete the team above, which becomes the fixed core. The written order is kept.'],
    'team.pool.add': ['Ajouter une réserve', 'Add a pool'],
    'team.pool.remove': ['Supprimer la réserve', 'Remove the pool'],
    'team.pool.count': ['Combien par combat', 'How many per battle'],
    'team.pool.fill': ['jusqu’à 6', 'up to 6'],
    'team.pool.empty': ['Aucun Pokémon à tirer.', 'No Pokémon to draw.'],
    'team.pool.nocore': ['Aucun Pokémon fixe : toute l’équipe est tirée au hasard.', 'No fixed Pokémon: the whole team is drawn.'],
    'team.pool.summary': ['+ réserve de %s', '+ a pool of %s'],

    'layers.add': ['Ajouter un calque', 'Add a layer'],
    'layers.empty': ['Aucun calque : l’écran serait noir.', 'No layer: the screen would be black.'],
    'layers.order': ['Dessinés dans cet ordre, le premier derrière.', 'Drawn in this order, the first one behind.'],
    'layers.up': ['Monter', 'Move up'],
    'layers.down': ['Descendre', 'Move down'],
    'layers.hide': ['Masquer dans l’aperçu', 'Hide in the preview'],
    'layers.duplicate': ['Dupliquer', 'Duplicate'],
    'layers.remove': ['Retirer', 'Remove'],
    'layers.part.place': ['Où', 'Where'],
    'layers.part.time': ['Quand', 'When'],
    'layers.part.sound': ['Son', 'Sound'],

    'stage.layout': ['Mise en page', 'Layout'],
    'stage.play': ['Animation', 'Animation'],
    'stage.hint': ['Clique un calque pour le prendre, glisse-le pour le placer, tire un coin pour le redimensionner.',
                   'Click a layer to take it, drag it to place it, pull a corner to resize it.'],
    'stage.hint.play': ['L’animation telle que le mod la dessine. Repasse en Mise en page pour déplacer un calque.',
                        'The animation as the mod draws it. Switch back to Layout to move a layer.'],
    'stage.keys': ['Flèches : 1 px · Maj : 10 px ou tout droit · Alt : sans aimant · Suppr : retirer · Ctrl+D : dupliquer',
                   'Arrows: 1 px · Shift: 10 px, or straight · Alt: no snapping · Delete: remove · Ctrl+D: duplicate'],
    'stage.snap': ['Aimanter', 'Snap'],
    'stage.grid': ['Repères', 'Guides'],
    'stage.anchor.hint': ['Le point d’où part le décalage. En changer ne déplace pas le calque : c’est ce à quoi il se tient.',
                          'The point the offset starts from. Changing it does not move the layer: it is what the layer holds on to.'],

    'timeline.title': ['Chronologie', 'Timeline'],
    'timeline.hint': ['Clique la règle pour voir un tick.', 'Click the ruler to see a tick.'],
    'timeline.bar': ['Glisser : le tick d’entrée · le bord droit : la durée de l’entrée',
                     'Drag: the entrance tick · its right edge: how long the entrance takes'],

    'preview.play': ['Lire', 'Play'],
    'preview.pause': ['Pause', 'Pause'],
    'preview.restart': ['Reprendre du début', 'From the start'],
    'preview.tick': ['Tick', 'Tick'],
    'preview.skin': ['Skin de l’aperçu', 'Preview skin'],
    'preview.skin.hint': ['Un pseudo Minecraft, pour voir la figure du dresseur. Rien n’en sort dans le JSON.',
                          'A Minecraft username, to see the trainer figure. None of it reaches the JSON.'],
    'preview.player': ['Le joueur', 'The player'],
    'preview.trainer': ['Le dresseur', 'The trainer'],
    'preview.note': ['Les figures et les Pokémon sont dessinés à plat : en jeu, ce sont des modèles.',
                     'Figures and Pokémon are drawn flat here: in game they are models.'],
    'preview.texture.missing': ['Texture absente de l’aperçu', 'Texture missing from the preview'],
    'preview.drop': ['Dépose un PNG pour le voir ici', 'Drop a PNG to see it here'],

    'json.copy': ['Copier', 'Copy'],
    'json.copied': ['Copié', 'Copied'],
    'json.paste': ['Remplacer par du JSON collé', 'Replace with pasted JSON'],
    'json.invalid': ['JSON invalide : %s', 'Invalid JSON: %s'],

    'check.ok': ['Rien à signaler.', 'Nothing to report.'],
    'check.title': ['Vérifications', 'Checks'],
    'check.errors': ['%s erreur(s)', '%s error(s)'],
    'check.warnings': ['%s avertissement(s)', '%s warning(s)'],

    'adv.criteria': ['Ce qu’il faut faire', 'What it takes'],
    'adv.mode.trainer': ['Battre un dresseur précis', 'Defeat one trainer'],
    'adv.mode.count': ['Battre un nombre de dresseurs', 'Defeat a number of trainers'],
    'adv.parent': ['Advancement parent', 'Parent advancement'],
    'adv.frame': ['Cadre', 'Frame'],
    'adv.frame.task': ['Normal', 'Task'],
    'adv.frame.goal': ['Objectif', 'Goal'],
    'adv.frame.challenge': ['Défi', 'Challenge'],
    'adv.icon': ['Icône', 'Icon'],
    'adv.title': ['Titre', 'Title'],
    'adv.description': ['Description', 'Description'],
    'adv.toast': ['Notification', 'Toast'],
    'adv.announce': ['Annonce dans le chat', 'Announce in chat'],
    'adv.hidden': ['Caché dans l’arbre', 'Hidden in the tree'],
    'adv.trainer': ['ID du dresseur', 'Trainer id'],
    'adv.count': ['Combien', 'How many'],
    'adv.category': ['Limité à la catégorie', 'Limited to category'],
    'adv.pack': ['Limité au pack', 'Limited to pack'],

    'pack.archive': ['Format de l’archive', 'Archive format'],
    'pack.archive.zip': ['.zip — mods/, datapacks/ ou resourcepacks/', '.zip — mods/, datapacks/ or resourcepacks/'],
    'pack.archive.jar': ['.jar — mods/ seul, dépendance déclarée', '.jar — mods/ only, dependency declared'],
    'pack.archive.hint': [
      'Le .zip se charge des trois endroits, mais chacun ne lit qu’une moitié : datapacks/ les dresseurs, resourcepacks/ les assets, mods/ les deux. Le .jar porte un fabric.mod.json, donc le jeu refuse de démarrer sans le mod - et il ne va que dans mods/.',
      'A .zip loads from all three places, but each reads one half only: datapacks/ the trainers, resourcepacks/ the assets, mods/ both. A .jar carries a fabric.mod.json, so the game refuses to start without the mod - and it only goes in mods/.'],

    'assets.title': ['Ressources', 'Assets'],
    'assets.hint': [
      'Les musiques, les skins et les images d’intro voyagent dans le même fichier que les dresseurs. Le sounds.json est écrit tout seul, à partir de ce qui est ici.',
      'Music, skins and intro images travel in the same file as the trainers. The sounds.json is written on its own, from what sits here.'],
    'assets.add': ['Ajouter un fichier', 'Add a file'],
    'category.root': ['— Racine —', '— Root —'],
    'category.pick': ['Le dossier du dresseur, qui est sa catégorie',
                      'The trainer’s folder, which is its category'],
    'ref.empty': ['— Vide —', '— Empty —'],
    'ref.typed': ['— Saisi à la main —', '— Typed by hand —'],
    'ref.pack': ['Dans ce pack', 'In this pack'],
    'ref.mod': ['Livré avec le mod', 'Shipped with the mod'],
    'assets.pick': ['Importer…', 'Import…'],
    'assets.pick.hint': ['Choisir un fichier : il entre dans le pack et remplit ce champ.',
                         'Choose a file: it goes into the pack and fills this field.'],
    'assets.copy': ['Copier la référence', 'Copy the reference'],
    'assets.listen': ['Écouter', 'Listen'],
    'assets.subtitle': ['Sous-titre (facultatif)', 'Subtitle (optional)'],
    'assets.delete.confirm': ['Retirer ce fichier du pack ?', 'Remove this file from the pack?'],
    'assets.wrong': ['Ce type de ressource attend un fichier .%s', 'This kind of asset expects a .%s file'],
    'assets.drop.skin': ['Ou dépose un PNG ici : il entre dans le pack',
                        'Or drop a PNG here: it goes into the pack'],
    'assets.drop.texture': ['Dépose un PNG pour ce calque, ou clique ici',
                            'Drop a PNG for this layer, or click here'],
    'assets.sounds.hint': [
      'Écrit à la publication. La clé est ce qu’un dresseur nomme ; stream vaut true pour une musique, qui dure et boucle.',
      'Written at export time. The key is what a trainer names; stream is true for music, which runs long and loops.'],
    'assets.size': ['%s au total', '%s in total'],

    'lang.title': ['Traductions', 'Translations'],
    'lang.hint': [
      'Une clé de traduction est résolue par le client : chaque joueur voit le texte dans sa langue, nom flottant compris. Sans texte, Minecraft affiche la clé telle quelle.',
      'A translation key is resolved by the client: every player sees the text in their own language, floating name included. With no text, Minecraft shows the key as it is.'],
    'lang.key': ['Clé', 'Key'],
    'lang.add': ['Une langue', 'A language'],
    'lang.add.prompt': ['Code de langue (fr_fr, en_us, es_es…)', 'Language code (fr_fr, en_us, es_es…)'],
    'lang.empty': [
      'Aucune clé pour l’instant. Écris du texte dans un dresseur, puis « Clés de traduction ».',
      'No key yet. Write text in a trainer, then use "Translation keys".'],
    'lang.keyify': ['Clés de traduction', 'Translation keys'],
    'lang.keyify.hint': [
      'Remplace les textes de ce dresseur par des clés, et range les phrases dans la première langue.',
      'Replaces this trainer’s texts with keys, and files the sentences under the first language.'],

    'list.add': ['Ajouter', 'Add'],
    'list.remove': ['Retirer', 'Remove'],
    'list.empty': ['Vide', 'Empty'],
    'null.silence': ['Silence (null)', 'Silence (null)'],
    'doc.open': ['Lire la doc', 'Read the docs'],
    'yes': ['Oui', 'Yes'],
    'no': ['Non', 'No']
  };

  let lang = 'fr';
  const listeners = [];

  const index = () => (lang === 'fr' ? 0 : 1);

  return {
    get lang() { return lang; },
    set(next) {
      if (next === lang) return;
      lang = next;
      try { localStorage.setItem('ct-lang', next); } catch (e) { /* private window */ }
      listeners.forEach((fn) => fn(lang));
    },
    restore() {
      try {
        const saved = localStorage.getItem('ct-lang');
        if (saved === 'fr' || saved === 'en') lang = saved;
        else if ((navigator.language || '').slice(0, 2) !== 'fr') lang = 'en';
      } catch (e) { /* private window */ }
    },
    onChange(fn) { listeners.push(fn); },
    /** A chrome string, with %s filled in by the arguments given. */
    t(key, ...args) {
      const entry = STRINGS[key];
      if (!entry) return key;
      return args.reduce((text, arg) => text.replace('%s', arg), entry[index()]);
    },
    /**
     * A count and the noun it counts, agreeing with it.
     *
     * The threshold is not the same in the two languages: French keeps the singular at zero
     * ("0 fichier"), English does not ("0 files"). That is why this lives here, where the
     * language is known, rather than being a ternary at each call site.
     */
    plural(count, one, many) {
      const single = lang === 'fr' ? count < 2 : count === 1;
      return count + ' ' + this.t(single ? one : many);
    },
    /** A { fr, en } pair from the schema. */
    of(pair) {
      if (!pair) return '';
      return lang === 'fr' ? pair.fr : pair.en;
    }
  };
})();
