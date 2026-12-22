package matheo1712.cobbletrainers.trainers

import com.cobblemon.mod.common.api.npc.NPCClasses
import com.cobblemon.mod.common.api.storage.party.NPCPartyStore
import com.cobblemon.mod.common.entity.npc.NPCEntity
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.life.TrainerHealing
import matheo1712.cobbletrainers.parser.ShowdownTeamParser
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.phys.Vec3

/**
 * Creates and spawns [com.cobblemon.mod.common.entity.npc.NPCEntity] instances from a [TrainerDefinition].
 */
object TrainerSpawner {

    /**
     * The NPC classes shipped by the mod. Datapacks configure trainers, never NPC classes:
     * what used to be worth changing there now lives on [TrainerDefinition].
     *
     * Battle format and AI difficulty are applied per entity, so they need no variant. Party
     * healing is the exception: Cobblemon only reads `autoHealParty` from the class
     * (`NPCBattleActor` and `PokemonBattle` both go through `npc.npc.autoHealParty`), so the
     * mod ships one class per value of that boolean. Keep the two files identical apart from
     * that one field - see [npcClassFor] for which one a trainer gets.
     */
    val NPC_CLASS_HEALING: ResourceLocation = CobblemonTrainers.id("trainer")
    val NPC_CLASS_NO_HEALING: ResourceLocation = CobblemonTrainers.id("trainer_no_heal")

    /**
     * The NPC class a trainer runs on.
     *
     * Cobblemon's healing is instant and invisible: a trainer on the healing class is never hurt
     * long enough to need a machine. So a trainer who uses one ([TrainerEntitySettings.healAtMachine])
     * is on the class that does not heal, even with `battle.healParty`, and the mod keeps that
     * promise itself - the machine trip, or [matheo1712.cobbletrainers.life.TrainerHealing]'s
     * fallbacks when there is no machine to walk to.
     */
    fun npcClassFor(definition: TrainerDefinition): ResourceLocation =
        if (definition.battle.healParty && !definition.entity.healAtMachine) NPC_CLASS_HEALING else NPC_CLASS_NO_HEALING

    private val LOGGER = CobblemonTrainers.LOGGER

    /**
     * Spawns a trainer in the world at the given position.
     *
     * @param yRot Which way the trainer faces, in degrees.
     * @param extraAspects Aspects applied on top of the trainer ID one. Used by the trainer
     *   spawner block to mark the trainers it owns; aspects are saved to NBT, so such a mark
     *   survives a restart.
     * @param identityAspect The aspect saying what this NPC is. A trainer's names its
     *   definition; a league's host is spawned through here too and names its league instead,
     *   which is all that tells the two apart on right-click.
     * @return the spawned [com.cobblemon.mod.common.entity.npc.NPCEntity], or null on failure.
     */
    fun spawn(
        server: MinecraftServer,
        level: ServerLevel,
        position: Vec3,
        definition: TrainerDefinition,
        trainerId: ResourceLocation,
        yRot: Float = 0f,
        extraAspects: Collection<String> = emptyList(),
        identityAspect: String = TrainerAspects.TRAINER.of(trainerId)
    ): NPCEntity? {
        // 1. Resolve the NPC class shipped by the mod. No fallback to an arbitrary class:
        //    failing loudly beats spawning an NPC that behaves unpredictably.
        val npcClassId = npcClassFor(definition)
        val npcClass = NPCClasses.getByIdentifier(npcClassId) ?: run {
            LOGGER.error(
                "NPC class {} is missing - is the mod's data pack loaded? Available classes: {}",
                npcClassId,
                NPCClasses.classes.joinToString(", ") { it.id.toString() }
            )
            return null
        }

        // 2. Create and position the entity
        val npc = NPCEntity(level)
        npc.npc = npcClass
        npc.moveTo(position.x, position.y, position.z, yRot, npc.xRot)
        // moveTo only sets the entity rotation; without these the trainer stands facing the
        // right way but with its body and head turned to whatever the defaults were.
        npc.yBodyRot = yRot
        npc.yHeadRot = yRot

        // 3. Display name. The npc.npc setter assigns a random one from the class, so this
        //    has to come after. Translatable so a resource pack may localise it.
        npc.customName = Component.translatable(definition.name)

        // 4. Tag the entity with its trainer ID. Applied aspects are serialized to NBT, which
        //    is how the definition is found again after a restart.
        npc.appliedAspects.add(identityAspect)
        npc.appliedAspects.addAll(extraAspects)
        // A custom resolver owns its geometry, texture and pose. Do not impose player-rig
        // aspects on it, and never change the NPC class shared by all trainers.
        val modelId = definition.skin.modelId()
        if (modelId == null) npc.appliedAspects.add("model-default")
        else npc.appliedAspects.addAll(definition.skin.modelAspects())
        // The name beside the bytes. The image still arrives through NPC_PLAYER_TEXTURE, so
        // nothing has to be installed client-side; this only lets a client that *does* hold the
        // same file in a resource pack draw that one instead.
        definition.skin.textureId()?.let {
            npc.appliedAspects.add(TrainerAspects.SKIN.of(it))
            // Same for the rig: the declared one wins on the client, and is right from the first frame.
            definition.skin.rig()?.let { rig ->
                npc.appliedAspects.add(TrainerAspects.RIG.of(rig))
                npc.appliedAspects -= "model-default"
                npc.appliedAspects += "model-$rig"
            }
        }

        // 5. Battle AI difficulty, overridden per entity so every trainer can differ while
        //    sharing one NPC class. Cobblemon clamps it to 0..5 anyway.
        npc.skill = definition.battle.difficulty.coerceIn(0, 5)

        // 6. initialize() resets `party` to whatever the NPC class provides, so the trainer
        //    team has to be assigned afterwards.
        npc.initialize(definition.battle.level.value)
        // Cobblemon synchronizes this override and persists it as ForcedResourceIdentifier.
        if (modelId != null) npc.forcedResourceIdentifier = modelId

        applyTeam(npc, definition, trainerId, definition.battle.level.value)
        TrainerOutfit.dress(npc, definition.cosmetics)
        npc.updateAspects()

        // 7. The skin arrives asynchronously, after the entity is spawned.
        if (modelId == null) applySkin(server, npc, definition.skin)

        if (!level.addFreshEntity(npc)) {
            LOGGER.error("Failed to spawn trainer {}", trainerId)
            return null
        }

        LOGGER.info(
            "Spawned trainer {} at {}, {}, {}",
            trainerId,
            position.x.toInt(),
            position.y.toInt(),
            position.z.toInt()
        )
        return npc
    }

    /**
     * Builds the team and assigns it to the entity.
     *
     * The team is deliberately set on `npc.party` (the entity store) rather than
     * `npc.npc.party`: the NPC class is a singleton shared by every NPC of that class, so
     * changing its team would replace it for all of them.
     *
     * The store is filled here instead of through `SimplePartyProvider`: its `provide()`
     * starts by calling `PokemonProperties.copy()`, which round-trips through
     * `saveToJSON`/`loadFromJSON` - and that pair, unlike `saveToNBT`, does not carry
     * `nickname`, so a Showdown nickname was silently lost on the way to the party. What
     * `provide()` does beyond that copy is the level default and the store itself, both
     * reproduced below.
     */
    /**
     * Rebuilds the trainer's party when the level tier of this battle is not the one it was
     * built from - see [TrainerTeams]. A trainer without `teams` is never touched.
     *
     * Rebuilding throws away the wear a `healParty: false` trainer carried: it is another team,
     * so there is nothing to carry it over to.
     */
    fun ensureTeam(npc: NPCEntity, definition: TrainerDefinition, trainerId: ResourceLocation, level: Int) {
        if (definition.teams.isEmpty()) return
        val key = TrainerAspects.TEAM.of(TrainerTeams.keyFor(definition, level))
        if (key in npc.appliedAspects) return

        LOGGER.debug("Trainer {} switches to team tier {} for level {}", trainerId, key, level)
        applyTeam(npc, definition, trainerId, level)
        npc.updateAspects()
    }

    /**
     * Draws a new team before a battle, for a trainer with a `teamPool` at this [level]. Called
     * before the versus screen, which may show the team: what it shows is what is fought.
     *
     * A `battle.healParty: false` trainer keeps the team it has while that team is hurt. Carrying
     * damage over is the point of that setting, and a fresh draw would be a full heal; once the
     * team is whole again - a healing machine - the next battle draws another.
     */
    fun redraw(npc: NPCEntity, definition: TrainerDefinition, trainerId: ResourceLocation, level: Int) {
        if (!TrainerTeams.draws(definition, level)) return
        if (!definition.battle.healParty && npc.party?.let(TrainerHealing::isHurt) == true) return

        applyTeam(npc, definition, trainerId, level)
        npc.updateAspects()
    }

    /**
     * Builds the party of the level tier [level] falls in, drawing from its pool if it has one,
     * and records both on the entity. The caller refreshes the aspects.
     */
    private fun applyTeam(npc: NPCEntity, definition: TrainerDefinition, trainerId: ResourceLocation, level: Int) {
        TrainerAspects.TEAM.set(npc.appliedAspects, TrainerTeams.keyFor(definition, level))
        val drawn = TrainerTeams.draw(definition, level)
        npc.appliedAspects.removeIf(TrainerAspects.DRAW::matches)
        if (drawn.isNotEmpty()) npc.appliedAspects += TrainerAspects.DRAW.of(drawn)

        // The party is replaced even when this tier has nobody to give: keeping the previous tier's
        // Pokémon under the new tier's name would fight with a team no screen describes.
        val team = TrainerTeams.teamFor(definition, level, drawn)
        if (team.isEmpty()) {
            if (npc.party != null) npc.party = NPCPartyStore(npc)
            return
        }

        val pokemonProps = ShowdownTeamParser.parse(team)
        if (pokemonProps.isEmpty()) {
            LOGGER.warn("Trainer {} has no valid Pokémon in its team", trainerId)
            if (npc.party != null) npc.party = NPCPartyStore(npc)
            return
        }

        val party = NPCPartyStore(npc)
        for (properties in pokemonProps) {
            // A `Level:` line on the Pokémon wins over the trainer-wide level.
            if (properties.level == null) {
                properties.level = definition.battle.level.value
            }
            // create() is where a property the parser accepted meets Cobblemon's registries -
            // an unknown species or held item throws here. One bad entry costs its Pokémon, not
            // the trainer, and not the tick that asked for the spawn.
            try {
                party.add(ShowdownTeamParser.createPokemon(properties))
            } catch (e: Exception) {
                LOGGER.warn("Skipping a Pokémon of trainer {}: {} ({})", trainerId, e.message, properties.asString(" "))
            }
        }
        npc.party = party
    }

    /**
     * Applies a skin to the NPC.
     *
     * Everything that can block - profile lookup, download, pack read - is [TrainerSkins]'
     * business; only the application to the entity comes back through the server thread. On
     * failure the NPC keeps the default skin of its class.
     */
    private fun applySkin(server: MinecraftServer, npc: NPCEntity, skin: TrainerSkin) {
        TrainerSkins.resolveAsync(server, skin) { texture ->
            if (texture == null) return@resolveAsync

            server.execute {
                if (!npc.isAlive) return@execute
                // Mirrors NPCEntity.loadTexture() without its network I/O: the model-*
                // aspects decide which rig is used when rendering.
                npc.appliedAspects -= "model-default"
                npc.appliedAspects -= "model-slim"
                npc.appliedAspects += "model-${texture.model.name.lowercase()}"
                npc.entityData.set(NPCEntity.NPC_PLAYER_TEXTURE, texture)
                npc.updateAspects()
            }
        }
    }
}
