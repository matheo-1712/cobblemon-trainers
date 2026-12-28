package matheo1712.cobbletrainers.config

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.platform.Platform
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * `config/cobblemon-trainers.json`, and the settings currently in force.
 *
 * Read once when the mod starts, then only by `/cobblemontrainers config reload`. It belongs to
 * whoever runs the world: the server, or the game itself in single player. A client's copy means
 * nothing on somebody else's server.
 *
 * **The file is the admin's.** The mod creates the one that is missing, and past that writes a
 * single section of it: [editDisabled], when a command asks. A value it could not use, or a key it
 * does not know, is left as it was typed.
 */
object ServerConfigFile {

    const val FILE_NAME = "${CobblemonTrainers.MOD_ID}.json"

    private val path: Path get() = Platform.current.gameDirectory.resolve("config").resolve(FILE_NAME)

    /** Nulls are written back too: they are something the admin typed. */
    private val GSON = GsonBuilder().setPrettyPrinting().serializeNulls().disableHtmlEscaping().create()

    /** Read at the moment of use, never kept: a reload swaps the whole object. */
    @Volatile
    var current = ServerConfig()
        private set

    /**
     * Reads the file again and puts it in force.
     *
     * @return how many of its values were not usable, or null when the file could not be read at
     *   all - the settings already in force then stay.
     */
    fun reload(): Int? {
        val parsed = load(path) ?: return null
        current = parsed.config
        return parsed.problems.size
    }

    /**
     * Changes what is disabled, in the file and in force. The other settings stay as they are in
     * force: hand edits waiting for a reload are kept in the file, not slipped in here.
     *
     * @return whether that changed anything, or null when the file could not be read or written -
     *   nothing is changed then, or the next restart would quietly undo it.
     */
    fun editDisabled(edit: (DisabledTrainers) -> DisabledTrainers): Boolean? {
        val before = load(path)?.config?.disabled ?: return null
        val after = edit(before)
        if (after != before && !writeDisabled(path, after)) return null
        // Even when the file already said so: it may have been edited by hand since the last read.
        val changed = after != current.disabled
        current = current.copy(disabled = after)
        return changed || after != before
    }

    internal fun writeDisabled(file: Path, disabled: DisabledTrainers): Boolean = try {
        val root = JsonParser.parseString(Files.readString(file)).asJsonObject
        root.add(ServerConfig.DISABLED, ServerConfig.toJson(disabled))
        write(file, root)
        true
    } catch (e: IOException) {
        CobblemonTrainers.LOGGER.error("Could not write {}", file, e)
        false
    }

    /** Through a second file, so that a crash halfway leaves the old one rather than half of one. */
    private fun write(file: Path, json: JsonObject) {
        Files.createDirectories(file.parent)
        val draft = file.resolveSibling("${file.fileName}.tmp")
        Files.writeString(draft, GSON.toJson(json) + "\n")
        Files.move(draft, file, StandardCopyOption.REPLACE_EXISTING)
    }

    /** Reads [file], creating it with the defaults when it is missing. Null when it is unreadable. */
    internal fun load(file: Path): ServerConfig.Parsed? {
        if (Files.notExists(file)) return ServerConfig.Parsed(ServerConfig().also { create(file, it) }, emptyList())

        val parsed = try {
            ServerConfig.parse(Files.readString(file))
        } catch (e: IOException) {
            CobblemonTrainers.LOGGER.error("Could not read {}", file, e)
            return null
        } catch (e: JsonParseException) {
            CobblemonTrainers.LOGGER.error("{} is not valid JSON, so none of it is used: {}", file, e.message)
            return null
        }
        parsed.problems.forEach { CobblemonTrainers.LOGGER.warn("{}: {}", FILE_NAME, it) }
        return parsed
    }

    /** A folder that cannot be written to costs the file, not the start of the server. */
    private fun create(file: Path, config: ServerConfig) {
        try {
            write(file, config.toJson())
        } catch (e: IOException) {
            CobblemonTrainers.LOGGER.warn("Could not create {}, using the default settings", file, e)
        }
    }
}
