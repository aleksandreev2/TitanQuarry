package dev.titan.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HopperBlockEntity.class)
public abstract class HopperLimitMixin {
    // Vanilla puts an entire ground stack in the first empty slot and discards the entity.
    // A dismantled chest module can drop up to five normal stacks in one entity.
    @Inject(method={"addItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/entity/item/ItemEntity;)Z",
        "m_59331_"},at=@At("HEAD"),cancellable=true,remap=false)
    private static void titan$collect(Container hopper,ItemEntity entity,CallbackInfoReturnable<Boolean> result) {
        var stack=entity.getItem();
        int limit=Math.min(hopper.getMaxStackSize(),stack.getMaxStackSize());
        int left=stack.getCount();
        if(left<=limit) return;
        // Keep the work bounded by the hopper size, even after a drastic limit reduction.
        for(int i=0;i<hopper.getContainerSize() && left>0 && limit>0;i++) {
            int amount=Math.min(left,limit);
            var rest=HopperBlockEntity.addItem(null,hopper,stack.copyWithCount(amount),null);
            left-=amount-rest.getCount();
            if(!rest.isEmpty()) break;
        }
        if(left==0) entity.discard();
        else if(left<stack.getCount()) entity.setItem(stack.copyWithCount(left));
        result.setReturnValue(left==0);
    }

    // Both Forge and vanilla roll a rejected one-item transfer back via setItem,
    // which normally clips the entire pre-existing stack to today's world limit.
    @Inject(method={"setItem","m_6836_"},at=@At("HEAD"),cancellable=true,remap=false)
    private void titan$restore(int slot,ItemStack original,CallbackInfo info) {
        var hopper=(HopperBlockEntity)(Object)this;
        if(original.getCount()<=hopper.getMaxStackSize()) return;
        var stored=hopper.getItem(slot);
        if(original.getCount()==stored.getCount()+1 && ItemStack.isSameItemSameTags(original,stored)) {
            stored.grow(1);
            info.cancel();
        }
    }
}
