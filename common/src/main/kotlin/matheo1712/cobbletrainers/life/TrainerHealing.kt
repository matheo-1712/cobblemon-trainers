package matheo1712.cobbletrainers.life

import com.cobblemon.mod.common.CobblemonBlockEntities
import com.cobblemon.mod.common.api.storage.party.PartyStore
import com.cobblemon.mod.common.block.entity.HealingMachineBlockEntity
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.util.getNearbyBlockEntities
import matheo1712.cobbletrainers.battle.TrainerBattleIntro
import matheo1712.cobbletrainers.dialogue.TrainerDialogue
import matheo1712.cobbletrainers.trainers.TrainerAspects
import matheo1712.cobbletrainers.trainers.TrainerDefinition
import matheo1712.cobbletrainers.trainers.TrainerPost
import matheo1712.cobbletrainers.trainers.TrainerRegistry
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.AABB

/**
 * When a trainer goes to a healing machine, and what happens when there is none to go to.
 *
 * The walking itself is [HealAtMachineGoal]'s; this holds the rules it asks about, so that the
 * battle code can ask the same ones.
 *
 * **When a team "needs" healing** follows `battle.healParty`, which stays the promise it always
 * was:
 * - With `healParty` - the default - the team is whole for every fight. Any scratch sends the
 *   trainer to the machine once the battle is over, and when no machine stands within
 *   `entity.healingRange` of their post, the team is healed on the spot, as Cobblemon used to.
 *   A player who challenges the trainer before they have had time to go is fought at full
 *   strength all the same - see [beforeBattle].
 * - Without it, damage carries over between fights: that is the point of the setting. The
 *   trainer only goes once they have nothing left standing - the moment a real trainer would -
 *   and stays beaten if there is no machine around, as before.
 *
 * Points worth not rediscovering:
 * - **The machine does the healing**, through the very call Cobblemon's own NPCs make:
 *   [HealingMachineBlockEntity.activate] puts the trainer's balls on the tray, plays the sound,
 *   uses up the charge and heals the party when its timer runs out. Nothing is faked here.
 * - **Never while someone is dealing with the trainer** - in a battle, in a conversation, or
 *   watching an intro about to open one. Leaving mid-sentence is the one thing that would make
 *   the trainer feel less alive, not more.
 * - **Called and tournament trainers stay put.** They exist for one battle and leave right
 *   after it; a walk across the room in between would only delay that.
 */
object TrainerHealing {

    /** What [TrainerAspects.TRIP] says while the trainer is away for this. */
    const val TRIP_HEAL = "heal"

    /** Blocks above and below the post a machine may stand - a gym floor, not a tower. */
    private const val VERTICAL_REACH = 4.0

    /** Whether the trainer is out on an errand, away from their post. */
    fun isAway(npc: NPCEntity): Boolean = TrainerAspects.TRIP.isIn(npc.appliedAspects)

    /**
     * Whether someone is dealing with this trainer: a battle - including the few seconds
     * Cobblemon keeps a finished one's id around, which is the pause before they walk off - an
     * intro about to open one, or a dialogue box on their face.
     */
    fun isBusy(npc: NPCEntity): Boolean {
        if (npc.battleIds.isNotEmpty()) return true
        if (TrainerBattleIntro.isPendingFor(npc)) return true
        return npc.level().players().any { it is ServerPlayer && TrainerDialogue.isTalking(it, npc) }
    }

    /**
     * Whether [party] is hurt enough for this trainer to go and heal it.
     *
     * Missing PP counts with `healParty`: a team restored "to full" that cannot use its best
     * move would be a team the setting did not keep its word about.
     */
    fun needsHeal(party: PartyStore, definition: TrainerDefinition): Boolean {
        val team = party.toList()
        if (team.isEmpty()) return false
        if (!definition.battle.healParty) return team.all { it.isFainted() }
        return isHurt(party)
    }

    /** Whether anything at all is missing from [party]: HP, PP, or a clean bill of health. */
    fun isHurt(party: PartyStore): Boolean = party.toList().any { pokemon ->
        pokemon.isFainted() ||
            pokemon.currentHealth < pokemon.maxHealth ||
            pokemon.status != null ||
            pokemon.moveSet.any { it.currentPp < it.maxPp }
    }

    /**
     * The machine this trainer should walk to now, or null when they stay where they are.
     *
     * Settles the no-machine case on the way: a `healParty` trainer with nothing to walk to is
     * healed here, exactly as the NPC class used to do it. A machine that exists but cannot be
     * used right now - a player on it, its charge spent - is waited for instead: it will be
     * free again, and until then [beforeBattle] keeps the fights fair.
     */
    fun tripTarget(npc: NPCEntity, level: ServerLevel): BlockPos? {
        val definition = TrainerRegistry.findByAspects(npc.aspects) ?: return null
        if (!definition.entity.healAtMachine || isTemporary(npc)) return null
        val party = npc.party ?: return null
        if (!needsHeal(party, definition)) return null

        val post = TrainerAspects.POST.read(npc.appliedAspects)?.position ?: npc.position()
        val machines = level.getNearbyBlockEntities(
            AABB(BlockPos.containing(post)).inflate(
                definition.entity.healingReach().toDouble(), VERTICAL_REACH, definition.entity.healingReach().toDouble()
            ),
            CobblemonBlockEntities.HEALING_MACHINE
        )
        if (machines.isEmpty()) {
            if (definition.battle.healParty) party.heal()
            return null
        }

        // Positions are read off the block entities: the ones paired with them come from a
        // scan, and are not guaranteed to be copies.
        val here = npc.blockPosition()
        return machines
            .map { it.second }
            .filter { !it.isInUse && it.canHeal(party) }
            .minByOrNull { it.blockPos.distSqr(here) }
            ?.blockPos
    }

    /**
     * Keeps `healParty`'s word for a trainer who did not make it to a machine: the path was
     * blocked, the machine was taken away, or it never freed up.
     */
    fun giveUp(npc: NPCEntity) {
        val definition = TrainerRegistry.findByAspects(npc.aspects) ?: return
        if (definition.battle.healParty) npc.party?.heal()
    }

    /**
     * Heals a `healParty` trainer that Cobblemon no longer heals on the way into a battle -
     * called just before one opens. A trainer on the healing NPC class needs nothing from us.
     */
    fun beforeBattle(npc: NPCEntity, definition: TrainerDefinition) {
        if (!definition.battle.healParty || npc.npc.autoHealParty) return
        val party = npc.party ?: return
        if (needsHeal(party, definition)) party.heal()
    }

    /**
     * Marks the trainer as gone on an errand, remembering the spot they leave from. The way
     * they faced is kept from before: they walk off facing the machine, and should come back
     * facing the room.
     */
    fun leavePost(npc: NPCEntity, why: String) {
        val post = (TrainerAspects.POST.read(npc.appliedAspects) ?: TrainerPost.of(npc)).movedTo(npc.position())
        TrainerAspects.POST.set(npc.appliedAspects, post)
        TrainerAspects.TRIP.set(npc.appliedAspects, why)
        npc.updateAspects()
    }

    /** Ends the errand: the trainer is back where they belong. */
    fun backAtPost(npc: NPCEntity) {
        if (npc.appliedAspects.removeIf(TrainerAspects.TRIP::matches)) npc.updateAspects()
    }

    private fun isTemporary(npc: NPCEntity): Boolean =
        TrainerAspects.CALL.isIn(npc.appliedAspects) || TrainerAspects.LEAGUE_RUN.isIn(npc.appliedAspects)
}
