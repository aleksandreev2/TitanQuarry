package dev.titan.mixin;

import dev.titan.StackRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

@Mixin(Slot.class)
public abstract class SlotLimitMixin {
    // A previous higher setting can leave the slot over capacity. Vanilla would insert a negative count.
    @Inject(method={"safeInsert(Lnet/minecraft/world/item/ItemStack;I)Lnet/minecraft/world/item/ItemStack;",
        "m_150656_"},at=@At("HEAD"),cancellable=true,remap=false)
    private void titan$keepExcess(ItemStack held,int amount,CallbackInfoReturnable<ItemStack> result) {
        var slot=(Slot)(Object)this;
        var stored=slot.getItem();
        if(!held.isEmpty() && stored.getCount()>stored.getMaxStackSize() && ItemStack.isSameItemSameTags(held,stored)
            && stored.getCount()>slot.getMaxStackSize(held)) result.setReturnValue(held);
    }
}
