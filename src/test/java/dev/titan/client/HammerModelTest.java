package dev.titan.client;

import static org.junit.Assert.*;
import org.junit.Test;

public class HammerModelTest {
    @Test public void bothSteelFacesAreBroadFlatAndBevelled() {
        for(int side:new int[]{-1,1}) {
            int bevels=0;
            double area=0;
            for(var f:HammerModel.FACES) {
                if(side*f.a().y()<4.6f) continue;
                if(side*f.normal().y()>.99f && Math.abs(side*f.a().y()-5.47)<.01f) {
                    var ab=f.b().sub(f.a(),new org.joml.Vector3f());
                    var ac=f.c().sub(f.a(),new org.joml.Vector3f());
                    var ad=f.d().sub(f.a(),new org.joml.Vector3f());
                    area+=.5*(ab.cross(ac).length()+ac.cross(ad).length());
                }
                if(side*f.normal().y()>.4 && side*f.normal().y()<.9) bevels++;
            }
            assertTrue("striking face must have width and depth",area>20);
            assertTrue("missing bevel on steel block",bevels>=4);
        }
    }

    @Test public void gemsAreRecessedOnBothSidesAndGripWrapsTheWristOrigin() {
        for(int side:new int[]{-1,1}) {
            float rim=0,gem=0;
            boolean handle=false;
            for(var f:HammerModel.FACES) {
                float x=side*f.a().x();
                if(Math.abs(f.a().y())<1.9 && Math.abs(f.a().z()+8.4)<1.9) {
                    if(f.finish().lit) gem=Math.max(gem,x);
                    else rim=Math.max(rim,x);
                }
                if(x>.6 && f.a().z()<0 && f.b().z()>0) handle=true;
            }
            assertTrue("missing side inset",gem>2.8 && rim>gem);
            assertTrue("no handle inside the palm",handle);
        }
    }
}
