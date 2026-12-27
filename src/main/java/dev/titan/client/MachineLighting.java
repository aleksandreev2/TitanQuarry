package dev.titan.client;

import dev.titan.Rig;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Probe the light map in world space, including machines mounted on a wall or ceiling. */
final class MachineLighting {
    private final Level level;
    private final BlockPos core;
    private final Matrix4f inverse;
    private final Vector3f point=new Vector3f();
    private final BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
    private final Long2IntOpenHashMap samples;
    private final int fallback;

    MachineLighting(Rig rig,Matrix4f base,int fallback,Long2IntOpenHashMap samples) {
        this.level=rig.getLevel();
        this.core=rig.getBlockPos();
        this.inverse=new Matrix4f(base).invert();
        this.fallback=fallback;
        this.samples=samples;
        samples.clear();
        samples.defaultReturnValue(-1);
    }

    private int probe(int x,int y,int z) {
        pos.setWithOffset(core,x,y,z);
        long key=pos.asLong();
        int value=samples.get(key);
        if (value!=-1) return value;
        value=level.hasChunkAt(pos) ? LightTexture.pack(level.getBrightness(LightLayer.BLOCK,pos),
            level.getBrightness(LightLayer.SKY,pos)) : fallback;
        samples.put(key,value);
        return value;
    }

    // The projector sits just outside the rock. Do not project into caves or through open floors.
    boolean surface(Matrix4f projector) {
        projector.transformPosition(0,0,-.06f,point);
        inverse.transformPosition(point);
        pos.setWithOffset(core,Mth.floor(point.x),Mth.floor(point.y),Mth.floor(point.z));
        return level.hasChunkAt(pos) && level.getBlockState(pos).isCollisionShapeFullBlock(level,pos);
    }

    int at(Matrix4f model,float x,float y,float z) {
        model.transformPosition(x,y,z,point);
        inverse.transformPosition(point).sub(.5f,.5f,.5f);
        int a=Mth.floor(point.x),b=Mth.floor(point.y),c=Mth.floor(point.z);
        float u=point.x-a,v=point.y-b,w=point.z-c;
        float block=0,sky=0;
        for(int i=0;i<8;i++) {
            float weight=((i&1)==0 ? 1-u : u)*((i&2)==0 ? 1-v : v)*((i&4)==0 ? 1-w : w);
            if(weight<.001f) continue;
            int sample=probe(a+(i&1),b+((i>>1)&1),c+(i>>2));
            block+=LightTexture.block(sample)*weight;
            sky+=LightTexture.sky(sample)*weight;
        }
        return Math.round(block*16) | (Math.round(sky*16)<<16);
    }
}
