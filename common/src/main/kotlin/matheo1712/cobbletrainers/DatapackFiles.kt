package matheo1712.cobbletrainers

import com.google.gson.Gson
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.resources.Resource
import net.minecraft.server.packs.resources.ResourceManager

/**
 * How the registries read their folder of [CobblemonTrainers.DATAPACK_ROOT]: every `.json`
 * under it, named by its path below that folder - `trainers/champions/erika.json` is
 * `<ns>:champions/erika`, and the folder itself never counts in an ID.
 *
 * One reading for the trainers, the intros and the leagues, so a rule about where a file sits
 * or what it is called holds for all three.
 */
internal object DatapackFiles {

    private const val EXTENSION = ".json"

    private val GSON = Gson()

    /** Every JSON file of [directory], with its ID and its own location for the log. */
    fun forEach(
        manager: ResourceManager,
        directory: String,
        action: (id: ResourceLocation, file: ResourceLocation, resource: Resource) -> Unit
    ) {
        manager.listResources(directory) { it.path.endsWith(EXTENSION) }.forEach { (file, resource) ->
            val path = file.path.removePrefix("$directory/").removeSuffix(EXTENSION)
            ResourceLocation.tryBuild(file.namespace, path)?.let { action(it, file, resource) }
        }
    }

    /**
     * Reads one file as [type] and hands it to [accept]. Whatever goes wrong - the JSON or what
     * [accept] does with it - costs that file and is logged, never the rest of the reload.
     */
    fun <T> read(file: ResourceLocation, resource: Resource, type: Class<T>, accept: (T) -> Unit) {
        try {
            resource.openAsReader().use { accept(GSON.fromJson(it, type)) }
        } catch (e: Exception) {
            CobblemonTrainers.LOGGER.error("Failed to load {}", file, e)
        }
    }

    /** [forEach] and [read] together, for a folder that holds one kind of file. */
    fun <T> load(manager: ResourceManager, directory: String, type: Class<T>, accept: (ResourceLocation, T) -> Unit) =
        forEach(manager, directory) { id, file, resource -> read(file, resource, type) { accept(id, it) } }

    /**
     * What a file wrote to name another one: anything with a colon is a full ID, and a bare
     * name belongs to [namespace]. Null for a blank or illegal name.
     */
    fun idOf(declared: String, namespace: String): ResourceLocation? {
        val trimmed = declared.trim().lowercase()
        if (trimmed.isEmpty()) return null
        return if (':' in trimmed) ResourceLocation.tryParse(trimmed) else ResourceLocation.tryBuild(namespace, trimmed)
    }
}
