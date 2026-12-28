package matheo1712.cobbletrainers.trainers

import net.minecraft.resources.ResourceLocation
import java.util.UUID

/**
 * One kind of `prefix:value` marker the mod applies to an NPC entity.
 *
 * Writing, recognising and reading one back all go through the same instance, so the prefix
 * and the value's text form cannot drift apart between the place that tags an entity and the
 * place that reads it.
 */
class TrainerAspect<T : Any> internal constructor(
    @JvmField val prefix: String,
    private val encode: (T) -> String,
    private val decode: (String) -> T?
) {

    /** The aspect carrying [value]. */
    fun of(value: T): String = prefix + encode(value)

    /** Whether [aspect] is one of these. */
    fun matches(aspect: String): Boolean = aspect.startsWith(prefix)

    /** The value [aspect] carries, or null when it is not one of these or does not decode. */
    fun parse(aspect: String): T? = if (matches(aspect)) decode(aspect.substring(prefix.length)) else null

    /**
     * The value of the first of these among [aspects], or null when there is none or it does
     * not decode. A plain loop: renderers call this once a frame.
     */
    fun read(aspects: Iterable<String>): T? {
        for (aspect in aspects) if (matches(aspect)) return decode(aspect.substring(prefix.length))
        return null
    }

    /** Whether any of [aspects] is one of these, whatever its value. */
    fun isIn(aspects: Iterable<String>): Boolean = aspects.any(::matches)

    /** Replaces whichever of these [aspects] holds by the one carrying [value]. */
    fun set(aspects: MutableCollection<String>, value: T) {
        aspects.removeIf(::matches)
        aspects += of(value)
    }
}

/**
 * Every marker the mod applies to an NPC entity.
 *
 * An aspect buys what would otherwise have to be written by hand: applied aspects are saved to
 * NBT, so a link survives a restart, and synced to every client that can see the entity, at no
 * cost on either side.
 */
object TrainerAspects {

    /**
     * The trainer definition an NPC stands for. The ID is kept whether or not a definition still
     * carries it: a trainer dropped from the datapacks keeps its identity, which is what
     * [TrainerProgress] is keyed on.
     */
    @JvmField
    val TRAINER = location("trainer_id:")

    /**
     * The trainer spawner block that put an NPC there, as [net.minecraft.core.BlockPos.asLong].
     * What lets a block recognise its own leftovers after a restart.
     */
    @JvmField
    val SPAWNER = TrainerAspect<Long>("trainer_spawner:", Long::toString, String::toLongOrNull)

    /**
     * The level tier the entity's party was built from, as [TrainerTeams.keyFor]. Saved with the
     * party, so a restart does not rebuild a team that is already the right one.
     */
    @JvmField
    val TEAM = text("trainer_team:")

    /**
     * Which Pokémon of a `teamPool` the entity's party was completed with, as indices into the
     * pool of its [TEAM] tier: `trainer_draw:0,3,7`. Absent without a pool. Saved with the party,
     * so what a trainer holds is still known after a restart - see [TrainerTeams.heldBy].
     */
    @JvmField
    val DRAW = TrainerAspect<List<Int>>(
        "trainer_draw:",
        { it.joinToString(",") },
        { body -> body.split(',').mapNotNull(String::toIntOrNull) }
    )

    /**
     * One trinket a trainer wears: the place it hangs, then the item ID
     * (`trainer_trinket:wrist:mega_showdown:mega_bracelet`). These have no vanilla equipment
     * slot to sit in - see [TrainerOutfit].
     */
    @JvmField
    val TRINKET = TrainerAspect<Pair<TrainerTrinketSlot, ResourceLocation>>(
        "trainer_trinket:",
        { (slot, item) -> "${slot.id}:$item" },
        { body ->
            val slot = TrainerTrinketSlot.of(body.substringBefore(':'))
            val item = ResourceLocation.tryParse(body.substringAfter(':', ""))
            if (slot != null && item != null) slot to item else null
        }
    )

    /**
     * One Pokémon sitting on a trainer: the shoulder, then the Pokémon as the pack described it
     * (`trainer_shoulder:left:mimikyu shiny=true`). See [TrainerShoulder].
     */
    @JvmField
    val SHOULDER = TrainerAspect<Pair<TrainerShoulder, String>>(
        "trainer_shoulder:",
        { (shoulder, pokemon) -> "${shoulder.id}:$pokemon" },
        { body ->
            val shoulder = TrainerShoulder.of(body.substringBefore(':'))
            val pokemon = body.substringAfter(':', "")
            if (shoulder != null && pokemon.isNotBlank()) shoulder to pokemon else null
        }
    )

    /** The Pokémon a trainer rides, as the pack described it (`trainer_mount:arcanine`). */
    @JvmField
    val MOUNT = text("trainer_mount:")

    /**
     * The texture a `texture` skin declared. The image itself still travels as bytes in
     * `NPC_PLAYER_TEXTURE`; this name beside them lets a client prefer the same file out of its
     * own resource packs - see [matheo1712.cobbletrainers.client.cache.TrainerSkinOverrides].
     */
    @JvmField
    val SKIN = location("trainer_skin:")

    /**
     * The player rig a `texture` skin declared (`slim` or `default`). The client applies it over
     * whatever `model-*` aspect arrived, so the rig always matches the declaration - see
     * `client.PosableStateMixin`.
     */
    @JvmField
    val RIG = text("trainer_rig:")

    /**
     * The player who called a trainer from their battle phone. What lets [TrainerCalls]
     * recognise a called trainer whose call a restart has forgotten.
     */
    @JvmField
    val CALL = uuid("trainer_call:")

    /**
     * The league an NPC is the host of. A host carries this *instead of* [TRAINER]: it is not a
     * trainer, and this is what sends its right-click to
     * [matheo1712.cobbletrainers.league.LeagueDialogue].
     */
    @JvmField
    val LEAGUE_HOST = location("league_host:")

    /**
     * The player a tournament spawned a trainer for. Same idea as [CALL], for
     * [matheo1712.cobbletrainers.league.LeagueRuns].
     */
    @JvmField
    val LEAGUE_RUN = uuid("league_run:")

    /**
     * Where a trainer stands and which way they face when nothing calls them away - see
     * [TrainerPost]. Saved so that a trainer whose chunk unloads halfway to a healing machine
     * still knows where to walk back to, and which way to turn once there.
     */
    @JvmField
    val POST = TrainerAspect<TrainerPost>("trainer_post:", TrainerPost::encode, TrainerPost::decode)

    /**
     * Why a trainer has left their [POST], while they are away from it (`heal`). Its presence is
     * the whole answer to "is this trainer out on an errand" - see
     * [matheo1712.cobbletrainers.life.TrainerHealing.isAway].
     */
    @JvmField
    val TRIP = text("trainer_trip:")

    /**
     * How far away, in blocks, the trainer can be challenged from - `battle.challengeRange`,
     * absent when it is Minecraft's own reach. Carried on the entity because the client is the
     * one that has to know: it decides what a right-click into the distance was aimed at. See
     * [matheo1712.cobbletrainers.battle.TrainerChallengeReach].
     */
    @JvmField
    val CHALLENGE = TrainerAspect<Int>("trainer_challenge:", Int::toString, String::toIntOrNull)

    private fun text(prefix: String) = TrainerAspect<String>(prefix, { it }, { it })

    private fun location(prefix: String) =
        TrainerAspect<ResourceLocation>(prefix, ResourceLocation::toString, ResourceLocation::tryParse)

    private fun uuid(prefix: String) =
        TrainerAspect<UUID>(prefix, UUID::toString) { runCatching { UUID.fromString(it) }.getOrNull() }
}
