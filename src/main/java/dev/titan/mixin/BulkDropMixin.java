package dev.titan.mixin;

import dev.titan.StackRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

import net.minecraft.world.item.ItemStack;

@Mixin(net.minecraft.world.Containers.class)
public abstract class BulkDropMixin {
    // Do not spawn tens of thousands of item entities on breaking one chest.
    @Inject(method={"dropItemStack","m_18992_"},at=@At("HEAD"),cancellable=true,remap=false)
    private static void titan$drop(net.minecraft.world.level.Level level,double x,double y,double z,
            ItemStack stack,CallbackInfo info) {
        if(stack.getCount()<=64) return;
        var item=new net.minecraft.world.entity.item.ItemEntity(level,x+.5,y+.5,z+.5,stack.copy());
        stack.setCount(0);
        level.addFreshEntity(item);
        info.cancel();
    }
}
