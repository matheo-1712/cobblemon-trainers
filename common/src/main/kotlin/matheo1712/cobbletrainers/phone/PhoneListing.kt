package matheo1712.cobbletrainers.phone

import matheo1712.cobbletrainers.trainers.RewardPreview
import matheo1712.cobbletrainers.trainers.TrainerCosmetics
import net.minecraft.network.chat.Component
import java.util.Locale

/**
 * One trainer of the battle phone, as this player stands with them right now.
 *
 * Text the server worded travels as components, which still read in the player's own language on
 * arrival. Names travel raw, as the pack wrote them, and the screen turns them into translatable
 * components.
 *
 * @param slots How many Pokémon each side sends out: 1, 2 or 3.
 * @param adjustedLevel The level a `_50` format sets both sides to, 0 for the ordinary ones.
 * @param rematch Whether the trainer ever takes a rematch once beaten.
 * @param cooldown Milliseconds left before that rematch when the listing was made, 0 for none.
 * @param requirements What is missing before the trainer accepts a battle, the rules on the team
 *   included. Empty for an open trainer.
 * @param locked Whether one of [requirements] is something to achieve. False with a non-empty
 *   list means only the player's team is turned down, which a trip to the PC settles.
 * @param rules The rules the player's team already follows. A broken one is in [requirements].
 * @param heal When the party is healed for free - `before`, `after`, `both` - or empty.
 * @param category ID of the folder the trainer is filed under, empty at the root of a pack.
 * @param location Where they are to be found, null for a trainer whose pack says nothing of it.
 * @param here Whether the player was standing where the trainer answers.
 * @param anywhere Whether they answer wherever the player stands - [location] is then only words.
 * @param callable Whether the trainer comes when called at all, wherever that is.
 * @param music Their battle theme, null until they are beaten.
 */
data class PhoneTrainer(
    val id: String,
    val name: String,
    val level: Int,
    val teamSize: Int,
    val slots: Int,
    val adjustedLevel: Int,
    val defeated: Boolean,
    val rematch: Boolean,
    val cooldown: Long,
    val requirements: List<Component>,
    val locked: Boolean,
    val rules: List<Component>,
    val heal: String,
    val category: String,
    val categoryName: String,
    val location: Component?,
    val here: Boolean,
    val anywhere: Boolean,
    val callable: Boolean,
    val music: String?,
    val rewards: List<RewardPreview>,
    val cosmetics: TrainerCosmetics = TrainerCosmetics()
) {
    val pack: String
        get() = id.substringBefore(':')

    /** @param elapsed Milliseconds since the listing was made: the cooldown runs on meanwhile. */
    fun status(elapsed: Long): PhoneStatus = when {
        defeated && !rematch -> PhoneStatus.DONE
        locked -> PhoneStatus.LOCKED
        defeated && cooldownLeft(elapsed) > 0 -> PhoneStatus.RESTING
        requirements.isNotEmpty() -> PhoneStatus.TEAM_REFUSED
        defeated -> PhoneStatus.REMATCH
        else -> PhoneStatus.OPEN
    }

    fun cooldownLeft(elapsed: Long): Long = (cooldown - elapsed).coerceAtLeast(0)

    /** Whether calling them is worth trying. Where the player stands is [here]'s business. */
    fun answers(elapsed: Long): Boolean = callable && status(elapsed).fights
}

/** Where a player stands with a trainer. [fights] is whether a battle could start now. */
enum class PhoneStatus(val fights: Boolean = false) {
    /** Never beaten, and nothing in the way. */
    OPEN(fights = true),

    /** Beaten, and ready to go again. */
    REMATCH(fights = true),

    /** Beaten, and not ready yet: the cooldown is running. */
    RESTING,

    /** Beaten for good. */
    DONE,

    /** Something is still to be achieved first. */
    LOCKED,

    /** Everything is achieved, but the party breaks a rule. */
    TEAM_REFUSED
}

/** The filters over the roster. */
enum class PhoneFilter(private val accepts: (PhoneTrainer, PhoneStatus) -> Boolean) {
    ALL({ _, _ -> true }),
    TO_BEAT({ trainer, status -> !trainer.defeated && status != PhoneStatus.LOCKED }),
    HERE({ trainer, status -> trainer.callable && trainer.here && status.fights }),
    REMATCH({ _, status -> status == PhoneStatus.REMATCH }),
    LOCKED({ _, status -> status == PhoneStatus.LOCKED });

    /** Lowercase name, the end of its translation key. */
    val key: String = name.lowercase(Locale.ROOT)

    fun accepts(trainer: PhoneTrainer, elapsed: Long): Boolean = accepts(trainer, trainer.status(elapsed))
}

/**
 * A league, as the phone tells of it. It is not entered from there: the player still has to go
 * and find its host.
 *
 * @param rewards What finishing it hands over, on top of what each trainer does.
 */
data class PhoneLeague(
    val id: String,
    val name: String,
    val host: String,
    val completed: Boolean,
    val members: List<PhoneLeagueMember>,
    val rewards: List<RewardPreview>
)

/**
 * A trainer of a league, in fighting order.
 *
 * @param id Empty for one the player is not supposed to know about yet - unlisted, or locked and
 *   hidden - who then has no name and no level either. Beating them lifts that.
 */
data class PhoneLeagueMember(val id: String, val name: String, val level: Int, val defeated: Boolean) {
    val known: Boolean
        get() = id.isNotEmpty()
}
