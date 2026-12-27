package dev.titan.mixin;

import dev.titan.StackRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(net.minecraft.world.item.Item.class)
public abstract class ItemLimitMixin {
    @Inject(method={"getMaxStackSize","m_41459_"},at=@At("RETURN"),cancellable=true,remap=false)
    private void titan$max(CallbackInfoReturnable<Integer> result) {
        if(result.getReturnValueI()==64 && StackRules.limit()!=64) result.setReturnValue(StackRules.limit());
    }
}
