package dev.titan;

import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import net.minecraftforge.gametest.*;
import net.minecraftforge.items.ItemStackHandler;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public class StackTests {
    @GameTest(template="empty",batch="titan_stacks")
    public static void tiersHaveIncreasingSpeedAndSockets(GameTestHelper h) {
        int previous=100, n=3;
        for(String name:List.of("mini_quarry","quarry","super_quarry","colossus","creative_quarry")) {
            var rig=TierTests.place(h,name);
            h.assertTrue(rig.upgrades.getSlots()==n++ && rig.cutTicks()<previous,"wrong sockets or speed: "+name);
            previous=rig.cutTicks();
        }
        h.succeed();
    }
    @GameTest(template="empty",batch="titan_stacks")
    public static void worldStackLimitChangesStandardItemsAndContainers(GameTestHelper h) {
        int old=StackRules.limit();
        try {
            StackRules.update(317);
            var p=h.makeMockSurvivalPlayer();
            var bag=p.getInventory();
            h.assertTrue(bag.getMaxStackSize()==317 && new ItemStack(Items.STONE).getMaxStackSize()==317,"inventory capped at 64");
            h.assertTrue(new ItemStack(Items.ENDER_PEARL).getMaxStackSize()==16 &&
                new ItemStack(Items.IRON_AXE).getMaxStackSize()==1,"changed special stacks");
            bag.add(new ItemStack(Items.STONE,325));
            h.assertTrue(bag.getItem(0).getCount()==317 && bag.getItem(1).getCount()==8,"inventory split failed");
            var chest=new net.minecraft.world.SimpleContainer(2);
            chest.setItem(0,new ItemStack(Items.GRAVEL,315));
            h.assertTrue(chest.getItem(0).getCount()==315 && new ItemStackHandler(1).getSlotLimit(0)==317,"storage still 64");
            var rig=TierTests.place(h,"quarry");
            rig.upgrades.insertItem(0,Upgrade.CHEST_5.stack(),false);
            var plan=new DropPlan(rig.items);
            h.assertTrue(plan.prepare(List.of(new ItemStack(Items.STONE,1586))),"capacity");
            plan.commit();
            StackRules.update(64);
            rig.load(rig.saveWithoutMetadata());
            h.assertTrue(rig.items.getStackInSlot(1).getCount()==1585 && rig.items.getStackInSlot(2).getCount()==1 &&
                !rig.canRemoveModule(0),"world limit downgrade lost stock");
        } finally { StackRules.update(old); }
        h.succeed();
    }
    @GameTest(template="empty",batch="titan_stacks")
    public static void loweredLimitCannotPullExcessIntoCursor(GameTestHelper h) {
        int old=StackRules.limit();
        try {
            StackRules.update(317);
            var holder=new net.minecraft.world.SimpleContainer(1);
            holder.setItem(0,new ItemStack(Items.STONE,300));
            StackRules.update(64);
            var slot=new net.minecraft.world.inventory.Slot(holder,0,0,0);
            var held=slot.safeInsert(new ItemStack(Items.STONE,10));
            h.assertTrue(held.getCount()==10 && slot.getItem().getCount()==300,"negative insertion moved old stock to cursor");
        } finally { StackRules.update(old); }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_stacks")
    public static void largeStacksRoundTripThroughLoadedChests(GameTestHelper h) {
        int old=StackRules.limit();
        try {
            StackRules.update(4097);
            var pos=new net.minecraft.core.BlockPos(4,3,5);
            h.setBlock(pos,net.minecraft.world.level.block.Blocks.CHEST);
            var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)h.getBlockEntity(pos);
            chest.setItem(0,new ItemStack(Items.STONE,4097));
            var tag=chest.saveWithoutMetadata();
            chest.clearContent();
            chest.load(tag);
            h.assertTrue(chest.getItem(0).getCount()==4097,"lost blocks after chest reload");
            var r=TierTests.place(h,"super_quarry");
            r.upgrades.insertItem(0,Upgrade.CHEST_5.stack(),false);
            r.items.setStackInSlot(1,new ItemStack(Items.IRON_INGOT,4097*5));
            var cap=r.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).orElseThrow(AssertionError::new);
            h.assertTrue(cap.extractItem(1,50000,false).getCount()==4097 && r.items.getStackInSlot(1).getCount()==4*4097,
                "external extraction exceeded a world stack");
        } finally { StackRules.update(old); }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_stacks")
    public static void largeStacksSurviveNBTAndBothPacketModes(GameTestHelper h) {
        for(int count:new int[]{1,64,127,128,192,320,16384,65537,1000000}) {
            var stack=new ItemStack(Items.DIAMOND,count);
            stack.getOrCreateTag().putString("owner","test");
            var nbt=stack.save(new CompoundTag());
            h.assertTrue(ItemStack.matches(stack,ItemStack.of(nbt)),"NBT lost count "+count);
            for(boolean share:new boolean[]{true,false}) {
                var buf=new FriendlyByteBuf(Unpooled.buffer());
                try {
                    buf.writeItemStack(stack,share);
                    buf.writeItem(ItemStack.EMPTY);
                    buf.writeItem(new ItemStack(Items.COAL,9));
                    h.assertTrue(ItemStack.matches(stack,buf.readItem()) && buf.readItem().isEmpty()
                        && buf.readItem().getCount()==9 && !buf.isReadable(),"packet lost count "+count);
                } finally { buf.release(); }
            }
        }
        h.succeed();
    }
    @GameTest(template="empty",batch="titan_stacks")
    public static void chestModulesChangeOnlyOutputAndCannotStack(GameTestHelper h) {
        var r=TierTests.place(h,"quarry");
        for(int mult:new int[]{2,3,5}) {
            var part=Upgrade.valueOf("CHEST_"+mult);
            r.upgrades.insertItem(0,part.stack(),false);
            h.assertTrue(!r.upgrades.insertItem(1,Upgrade.valueOf(mult==2?"CHEST_3":"CHEST_2").stack(),false).isEmpty(),"multipliers combined");
            int limit=mult*64;
            var drops=new DropPlan(r.items);
            h.assertTrue(drops.prepare(List.of(new ItemStack(Items.COBBLESTONE,limit+1))),"drop plan");
            drops.commit();
            r.load(r.saveWithoutMetadata());
            h.assertTrue(r.items.getStackInSlot(1).getCount()==limit && r.items.getStackInSlot(2).getCount()==1 &&
                r.items.getSlotLimit(0)==64,"invalid storage/fuel count "+mult);
            h.assertTrue(r.upgrades.extractItem(0,1,false).isEmpty(),"removed full storage module");
            r.items.setStackInSlot(1,ItemStack.EMPTY);
            r.items.setStackInSlot(2,ItemStack.EMPTY);
            h.assertTrue(!r.upgrades.extractItem(0,1,false).isEmpty(),"failed to remove empty storage module");
        }
        h.succeed();
    }
    @GameTest(template="empty",batch="titan_stacks")
    public static void fourthLegacyMiniSocketIsRecoverable(GameTestHelper h) {
        var r=TierTests.place(h,"mini_quarry");
        var old=new ItemStackHandler(4);
        old.setStackInSlot(3,Upgrade.ARMOR.stack());
        var tag=r.saveWithoutMetadata();
        tag.put("Upgrades",old.serializeNBT());
        r.load(tag);
        h.assertTrue(r.upgrades.getSlots()==4 && r.has(Upgrade.ARMOR),"missing legacy part");
        r.upgrades.extractItem(3,1,false);
        h.assertTrue(!r.upgrades.insertItem(3,Upgrade.ARMOR.stack(),false).isEmpty(),"reinstalled fourth mini part");
        h.succeed();
    }
}
