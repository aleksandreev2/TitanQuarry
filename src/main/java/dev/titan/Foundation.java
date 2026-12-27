package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.chunk.LevelChunk;

/** Gaps behind the winches, in front-left, front-right, rear-left, rear-right order. */
public final class Foundation {
    public static final int LIMIT=24;
    private final byte[] spans=new byte[4];
    public int span(int corner) { return spans[corner]; }

    public boolean scan(ServerLevel level,Rig rig) {
        boolean changed=false;
        for(int i=0;i<4;i++) {
            int x=(i&1)==0 ? -rig.width/2-1 : (rig.width+1)/2;
            int gap=measure(level,rig,rig.local(x,i<2 ? 0 : rig.width+1,1).mutable());
            if(spans[i]!=gap) {
                spans[i]=(byte)gap;
                changed=true;
            }
        }
        return changed;
    }

    private static int measure(ServerLevel level,Rig rig,BlockPos.MutableBlockPos pos) {
        var dig=rig.dig();
        LevelChunk chunk=null;
        for(int gap=0;gap<=LIMIT;gap++,pos.move(dig)) {
            if(level.isOutsideBuildHeight(pos)) return 0;
            int x=pos.getX()>>4,z=pos.getZ()>>4;
            if(chunk==null || chunk.getPos().x!=x || chunk.getPos().z!=z) {
                chunk=level.getChunkSource().getChunkNow(x,z);
                if(chunk==null) return 0;
            }
            var block=chunk.getBlockState(pos);
            // A shape cannot request neighbouring chunks. Fluids, grass and work lights have no collision.
            if(block.isAir() || block.getCollisionShape(EmptyBlockGetter.INSTANCE,pos).isEmpty()) continue;
            return block.isFaceSturdy(EmptyBlockGetter.INSTANCE,pos,dig.getOpposite()) ? gap : 0;
        }
        return 0;
    }

    public void save(CompoundTag n) { n.putByteArray("Foundation",spans.clone()); }
    public void load(CompoundTag n) {
        byte[] data=n.getByteArray("Foundation");
        for(int i=0;i<4;i++)
            spans[i]=data.length==4 && data[i]>=0 && data[i]<=LIMIT ? data[i] : 0;
    }
}
