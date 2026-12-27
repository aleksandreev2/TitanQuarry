package dev.titan.mixin;

import dev.titan.StackRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

@Mixin(ItemStack.class)
public abstract class StackCountMixin {
    // Existing saves stay readable. Wide counts persist even after the world limit is reduced.
    @Inject(method={"save","m_41739_"},at=@At("RETURN"),remap=false)
    private void titan$save(CompoundTag tag,CallbackInfoReturnable<CompoundTag> result) {
        int count=((ItemStack)(Object)this).getCount();
        if(count>Byte.MAX_VALUE) result.getReturnValue().putInt("Count",count);
    }
    @Inject(method="<init>(Lnet/minecraft/nbt/CompoundTag;)V",at=@At("RETURN"),remap=false)
    private void titan$load(CompoundTag tag,CallbackInfo info) {
        if(tag.contains("Count",Tag.TAG_INT)) ((ItemStack)(Object)this).setCount(tag.getInt("Count"));
    }
}
