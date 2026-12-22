package matheo1712.cobbletrainers.trainers

import matheo1712.cobbletrainers.battle.TrainerBattleFormats
import matheo1712.cobbletrainers.battle.TrainerBattleMusic
import matheo1712.cobbletrainers.battle.ai.TrainerGimmicks
import matheo1712.cobbletrainers.intro.TrainerIntros
import net.minecraft.resources.ResourceLocation

/**
 * How a battle against this trainer goes.
 *
 * @param level Level of the Pokémon that do not state one themselves - a plain number - or a
 *   level that follows the challenger. See [TrainerLevel].
 * @param format How many Pokémon fight at once: `singles`, `doubles` or `triples`.
 * @param difficulty Battle AI difficulty, from 0 to 5. This is *not* the level, see [level].
 * @param healParty Whether the trainer team is healed to full when a battle starts and again
 *   once it ends. With false, damage carries over between fights.
 * @param music Sound ID played to the players for the duration of the battle. Defaults to the
 *   track shipped by the mod; set it to `null` or `""` for a silent trainer, or to your own
 *   sound ID - provided by a resource pack - for another track.
 * @param gimmicks Battle gimmicks this trainer uses when the fight offers them - `mega`,
 *   `zmove`, `max` and `terastal`. Empty by default: giving a Pokémon a Mega Stone is not on its
 *   own a declaration that the trainer knows what to do with it. Only `terastal` works on a
 *   plain install; the other three need the mod that teaches the simulator about them, and do
 *   nothing without it. See `docs/GIMMICKS.md`.
 * @param intro The screen this trainer is announced with, named as `<namespace>:<name>` - or
 *   bare, which is one of the mod's own, `bw` being the one it ships. Null - the default - is a
 *   trainer whose battle simply starts, which is what every trainer written before this did.
 *   How long it lasts is the intro's own business; see
 *   [matheo1712.cobbletrainers.intro.TrainerIntro].
 * @param challengeRange How far away, in blocks, a player can right-click the trainer to
 *   challenge them - up to [MAX_CHALLENGE_RANGE]. 0, the default, leaves it to Minecraft's own
 *   reach (3 blocks). The challenge opens the same dialogue box as a click up close; see
 *   [matheo1712.cobbletrainers.battle.TrainerChallengeReach].
 */
data class TrainerBattleSettings(
    val level: TrainerLevel = TrainerLevel(),
    val format: String = "singles",
    val difficulty: Int = 5,
    val healParty: Boolean = true,
    val music: String? = TrainerBattleMusic.DEFAULT_TRACK,
    val gimmicks: List<String> = emptyList(),
    val intro: String? = null,
    val challengeRange: Int = 0
) {

    /** [challengeRange], kept between nothing and [MAX_CHALLENGE_RANGE]. */
    fun challengeReach(): Int = challengeRange.coerceIn(0, MAX_CHALLENGE_RANGE)

    /**
     * Logs the gimmick names that mean nothing here. A pack writing `ultra` today has asked for
     * something the mod does not do yet, which is worth saying plainly: silence would read as a
     * trainer who simply never gets the chance to use it.
     *
     * The intro, the format and the music are checked the same way, and for the same reason: each
     * falls back on something quietly at battle time - no screen, singles, no music - which is
     * silence exactly where a pack author would want a word.
     */
    fun validate(id: ResourceLocation) {
        validateIntro(id)
        if (challengeRange !in 0..MAX_CHALLENGE_RANGE) {
            warnTrainer(
                id, "battle.challengeRange {} is outside 0-{}, so {} is used.",
                challengeRange, MAX_CHALLENGE_RANGE, challengeReach()
            )
        }
        level.validate(id, format)
        warnUnknownWord(id, "battle.format", format.trim(), TrainerBattleFormats.NAMES, "falling back to singles")
        if (!music.isNullOrBlank() && ResourceLocation.tryParse(music) == null) {
            warnTrainer(id, "battle.music '{}' is not a valid sound ID, so the battle has no music.", music)
        }

        for (name in gimmicks) {
            if (TrainerGimmicks.isSupported(name)) continue

            if (TrainerGimmicks.isKnownToCobblemon(name)) {
                warnTrainer(
                    id, "battle.gimmicks lists '{}', which this mod does not support yet. " +
                        "Only '{}' are used.",
                    name, TrainerGimmicks.SUPPORTED.joinToString("', '")
                )
            } else {
                warnTrainer(
                    id, "unknown battle gimmick '{}'. Expected one of: {}",
                    name, TrainerGimmicks.SUPPORTED.joinToString(", ")
                )
            }
        }
    }

    /**
     * Says so when `battle.intro` names an intro no pack loaded. Checked here rather than at the
     * battle because this is the moment a pack author is reading the log - and because by then
     * the only honest answer is to open the battle without a screen.
     */
    private fun validateIntro(id: ResourceLocation) {
        val declared = intro?.trim()?.takeIf { it.isNotEmpty() } ?: return

        val introId = TrainerIntros.idOf(declared)
        if (introId == null) {
            warnTrainer(id, "battle.intro '{}' is not a valid id. Expected <namespace>:<name>.", declared)
            return
        }

        if (TrainerIntros.get(introId) == null) {
            warnTrainer(
                id, "battle.intro names {}, which no pack provides. Loaded intros: {}",
                introId, TrainerIntros.ids().joinToString(", ").ifEmpty { "none" }
            )
        }
    }

    companion object {
        /**
         * The farthest a trainer can be challenged from. Well inside Cobblemon's
         * `defaultFleeDistance`, past which [matheo1712.cobbletrainers.battle.TrainerBattleRange]
         * ends the battle: a challenge must not open a fight its own distance already lost.
         */
        const val MAX_CHALLENGE_RANGE = 16
    }
}
