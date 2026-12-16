package matheo1712.cobbletrainers.battle.ai

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.moves.Moves
import com.cobblemon.mod.common.api.moves.categories.DamageCategories
import com.cobblemon.mod.common.battles.ActiveBattlePokemon
import com.cobblemon.mod.common.battles.InBattleMove
import com.cobblemon.mod.common.battles.ShowdownMoveset
import com.cobblemon.mod.common.battles.ai.strongBattleAI.AIUtility
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.pokemon.Pokemon
import java.util.UUID

/** The living opponents of this Pokémon, which is who every reading of the AI is about. */
internal fun ActiveBattlePokemon.livingOpponents(): List<BattlePokemon> =
    getAllActivePokemon()
        .filter { !isAllied(it) && it.isAlive() }
        .mapNotNull { it.battlePokemon }

/** The battle as this turn's correction needs it, every usable move already judged. */
internal class Situation(
    val battle: PokemonBattle,
    val active: ActiveBattlePokemon,
    val selfBattle: BattlePokemon,
    val opponents: List<BattlePokemon>,
    val moveset: ShowdownMoveset,
    val moves: List<ScoredMove>,
    /** At least one target still has an unbroken Disguise or Ice Face. */
    val guarded: Boolean,
    /** The Pokémon has just come onto the field. See [BattleMemory.justEntered]. */
    val freshActive: Boolean
) {
    val self: Pokemon = selfBattle.effectedPokemon
    val opponentPokemon: List<Pokemon> = opponents.map { it.effectedPokemon }
    val hpFraction: Double = selfBattle.health.toDouble() / selfBattle.maxHealth.coerceAtLeast(1)

    /** The best move that is not dead weight, by expected damage. */
    val best: ScoredMove? = moves.filterNot { it.useless }.maxByOrNull { it.damage }

    /**
     * The best move that actually attacks. What replaces a refused heal: falling back on
     * [best] could hand the heal straight back when the Pokémon carries nothing else.
     */
    val bestAttack: ScoredMove? = moves.filter { it.damaging && !it.useless }.maxByOrNull { it.damage }

    /** The least valuable thing that still hits, for breaking a guard. */
    val cheapestAttack: ScoredMove? =
        moves.filter { it.damaging && !it.useless }.minByOrNull { it.damage }

    /** An opponent can knock this Pokémon out this turn, Sturdy and Focus Sash accounted for. */
    val facingLethal: Boolean =
        !BattleGuards.survivesLethalHit(selfBattle) &&
            BattleDamage.worstIncoming(selfBattle, opponents) >= selfBattle.health

    companion object {

        /** Everything a correction needs, read once per turn. Null when there is nothing to judge. */
        fun read(
            active: ActiveBattlePokemon,
            battle: PokemonBattle,
            moveset: ShowdownMoveset,
            freshActive: Boolean,
            level: CorrectionLevel,
            memory: BattleMemory
        ): Situation? {
            val selfBattle = active.battlePokemon ?: return null
            val opponents = active.livingOpponents()
            if (opponents.isEmpty()) return null

            val usable = moveset.moves.filter { it.canBeUsed() && !it.disabled }
            // Encore, Outrage and friends leave nothing to decide.
            if (usable.any { it.mustBeUsed() }) return null

            return Situation(
                battle = battle,
                active = active,
                selfBattle = selfBattle,
                opponents = opponents,
                moveset = moveset,
                moves = usable.map { score(it, selfBattle, opponents, level, memory.struck) },
                guarded = opponents.any { BattleGuards.guardIntact(it, it.uuid in memory.struck) },
                freshActive = freshActive
            )
        }

        private fun score(
            move: InBattleMove,
            selfBattle: BattlePokemon,
            opponents: List<BattlePokemon>,
            level: CorrectionLevel,
            struck: Set<UUID>
        ): ScoredMove {
            val template = Moves.getByName(move.id)
                ?: return ScoredMove(move, purposeful = true)

            val base = ScoredMove(
                move = move,
                purposeful = move.id in purposefulMoves,
                recovery = move.id in AIUtility.selfRecoveryMoves,
                priority = template.priority,
                protect = move.id in AIUtility.protectMoves
            )

            val status = AIUtility.statusMoves[move.id]
            if (status != null) {
                // A status nobody can catch: Toxic on a Steel type, a burn on a Fire type, or simply
                // a target that already carries one. Only refused at full correction, since missing
                // it is a plausible mistake rather than an impossible move.
                val lands = opponents.any {
                    it.effectedPokemon.status == null &&
                        AIUtility.canAffectWithStatus(status, it.effectedPokemon.types, it.effectedPokemon.ability)
                }
                return base.copy(useless = !lands && level == CorrectionLevel.FULL)
            }

            if (template.damageCategory == DamageCategories.STATUS) return base

            val type = template.getEffectiveElementalType(selfBattle.effectedPokemon)
            val withAbilities = level == CorrectionLevel.FULL
            var bestMultiplier = 0.0
            var bestDamage = 0.0
            var kills = false
            for (opponent in opponents) {
                val multiplier = BattleTypeChart.multiplier(type, opponent.effectedPokemon, withAbilities)
                val damage = BattleDamage.estimate(template, selfBattle, opponent, multiplier)
                if (multiplier > bestMultiplier) bestMultiplier = multiplier
                if (damage > bestDamage) bestDamage = damage

                // Sturdy, a Focus Sash and an unbroken Disguise all turn a lethal hit into a free
                // turn for the opponent. Believing in the knockout is worse than not seeing it.
                val blocked = BattleGuards.survivesLethalHit(opponent) ||
                    BattleGuards.guardIntact(opponent, opponent.uuid in struck)
                if (!blocked && damage >= opponent.health) kills = true
            }

            val accuracy = if (template.accuracy in 1.0..100.0) template.accuracy / 100.0 else 1.0
            return base.copy(
                damage = bestDamage * accuracy,
                multiplier = bestMultiplier,
                kills = kills,
                useless = bestMultiplier == 0.0,
                damaging = true
            )
        }

        /**
         * Every move Cobblemon's AI has a listed intent for. Read from its own tables so that a
         * Cobblemon update carries here on its own.
         */
        private val purposefulMoves: Set<String> by lazy {
            buildSet {
                addAll(AIUtility.statusMoves.keys)
                addAll(AIUtility.boostFromMoves.keys)
                addAll(AIUtility.weatherSetupMoves.keys)
                addAll(AIUtility.entryHazards)
                addAll(AIUtility.antiHazardsMoves)
                addAll(AIUtility.antiBoostMoves)
                addAll(AIUtility.pivotMoves)
                addAll(AIUtility.setupMoves)
                addAll(AIUtility.selfRecoveryMoves)
                addAll(AIUtility.protectMoves)
                addAll(AIUtility.accuracyLoweringMoves)
            }
        }
    }
}

/** One usable move, judged. */
internal data class ScoredMove(
    val move: InBattleMove,
    /** Expected damage in hit points, accuracy folded in. Ranking only. */
    val damage: Double = 0.0,
    /** Best type multiplier against any target. */
    val multiplier: Double = 0.0,
    /** The move takes a target out this turn if it hits. */
    val kills: Boolean = false,
    /** The move cannot achieve anything at all against any target. */
    val useless: Boolean = false,
    /**
     * Cobblemon has a stated reason to play this move - a status, a boost, a hazard, a
     * recovery, a weather, a protect. Such a move is never traded for raw damage, which is
     * what keeps the correction from flattening Cobblemon's play into "always hit hardest".
     */
    val purposeful: Boolean = false,
    /** A self-recovery move, judged by [BattleCorrections.correctHeal] rather than by damage. */
    val recovery: Boolean = false,
    /** An attacking move, so that a support Pokémon is not mistaken for a walled one. */
    val damaging: Boolean = false,
    /** Move priority, which decides whether a knockout actually lands first. */
    val priority: Int = 0,
    /** Protect and its siblings, which do not survive being played twice running. */
    val protect: Boolean = false
)
