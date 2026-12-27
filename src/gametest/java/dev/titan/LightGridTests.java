package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public final class LightGridTests {
    private static Rig shaft(GameTestHelper h,int x,int y,int z) {
        var state=Titan.SHORT.get().defaultBlockState()
            .setValue(CoreBlock.DIG,Direction.DOWN).setValue(CoreBlock.FRONT,Direction.NORTH);
        return new Rig(h.absolutePos(new BlockPos(x,y,z)),state);
    }

    @GameTest(template="empty",batch="titan_lighting")
    public static void blockedCarriageLeavesSaveClean(GameTestHelper h) {
        var rig=shaft(h,9,3,13);
        var grid=new LightGrid();
        var blocked=new BlockPos(8,5,12);
        h.setBlock(blocked,Blocks.STONE);
        grid.follow(h.getLevel(),rig,0);
        h.assertBlockPresent(Blocks.STONE,blocked);
        h.assertTrue(!grid.isDirty(),"blocked carriage forced the lighting data to be saved");
        h.assertTrue(grid.save(new CompoundTag()).getList("Rigs",Tag.TAG_COMPOUND).isEmpty(),
            "blocked carriage persisted an empty owner");
        h.setBlock(blocked,Blocks.AIR);
        grid.update(h.getLevel(),rig,3,0,true);
        h.assertBlockPresent(Titan.LIGHT.get(),blocked);
        h.assertTrue(grid.isDirty() && grid.claimed(h.absolutePos(blocked)),"unblocked light was not saved");
        grid.setDirty(false);
        grid.update(h.getLevel(),rig,3,0,true);
        h.assertTrue(!grid.isDirty(),"unchanged light refresh dirtied the save");
        h.setBlock(blocked,Blocks.DIRT);
        grid.update(h.getLevel(),rig,3,0,true);
        h.assertTrue(!grid.claimed(h.absolutePos(blocked)),"replaced light remained claimed");
        grid.release(h.getLevel(),rig.getBlockPos());
        h.assertBlockPresent(Blocks.DIRT,blocked);
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_lighting")
    public static void twoCarriagesAndOneFixedLampShareAcrossReload(GameTestHelper h) {
        var level=h.getLevel();
        var a=shaft(h,9,3,13);
        var b=shaft(h,7,3,13);
        var fixed=shaft(h,11,4,12);
        var shared=new BlockPos(8,5,12);
        var next=shared.east();
        var grid=new LightGrid();
        grid.update(level,fixed,1,0,true);
        grid.follow(level,a,0);
        grid.follow(level,b,3);
        h.assertBlockPresent(Titan.LIGHT.get(),shared);
        grid=LightGrid.load(grid.save(new CompoundTag()));
        grid.follow(level,a,2);
        h.assertBlockPresent(Titan.LIGHT.get(),next);
        h.assertBlockPresent(Titan.LIGHT.get(),shared);
        grid.release(level,fixed.getBlockPos());
        h.assertBlockPresent(Titan.LIGHT.get(),shared);
        grid.release(level,b.getBlockPos());
        h.assertBlockPresent(Blocks.AIR,shared);
        h.assertTrue(!grid.claimed(h.absolutePos(shared)),"last shared light claim was not released");
        h.assertBlockPresent(Titan.LIGHT.get(),next);
        grid.release(level,a.getBlockPos());
        h.assertBlockPresent(Blocks.AIR,next);
        h.succeed();
    }
}
