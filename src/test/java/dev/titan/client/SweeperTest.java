package dev.titan.client;

import java.util.ArrayDeque;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.Test;
import static org.junit.Assert.*;

public class SweeperTest {
    // Sample the moving tips near the centre of the opening, clear of both winches.
    private static final class Probe extends Machine {
        final ArrayDeque<Matrix4f> stack=new ArrayDeque<>();
        Matrix4f pose=new Matrix4f();
        float firstRightY=Float.NaN;
        boolean left,right;
        void push(float x,float y,float z) { stack.push(pose); pose=new Matrix4f(pose).translate(x,y,z); }
        void pop() { pose=stack.pop(); }
        void rx(float a) { pose.rotateX((float)Math.toRadians(a)); }
        void ry(float a) { pose.rotateY((float)Math.toRadians(a)); }
        void rz(float a) { pose.rotateZ((float)Math.toRadians(a)); }
        void scale(float s) { pose.scale(s); }
        void halo(float x,float y,float z,float radius,float strength) {}
        void pool(float x,float y,float z,float radius,float strength,boolean ground) {}
        void contact(float x,float z,float halfWidth,float halfDepth) {}
        void face(int c,float ax,float ay,float az,float bx,float by,float bz,
                  float cx,float cy,float cz,float dx,float dy,float dz) {}
        void box(float x,float y,float z,float w,float h,float d,int color) {
            var p=pose.transformPosition(x,y,z,new Vector3f());
            if(Math.abs(p.x)>1.6 || Math.abs(p.z+5)>.65 || Math.abs(p.y)>.5) return;
            if(p.x<0) left=true;
            if(p.x>0) {
                right=true;
                if(Float.isNaN(firstRightY)) firstRightY=p.y;
            }
        }
        Probe(int mount,float t) {
            wall=mount==1;
            ceiling=mount==2;
            draw(9,0,0,t,0,false);
            assertTrue(stack.isEmpty());
        }
    }

    @Test public void teethFollowTheTravellingWinchesAndTurnWithTheirMotion() {
        for(int mount=0;mount<3;mount++) {
            var a=new Probe(mount,.405f);
            var b=new Probe(mount,.408f);
            assertTrue("no cutting edge between the travelling winches",a.left && a.right && b.left && b.right);
            assertNotEquals("teeth slide without turning",a.firstRightY,b.firstRightY,.001f);
            for(float time:new float[]{.23f,.61f,1f}) {
                var idle=new Probe(mount,time);
                assertFalse("stationary teeth obstruct the opening",idle.left || idle.right);
            }
        }
    }
}
