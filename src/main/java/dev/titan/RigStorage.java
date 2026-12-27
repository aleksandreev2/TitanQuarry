package dev.titan;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;

/** The quarry alone can exceed an item's normal stack size, and only in output slots. */
class RigStorage extends ItemStackHandler {
    private final Rig rig;
    RigStorage(Rig rig) { super(rig.tier.slots+1); this.rig=rig; }
    @Override public int getSlotLimit(int slot) {
        return StackRules.limit()*(slot==0 ? 1 : Upgrade.multiplier(rig.upgradeMask()));
    }
    static int capacity(ItemStackHandler items,int slot,ItemStack stack) {
        return items instanceof RigStorage storage && slot>0 ? storage.rig.storageLimit(stack)
            : Math.min(items.getSlotLimit(slot),stack.getMaxStackSize());
    }
}
