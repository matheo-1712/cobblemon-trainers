package matheo1712.cobbletrainers.client.phone

import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.phone.PhoneStatus
import matheo1712.cobbletrainers.phone.PhoneTrainer
import matheo1712.cobbletrainers.trainers.RewardPreview
import matheo1712.cobbletrainers.trainers.TrainerCooldown
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent

/** The sentences of the phone that more than one page says. */
internal object PhoneText {

    fun of(key: String, vararg args: Any): MutableComponent = CobblemonTrainers.lang("screen.battle_phone.$key", *args)

    fun name(trainer: PhoneTrainer): Component = Component.translatable(trainer.name)

    fun level(level: Int): Component = of("level", level)

    fun level(trainer: PhoneTrainer): Component =
        level(if (trainer.adjustedLevel > 0) trainer.adjustedLevel else trainer.level)

    /** Where the player stands with a trainer, in a word. */
    fun status(status: PhoneStatus): Component = of(
        when (status) {
            PhoneStatus.OPEN -> "status.to_beat"
            PhoneStatus.LOCKED -> "status.locked"
            PhoneStatus.TEAM_REFUSED -> "status.team"
            PhoneStatus.REMATCH, PhoneStatus.RESTING, PhoneStatus.DONE -> "status.beaten"
        }
    )

    /** The second line of a row: the one thing most worth knowing about that trainer now. */
    fun summary(trainer: PhoneTrainer, elapsed: Long, theme: PhoneTheme): Pair<Component, Int> =
        when (trainer.status(elapsed)) {
            PhoneStatus.OPEN -> trainer.location?.let { place(trainer, it, theme) } ?: (of("status.to_beat") to theme.dim)
            PhoneStatus.REMATCH -> of("summary.rematch") to PhoneTheme.GOOD
            PhoneStatus.RESTING -> resting(trainer, elapsed) to PhoneTheme.WAIT
            PhoneStatus.DONE -> of("summary.done") to theme.dim
            PhoneStatus.TEAM_REFUSED -> of("summary.team") to PhoneTheme.BAD
            PhoneStatus.LOCKED ->
                (trainer.requirements.singleOrNull() ?: of("summary.locked", trainer.requirements.size)) to theme.faint
        }

    /** Green once the player stands there - which only says something of a place with conditions. */
    fun place(trainer: PhoneTrainer, location: Component, theme: PhoneTheme): Pair<Component, Int> =
        if (trainer.here && !trainer.anywhere) of("place.here", location) to PhoneTheme.GOOD
        else of("place", location) to theme.dim

    fun resting(trainer: PhoneTrainer, elapsed: Long): Component =
        of("summary.resting", TrainerCooldown.describe(trainer.cooldownLeft(elapsed)))

    /** A reward as its tooltip tells it: how many of what, and whether it drops again. */
    fun reward(reward: RewardPreview): List<Component> = listOfNotNull(
        of("reward", reward.stack.count, reward.stack.hoverName),
        when {
            !reward.due -> of("reward.claimed").withStyle(ChatFormatting.GRAY)
            reward.once -> of("reward.once").withStyle(ChatFormatting.GOLD)
            else -> null
        }
    )
}
