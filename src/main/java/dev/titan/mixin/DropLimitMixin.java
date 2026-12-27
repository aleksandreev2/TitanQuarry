package dev.titan.mixin;

import dev.titan.StackRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(net.minecraft.world.entity.item.ItemEntity.class)
public abstract class DropLimitMixin {
    @ModifyConstant(method={"merge(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)V",
        "m_32022_"},constant=@Constant(intValue=64),remap=false)
    private static int titan$mergeLimit(int vanilla) { return StackRules.limit(); }
}
