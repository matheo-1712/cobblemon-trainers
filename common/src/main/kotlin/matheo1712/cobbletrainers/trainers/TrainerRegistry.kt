package matheo1712.cobbletrainers.trainers

import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.DatapackFiles
import matheo1712.cobbletrainers.config.ServerConfigFile
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.resources.ResourceManager

/**
 * In-memory registry of the available trainers and their categories.
 *
 * Trainers come from datapacks only: any pack may provide
 * `data/<namespace>/cobblemontrainers/trainers/<path>.json`, including the mod itself. The
 * trainer ID is `<namespace>:<path>`, the path being everything under the directory, subfolders
 * included - so `cobblemontrainers/trainers/champions/erika.json` is
 * `<namespace>:champions/erika`. A pack loaded later overrides a trainer with the same ID,
 * following the usual datapack stacking rules.
 *
 * **A folder is a category.** The directory a trainer sits in is its category, which is what
 * the battle phone groups on and what a `victories` requirement may be counted over. A
 * category describes itself through [CATEGORY_FILE], and a pack can set its global display
 * position through [PACK_FILE]. Everything else in the folder is a trainer. See
 * [TrainerCategory] and [TrainerPack].
 *
 * Reloading is driven by the server resource manager (see [matheo1712.cobbletrainers.CobblemonTrainers.onInitialize]),
 * so `/reload` reloads trainers too.
 */
object TrainerRegistry {

    /**
     * Directory scanned inside datapacks, under the mod's own
     * [root][CobblemonTrainers.DATAPACK_ROOT] - itself one level under `data/<namespace>/`,
     * the layout Cobblemon's own registries use (`data/<namespace>/species/`, `.../npcs/`).
     *
     * The root is named after the mod rather than `trainers/`, so a pack that also declares
     * trainers for another mod cannot collide with ours; the `trainers/` folder inside it is
     * what leaves room for everything else the mod reads from a pack, the intros first.
     *
     * The prefix is stripped from the ID, so moving the files here left every trainer ID
     * alone - which is what [TrainerProgress] and the advancements of a pack are keyed on.
     */
    const val DATAPACK_DIRECTORY = "${CobblemonTrainers.DATAPACK_ROOT}/trainers"

    /**
     * `champions/category.json` describes the `champions` folder; `pack.json` at this directory's
     * root sets the whole namespace's display order.
     */
    const val CATEGORY_FILE = "category"
    const val PACK_FILE = "pack"

    private const val PATH_SEPARATOR = '/'

    private val trainers = mutableMapOf<ResourceLocation, TrainerDefinition>()
    private val categories = mutableMapOf<ResourceLocation, TrainerCategory>()
    private val packs = mutableMapOf<String, TrainerPack>()

    /**
     * [listed] in reading order, sorted once per reload rather than once per caller: the
     * battle phone asks for it while building every line it sends, and a `victories`
     * requirement asks again for every trainer it evaluates.
     */
    private var listedOrder: List<Pair<ResourceLocation, TrainerDefinition>> = emptyList()

    fun reload(manager: ResourceManager) {
        trainers.clear()
        categories.clear()
        packs.clear()

        DatapackFiles.forEach(manager, DATAPACK_DIRECTORY) { id, file, resource ->
            val name = id.path.substringAfterLast(PATH_SEPARATOR)
            when {
                id.path == PACK_FILE ->
                    DatapackFiles.read(file, resource, TrainerPack::class.java) { packs[id.namespace] = it }

                name == CATEGORY_FILE -> {
                    val folder = id.path.substringBeforeLast(PATH_SEPARATOR, "")
                    if (folder.isEmpty()) {
                        CobblemonTrainers.LOGGER.warn(
                            "Ignoring {}: a {}.json describes the folder it sits in, and this one sits in none",
                            file, CATEGORY_FILE
                        )
                    } else {
                        DatapackFiles.read(file, resource, TrainerCategory::class.java) {
                            categories[ResourceLocation.fromNamespaceAndPath(id.namespace, folder)] = it
                        }
                    }
                }

                else -> DatapackFiles.read(file, resource, TrainerDefinition::class.java) { definition ->
                    definition.validate(id)
                    trainers[id] = definition
                }
            }
        }

        listedOrder = sortForDisplay(trainers.filterValues { it.progress.listed }.toList())

        CobblemonTrainers.LOGGER.info(
            "Loaded {} trainer(s) in {} categor(y/ies): {}",
            trainers.size,
            categories.size,
            trainers.keys.joinToString(", ")
        )
    }

    /**
     * Resolves the ID typed in the command.
     *
     * Brigadier always yields a complete [ResourceLocation]: a bare name arrives under the
     * `minecraft` namespace. So try the exact ID first, then, if the namespace is the default
     * one, the mod namespace, then any namespace holding that path, and finally any trainer
     * whose file is named that way whatever folder it sits in - `/spawntrainer erika` finds
     * `mon_pack:champions/erika`.
     */
    fun resolveId(input: ResourceLocation): ResourceLocation? {
        if (input in trainers) return input
        if (input.namespace != ResourceLocation.DEFAULT_NAMESPACE) return null

        ResourceLocation.tryBuild(CobblemonTrainers.MOD_ID, input.path)
            ?.takeIf { it in trainers }
            ?.let { return it }

        return trainers.keys.firstOrNull { it.path == input.path }
            ?: trainers.keys.firstOrNull { it.fileName() == input.path }
    }

    /**
     * Reads the trainer ID tagged on an NPC entity through its applied aspects.
     *
     * The aspect is written at spawn time and saved to NBT, so the link survives a restart.
     * The ID is returned whether or not a definition still carries it: a trainer dropped from
     * the datapacks keeps its identity, which is what [TrainerProgress] is keyed on.
     */
    fun idFromAspects(aspects: Collection<String>): ResourceLocation? = TrainerAspects.TRAINER.read(aspects)

    /** Finds the trainer tagged on an NPC entity, or null if it is not one of ours. */
    fun findByAspects(aspects: Collection<String>): TrainerDefinition? =
        idFromAspects(aspects)?.let { trainers[it] }

    fun get(id: ResourceLocation): TrainerDefinition? = trainers[id]

    /**
     * Whether the admin turned that trainer off, alone or with its pack.
     *
     * Asked at each door - what spawns a trainer, what lists them, what opens a battle - rather
     * than hidden behind [get]: one still standing in the world, or in the middle of a battle,
     * has to keep its definition, or it would fight with no rules and end with no result.
     */
    fun isDisabled(id: ResourceLocation): Boolean = id in ServerConfigFile.current.disabled

    /**
     * The trainer's name as a player reads it, or its ID for one that no pack provides any more
     * or that has no name - a message naming nobody would say less than the ID does.
     */
    fun displayName(id: ResourceLocation): MutableComponent =
        get(id)?.name?.takeIf { it.isNotBlank() }?.let { Component.translatable(it) }
            ?: Component.literal(id.toString())
    fun allIds(): Set<ResourceLocation> = trainers.keys.toSet()

    /**
     * The category a trainer belongs to, which is the folder it sits in, or null for one at
     * the root of the directory.
     */
    fun categoryOf(id: ResourceLocation): ResourceLocation? {
        val folder = id.path.substringBeforeLast(PATH_SEPARATOR, "")
        if (folder.isEmpty()) return null
        return ResourceLocation.tryBuild(id.namespace, folder)
    }

    /** The declared presentation of a category, or null when the pack shipped no file for it. */
    fun category(id: ResourceLocation): TrainerCategory? = categories[id]

    /** What to show as the name of a category: its own if it declares one, else the folder. */
    fun categoryName(id: ResourceLocation): String =
        categories[id]?.name?.takeIf { it.isNotBlank() } ?: id.path

    /**
     * The trainers a progress listing should show - the battle phone and `/listtrainers` - in
     * the order they are meant to be read: by datapack rank, then category, then ID.
     *
     * Everything that presents progress to a player goes through here rather than [allIds]: the
     * demo trainers shipped by this mod and by others are loaded in every world, and a player
     * has no reason to see them among the trainers they are meant to hunt down. See
     * [TrainerProgressRules.listed]. Nor to see one the admin [turned off][isDisabled].
     */
    fun listed(): List<Pair<ResourceLocation, TrainerDefinition>> = listedOrder.filterNot { (id, _) -> isDisabled(id) }

    private fun sortForDisplay(
        entries: List<Pair<ResourceLocation, TrainerDefinition>>
    ): List<Pair<ResourceLocation, TrainerDefinition>> =
        entries.sortedWith(
            compareBy(
                { (id, _) -> packs[id.namespace]?.order ?: TrainerPack.UNORDERED },
                { (id, _) -> id.namespace },
                // Trainers filed at the root of a pack come last, under their own heading: a
                // category is something the pack chose, the root is what is left.
                { (id, _) -> if (categoryOf(id) == null) 1 else 0 },
                { (id, _) -> categoryOf(id)?.let { category(it)?.order } ?: TrainerCategory.UNORDERED },
                { (id, _) -> categoryOf(id)?.path.orEmpty() },
                { (id, _) -> id.path }
            )
        )

    /**
     * The listed trainers a `victories` requirement counts over: every one of them, or only
     * those of one datapack, or only those of one category. A disabled one is not counted: "all of
     * them" has to stay within reach.
     */
    fun listedIds(namespace: String? = null, category: ResourceLocation? = null): List<ResourceLocation> =
        listedOrder.mapNotNull { (id, _) ->
            id.takeIf {
                (namespace == null || it.namespace == namespace) &&
                    (category == null || categoryOf(it) == category) &&
                    !isDisabled(it)
            }
        }

    /** The file name of a trainer, its folders left out. */
    private fun ResourceLocation.fileName(): String = path.substringAfterLast(PATH_SEPARATOR)
}
