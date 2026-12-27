package dev.titan.client;

public class MachineTest extends Machine {
    int depth, boxes, lit, turns, spinning, teeth;
    float longest;
    void face(int c,float ax,float ay,float az,float bx,float by,float bz,
              float cx,float cy,float cz,float dx,float dy,float dz) {
        assert Float.isFinite(ax+ay+az+bx+by+bz+cx+cy+cz+dx+dy+dz);
    }
    void halo(float x,float y,float z,float r,float intensity) { assert r>0 && intensity>=0; }
    void contact(float x,float z,float w,float d) { assert w>=0 && d>=0; }
    int pools;
    void pool(float x,float y,float z,float r,float intensity,boolean ground) { assert r>0 && intensity>=0; pools++; }
    @org.junit.Test public void tunnelLampSpillOnWallAndFloor() {
        MachineTest sample=new MachineTest();
        sample.wall=true;
        sample.draw(9,10*81,0,1,0,false);
        assert sample.pools==16 : "expected eight wall lights and eight reflections by the tracks";
    }
    float offset, motor;
    private final float[] translations=new float[40];
    private float firstLink,lastLink,railStart,railEnd;
    void push(float x,float y,float z) {
        if (depth==0) offset=x;
        translations[depth+1]=translations[depth]+x;
        depth++;
    }
    void pop() { depth--; assert depth>=0; }
    void scale(float s) { assert s>0 && Float.isFinite(s); }
    void rx(float a) { assert Float.isFinite(a); }
    void ry(float a) { assert Float.isFinite(a); turns++; }
    void rz(float a) { assert Float.isFinite(a); spinning++; }
    void box(float x,float y,float z,float w,float h,float d,int color) {
        assert Float.isFinite(x+y+z+w+h+d) && w>=0 && h>=0 && d>=0;
        if (depth==1 && color==DARK && h>1 && w>1) motor=Math.abs(offset)+w/2;
        boxes++;
        if (color==GLOW) lit++;
        longest=Math.max(longest,w);
        if (color==SHAFT && w<.22f) teeth++;
        if (color==INK && Math.abs(d-.204f)<.001f && Math.abs(h-.204f)<.001f) {
            if (firstLink==0) firstLink=translations[depth];
            lastLink=translations[depth];
        }
        if (color==DARK && w==.27f && h==.31f) {
            railStart=Math.min(railStart,z-d*.5f);
            railEnd=Math.max(railEnd,z+d*.5f+1);
        }
    }
    @org.junit.Test public void cableStaysBetweenMotorAndRightTruck() {
        for (int index:new int[]{0,8,19,29}) {
            MachineTest sample=new MachineTest();
            sample.draw(9,index,14,1,58,true);
            assert sample.lastLink>3.80f && sample.lastLink<4.32f : "loose cable at "+sample.lastLink;
            assert sample.firstLink>sample.offset && sample.firstLink<=sample.offset+.80f;
        }
    }
    @org.junit.Test public void internalTracksEmergeFromTheirEndSupports() {
        MachineTest sample=new MachineTest();
        sample.draw(9,0,0,.6f,0,false);
        assert sample.railStart<-9 && sample.railEnd>.2f : "detached guide";
    }
    @org.junit.Test public void controllerDriveWorksBeforeTheRearCornersLeave() {
        MachineTest m=new MachineTest();
        m.draw(9,0,0,.22f,0,false);
        assert m.spinning>6 : "no running gears under the doors";
    }
    @org.junit.Test public void workLightsFollowDepthAndNoLargePanelsPopIn() {
        MachineTest first=new MachineTest(), deep=new MachineTest();
        first.draw(9,0,0,1,0,false);
        deep.draw(9,81*9,0,1,0,false);
        assert deep.lit>=first.lit+6 : "missing paired lanterns along the shaft";
        assert deep.teeth>first.teeth : "no teeth on the telescoping racks";
        float last=0;
        for(int i=0;i<=640;i++) {
            MachineTest sample=new MachineTest();
            sample.draw(15,0,0,i/640f,0,false);
            assert Math.abs(sample.longest-last)<.6f : "a full beam appeared at "+i;
            last=sample.longest;
        }
    }
    @org.junit.Test public void unfoldingAndEndStopClearance() {
        MachineTest m = new MachineTest();
        m.draw(9,0,0,0,0,false);
        assert m.boxes==0 : "folded machine should be a single controller";
        m.draw(9,0,0,.24f,0,false);
        assert m.boxes>0 : "nothing unfolds";
        int early=m.boxes;
        m.boxes=0;
        m.draw(9,500,11,1,90,true);
        assert m.boxes>early && m.lit>=4 && m.turns>0 : "no deployed frame, lights or drill";
        for (int width:new int[]{5,9,15}) {
            m.draw(width,0,14,1,0,true);
            assert m.motor>0 && m.motor < width*.5f-.43f : "motor collides with end stop";
        }
        for (int i=0;i<=160;i++) {
            m.draw(15,70000,7,i/160f,19*i,false);
            assert m.depth==0 : "transform stack leaked";
        }
    }
}
