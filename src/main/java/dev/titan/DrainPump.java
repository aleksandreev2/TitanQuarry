package dev.titan;

import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A running pump follows connected spills and revisits the open shaft independently of drill travel.
 * All cursors are disposable. Rebuilding them after load never credits fluid that is no longer there. */
final class DrainPump {
    static final int BUDGET=8;
    private static final int READS=128, MAX_NEIGHBORS=256;
    private final IntLinkedOpenHashSet neighbors=new IntLinkedOpenHashSet();
    private final BlockPos.MutableBlockPos scan=new BlockPos.MutableBlockPos();
    private final Direction right,along,in;
    private final BlockPos corner;
    private final int side,area;
    private int cursor,faceCursor;

    DrainPump(Rig rig) {
        side=rig.width;
        area=side*side;
        in=rig.dig();
        along=in.getAxis().isVertical() ? rig.front() : Direction.UP;
        right=in==Direction.UP ? rig.front().getCounterClockWise() : rig.front().getClockWise();
        corner=rig.local(-side/2,1,0);
    }

    static boolean liquid(BlockState s) { return s.is(Blocks.WATER) || s.is(Blocks.LAVA); }

    // A poured bucket on a large machine should not wait for the scan to wrap.
    void prioritize(BlockPos pos) {
        var offset=pos.subtract(corner);
        int x=offset.get(right.getAxis())*right.getAxisDirection().getStep();
        int row=offset.get(along.getAxis())*along.getAxisDirection().getStep();
        int depth=offset.get(in.getAxis())*in.getAxisDirection().getStep();
        if(x<0 || x>=side || row<0 || row>=side || depth<0 || neighbors.size()>=MAX_NEIGHBORS) return;
        neighbors.addAndMoveToFirst(depth*area+row*side+x);
    }

    // The queue uses local row-major coordinates. Layer zero is the opening in the frame.
    private void spread(int cell) {
        if(neighbors.size()>MAX_NEIGHBORS-6) return;
        if(cell>=area) neighbors.add(cell-area);
        if(cell%side>0) neighbors.add(cell-1);
        if(cell%side<side-1) neighbors.add(cell+1);
        if(cell%area>=side) neighbors.add(cell-side);
        if(cell%area<area-side) neighbors.add(cell+side);
        neighbors.add(cell+area);
    }

    void atDrill(int index) {
        var hit=PathPlan.cell(side,index);
        spread(hit.depth()*area+(hit.forward()-1)*side+hit.x()+side/2);
    }

    int sweep(ServerLevel level,Rig rig) {
        // Never scan an untouched layer behind the work face. Keep one removal for the
        // drill itself, even if a river keeps pouring into a previously cleared layer.
        int depth=Math.min(rig.index/area+1,in.getAxis().isVertical() ? level.getHeight() : Rig.LIMIT);
        // Once the drill has reached the face, look for exposed fuel even if the
        // first solid stalled a dry engine. Do not look past that layer.
        boolean onFace=rig.state==Rig.State.CUTTING || rig.state==Rig.State.EMPTY || rig.state==Rig.State.FULL;
        int end=area+(onFace ? area*depth : Math.min(rig.index,area*depth));
        int drained=0,checked=0;
        for(int reads=0;reads<READS && drained<BUDGET-1;reads++) {
            int cell;
            if(!neighbors.isEmpty() && (reads%4!=3 || checked==end)) {
                cell=neighbors.removeFirstInt();
                if(cell/area>depth) continue;
            } else if(onFace && end>READS && reads%4==1) {
                if(faceCursor>=area) faceCursor=0;
                cell=depth*area+faceCursor++;
            } else {
                if(checked==end) break;
                checked++;
                if(cursor>=end) cursor=0;
                cell=cursor++;
                // Full layers use the cheap row-major scan. During travel only the
                // partially visited last layer needs the drill's serpentine order.
                if(!onFace && cell>=depth*area) {
                    var p=PathPlan.cell(side,cell-area);
                    cell=p.depth()*area+(p.forward()-1)*side+p.x()+side/2;
                }
            }
            scan.set(corner).move(right,cell%side).move(along,cell%area/side).move(in,cell/area);
            if(level.isOutsideBuildHeight(scan)) continue;
            var chunk=level.getChunkSource().getChunkNow(scan.getX()>>4,scan.getZ()>>4);
            if(chunk==null) continue;
            var state=chunk.getBlockState(scan);
            if(!liquid(state) || !level.getWorldBorder().isWithinBounds(scan)) continue;
            if(!rig.drain(level,scan.immutable(),state)) break;
            drained++;
            spread(cell);
        }
        return drained;
    }
}
