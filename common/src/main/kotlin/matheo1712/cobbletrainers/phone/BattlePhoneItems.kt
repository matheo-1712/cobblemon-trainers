package matheo1712.cobbletrainers.phone

import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.block.TrainerBlocks
import matheo1712.cobbletrainers.platform.Platform
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item

/**
 * The battle phones, one per colour.
 *
 * Their IDs are the ones they have always had, through the time they spent in the separate
 * Cobblemon BattlePhone mod: a phone already in a world is still that phone.
 */
object BattlePhoneItems {

    /** The colour of the plain `battle_phone` ID, which predates the others. */
    const val DEFAULT_COLOR = "blue"

    /** Every colour a phone comes in, the default one first. */
    val COLORS = listOf(DEFAULT_COLOR, "black", "green", "pink", "red", "white", "yellow")

    /** Translation key of the key binding that opens the phone, named here for the tooltip. */
    const val OPEN_KEY = "key.${CobblemonTrainers.MOD_ID}.battle_phone"

    /** One to a slot: a phone holds no state, so a stack of them says nothing. */
    val PHONES: List<BattlePhoneItem> = COLORS.map { BattlePhoneItem(Item.Properties().stacksTo(1), it) }

    fun register() {
        PHONES.forEach { phone ->
            val path = if (phone.color == DEFAULT_COLOR) "battle_phone" else "battle_phone_${phone.color}"
            Platform.current.register(BuiltInRegistries.ITEM, CobblemonTrainers.id(path), phone)
        }
        // Before the spawner: the phone is the item of the tab a player actually uses.
        TrainerBlocks.addToTab(0, PHONES)
    }

    /**
     * The phone [player] would pull out: the one in hand, else the first of the inventory. Null
     * for a player who carries none.
     */
    fun carriedBy(player: Player): BattlePhoneItem? =
        (sequenceOf(player.mainHandItem, player.offhandItem) + player.inventory.items.asSequence())
            .firstNotNullOfOrNull { it.item as? BattlePhoneItem }
}
