package dev.titan.client;

import java.util.ArrayDeque;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.junit.Test;
import static org.junit.Assert.*;

public class MachineViewTest {
    private static final Matrix4f PERSPECTIVE=new Matrix4f().setPerspective((float)Math.toRadians(70),16f/9,.05f,512);

    private static final class Sample extends Machine {
        final ArrayDeque<Matrix4f> stack=new ArrayDeque<>();
        Matrix4f pose=new Matrix4f().translate(0,-3,-5);
        final MachineView view=new MachineView(PERSPECTIVE,new Matrix4f(),pose);
        final boolean cull;
        int boxes,faces,lamps,inFrame;
        Sample(boolean cull) {
            this.cull=cull;
            distant=true;
        }
        boolean visible(float x,float y,float z,float w,float h,float d) {
            return !cull || view.visible(pose,x,y,z,w,h,d);
        }
        void push(float x,float y,float z) { stack.push(pose); pose=new Matrix4f(pose).translate(x,y,z); }
        void pop() { pose=stack.pop(); }
        void rx(float a) { pose.rotateX((float)Math.toRadians(a)); }
        void ry(float a) { pose.rotateY((float)Math.toRadians(a)); }
        void rz(float a) { pose.rotateZ((float)Math.toRadians(a)); }
        void scale(float s) { pose.scale(s); }
        void face(int c,float ax,float ay,float az,float bx,float by,float bz,
                  float cx,float cy,float cz,float dx,float dy,float dz) { faces++; }
        void box(float x,float y,float z,float w,float h,float d,int color) {
            boxes++;
            if(view.faces(pose,x,y,z,w,h,d)!=0) inFrame++;
        }
        void pool(float x,float y,float z,float r,float intensity,boolean ground) { lamps++; }
        void contact(float x,float z,float w,float d) {}
        void halo(float x,float y,float z,float r,float intensity) {}
        void run() {
            // A large, deep pit seen from alongside the left edge.
            pose.translate(70,0,35).rotateY(-.4f);
            draw(128,128*128*80,9,1,53,true);
            assertTrue(stack.isEmpty());
        }
    }

    @Test public void skipsOffscreenAssembliesBeforeBuildingThem() {
        Sample all=new Sample(false), visible=new Sample(true);
        all.run();
        visible.run();
        System.out.printf("boxes %d -> %d, loose faces %d -> %d, light projections %d -> %d%n",
            all.boxes,visible.boxes,all.faces,visible.faces,all.lamps,visible.lamps);
        assertTrue(visible.boxes>0 && visible.boxes<all.boxes*.75);
        assertTrue(visible.faces<all.faces*.75);
        assertTrue(visible.lamps<all.lamps*.75);
        assertEquals(all.inFrame,visible.inFrame);
    }

    @Test public void turnedPartsOutsideTheViewDoNotBuildFaces() {
        var m=new Sample(true);
        m.pose.identity().translate(0,0,6);
        m.drum(0,.4f,1,Metalwork.IRON,16);
        assertEquals("A drum behind the camera still built its faces",0,m.faces);
        m.pose.identity().translate(0,0,-6);
        m.drum(0,.4f,1,Metalwork.IRON,16);
        assertEquals("Two caps and a barrel must remain visible",48,m.faces);
    }

    @Test public void turnedProfilesPreserveVertexBitsAcrossDetailLevels() {
        for(int sides:new int[]{6,8,10,12,14,16,20,24}) {
            var m=new MachineTest() {
                int emitted;
                @Override void face(int c,float ax,float ay,float az,float bx,float by,float bz,
                                    float cx,float cy,float cz,float dx,float dy,float dz) {
                    float a=emitted*(float)(2*Math.PI)/sides, b=(emitted+1)*(float)(2*Math.PI)/sides;
                    float x0=(float)Math.cos(a),z0=(float)Math.sin(a);
                    float x1=(float)Math.cos(b),z1=(float)Math.sin(b);
                    assertArrayEquals(new float[]{x0*.3f,-1,z0*.3f,x0*.5f,2,z0*.5f,
                        x1*.5f,2,z1*.5f,x1*.3f,-1,z1*.3f},
                        new float[]{ax,ay,az,bx,by,bz,cx,cy,cz,dx,dy,dz},0);
                    emitted++;
                }
            };
            m.band(-1,.3f,2,.5f,Metalwork.IRON,sides);
            assertEquals(sides,m.emitted);
        }
    }

    @Test public void movingPartsKeepTheirVisibleBoxesAcrossMountsAndDeployment() {
        for(int mount=0;mount<3;mount++) for(float open:new float[]{.1f,.54f,.68f,.83f,.96f,1}) {
            var all=new Sample(false);
            var clipped=new Sample(true);
            for(var m:new Sample[]{all,clipped}) {
                m.distant=false;
                m.wall=mount==1;
                m.pose.identity().translate(3,-4,-4).rotateX(.5f).rotateY(-.56f);
                if(m.wall) m.rx(90);
                if(mount==2) m.rz(180);
                m.draw(15,15*15*9,10,open,35,true);
                assertTrue(m.stack.isEmpty());
            }
            assertEquals("mount "+mount+" open "+open,all.inFrame,clipped.inFrame);
        }
    }

    @Test public void keepsVisibleFacesDuringWallAndCeilingRotations() {
        var model=new Matrix4f().translate(1,1,-8);
        var view=new MachineView(PERSPECTIVE,new Matrix4f(),model);
        assertEquals(1|4|32,view.faces(model,0,0,0,1,1,1));
        assertTrue(view.capVisible(model,-.2f,-1));
        assertFalse(view.capVisible(model,.2f,1));
        model.rotateX((float)Math.PI/2);
        assertEquals(1|4|16,view.faces(model,0,0,0,1,1,1));
        assertTrue(view.capVisible(model,.2f,1));
        assertFalse(view.capVisible(model,-.2f,-1));
        model.identity().translate(1,1,-8).rotateZ((float)Math.PI);
        assertEquals(1|8|16,view.faces(model,0,0,0,1,1,1));
        assertEquals(0,view.faces(model,0,0,18,1,1,1));
        assertTrue(view.visible(model,0,0,8,1,1,1));
        assertTrue(view.visible(model,20,0,0,24,1,1));
    }

    @Test public void unknownPassesKeepAllGeometry() {
        var model=new Matrix4f().translate(10,0,10);
        for(var view:new MachineView[]{
                new MachineView(new Matrix4f().setOrtho(-1,1,-1,1,.1f,160),new Matrix4f(),model),
                new MachineView(PERSPECTIVE,new Matrix4f().scale(-1,1,1),model),
                new MachineView(PERSPECTIVE,new Matrix4f(),new Matrix4f(model).m10(.75f)),
                new MachineView(PERSPECTIVE,new Matrix4f(),new Matrix4f(model).scale(-1,1,1))})
            assertEquals(63,view.faces(model,0,0,0,1,1,1));
    }

    @Test public void forgePoseStackAndViewBobbingUseTheProjectedEye() {
        var base=new Matrix4f().rotate(new Quaternionf().rotationX(.2f))
            .rotate(new Quaternionf().rotationY(.5f)).translate(4,-2,-9)
            .translate(.5f,.5f,.5f).rotate(new Quaternionf().rotationY(1.57f));
        var bob=new Matrix4f(PERSPECTIVE).translate(.1f,-.05f,0).rotateZ(.015f);
        var view=new MachineView(bob,new Matrix4f(),base);
        assertEquals(3,Integer.bitCount(view.faces(base,0,0,0,1,1,1)));
        var model=new Matrix4f().translate(-.05f,.02f,-1);
        // Translating the projection to the right and down puts the eye to the left and up.
        assertEquals(1|4|16,view.faces(model,0,0,0,.01f,.01f,.01f));
    }
}
