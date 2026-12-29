package dev.titan.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.Test;
import static org.junit.Assert.*;

/** Inspect the actual emitted cutter, including its plate, scale, yaw and telescoping shaft. */
public class SideCarriageTest {
    private static final class Probe extends Machine {
        private Matrix4f m=new Matrix4f();
        private final ArrayDeque<Matrix4f> stack=new ArrayDeque<>();
        private final ArrayList<Vector3f> caps=new ArrayList<>();
        private final ArrayList<Vector3f> teeth=new ArrayList<>();
        private final ArrayList<Vector3f> halos=new ArrayList<>();
        private final ArrayList<Float> radii=new ArrayList<>();
        private float lowest;

        void push(float x,float y,float z) { stack.push(m); m=new Matrix4f(m).translate(x,y,z); }
        void pop() { m=stack.pop(); }
        void rx(float a) { m.rotateX((float)Math.toRadians(a)); }
        void ry(float a) { m.rotateY((float)Math.toRadians(a)); }
        void rz(float a) { m.rotateZ((float)Math.toRadians(a)); }
        void scale(float size) { assertTrue(size>0); m.scale(size); }
        void halo(float x,float y,float z,float radius,float strength) {
            if(strength<=0 || radius<=0) return;
            halos.add(m.transformPosition(x,y,z,new Vector3f()));
            radii.add(radius);
        }
        void contact(float x,float z,float width,float depth) {}
        void pool(float x,float y,float z,float radius,float strength,boolean ground) {}
        void box(float x,float y,float z,float w,float h,float d,int c) {
            assertTrue(w>=0 && h>=0 && d>=0);
            if(c==SHAFT) teeth.add(m.transformPosition(x,y,z,new Vector3f()));
        }
        void face(int c,float ax,float ay,float az,float bx,float by,float bz,
                  float cx,float cy,float cz,float dx,float dy,float dz) {
            var p=m.transformPosition(ax,ay,az,new Vector3f());
            lowest=Math.min(lowest,p.y);
            if(c==SHAFT && ax==0 && az==0 && ay==by && ay==cy && ay==dy)
                caps.add(p);
        }

        Probe() {}
        Probe(int width,int dir,int index,float phase,float deploy) {
            sideDirection=dir;
            sideTop=6;
            sideIndex=index;
            sidePhase=phase;
            sideDeployment=deploy;
            sideCarriage(width,1);
            assertTrue("leaked carriage pose",stack.isEmpty());
        }

        void expectTip(float x,float y,float z) {
            assertTrue("missing tool at "+x+", "+y+", "+z,
                caps.stream().anyMatch(p->p.distanceSquared(x,y,z)<.00001f));
        }
    }

    @Test public void turnsAroundTheShaftCentreAndReachesTheFirstExposedCell() {
        new Probe(5,0,0,14,1).expectTip(-2.5f,-6,-1);
        new Probe(5,1,0,14,1).expectTip(-2,-6,-5.5f);
        new Probe(5,2,0,14,1).expectTip(2.5f,-6,-5);
        new Probe(5,3,0,14,1).expectTip(2,-6,-.5f);
        // Even widths are centred between two columns, before the renderer's half-block offset.
        new Probe(6,0,0,14,1).expectTip(-3,-6,-1);
        new Probe(6,2,0,14,1).expectTip(3,-6,-6);
    }

    @Test public void travelsDownThenOutAndRetractsBetweenAdjacentCells() {
        new Probe(5,1,5,14,1).expectTip(2,-7,-5.5f);
        new Probe(5,1,25,14,1).expectTip(2,-10,-6.5f);
        new Probe(5,1,26,14,1).expectTip(1,-10,-6.5f);
        new Probe(5,1,1,4,1).expectTip(-1.5f,-6,-5.19f);
        var a=new Probe(5,1,26,10,1);
        var b=new Probe(5,1,26,13,1);
        assertFalse("blade teeth stay still while drilling",a.teeth.equals(b.teeth));
    }

    @Test public void shaftLampClearsTheSelectedOpeningButNotTheOppositeWall() {
        var p=new Probe();
        p.upgrades=dev.titan.Upgrade.SIDE_DRILL.bit();
        p.sideDirection=0;
        p.sideTop=5;
        p.sideDeployment=1;
        p.draw(5,325,14,1,0,true);
        assertFalse("lamp inside the left tunnel",p.halos.stream().anyMatch(v->v.distance(-2.185f,-7.06f,-3)<.01f));
        assertTrue("opposite wall went dark",p.halos.stream().anyMatch(v->v.distance(2.185f,-7.06f,-3)<.01f));
        assertTrue("lamp above the entrance disappeared",p.halos.stream().anyMatch(v->v.distance(-2.185f,-4.06f,-3)<.01f));
    }

    @Test public void gearboxShieldsTheNearLampAtBothEndsOfTheRail() {
        for (int width:new int[]{5,6,33,128}) {
            var left=new Probe(width,1,0,14,1);
            var right=new Probe(width,1,width-1,14,1);
            assertEquals("left lamp is behind the gearbox",1,left.halos.size());
            assertTrue(left.halos.get(0).x>0);
            assertEquals("right lamp is behind the gearbox",1,right.halos.size());
            assertTrue(right.halos.get(0).x<0);
            var centre=new Probe(width,1,width/2,14,1);
            assertEquals("both lamps should be visible",2,centre.halos.size());
        }
    }

    @Test public void emergingLampDoesNotPaintTheGearboxDuringTravel() {
        // Halfway from the leftmost cell to the next. The housing extends
        // 0.45 blocks on either side of the carriage centre at X = -1.5.
        var moving=new Probe(5,1,1,4,1);
        assertEquals(2,moving.halos.size());
        for(int i=0;i<moving.halos.size();i++) {
            float gap=Math.abs(moving.halos.get(i).x+1.5f)-.45f;
            assertTrue("flare crosses the housing",moving.radii.get(i)<=gap);
        }
    }

    @Test public void loweringMovesTheActualToolOutOfTheRimCassette() {
        var stowed=new Probe(5,1,0,0,0);
        var moving=new Probe(5,1,0,0,.4f);
        var deployed=new Probe(5,1,0,0,1);
        assertTrue(stowed.lowest>-.6f);
        assertTrue(moving.lowest<-.6f && moving.lowest>deployed.lowest);
        assertTrue(deployed.lowest<=-6);
    }
}
