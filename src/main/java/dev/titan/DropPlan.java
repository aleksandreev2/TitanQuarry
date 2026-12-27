package dev.titan;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;

/** Scratch space for one cut. Slot zero belongs to fuel. Never edit a live stack here. */
final class DropPlan {
    private final ItemStackHandler items;
    private final ItemStack[] pending;
    private final int[] touched, before;
    private int size;

    DropPlan(ItemStackHandler items) {
        this.items=items;
        pending=new ItemStack[items.getSlots()];
        touched=new int[items.getSlots()];
        before=new int[items.getSlots()];
    }

    boolean prepare(List<ItemStack> drops) {
        clear();
        for(var drop:drops) {
            if(drop.isEmpty()) continue;
            int left=drop.getCount();
            for(int slot=1;slot<pending.length && left>0;slot++) {
                var stack=pending[slot]==null ? items.getStackInSlot(slot) : pending[slot];
                int room=RigStorage.capacity(items,slot,drop)-stack.getCount();
                if(room<=0 || (!stack.isEmpty() && !ItemHandlerHelper.canItemStacksStack(drop,stack))) continue;
                int amount=Math.min(room,left);
                if(pending[slot]==null) {
                    before[slot]=stack.getCount();
                    touched[size++]=slot;
                    pending[slot]=(stack.isEmpty() ? drop : stack).copyWithCount(stack.getCount()+amount);
                } else pending[slot].grow(amount);
                left-=amount;
            }
            if(left!=0) {
                clear();
                return false;
            }
        }
        return true;
    }

    // Forge events and block updates can call back into the inventory, even on the server thread.
    boolean recheck(List<ItemStack> drops) {
        for(int i=0;i<size;i++) {
            int slot=touched[i];
            var live=items.getStackInSlot(slot);
            if(pending[slot].getCount()>RigStorage.capacity(items,slot,pending[slot]) || live.getCount()!=before[slot] || (!live.isEmpty() && !ItemHandlerHelper.canItemStacksStack(pending[slot],live)))
                return prepare(drops);
        }
        return true;
    }

    void commit() {
        for(int i=0;i<size;i++) {
            int slot=touched[i];
            items.setStackInSlot(slot,pending[slot]);
        }
        clear();
    }

    void clear() {
        while(size>0) pending[touched[--size]]=null;
    }
}
