package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;

/** A second carriage in a completed section of the shaft. All distances are relative to the core. */
public final class SideDrill {
    public static final int DEPLOY=40;
    private static final int COVER=2, CLEARANCE=4, SCAN_BUDGET=64;
    public enum State { WAITING, LOWERING, CUTTING, CHUNK, UNSAFE, BLOCKED, FULL, EMPTY, DONE }
    private int direction=-1, top, index, phase, deployment;
    private int candidate=COVER+1, column;
    private State state=State.WAITING;
    private BlockState material;

    public int direction() { return direction; }
    public int top() { return top; }
    public int index() { return index; }
    public int phase() { return phase; }
    public int deployment() { return deployment; }
    public State state() { return state; }
    public boolean cutting() { return state==State.CUTTING; }

    void reset(int dir) {
        direction=dir;
        top=index=phase=deployment=column=0;
        candidate=COVER+1;
        state=State.WAITING;
        material=null;
    }

    void pause() {
        if(state!=State.DONE) state=State.WAITING;
        column=0;
    }

    void clientTick(Rig rig) {
        if(!rig.running || !rig.open || rig.extension!=Rig.DEPLOY) return;
        if(state==State.LOWERING && deployment<DEPLOY) deployment++;
        if(cutting() && phase<rig.cutTicks()) phase++;
    }

    private void change(Rig rig,State next) {
        if(state!=next) { state=next; rig.sync(); }
    }

    /** Rotate around the centre of the opening, not the core. Even sizes have a half-block offset. */
    private BlockPos cell(Rig rig,int col,int depth,int distance) {
        int w=rig.width;
        return switch(direction) {
            case 0 -> rig.local(-w/2-distance,col+1,depth);
            case 1 -> rig.local(col-w/2,w+distance,depth);
            case 2 -> rig.local(w-1-w/2+distance,w-col,depth);
            case 3 -> rig.local(w-1-w/2-col,1-distance,depth);
            default -> throw new IllegalStateException("No side drill direction");
        };
    }

    public BlockPos target(Rig rig) {
        var c=PathPlan.cell(rig.width,Math.min(index,rig.width*rig.width*Rig.LIMIT-1));
        return cell(rig,c.x()+rig.width/2,top+c.forward()-1,c.depth());
    }

    // The first slice is lit by the shaft. Keep the moving source inside the
    // tunnel so it never shares a voxel with a stationary shaft lamp.
    int lightIndex(Rig rig) {
        return top>0 && index>=rig.width*rig.width && !halted() ? index : -1;
    }
    BlockPos lamp(Rig rig) {
        if(lightIndex(rig)<0) return null;
        var c=PathPlan.cell(rig.width,index);
        return cell(rig,c.x()+rig.width/2,top+c.forward()-1,c.depth()-1);
    }

    private static boolean stone(BlockState s) {
        return !s.hasBlockEntity() && s.getFluidState().isEmpty() &&
            (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER)
                || s.is(Tags.Blocks.ORES) || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.SANDSTONE)
                || s.is(Blocks.RED_SANDSTONE) || s.is(Blocks.END_STONE) || s.is(Blocks.CALCITE)
                || s.is(Blocks.DRIPSTONE_BLOCK));
    }

    private boolean covered(ServerLevel level,BlockPos ceiling) {
        for(int h=1;h<=COVER;h++) {
            var rock=level.getBlockState(ceiling.above(h));
            if(!stone(rock) || !rock.isCollisionShapeFullBlock(level,ceiling.above(h))) return false;
        }
        return true;
    }

    // Four extra layers keep the descending gearbox clear of the horizontal guide rails.
    public int requiredDepth(Rig rig) {
        return (top==0 ? candidate : top)+rig.width-1+CLEARANCE;
    }
    boolean room(Rig rig) {
        return direction>=0 && rig.dig()==Direction.DOWN && state!=State.DONE
            && rig.index/(rig.width*rig.width)>=requiredDepth(rig);
    }

    /** Check every column before opening a new slice. Never load a chunk just to survey it. */
    private boolean survey(ServerLevel level,Rig rig) {
        int dist=index/(rig.width*rig.width)+1;
        for(int budget=0;budget<SCAN_BUDGET && room(rig);budget++) {
            int y=top==0 ? candidate : top;
            BlockPos p=cell(rig,column,y,dist);
            if(!level.getWorldBorder().isWithinBounds(p) || level.isOutsideBuildHeight(p.below(rig.width-1))) {
                change(rig,State.DONE);
                return false;
            }
            if(!level.hasChunkAt(p)) { change(rig,State.CHUNK); return false; }
            if(!covered(level,p) || top==0 && !stone(level.getBlockState(p))) {
                column=0;
                if(top!=0) { change(rig,State.UNSAFE); return false; }
                candidate++;
                continue;
            }
            if(++column==rig.width) {
                if(top==0) {
                    top=candidate;
                    change(rig,State.LOWERING);
                }
                return true;
            }
        }
        change(rig,State.WAITING);
        return false;
    }

    public boolean halted() { return state==State.UNSAFE || state==State.BLOCKED || state==State.DONE; }

    void tick(ServerLevel level,Rig rig) {
        if(!room(rig) || halted()) return;
        if(state==State.CHUNK && (level.getGameTime()+rig.getBlockPos().hashCode())%10!=0) return;
        if(column<rig.width && !survey(level,rig)) return;
        if(deployment<DEPLOY) {
            deployment++;
            change(rig,State.LOWERING);
            rig.setChanged();
            return;
        }
        var p=target(rig);
        if(!level.hasChunkAt(p)) { change(rig,State.CHUNK); return; }
        var s=level.getBlockState(p);
        if(s.isAir() || s.is(Titan.LIGHT.get())) {
            advance(rig);
            return;
        }
        if(!stone(s) || s.getDestroySpeed(level,p)<0) { change(rig,State.BLOCKED); return; }
        if(material!=null && material!=s) phase=0;
        material=s;
        if(!rig.ensureFuel()) { change(rig,State.EMPTY); return; }
        if(phase<rig.cutTicks()) {
            change(rig,State.CUTTING);
            phase++;
            rig.setChanged();
            if(phase<rig.cutTicks()) return;
        }
        // The terrain may have changed since the survey or while the machine was paused.
        var roof=p.above(PathPlan.cell(rig.width,index).forward()-1);
        if(!covered(level,roof)) { change(rig,State.UNSAFE); return; }
        var failure=rig.cut(level,p,s);
        if(rig.isRemoved()) return;
        if(failure!=null) { change(rig,failure==Rig.State.FULL ? State.FULL : State.BLOCKED); return; }
        advance(rig);
    }

    private void advance(Rig rig) {
        phase=0;
        material=null;
        index++;
        if(index%(rig.width*rig.width)==0) column=0;
        state=index>=rig.width*rig.width*Rig.LIMIT ? State.DONE : State.WAITING;
        rig.sync();
    }

    void save(CompoundTag tag) {
        if(direction<0) return;
        var data=new CompoundTag();
        data.putInt("Direction",direction);
        data.putInt("Top",top);
        data.putInt("Index",index);
        data.putInt("Phase",phase);
        data.putInt("Deployment",deployment);
        data.putInt("State",state.ordinal());
        tag.put("SideDrill",data);
    }

    void load(CompoundTag tag,Rig rig) {
        reset(-1);
        if(!tag.contains("SideDrill") || !rig.has(Upgrade.SIDE_DRILL) || rig.dig()!=Direction.DOWN) return;
        var data=tag.getCompound("SideDrill");
        int dir=data.getInt("Direction");
        if(dir<0 || dir>3) return;
        direction=dir;
        int anchor=data.getInt("Top");
        if(anchor<=COVER || anchor>rig.index/(rig.width*rig.width)-rig.width+1-CLEARANCE) return;
        top=anchor;
        index=Math.max(0,Math.min(data.getInt("Index"),rig.width*rig.width*Rig.LIMIT));
        phase=Math.max(0,Math.min(data.getInt("Phase"),rig.cutTicks()));
        deployment=Math.max(0,Math.min(data.getInt("Deployment"),DEPLOY));
        state=State.values()[Math.floorMod(data.getInt("State"),State.values().length)];
        if(index>=rig.width*rig.width*Rig.LIMIT) state=State.DONE;
    }
}
