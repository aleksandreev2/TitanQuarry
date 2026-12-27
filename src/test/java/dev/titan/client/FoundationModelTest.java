package dev.titan.client;

import dev.titan.Foundation;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;

public class FoundationModelTest {
    private static final class Feet extends Frame {
        float low;
        void push(float x,float y,float z) {}
        void pop() {}
        void rx(float a) {}
        void ry(float a) {}
        void rz(float a) {}
        void scale(float s) {}
        void face(int c,float ax,float ay,float az,float bx,float by,float bz,
                  float cx,float cy,float cz,float dx,float dy,float dz) {}
        void halo(float x,float y,float z,float radius,float strength) {}
        void pool(float x,float y,float z,float radius,float strength,boolean ground) {}
        void contact(float x,float z,float halfWidth,float halfDepth) {}
        @Override void box(float x,float y,float z,float w,float h,float d,int c) {
            // Only the legs are drawn below the plane in this isolated perimeter.
            low=Math.min(low,y-h*.5f);
        }
        float drawLegs(float t) {
            low=0;
            perimeter(t,3,0,0,false);
            return low;
        }
    }

    @Test public void feetReachTheMountingSurfaceOnlyAfterTheWinchStops() {
        var feet=new Feet();
        feet.foundation=new Foundation();
        var tag=new CompoundTag();
        tag.putByteArray("Foundation",new byte[]{0,0,0,3});
        feet.foundation.load(tag);
        assertTrue(feet.drawLegs(.54f)>=-.5f);
        assertEquals(-3.5f,feet.drawLegs(1),.001f);
        feet.foundation.load(new CompoundTag());
        assertTrue(feet.drawLegs(1)>=-.5f);
    }
}
