package dev.titan;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

public final class Panel extends AbstractContainerMenu {
    public final Rig rig;
    public static final int STORAGE_X=136, STORAGE_Y=74, BAG_X=STORAGE_X, BAG_Y=148;
    public static final int SUPPLY_X=14, FUEL_Y=76, PAYMENT_Y=101;
    public static final int MODULE_Y=13;
    public static final int SIDE_DRILL=-2,PREV=2,NEXT=3,RESIZE=4;
    private final DataSlot page=DataSlot.standalone();
    public int page() { return page.get(); }
    public int pages() { return (rig.tier.slots+26)/27; }
    public int paymentSlot() { return rig.tier.creative() ? -1 : rig.items.getSlots(); }
    public int upgradeStart() { return rig.items.getSlots()+(rig.tier.creative() ? 0 : 1); }
    public int bagStart() { return upgradeStart()+rig.upgrades.getSlots(); }
    public boolean isUpgradeSlot(int index) { return index>=upgradeStart() && index<bagStart(); }
    public boolean isOutputSlot(int index) { return index>0 && index<rig.items.getSlots(); }
    private int columns() { return (rig.upgrades.getSlots()+1)/2; }
    public int rackLeft() { return 297-columns()*20; }

    public enum Hint { CLOSED, CLOSING, OPENING, START, RESUME, CUTTING, FUEL, FULL, CHUNK,
        END, BEDROCK, BLOCKED, REPAIR, ACCESS, WORKING, CLEARING, OBSTRUCTED, SEEKING }

    public boolean sizeEditable() { return rig.tier!=RigTier.MINI && rig.canResize(); }
    public long reserve() { return rig.reserve(); }

    public Hint hint() { return hint(reserve()); }
    public Hint hint(long reserve) {
        if(!rig.open) return rig.extension>0 ? Hint.CLOSING : Hint.CLOSED;
        if(rig.waitingForRoom()) return switch(rig.state) {
            case CHUNK -> Hint.CHUNK;
            case FULL -> Hint.FULL;
            case OBSTRUCTED -> Hint.OBSTRUCTED;
            default -> Hint.CLEARING;
        };
        if(rig.extension<Rig.DEPLOY) return Hint.OPENING;
        if(rig.inService()) return Hint.WORKING;
        if(rig.broken()) return getSlot(paymentSlot()).hasItem() ? Hint.ACCESS : Hint.REPAIR;
        return switch(rig.state) {
            case FULL -> Hint.FULL;
            case CHUNK -> Hint.CHUNK;
            case BEDROCK -> Hint.BEDROCK;
            case END -> Hint.END;
            case BLOCKED -> Hint.BLOCKED;
            case SEEKING -> Hint.SEEKING;
            default -> {
                if(!rig.tier.creative() && reserve==0 && (!rig.has(Upgrade.PUMP) || rig.state==Rig.State.EMPTY))
                    yield Hint.FUEL;
                if(rig.running) yield Hint.CUTTING;
                yield rig.index==0 ? Hint.START : Hint.RESUME;
            }
        };
    }

    public Panel(int id, Inventory inv, FriendlyByteBuf data) {
        this(id,inv,(Rig)inv.player.level().getBlockEntity(data.readBlockPos()));
    }

    // These handlers use the standard item and slot caps. Forge's generic
    // capacity probe temporarily empties the slot, dirtying the chunk twice.
    private static class RigSlot extends SlotItemHandler {
        RigSlot(ItemStackHandler handler,int index,int x,int y) { super(handler,index,x,y); }
        @Override public boolean mayPlace(ItemStack stack) {
            // Never merge into a supply stack left above the limit by a world settings change.
            return getItem().getCount()<=getMaxStackSize() && super.mayPlace(stack);
        }
        @Override public int getMaxStackSize(ItemStack stack) {
            return !stack.isEmpty() && getItemHandler().isItemValid(getSlotIndex(),stack)
                ? Math.min(getMaxStackSize(),stack.getMaxStackSize()) : 0;
        }
    }

    public Panel(int id, Inventory inv, Rig rig) {
        super(Titan.PANEL.get(),id);
        this.rig=rig;
        addDataSlot(page);
        addSlot(new RigSlot(rig.items,0,SUPPLY_X,FUEL_Y) {
            @Override public boolean isActive() { return !rig.tier.creative(); }
            @Override public boolean mayPlace(ItemStack stack) { return isActive() && Rig.burn(stack)>0 && super.mayPlace(stack); }
        });
        for (int i=0;i<rig.tier.slots;i++) {
            int group=i/27;
            addSlot(new RigSlot(rig.items,i+1,STORAGE_X+i%9*18,STORAGE_Y+(i/9%3)*18) {
                @Override public boolean isActive() { return group==page(); }
                @Override public boolean mayPickup(Player p) { return isActive() && super.mayPickup(p); }
                @Override public boolean mayPlace(ItemStack s) { return false; }
            });
        }
        // Keep the output indices identical across pages. Payment never shares a slot with loot.
        if (!rig.tier.creative()) {
            addSlot(new RigSlot(rig.payment,0,SUPPLY_X,PAYMENT_Y) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return stack.is(Items.EMERALD) && super.mayPlace(stack);
                }
            });
        }
        int columns=columns();
        for(int i=0;i<rig.upgrades.getSlots();i++) {
            int pad=i>=columns && (rig.upgrades.getSlots()&1)!=0 ? 10 : 0;
            addSlot(new RigSlot(rig.upgrades,i,rackLeft()+4+pad+i%columns*20,MODULE_Y+i/columns*20) {
                @Override public boolean isActive() { return getSlotIndex()<rig.tier.modules || hasItem(); }
                @Override public boolean mayPlace(ItemStack stack) {
                    return !rig.running && rig.canRemoveModule(getSlotIndex()) && super.mayPlace(stack);
                }
                @Override public boolean mayPickup(Player p) { return !rig.running && isActive() && super.mayPickup(p); }
            });
        }
        for (int i=0;i<27;i++)
            addSlot(new Slot(inv,i+9,BAG_X+i%9*18,BAG_Y+i/9*18));
        for (int i=0;i<9;i++) addSlot(new Slot(inv,i,BAG_X+i*18,BAG_Y+58));
    }

    @Override public boolean stillValid(Player p) {
        return !rig.isRemoved() && p.level()==rig.getLevel()
            && p.distanceToSqr(rig.getBlockPos().getCenter())<=64
            && p.level().hasChunkAt(rig.getBlockPos()) && p.level().getBlockEntity(rig.getBlockPos())==rig;
    }
    @Override public boolean clickMenuButton(Player p,int id) {
        if(!stillValid(p)) return false;
        if(id==SIDE_DRILL) return !p.isSpectator() && rig.cycleSide();
        if(id==0 || id==1) return rig.command(id);
        if(id==PREV && page()>0) { page.set(page()-1); return true; }
        if(id==NEXT && page()+1<pages()) { page.set(page()+1); return true; }
        // Packet ids are signed bytes. 4..127 encode the inclusive range 5..128.
        if(id>=RESIZE && id<=127 && rig.tier.creative()) return rig.resize(id+1);
        return id==RESIZE && rig.command(2);
    }
    @Override public void clicked(int index,int button,ClickType type,Player player) {
        // Vanilla's hotbar swap copies the entire stack without asking the handler to extract.
        if(type==ClickType.SWAP && index>=0 && index<bagStart()) {
            Slot slot=getSlot(index);
            var stack=slot.getItem();
            if(stack.getCount()>stack.getMaxStackSize()) {
                resetQuickCraft();
                if(!slot.isActive() || !(Inventory.isHotbarSlot(button) || button==40)) return;
                var inventory=player.getInventory();
                if(inventory.getItem(button).isEmpty()) {
                    var taken=slot.safeTake(stack.getMaxStackSize(),Integer.MAX_VALUE,player);
                    if(!taken.isEmpty()) inventory.setItem(button,taken);
                }
                return;
            }
        }
        super.clicked(index,button,type,player);
    }
    @Override public ItemStack quickMoveStack(Player p,int index) {
        if (index<0 || index>=slots.size()) return ItemStack.EMPTY;
        Slot slot=slots.get(index);
        if (!slot.isActive() || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack=slot.getItem(), before=stack.copy();
        boolean moved;
        int bag=bagStart();
        if (index<bag) {
            if(isUpgradeSlot(index) && (!slot.mayPickup(p) || !stillValid(p))) return ItemStack.EMPTY;
            // Empty inventory slots enforce only the container limit in moveItemStackTo.
            // The vanilla shift-click loop will ask for another parcel if there is room.
            int count=Math.min(stack.getCount(),stack.getMaxStackSize());
            var parcel=stack.copyWithCount(count);
            moved=moveItemStackTo(parcel,bag,slots.size(),true);
            if(moved) stack.shrink(count-parcel.getCount());
        } else if (Upgrade.of(stack)!=null) {
            if(rig.running || !stillValid(p)) return ItemStack.EMPTY;
            // Skip occupied sockets even for identical stacks. The rack validates
            // duplicates and incompatible modules against the rest of the rack.
            for(int i=0;i<rig.tier.modules;i++) {
                if(!rig.upgrades.getStackInSlot(i).isEmpty()) continue;
                stack=rig.upgrades.insertItem(i,stack,false);
                break;
            }
            moved=stack.getCount()<before.getCount();
        }
        // Vanilla merges stacks in place. SlotItemHandler.setChanged() only
        // notifies a dummy container, so write through the handler on both ends.
        else if (!rig.tier.creative() && (stack.is(Items.EMERALD) || Rig.burn(stack)>0)) {
            var supply=stack.is(Items.EMERALD) ? rig.payment : rig.items;
            stack=supply.insertItem(0,stack,false);
            moved=stack.getCount()<before.getCount();
        } else if (index<bag+27) moved=moveItemStackTo(stack,bag+27,slots.size(),false);
        else moved=moveItemStackTo(stack,bag,bag+27,false);
        if (!moved) return ItemStack.EMPTY;
        slot.set(stack.isEmpty() ? ItemStack.EMPTY : stack);
        slot.onTake(p,stack);
        return before;
    }
}
