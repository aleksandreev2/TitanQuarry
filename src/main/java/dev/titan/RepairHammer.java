package dev.titan;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class RepairHammer extends Item {
    RepairHammer() { super(new Properties().durability(64).rarity(Rarity.RARE)); }
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("titan.hammer.use").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("titan.hammer.give").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("titan.hammer.left",stack.getMaxDamage()-stack.getDamageValue()).withStyle(ChatFormatting.GRAY));
    }
    static InteractionResult repair(Level level,Rig rig,Player player,InteractionHand hand) {
        if(!level.isClientSide) {
            if(!player.mayBuild()) return InteractionResult.FAIL;
            if(!rig.wearOn || rig.wear==0) {
                player.displayClientMessage(Component.translatable(rig.wearOn ? "titan.hammer.full" : "titan.hammer.off"),true);
                return InteractionResult.CONSUME;
            }
            rig.restoreWear(rig.wear-rig.tier.life/4);
            if(!player.getAbilities().instabuild)
                player.getItemInHand(hand).hurtAndBreak(1,player,p->p.broadcastBreakEvent(hand));
            ModEffects.play(level,rig.getBlockPos(),SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.54f,1.26f);
            player.displayClientMessage(Component.translatable("titan.hammer.done",rig.remaining(),rig.tier.life),true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
