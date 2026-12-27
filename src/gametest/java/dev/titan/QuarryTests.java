package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public class QuarryTests {
    private static final BlockPos CORE = new BlockPos(6,3,10);
    private static final BlockPos FIRST = new BlockPos(2,2,9);

    private static Rig place(GameTestHelper h, Direction dig) {
        h.setBlock(CORE, Titan.CORE.get().defaultBlockState().setValue(CoreBlock.DIG, dig));
        return (Rig)h.getBlockEntity(CORE);
    }
    private static int blockLight(GameTestHelper h, BlockPos p) {
        return h.getLevel().getBrightness(LightLayer.BLOCK,h.absolutePos(p));
    }

    @GameTest(template="empty", timeoutTicks=130)
    public static void shaftLightsAndFold(GameTestHelper h) {
        Rig rig=place(h,Direction.DOWN);
        rig.extension=Rig.DEPLOY;
        rig.index=81;
        BlockPos lamp=CORE.offset(-4,-1,-2), rim=CORE.offset(5,1,0);
        BlockPos occupied=CORE.offset(4,-1,-2);
        h.setBlock(occupied,Blocks.STONE);
        h.runAfterDelay(42,()->{
            int light=blockLight(h,lamp.east());
            h.assertTrue(light==14,"shaft neighbour expected 14, measured "+light);
            h.assertTrue(blockLight(h,rim)==15,"no actual light at winch");
            h.assertBlockPresent(Blocks.STONE,occupied);
            h.setBlock(lamp,Blocks.DIRT);
            rig.command(1);
        });
        h.succeedWhen(()->{
            h.assertTrue(h.getTick()>=50,"await folding");
            h.assertBlockPresent(Blocks.DIRT,lamp);
            h.assertBlockPresent(Blocks.AIR,rim);
            h.assertBlockPresent(Blocks.AIR,CORE.offset(-4,-1,-8));
            int after=blockLight(h,lamp.east());
            h.assertTrue(after<7,"shaft light after folding "+after);
        });
    }
    @GameTest(template="empty", timeoutTicks=190)
    public static void sharedLightsSurviveReloadAndOneRemoval(GameTestHelper h) {
        Rig first=place(h,Direction.DOWN);
        BlockPos other=CORE.north(6), shared=CORE.offset(3,1,-6);
        h.setBlock(other,Titan.CORE.get().defaultBlockState().setValue(CoreBlock.FRONT,Direction.SOUTH));
        Rig second=(Rig)h.getBlockEntity(other);
        first.width=second.width=5;
        first.extension=second.extension=Rig.DEPLOY;
        h.runAfterDelay(18,()->{
            h.assertBlockPresent(Titan.LIGHT.get(),shared);
            var restored=LightGrid.load(LightGrid.get(h.getLevel()).save(new net.minecraft.nbt.CompoundTag()));
            h.assertTrue(restored.claimed(h.absolutePos(shared)),"lost light ownership in save");
            h.setBlock(CORE,Blocks.AIR);
        });
        h.runAfterDelay(125,()->{
            h.assertBlockPresent(Titan.LIGHT.get(),shared);
            h.setBlock(other,Blocks.AIR);
            h.assertBlockPresent(Blocks.AIR,shared);
            h.succeed();
        });
    }
    @GameTest(template="empty", timeoutTicks=100)
    public static void movingLampAndLayerBoundary(GameTestHelper h) {
        Rig rig=place(h,Direction.DOWN);
        rig.width=5;
        rig.extension=Rig.DEPLOY;
        rig.index=24;
        rig.phase=Rig.CUT-1;
        rig.fuel=100;
        // The empty last cell is skipped. A solid target on layer two
        // keeps the carriage there long enough to observe the light move.
        h.setBlock(CORE.offset(2,-2,-5),Blocks.STONE);
        BlockPos row=CORE.offset(-2,-1,-3), old=CORE.offset(1,2,-4);
        BlockPos next=old.below();
        h.runAfterDelay(4,()->{
            h.assertBlockPresent(Titan.LIGHT.get(),old);
            h.assertBlockPresent(Blocks.AIR,row);
            rig.command(0);
        });
        h.runAfterDelay(6,()->{
            h.assertTrue(rig.index==25,"first layer should be finished");
            h.assertBlockPresent(Titan.LIGHT.get(),row);
        });
        h.runAfterDelay(14,()->{
            h.assertBlockPresent(Blocks.AIR,old);
            h.assertBlockPresent(Titan.LIGHT.get(),next);
            h.assertTrue(rig.fuel==100,"lighting consumed fuel");
            rig.command(0);
            h.succeed();
        });
    }
    @GameTest(template="empty", timeoutTicks=140)
    public static void tunnelLightsAndBreak(GameTestHelper h) {
        Rig rig=place(h,Direction.NORTH);
        rig.width=5;
        rig.extension=Rig.DEPLOY;
        rig.index=4*25;
        BlockPos lamp=CORE.offset(2,5,-4);
        h.runAfterDelay(44,()->{
            int light=blockLight(h,lamp.west());
            h.assertTrue(light==14,"tunnel neighbour expected 14, measured "+light);
            h.assertTrue(blockLight(h,lamp)==15,"missing tunnel source");
            h.assertBlockPresent(Blocks.AIR,lamp.north());
            h.setBlock(CORE,Blocks.AIR);
        });
        h.runAfterDelay(95,()->{
            h.assertBlockPresent(Blocks.AIR,lamp);
            h.assertTrue(blockLight(h,lamp)<4,"tunnel remains lit after core removal");
            h.succeed();
        });
    }
    @GameTest(template="empty", timeoutTicks=150)
    public static void ceilingPauseAndFold(GameTestHelper h) {
        Rig rig=place(h,Direction.UP);
        h.assertTrue(rig.command(2) && rig.width==15,"first size change");
        h.assertTrue(rig.command(2) && rig.width==5,"second size change");
        rig.extension=Rig.DEPLOY;
        BlockPos target=new BlockPos(8,4,9);
        h.setBlock(target,Blocks.STONE);
        h.setBlock(target.west(),Blocks.STONE);
        rig.items.setStackInSlot(0,new ItemStack(Items.COAL));
        rig.command(0);
        h.runAfterDelay(19,()->{
            h.assertBlockPresent(Blocks.AIR,target);
            h.assertTrue(!rig.command(2),"changed size while mining");
            rig.command(0);
        });
        h.runAfterDelay(53,()->{
            h.assertBlockPresent(Blocks.STONE,target.west());
            h.assertTrue(!rig.running && rig.index==1 && rig.fuel==1550,"pause ignored");
            rig.command(1);
        });
        h.runAfterDelay(77,()->{
            h.assertTrue(!rig.open && rig.extension<150 && rig.index==1,"fold ignored or reset position");
            rig.command(0);
        });
        h.runAfterDelay(125,()->{
            h.assertBlockPresent(Blocks.AIR,target.west());
            h.assertTrue(rig.items.getStackInSlot(1).getCount()==2 && rig.fuel==1500,"resume duplicated drops or consumed extra fuel");
            h.succeed();
        });
    }
    @GameTest(template="empty", timeoutTicks=300)
    public static void mineExportStop(GameTestHelper h) {
        Rig rig = place(h, Direction.DOWN);
        h.setBlock(FIRST, Blocks.STONE);
        h.setBlock(FIRST.east(), Blocks.BEDROCK);
        h.setBlock(CORE.south(), Blocks.CHEST);
        rig.items.setStackInSlot(0, new ItemStack(Items.COAL));
        rig.command(0);
        h.runAfterDelay(235, () -> {
            h.assertBlockPresent(Blocks.AIR,FIRST);
            h.assertBlockPresent(Blocks.BEDROCK,FIRST.east());
            var box = (ChestBlockEntity)h.getBlockEntity(CORE.south());
            h.assertTrue(box.countItem(Items.COBBLESTONE)==1,"must export one mined drop");
            h.assertTrue(rig.index==1 && rig.fuel==1550 && !rig.running,"must stop on bedrock");
            h.succeed();
        });
    }

    @GameTest(template="empty", timeoutTicks=300)
    public static void wallAndReload(GameTestHelper h) {
        Rig rig = place(h, Direction.NORTH);
        BlockPos target = new BlockPos(2,4,9);
        h.setBlock(target, Blocks.DIRT);
        h.setBlock(target.east(), Blocks.CHEST);
        rig.items.setStackInSlot(0, new ItemStack(Items.CHARCOAL));
        rig.command(0);
        h.runAfterDelay(232, () -> {
            h.assertBlockPresent(Blocks.AIR,target);
            h.assertBlockPresent(Blocks.CHEST,target.east());
            Rig copy = new Rig(rig.getBlockPos(),rig.getBlockState());
            copy.load(rig.saveWithoutMetadata());
            h.assertTrue(copy.index==1 && copy.fuel==1550 && copy.running && copy.state==Rig.State.BLOCKED
                && h.absolutePos(target.east()).equals(copy.obstruction),"reload changed progress or lost the chest location");
            h.assertTrue(copy.items.getStackInSlot(1).is(Items.DIRT),"lost drops on reload");
            h.succeed();
        });
    }

    @GameTest(template="empty", timeoutTicks=350)
    public static void waitForFuelAndSpace(GameTestHelper h) {
        Rig rig = place(h,Direction.DOWN);
        h.setBlock(FIRST, Blocks.STONE);
        rig.command(0);
        h.runAfterDelay(190, () -> {
            h.assertBlockPresent(Blocks.STONE, FIRST);
            for (int i=1;i<rig.items.getSlots();i++) rig.items.setStackInSlot(i,new ItemStack(Items.DIRT,64));
            rig.items.setStackInSlot(0, new ItemStack(Items.COAL));
        });
        h.runAfterDelay(230, () -> {
            h.assertBlockPresent(Blocks.STONE, FIRST);
            h.assertTrue(rig.index==0,"skipped while full");
            rig.items.setStackInSlot(2, ItemStack.EMPTY);
        });
        h.runAfterDelay(270, () -> {
            h.assertBlockPresent(Blocks.AIR,FIRST);
            h.assertTrue(rig.items.getStackInSlot(2).is(Items.COBBLESTONE),"no resume after space available");
            h.succeed();
        });
    }
}
