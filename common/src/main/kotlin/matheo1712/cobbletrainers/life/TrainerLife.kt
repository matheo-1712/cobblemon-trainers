package matheo1712.cobbletrainers.life

import com.cobblemon.mod.common.entity.npc.NPCEntity
import matheo1712.cobbletrainers.mixin.MobAccessor
import matheo1712.cobbletrainers.platform.Platform
import matheo1712.cobbletrainers.trainers.TrainerAspects
import matheo1712.cobbletrainers.trainers.TrainerPost
import matheo1712.cobbletrainers.trainers.TrainerRegistry
import net.minecraft.world.entity.Entity

/**
 * What a trainer does between battles: today, going to heal their team at a healing machine
 * near their post when it needs it, and walking back - see [TrainerHealing] and
 * [HealAtMachineGoal].
 *
 * It sits on the same vanilla goal selector as [matheo1712.cobbletrainers.trainers.TrainerGaze],
 * above it: a trainer on their way to the machine does not stop to stare at passers-by.
 *
 * As for the gaze, **the hook is entity load**: goals are not saved, and loading covers a fresh
 * spawn and a trainer read back from disk with one rule. The [TrainerAspects.POST] the errand
 * walks back to is written then too, the first time only.
 */
object TrainerLife {

    /** Above the gaze's 8: walking to the machine holds both the legs and the eyes. */
    private const val HEAL_PRIORITY = 2

    fun register() {
        Platform.current.onEntityLoad { entity, _ -> bringToLife(entity) }
    }

    private fun bringToLife(entity: Entity) {
        if (entity !is NPCEntity) return
        if (TrainerRegistry.idFromAspects(entity.aspects) == null) return

        if (!TrainerAspects.POST.isIn(entity.appliedAspects)) {
            TrainerAspects.POST.set(entity.appliedAspects, TrainerPost.of(entity))
            entity.updateAspects()
        }

        // Same hop through Any as TrainerGaze: the accessor only exists once the mixin applied.
        val goals = (entity as Any as MobAccessor).cobbletrainersGoalSelector()
        goals.addGoal(HEAL_PRIORITY, HealAtMachineGoal(entity))
    }
}
