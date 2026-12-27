package dev.titan.client;

import java.util.ArrayDeque;
import java.util.HashSet;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.Test;
import static org.junit.Assert.*;

/** Record the emitted fixture separately from its additive light passes. */
public class BeaconTest {
    private static final class Lamp extends Equipment {
        final ArrayDeque<Matrix4f> stack=new ArrayDeque<>();
        final HashSet<Vector3f> shell=new HashSet<>();
        Matrix4f pose=new Matrix4f();
        Vector3f highlight, direction;
        float bottom=Float.POSITIVE_INFINITY;

        Lamp(boolean on,boolean broken,boolean far,float tick) {
            clock=tick;
            distant=far;
            emergency=broken;
            beacon(1,on,1);
            assertTrue(stack.isEmpty());
        }
        void push(float x,float y,float z) { stack.push(pose); pose=new Matrix4f(pose).translate(x,y,z); }
        void pop() { pose=stack.pop(); }
        void rx(float a) { pose.rotateX((float)Math.toRadians(a)); }
        void ry(float a) { pose.rotateY((float)Math.toRadians(a)); }
        void rz(float a) { pose.rotateZ((float)Math.toRadians(a)); }
        void scale(float s) { pose.scale(s); }
        void point(float x,float y,float z) {
            var p=pose.transformPosition(x,y,z,new Vector3f());
            bottom=Math.min(bottom,p.y);
            shell.add(p);
        }
        void face(int c,float ax,float ay,float az,float bx,float by,float bz,
                  float cx,float cy,float cz,float dx,float dy,float dz) {
            point(ax,ay,az); point(bx,by,bz); point(cx,cy,cz); point(dx,dy,dz);
        }
        void box(float x,float y,float z,float w,float h,float d,int color) {
            for(int k=0;k<8;k++) point(x+((k&1)==0 ? -w : w)/2,
                y+((k&2)==0 ? -h : h)/2,z+((k&4)==0 ? -d : d)/2);
        }
        void halo(float x,float y,float z,float radius,float strength) {
            highlight=pose.transformPosition(x,y,z,new Vector3f());
        }
        void beam(float power) { direction=pose.transformDirection(0,0,1,new Vector3f()); }
        void pool(float x,float y,float z,float radius,float strength,boolean ground) {}
        void contact(float x,float z,float halfWidth,float halfDepth) {}
    }

    @Test public void mountHasNoAirGapAtEitherDetailLevel() {
        // Upper surface of the winch's brass plate in the fixture's local coordinates.
        for(boolean far:new boolean[]{false,true}) for(int mode=0;mode<3;mode++) {
            var lamp=new Lamp(mode==1,mode==2,far,0);
            assertTrue("floating beacon base at "+lamp.bottom,lamp.bottom<=.1001f);
        }
    }
    @Test public void rotatingLightLeavesTheHousingFixedAcrossOperatingStates() {
        var idle=new Lamp(false,false,false,0);
        assertFalse(idle.shell.isEmpty());
        for(boolean alarm:new boolean[]{false,true}) for(float t:new float[]{0,3.2f,17.6f}) {
            var lamp=new Lamp(!alarm,alarm,false,t);
            assertTrue("lens or metalwork moved with the sweep",idle.shell.equals(lamp.shell));
        }
    }
    @Test public void brightSpotSweepsWithTheBeam() {
        for(boolean alarm:new boolean[]{false,true}) {
            var a=new Lamp(!alarm,alarm,false,0);
            var b=new Lamp(!alarm,alarm,false,5);
            assertTrue("stationary glare",a.highlight.distance(b.highlight)>.1f);
            for(var lamp:new Lamp[]{a,b}) {
                var radial=new Vector3f(lamp.highlight.x,0,lamp.highlight.z).normalize();
                assertTrue("glare opposite beam",radial.dot(lamp.direction)>.99f);
            }
        }
    }
}
