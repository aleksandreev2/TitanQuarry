package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;

/**
 * Survey the swept interior, folded rails and winch shoulders in the same basis as Rig.target().
 * Zero is the plane through the core, positive depths belong exclusively to the drill.
 * No prebuilt list even on the 128 x 128 machine. Only the current voxel can block progress.
 */
final class FrameClearance {
    private static final int READS=1024, BREAKS=8;
    private int cursor, retry, side, spin, time, duration;
    private boolean recheck, audit;
    private BlockPos hit;
    private BlockState material, held;
    private boolean denied;
    private final BlockPos.MutableBlockPos scan=new BlockPos.MutableBlockPos();

    void reset(Rig rig) {
        endHit(rig);
        cursor=retry=side=spin=0;
        recheck=audit=false;
        held=null;
    }

    // Ores follow the same impact, protection and storage checks as the surrounding rock.
    private static boolean terrain(BlockState s) {
        if(s.hasBlockEntity()) return false;
        return s.is(Tags.Blocks.ORES) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER)
            || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.TERRACOTTA)
            || s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS)
            || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.SANDSTONE)
            || s.is(Blocks.RED_SANDSTONE) || s.is(Blocks.NETHERRACK) || s.is(Blocks.END_STONE)
            || s.is(Blocks.SOUL_SAND) || s.is(Blocks.SOUL_SOIL) || s.is(Blocks.CALCITE)
            || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.POINTED_DRIPSTONE)
            || s.is(Blocks.GRASS) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.DEAD_BUSH)
            || s.is(Blocks.FERN) || s.is(Blocks.LARGE_FERN) || s.is(Blocks.VINE)
            || s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)
            || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.HANGING_ROOTS);
    }

    // The first three rows are swept sideways as the winches leave the core.
    // Then traverse one row at a time with the moving crossbar. No plan of the
    // whole machine is built, even on a 128-wide rig.
    private int limit(Rig rig,boolean wall) {
        int size=side+4;
        float t=(rig.extension+1f)/Rig.DEPLOY;
        int columns=DeploymentMotion.frontColumns(t,side);
        if(columns<size) return columns*3*5;
        int rows=DeploymentMotion.lastRow(t,side,wall)+(wall ? 1 : 2);
        return Math.min(size,Math.max(3,rows))*size*5;
    }

    // Keep the same safety envelope as the feet and travelling bridge. Height is
    // measured away from the rock. Never touch a mining layer or the output port.
    private boolean swept(int x,int row,int height,boolean wall) {
        if(x==0 && row==0 && height==0) return false;
        int col=x+side/2+2;
        int edge=Math.min(col,side+3-col);
        int end=Math.min(row+1,side+2-row);
        boolean corner=edge<=2 && (wall ? row<=2 || row>=side && row<=side+2 : end<=2);
        boolean interior=edge>=2 && end>=2;
        boolean rim=edge==1 && end>=1 || end==1 && edge>=1;
        boolean power=Math.abs(x)<=1 && row==0;
        boolean winchPath=edge<=2 && row>=0 && row<=side+1 && height<=(wall?1:2);
        boolean frontSweep=!wall && (row==-1 && height==0 && x!=0 || row==0 && height==2);
        boolean endTruck=edge==1 && row>=1 && row<=side && height<=3;
        return interior || winchPath || frontSweep || endTruck || rim && height<=1 || power && height<=1 ||
            corner && height<=(wall?1:2) || wall && row==side+3 && edge==1 && height==0;
    }

    boolean check(ServerLevel level,Rig rig) {
        if(side!=rig.width) { reset(rig); side=rig.width; }
        if(retry>0) { retry--; return false; }
        if(spin>0) spin--;
        int size=side+4, cleared=0;
        var axis=rig.dig();
        boolean wall=axis.getAxis().isHorizontal();
        var right=axis==Direction.UP ? rig.front().getCounterClockWise() : rig.front().getClockWise();
        var along=wall ? Direction.UP : rig.front();
        int limit=limit(rig,wall);
        // Recheck for falling gravel and late placements during the bridge lift.
        if(!audit && rig.extension>=94) { audit=true; cursor=0; }
        for(int n=0;cursor<limit && n<READS && cleared<BREAKS;n++) {
            int column=cursor/5, height=4-cursor%5;
            boolean front=column<3*size;
            int i=column/3;
            int x=front ? ((i&1)==0 ? i/2 : -(i+1)/2) : column%size-side/2-2;
            int row=(front ? column%3 : column/size)-(wall ? 0 : 1);
            if(!swept(x,row,height,wall)) { cursor++; continue; }
            scan.set(rig.getBlockPos()).move(right,x).move(along,row).move(axis,-height);
            if(level.isOutsideBuildHeight(scan) || !level.getWorldBorder().isWithinBounds(scan))
                return waitFor(rig,Rig.State.OBSTRUCTED);
            var chunk=level.getChunkSource().getChunkNow(scan.getX()>>4,scan.getZ()>>4);
            if(chunk==null) return waitFor(rig,Rig.State.CHUNK);
            var state=chunk.getBlockState(scan);
            if(hit!=null && state!=material) endHit(rig);
            // Do not repeat a vetoed BreakEvent on the same block, or start a
            // new impact each time we check whether the store has room.
            if(held!=null && denied && state.is(held.getBlock()))
                return waitFor(rig,Rig.State.OBSTRUCTED);
            boolean alreadyHit=state==held;
            held=null;
            if(!state.isAir() && !state.is(Titan.LIGHT.get()) && !(state.getBlock() instanceof LiquidBlock)) {
                if(!terrain(state) || state.getDestroySpeed(level,scan)<0)
                    return waitFor(rig,Rig.State.OBSTRUCTED);
                if(!alreadyHit && spin==0 && !strike(level,rig,state)) return false;
                var pos=scan.immutable();
                var failure=rig.clearForFrame(level,pos,state);
                if(rig.isRemoved() || !rig.open) return false;
                if(failure!=null) {
                    held=state;
                    denied=failure==Rig.State.OBSTRUCTED;
                    return waitFor(rig,failure);
                }
                // Within a continuous seam the drum stays at speed. Bound the
                // cost of dust and sound independently of the number of blocks.
                if(cleared++==0) ModEffects.destroy(level,pos,state);
                spin=4;
            }
            cursor++;
            if(recheck) { cursor=0; recheck=false; }
        }
        // The last safety pass may overlap the lift, but must finish before drilling.
        if(cursor<limit && (!audit || cleared>0 || rig.extension+1==Rig.DEPLOY)) {
            rig.deploymentState(Rig.State.CLEARING,null);
            return false;
        }
        rig.deploymentState(Rig.State.OPENING,null);
        return true;
    }

    private boolean strike(ServerLevel level,Rig rig,BlockState state) {
        if(hit==null) {
            hit=scan.immutable();
            material=state;
            duration=Math.max(2,Math.min(5,1+(int)(state.getDestroySpeed(level,hit)*2)));
            time=0;
            rig.deploymentState(Rig.State.CLEARING,null);
        }
        if(time>=duration) { endHit(rig); return true; }
        level.destroyBlockProgress(crackId(rig),hit,(++time*9)/duration);
        return false;
    }

    private static int crackId(Rig rig) { return rig.getBlockPos().hashCode() | Integer.MIN_VALUE; }

    private void endHit(Rig rig) {
        if(hit!=null && rig.getLevel() instanceof ServerLevel level)
            level.destroyBlockProgress(crackId(rig),hit,-1);
        hit=null;
        material=null;
    }

    private boolean waitFor(Rig rig,Rig.State reason) {
        endHit(rig);
        // Retry this voxel only. Once it clears, revalidate the part already deployed.
        recheck=true;
        retry=9;
        spin=0;
        rig.deploymentState(reason,scan.immutable());
        return false;
    }
}
