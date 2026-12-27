package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.function.Consumer;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public class ThroughputTests {
    private static final BlockPos CORE=new BlockPos(6,3,10);

    @GameTest(template="empty",batch="titan_storage")
    public static void allDropsMustFitTogether(GameTestHelper h) {
        var r=setup(h);
        r.items.setStackInSlot(0,new ItemStack(Items.COAL));
        r.items.setStackInSlot(1,new ItemStack(Items.ENDER_PEARL,15));
        for(int i=3;i<r.items.getSlots();i++) r.items.setStackInSlot(i,new ItemStack(Items.DIRT,64));
        var plan=new DropPlan(r.items);
        var pearls=new ItemStack(Items.ENDER_PEARL,14);
        var tagged=new ItemStack(Items.ENDER_PEARL);
        tagged.getOrCreateTag().putString("batch","other");
        h.assertTrue(!plan.prepare(java.util.List.of(pearls,tagged)) && r.items.getStackInSlot(2).isEmpty()
            && r.items.getStackInSlot(1).getCount()==15,"partial insert or merged incompatible tags");
        h.assertTrue(plan.prepare(java.util.List.of(pearls,new ItemStack(Items.ENDER_PEARL,3))),
            "did not distribute the two drops across the last slots");
        plan.commit();
        h.assertTrue(r.items.getStackInSlot(1).getCount()==16 && r.items.getStackInSlot(2).getCount()==16
            && r.items.getStackInSlot(0).is(Items.COAL) && pearls.getCount()==14,"stack limit or fuel corrupted");
        h.succeed();
    }

    private static Rig setup(GameTestHelper h) {
        h.setBlock(CORE,Titan.SHORT.get().defaultBlockState());
        var r=(Rig)h.getBlockEntity(CORE);
        r.extension=Rig.DEPLOY;
        r.running=true;
        r.fuel=500;
        r.phase=r.tier.ticks-1;
        h.getLevel().setBlockAndUpdate(r.target(),Blocks.STONE.defaultBlockState());
        return r;
    }

    private static void duringBreak(GameTestHelper h,Rig r,Consumer<BlockEvent.BreakEvent> action) {
        var target=r.target();
        var bus=MinecraftForge.EVENT_BUS;
        Consumer<BlockEvent.BreakEvent> hook=e->{
            if(e.getLevel()==h.getLevel() && target.equals(e.getPos())) action.accept(e);
        };
        bus.addListener(EventPriority.NORMAL,false,BlockEvent.BreakEvent.class,hook);
        try { Rig.tick(h.getLevel(),r.getBlockPos(),r.getBlockState(),r); }
        finally { bus.unregister(hook); }
    }

    @GameTest(template="empty",batch="titan_storage")
    public static void extractionDuringBreakIsNotUndone(GameTestHelper h) {
        Rig r=setup(h);
        r.items.setStackInSlot(1,new ItemStack(Items.COBBLESTONE,63));
        r.items.setStackInSlot(2,new ItemStack(Items.DIAMOND,4));
        duringBreak(h,r,e->{
            r.items.extractItem(1,1,false);
            r.items.extractItem(2,1,false);
        });
        h.assertTrue(r.index==1 && r.items.getStackInSlot(1).getCount()==63
            && r.items.getStackInSlot(2).getCount()==3,"withdrawal overwritten by mining");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_storage")
    public static void lastSlotTakenDuringBreak(GameTestHelper h) {
        Rig r=setup(h);
        BlockPos p=r.target();
        for(int i=2;i<r.items.getSlots();i++) r.items.setStackInSlot(i,new ItemStack(Items.DIRT,64));
        duringBreak(h,r,e->r.items.setStackInSlot(1,new ItemStack(Items.GOLD_INGOT)));
        h.assertTrue(r.state==Rig.State.FULL && r.index==0 && r.fuel==500 && r.wear==0
            && h.getLevel().getBlockState(p).is(Blocks.STONE) && r.items.getStackInSlot(1).is(Items.GOLD_INGOT),
            "full storage should preserve both the block and the deposit");
        r.items.extractItem(3,64,false);
        h.succeedWhen(()->{
            h.assertTrue(r.index==1 && r.items.getStackInSlot(3).is(Items.COBBLESTONE)
                && r.items.getStackInSlot(1).is(Items.GOLD_INGOT) && r.fuel==420,"failed to resume once");
        });
    }

    @GameTest(template="empty",batch="titan_storage")
    public static void removingMachineCancelsCut(GameTestHelper h) {
        Rig r=setup(h);
        BlockPos p=r.target();
        duringBreak(h,r,e->h.setBlock(CORE,Blocks.AIR));
        h.assertTrue(h.getLevel().getBlockState(p).is(Blocks.STONE) && r.index==0,"orphan rig cut a block");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_storage")
    public static void neighborDuringRemovalRedirectsLoot(GameTestHelper h) {
        var r=setup(h);
        var target=r.target();
        var bus=MinecraftForge.EVENT_BUS;
        Consumer<BlockEvent.NeighborNotifyEvent> hook=e->{
            if(e.getLevel()==h.getLevel() && target.equals(e.getPos()) && e.getState().isAir())
                r.items.setStackInSlot(1,new ItemStack(Items.IRON_INGOT));
        };
        bus.addListener(EventPriority.NORMAL,false,BlockEvent.NeighborNotifyEvent.class,hook);
        try { Rig.tick(h.getLevel(),r.getBlockPos(),r.getBlockState(),r); }
        finally { bus.unregister(hook); }
        h.assertTrue(r.items.getStackInSlot(1).is(Items.IRON_INGOT) && r.items.getStackInSlot(2).is(Items.COBBLESTONE)
            && r.index==1 && r.fuel==420,"neighbor callback overwrote the output or the new deposit");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_storage")
    public static void savedOutputResumesAfterEmptyScan(GameTestHelper h) {
        var r=setup(h);
        r.running=false;
        r.items.setStackInSlot(9,new ItemStack(Items.DIAMOND,3));
        var data=r.saveWithoutMetadata();
        r.items.extractItem(9,3,false);
        h.setBlock(CORE.south(),Blocks.CHEST);
        var chest=(ChestBlockEntity)h.getBlockEntity(CORE.south());
        h.runAfterDelay(10,()->r.load(data));
        h.runAfterDelay(21,()->{
            h.assertTrue(chest.countItem(Items.DIAMOND)==3 && r.items.getStackInSlot(9).isEmpty(),
                "restored inventory did not restart automatic export");
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="titan_storage")
    public static void cancelledCutLeavesNoPendingDrops(GameTestHelper h) {
        Rig r=setup(h);
        r.items.setStackInSlot(1,new ItemStack(Items.COBBLESTONE,55));
        duringBreak(h,r,e->e.setCanceled(true));
        h.assertTrue(r.state==Rig.State.BLOCKED && r.items.getStackInSlot(1).getCount()==55
            && r.fuel==500 && r.wear==0 && h.getLevel().getBlockState(r.target()).is(Blocks.STONE),
            "cancelled cut mutated inventory");
        r.command(0);
        h.assertTrue(!r.running,"could not pause protected cut");
        r.command(0);
        r.phase=r.tier.ticks-1;
        Rig.tick(h.getLevel(),r.getBlockPos(),r.getBlockState(),r);
        h.assertTrue(r.index==1 && r.items.getStackInSlot(1).getCount()==56,"stale drops on retry");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_storage")
    public static void rejectedExportStillChecksTaggedStacks(GameTestHelper h) {
        var r=setup(h);
        r.running=false;
        h.setBlock(CORE.south(),Blocks.CHEST);
        var chest=(ChestBlockEntity)h.getBlockEntity(CORE.south());
        for(int i=0;i<chest.getContainerSize();i++) chest.setItem(i,new ItemStack(Items.DIRT,64));
        var tagged=new ItemStack(Items.COBBLESTONE,64);
        tagged.getOrCreateTag().putInt("batch",2);
        chest.setItem(7,tagged.copyWithCount(62));
        for(int i=1;i<9;i++) r.items.setStackInSlot(i,new ItemStack(Items.COBBLESTONE,64));
        r.items.setStackInSlot(9,tagged);
        h.succeedWhen(()->{
            h.assertTrue(chest.getItem(7).getCount()==64 && r.items.getStackInSlot(1).getCount()==64
                && r.items.getStackInSlot(9).getCount()==62,"rejected stack hid an acceptable one");
        });
    }
}
