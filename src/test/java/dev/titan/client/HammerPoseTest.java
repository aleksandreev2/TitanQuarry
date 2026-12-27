package dev.titan.client;

import static org.junit.Assert.*;
import org.junit.Test;

public class HammerPoseTest {
    // Reconstruct the lowest point of the head, including its bevels. The grip stays near the body.
    private static double height(HammerPose p) {
        double wrist=12-10*Math.cos(p.lean())+5.25*(Math.cos(p.upper())+Math.cos(p.forearm()));
        double c=Math.cos(p.tilt()),s=Math.sin(p.tilt()),edge=Double.NEGATIVE_INFINITY;
        for(var f:HammerModel.FACES) {
            if(f.a().z()>-HammerModel.REACH+3.11) continue;
            edge=Math.max(edge,c*f.a().y()-s*f.a().z());
            edge=Math.max(edge,c*f.b().y()-s*f.b().z());
            edge=Math.max(edge,c*f.c().y()-s*f.c().z());
            edge=Math.max(edge,c*f.d().y()-s*f.d().z());
        }
        return (24.016-wrist-edge)*.9375/16;
    }

    @Test public void strikesReachTopFaceAtFourSoundCues() {
        for(float distance:new float[]{1,1.15f,1.35f}) {
            for(int t=11;t<64;t+=16) {
                HammerPose p=HammerPose.at(t,distance);
                assertNotNull("missing working pose",p);
                double reach=10*Math.sin(p.lean())-5.25*(Math.sin(p.upper())+Math.sin(p.forearm()));
                double handle=HammerModel.REACH;
                double z=(reach+handle*Math.cos(p.yaw())*Math.cos(p.tilt()))*.9375/16;
                double x=(-6.25+handle*Math.sin(p.yaw())*Math.cos(p.tilt()))*.9375/16;
                assertEquals(1,height(p),.015);
                assertTrue("hammer misses core",Math.abs(x)<.18 && Math.abs(distance-z)<.38);
                assertTrue("wind-up too low",height(HammerPose.at(t-5,distance))>1.9);
                assertTrue("no rebound",height(HammerPose.at(t+1,distance))>1.10);
            }
        }
    }
    @Test public void noClippingOrTeleportAtLoopSeams() {
        double last=height(HammerPose.at(0,1.22f));
        for(int i=1;i<64*40;i++) {
            double y=height(HammerPose.at(i/40f,1.22f));
            assertTrue("below surface at "+i,y>=.986);
            assertTrue("motion discontinuity at "+i,Math.abs(y-last)<.05);
            last=y;
        }
    }
}
