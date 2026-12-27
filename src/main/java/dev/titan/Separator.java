package dev.titan;

import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.world.item.*;
import net.minecraftforge.common.Tags;
import net.minecraftforge.items.*;

/** A stable partition by material and item. Only runs after output changes. */
final class Separator {
    private static final Comparator<ItemStack> ORDER=Comparator.comparingInt(Separator::group)
        .thenComparingInt(a->Item.getId(a.getItem()));

    private static int group(ItemStack s) {
        if(s.is(Tags.Items.GEMS) || s.is(Tags.Items.RAW_MATERIALS) || s.is(Tags.Items.ORES)
            || s.is(Tags.Items.INGOTS) || s.is(Tags.Items.DUSTS) || s.is(Items.COAL)) return 0;
        return s.getItem() instanceof BlockItem ? 2 : 1;
    }

    static void sort(ItemStackHandler items) {
        var stacks=new ArrayList<ItemStack>(items.getSlots()-1);
        for(int slot=1;slot<items.getSlots();slot++) {
            var s=items.getStackInSlot(slot);
            if(!s.isEmpty()) stacks.add(s);
        }
        stacks.sort(ORDER);
        int out=0,first=0;
        for(int i=0;i<stacks.size();i++) {
            var next=stacks.get(i);
            if(out>0 && !stacks.get(out-1).is(next.getItem())) first=out;
            // Merge matching stacks only. A tagged variant never changes the other stack.
            for(int j=first;j<out && !next.isEmpty();j++) {
                var prev=stacks.get(j);
                int room=RigStorage.capacity(items,j+1,prev)-prev.getCount();
                if(room<=0) { if(first==j) first++; continue; }
                if(!ItemHandlerHelper.canItemStacksStack(prev,next)) continue;
                int moved=Math.min(room,next.getCount());
                stacks.set(j,prev.copyWithCount(prev.getCount()+moved));
                next=next.copyWithCount(next.getCount()-moved);
            }
            if(!next.isEmpty()) stacks.set(out++,next);
        }
        for(int slot=1;slot<items.getSlots();slot++) {
            var next=slot<=out ? stacks.get(slot-1) : ItemStack.EMPTY;
            if(next!=items.getStackInSlot(slot)) items.setStackInSlot(slot,next);
        }
    }
}
