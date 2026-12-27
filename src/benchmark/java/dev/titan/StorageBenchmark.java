package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.lang.management.ManagementFactory;
import java.util.Arrays;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public class StorageBenchmark {
    // A standalone development run. Do not use timing thresholds as correctness assertions.
    private static void measure(String name,Runnable work) {
        if(!(ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean mem)
            || !mem.isThreadAllocatedMemoryEnabled()) throw new IllegalStateException("Use a HotSpot JDK with allocation counters");
        long id=Thread.currentThread().getId();
        int n=300;
        for(int i=0;i<1000;i++) work.run();
        long[] times=new long[7],bytes=new long[7];
        for(int run=0;run<times.length;run++) {
            long start=mem.getThreadAllocatedBytes(id), t=System.nanoTime();
            for(int i=0;i<n;i++) work.run();
            times[run]=(System.nanoTime()-t)/n;
            bytes[run]=(mem.getThreadAllocatedBytes(id)-start)/n;
        }
        Arrays.sort(times);
        Arrays.sort(bytes);
        System.out.println("Titan benchmark "+name+" ns/op="+times[3]+" bytes/op="+bytes[3]+" times="+Arrays.toString(times));
    }

    @GameTest(template="empty",batch="titan_profile")
    public static void bench(GameTestHelper h) throws Exception {
        BlockPos core=new BlockPos(6,3,10);
        h.setBlock(core,Titan.FREE.get().defaultBlockState());
        Rig r=(Rig)h.getBlockEntity(core);
        r.extension=Rig.DEPLOY;
        r.width=5;
        r.running=true;
        var level=h.getLevel();
        var target=r.target();
        ItemStack dirt=new ItemStack(Items.DIRT,64);
        dirt.getOrCreateTag().putString("Layer","Granite");
        for(int i=1;i<216;i++) r.items.setStackInSlot(i,dirt.copy());
        measure("cut",()->{
            r.items.setStackInSlot(216,ItemStack.EMPTY);
            r.phase=1;
            r.index=0;
            level.setBlock(target,Blocks.STONE.defaultBlockState(),Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_CLIENTS);
            Rig.tick(level,r.getBlockPos(),r.getBlockState(),r);
            if(r.index!=1 || !r.items.getStackInSlot(216).is(Items.COBBLESTONE)) throw new AssertionError("cut failed");
        });
        r.running=false;
        r.items.setStackInSlot(216,dirt.copy());
        h.setBlock(core.south(),Blocks.CHEST);
        var chest=(ChestBlockEntity)h.getBlockEntity(core.south());
        for(int i=0;i<27;i++) chest.setItem(i,new ItemStack(Items.COBBLESTONE,64));
        // Repeatedly exercise exactly one transfer attempt, independent of the eight-tick timer.
        var method=Rig.class.getDeclaredMethod("export",ServerLevel.class);
        method.setAccessible(true);
        measure("rejected_export",()->{
            try { method.invoke(r,level); } catch(Exception e) { throw new RuntimeException(e); }
        });
        for(int i=1;i<=216;i++) h.assertTrue(r.items.getStackInSlot(i).getCount()==64,"lost dirt");
        h.succeed();
    }
}
