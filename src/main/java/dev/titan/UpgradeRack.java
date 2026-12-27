package dev.titan;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;

/** Tier-specific slots owned by the panel, separate from hopper and storage indices. */
public final class UpgradeRack extends ItemStackHandler {
    private final Runnable changed;
    private final Rig rig;
    UpgradeRack(Rig rig,Runnable changed) {
        super(rig.tier.modules);
        this.rig=rig;
        this.changed=changed;
    }

    @Override public int getSlotLimit(int slot) { return 1; }
    @Override public boolean isItemValid(int slot,ItemStack stack) {
        var candidate=Upgrade.of(stack);
        if(slot>=rig.tier.modules || candidate==null) return false;
        for(int i=0;i<getSlots();i++) {
            if(i==slot) continue;
            var other=Upgrade.of(getStackInSlot(i));
            if(other==candidate || (other!=null && (other.bitHead() && candidate.bitHead() || other.storage() && candidate.storage()))) return false;
        }
        return true;
    }
    @Override public ItemStack extractItem(int slot,int amount,boolean simulate) {
        if(!rig.canRemoveModule(slot)) return ItemStack.EMPTY;
        return super.extractItem(slot,amount,simulate);
    }

    void clientSize(boolean legacy) {
        int count=rig.tier==RigTier.MINI && legacy ? 4 : rig.tier.modules;
        if(count!=getSlots()) setSize(count);
    }
    @Override protected void onContentsChanged(int slot) { changed.run(); }

    @Override public void deserializeNBT(CompoundTag data) {
        var copy=data.copy();
        int n=rig.tier.modules;
        if(n==3) for(var entry:data.getList("Items",10))
            if(((CompoundTag)entry).getInt("Slot")==3) { n=4; break; }
        copy.putInt("Size",n);
        super.deserializeNBT(copy);
        for(int i=getSlots()-1;i>=0;i--) {
            var stack=getStackInSlot(i);
            if(i>=rig.tier.modules ? Upgrade.of(stack)==null : !isItemValid(i,stack)) stacks.set(i,ItemStack.EMPTY);
            else stack.setCount(1);
        }
    }

    int mask() {
        int result=0;
        for(var stack:stacks) {
            var part=Upgrade.of(stack);
            if(part!=null) result|=part.bit();
        }
        return result;
    }
}
