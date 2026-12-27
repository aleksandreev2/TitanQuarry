package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.VanillaInventoryCodeHooks;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public final class HopperTests {
    private static final BlockPos CORE=new BlockPos(6,3,10);

    private static HopperBlockEntity hopper(GameTestHelper h,BlockPos pos) {
        h.setBlock(pos,Blocks.HOPPER);
        return (HopperBlockEntity)h.getBlockEntity(pos);
    }

    @GameTest(template="empty",batch="titan_stacks")
    public static void dismantledStorageFillsFiveSlotsWithoutLosingLoot(GameTestHelper h) {
        var hopper=hopper(h,CORE.below());
        var rig=TierTests.place(h,"quarry");
        rig.upgrades.setStackInSlot(0,Upgrade.CHEST_5.stack());
        rig.items.setStackInSlot(1,new ItemStack(Items.DIAMOND,320));
        h.setBlock(CORE,Blocks.AIR);
        var drops=h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(h.absolutePos(CORE)).inflate(1),
            e->e.getItem().is(Items.DIAMOND));
        for(var drop:drops) HopperBlockEntity.addItem(hopper,drop);
        int total=hopper.countItem(Items.DIAMOND);
        h.assertTrue(total==320 && drops.stream().noneMatch(ItemEntity::isAlive),
            "hopper kept "+total+" of 320 diamonds from the dismantled quarry");
        for(int i=0;i<5;i++) h.assertTrue(hopper.getItem(i).getCount()==64,"overfilled hopper slot "+i);
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_stacks")
    public static void partialPickupKeepsTaggedRemainderOnGround(GameTestHelper h) {
        var hopper=hopper(h,CORE);
        var stack=new ItemStack(Items.ENDER_PEARL,80);
        stack.getOrCreateTag().putString("batch","titan");
        hopper.setItem(0,stack.copyWithCount(13));
        for(int i=2;i<5;i++) hopper.setItem(i,new ItemStack(Items.STONE,64));
        var entity=new ItemEntity(h.getLevel(),0,0,0,stack.copy());
        boolean done=HopperBlockEntity.addItem(hopper,entity);
        h.assertTrue(!done && entity.isAlive() && ItemStack.matches(entity.getItem(),stack.copyWithCount(61))
            && ItemStack.matches(hopper.getItem(0),stack.copyWithCount(16))
            && ItemStack.matches(hopper.getItem(1),stack.copyWithCount(16)),
            "partial pearl pickup lost its remainder, tag or stack limit");
        h.assertTrue(!HopperBlockEntity.addItem(hopper,entity) && entity.getItem().getCount()==61,
            "full hopper changed the leftover stack");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_stacks")
    public static void blockedHopperLeavesOversizedChestStackIntact(GameTestHelper h) {
        int old=StackRules.limit();
        try {
            var hopper=hopper(h,CORE);
            h.setBlock(CORE.above(),Blocks.CHEST);
            var chest=(ChestBlockEntity)h.getBlockEntity(CORE.above());
            StackRules.update(317);
            chest.setItem(0,new ItemStack(Items.STONE,300));
            StackRules.update(64);
            for(int i=0;i<5;i++) hopper.setItem(i,new ItemStack(Items.COAL,32));
            h.assertTrue(!HopperBlockEntity.suckInItems(h.getLevel(),hopper) && chest.getItem(0).getCount()==300,
                "blocked hopper truncated old stock in the chest");
            hopper.setItem(4,ItemStack.EMPTY);
            h.assertTrue(HopperBlockEntity.suckInItems(h.getLevel(),hopper) && chest.getItem(0).getCount()==299
                && hopper.countItem(Items.STONE)==1,"opening one slot failed to pull exactly one item");
        } finally { StackRules.update(old); }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_stacks")
    public static void rejectedTransferRestoresOldStackAfterLimitReduction(GameTestHelper h) {
        int old=StackRules.limit();
        try {
            var rig=TierTests.place(h,"quarry");
            var hopper=hopper(h,CORE.above());
            StackRules.update(317);
            hopper.setItem(0,new ItemStack(Items.STONE,300));
            hopper.setItem(1,new ItemStack(Items.COAL,2));
            StackRules.update(64);
            h.assertTrue(VanillaInventoryCodeHooks.insertHook(hopper) && rig.items.getStackInSlot(0).is(Items.COAL)
                && hopper.getItem(1).getCount()==1,"hopper did not deliver the valid fuel");
            h.assertTrue(hopper.getItem(0).getCount()==300,
                "rollback kept "+hopper.getItem(0).getCount()+" of 300 rejected blocks");
        } finally { StackRules.update(old); }
        h.succeed();
    }
}
