package matheo1712.cobbletrainers.phone

import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.level.Level

/**
 * The battle phone: what a player has instead of `/cobblemontrainers list`.
 *
 * It holds nothing. What the screen shows is the server's own record, so any number of phones
 * show the same thing and losing one loses nothing.
 *
 * @param color Which of [BattlePhoneItems.COLORS] dresses the item and its screen.
 */
class BattlePhoneItem(properties: Properties, val color: String) : Item(properties) {

    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        // The screen is opened by the packet the server sends back, never here: the client has
        // no trainer registry and no progress of its own.
        if (player is ServerPlayer) BattlePhoneNetworking.open(player, color)
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide)
    }

    override fun appendHoverText(
        stack: ItemStack,
        context: TooltipContext,
        tooltip: MutableList<Component>,
        flag: TooltipFlag
    ) {
        super.appendHoverText(stack, context, tooltip, flag)
        // The key name is resolved by the client, so the line follows a player who rebinds it.
        tooltip.add(
            CobblemonTrainers.lang("item.battle_phone.tooltip", Component.keybind(BattlePhoneItems.OPEN_KEY))
                .withStyle(ChatFormatting.GRAY)
        )
    }
}
