package dev.titan;

import java.util.Arrays;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Only compiled for -Pbenchmark. Measures the server, not rendering or time spent sleeping. */
@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public final class FleetBenchmark {
    private static final int WARM=40, SAMPLES=100;
    private static final int[] STAGES={0,1,4,16};
    private final long[] nanos=new long[SAMPLES];
    private int remaining;
    private long start;

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e) {
        if(e.phase==TickEvent.Phase.START) start=System.nanoTime();
        else if(remaining>0) {
            if(remaining<=SAMPLES) nanos[SAMPLES-remaining]=System.nanoTime()-start;
            remaining--;
        }
    }

    @GameTest(template="empty",batch="titan_fleet",timeoutTicks=720)
    public static void fleet(GameTestHelper h) {
        var level=h.getLevel();
        var probe=new FleetBenchmark();
        var rigs=new Rig[16];
        var chunks=new ArrayList<ChunkPos>();
        var base=new ChunkPos(h.absolutePos(new BlockPos(6,3,10)));
        // One complete work area per chunk in the disposable flat benchmark world.
        for(int i=0;i<rigs.length;i++) {
            var cp=new ChunkPos(base.x+i%4,base.z+i/4);
            if(level.setChunkForced(cp.x,cp.z,true)) chunks.add(cp);
            var pos=new BlockPos(cp.getMinBlockX()+8,48,cp.getMinBlockZ()+12);
            level.setBlockAndUpdate(pos,Titan.FREE.get().defaultBlockState());
            Rig rig=rigs[i]=(Rig)level.getBlockEntity(pos);
            rig.width=9;
            rig.extension=Rig.DEPLOY;
            for(int j=0;j<4*81;j++) {
                var cell=PathPlan.cell(9,j);
                level.setBlock(rig.local(cell.x(),cell.forward(),cell.depth()),Blocks.STONE.defaultBlockState(),
                    Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_CLIENTS);
            }
        }
        MinecraftForge.EVENT_BUS.register(probe);
        int period=WARM+SAMPLES+2;
        for(int k=0;k<STAGES.length;k++) {
            int count=STAGES[k];
            long begin=20L+period*k;
            int[] prior=new int[rigs.length];
            h.runAtTickTime(begin,()->{
                for(int i=0;i<count;i++) {
                    if(!rigs[i].running) rigs[i].command(0);
                    prior[i]=rigs[i].index;
                }
                probe.remaining=WARM+SAMPLES;
            });
            h.runAtTickTime(begin+period-1,()->{
                h.assertTrue(probe.remaining==0,"server tick samples missing");
                int blocks=0;
                for(int i=0;i<count;i++) {
                    int n=rigs[i].index-prior[i];
                    h.assertTrue(n>50,"inactive benchmark rig "+i+": "+n+" "+rigs[i].state);
                    blocks+=n;
                }
                Arrays.sort(probe.nanos);
                System.out.println("Titan fleet active="+count+" progress="+blocks+" samples="+SAMPLES+
                    " median_us="+(probe.nanos[49]+probe.nanos[50])/2000+" p95_us="+probe.nanos[94]/1000+
                    " max_us="+probe.nanos[99]/1000+" over50ms="+Arrays.stream(probe.nanos).filter(n->n>50_000_000).count());
            });
        }
        h.runAtTickTime(20L+period*STAGES.length,()->{
            MinecraftForge.EVENT_BUS.unregister(probe);
            for(var cp:chunks) level.setChunkForced(cp.x,cp.z,false);
            h.succeed();
        });
    }
}
