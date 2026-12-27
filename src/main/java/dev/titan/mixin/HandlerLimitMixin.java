package dev.titan.mixin;

import dev.titan.StackRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(net.minecraftforge.items.ItemStackHandler.class)
public abstract class HandlerLimitMixin {
    @ModifyConstant(method="getSlotLimit",constant=@Constant(intValue=64),remap=false)
    private int titan$handlerLimit(int vanilla) { return StackRules.limit(); }
}
