package dev.titan.client;

import dev.titan.Upgrade;
import java.util.ArrayDeque;
import java.util.HashSet;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.Test;
import static org.junit.Assert.*;

public class EquipmentTest {
    private static final class Probe extends Machine {
        final ArrayDeque<Matrix4f> stack=new ArrayDeque<>();
        final HashSet<Integer> materials=new HashSet<>();
        Matrix4f pose=new Matrix4f();
        float rotation,lowestFace,lowestCap;
        int beams;
        boolean exhaust,valve,intersectsWinch;
        void push(float x,float y,float z) { stack.push(pose); pose=new Matrix4f(pose).translate(x,y,z); }
        void pop() { pose=stack.pop(); }
        void rx(float a) { pose.rotateX((float)Math.toRadians(a)); }
        void ry(float a) { pose.rotateY((float)Math.toRadians(a)); }
        void rz(float a) { pose.rotateZ((float)Math.toRadians(a)); rotation+=a; }
        void scale(float s) { pose.scale(s); }
        void face(int c,float ax,float ay,float az,float bx,float by,float bz,
                  float cx,float cy,float cz,float dx,float dy,float dz) {
            materials.add(c);
            // Mesh.face computes its normal from B-A and D-A, including triangular caps.
            var u=new Vector3f(bx-ax,by-ay,bz-az);
            if(u.cross(dx-ax,dy-ay,dz-az).lengthSquared()>=1e-14f) {
                lowestFace=Math.min(lowestFace,Math.min(ay,by));
                if(ay==by && ay==cy && ay==dy && u.y<0) lowestCap=Math.min(lowestCap,ay);
            }
            var p=pose.transformPosition(ax,ay,az,new Vector3f());
            float y=ceiling ? -p.y : p.y, z=p.z-(wall ? .72f : 0);
            if(Math.abs(y-1.36f)<.002 && Math.hypot(p.x+.295f,z-.105f)<.155) exhaust=true;
            if(Math.abs(y-.98f)<.002 && Math.hypot(p.x-.302f,z-.165f)<.125) valve=true;
        }
        void box(float x,float y,float z,float w,float h,float d,int color) {
            materials.add(color);
            if(!wall) return;
            var p=pose.transformPosition(x,y,z,new Vector3f());
            var size=pose.getScale(new Vector3f());
            // On a wall the 5x5 winch's inboard shoe extends 1.202 from the end of the rail.
            if(Math.abs(p.x)+size.x*w/2>1.798f && Math.abs(p.y-.147f)<.126f+size.y*h/2 &&
                Math.abs(p.z-.425f)<.126f+size.z*d/2) intersectsWinch=true;
        }
        void pool(float x,float y,float z,float r,float intensity,boolean ground) {}
        void contact(float x,float z,float w,float d) {}
        void halo(float x,float y,float z,float r,float intensity) {}
        void beam(float strength) { beams++; }
        void paint(int mask,float spin,boolean active) {
            upgrades=mask;
            powerPack(1,spin);
            draw(9,0,2,1,spin,active);
            assertTrue(stack.isEmpty());
        }
    }

    @Test public void fixedSmokeAndSteamPortsMatchClientParticles() {
        for(int i=0;i<3;i++) {
            var m=new Probe();
            m.wall=i==1;
            m.ceiling=i==2;
            m.powerPack(1,0);
            assertTrue("missing open exhaust for mount "+i,m.exhaust);
            assertTrue("missing relief valve for mount "+i,m.valve);
        }
    }
    @Test public void eachModuleHasDistinctMetalworkAndTurbineSpins() {
        var plain=new Probe();
        plain.paint(0,0,false);
        var extras=new HashSet<HashSet<Integer>>();
        for(int i=0;i<Upgrade.values().length;i++) {
            var m=new Probe();
            m.paint(1<<i,0,false);
            m.materials.removeAll(plain.materials);
            assertFalse("no added material for module "+i,m.materials.isEmpty());
            assertTrue("indistinguishable modules",extras.add(m.materials));
        }
        var a=new Probe();
        var b=new Probe();
        a.upgrades=b.upgrades=1;
        a.powerPack(1,14);
        b.powerPack(1,96);
        assertNotEquals(a.rotation,b.rotation,.01);
    }
    @Test public void wallModulesClearMiniWinchShoes() {
        var pack=new Probe();
        pack.wall=true;
        pack.upgrades=Upgrade.PUMP.bit() | Upgrade.CHEST_5.bit() | Upgrade.TURBINE.bit() | Upgrade.ECONOMIZER.bit();
        pack.powerPack(1,45);
        assertFalse("accessory intersects winch shoe",pack.intersectsWinch);
    }
    @Test public void pumpImpellerRunsAndStorageFitsAlongsideExistingModules() {
        for(int mount=0;mount<3;mount++) {
            var slow=new Probe();
            var fast=new Probe();
            slow.wall=fast.wall=mount==1;
            slow.ceiling=fast.ceiling=mount==2;
            slow.upgrades=fast.upgrades=Upgrade.PUMP.bit();
            slow.powerPack(1,10);
            fast.powerPack(1,50);
            assertNotEquals("stationary pump drive",slow.rotation,fast.rotation,.01f);
            var trims=new HashSet<HashSet<Integer>>();
            for(var part:new Upgrade[]{Upgrade.CHEST_2,Upgrade.CHEST_3,Upgrade.CHEST_5}) {
                var combined=new Probe();
                combined.wall=slow.wall;
                combined.ceiling=slow.ceiling;
                int service=Upgrade.TURBINE.bit() | Upgrade.ECONOMIZER.bit() | Upgrade.ARMOR.bit()
                    | Upgrade.SEPARATOR.bit() | Upgrade.FORTUNE.bit() | Upgrade.PUMP.bit();
                combined.paint(part.bit()|service,50,true);
                assertTrue("module hid the pump",combined.materials.containsAll(fast.materials));
                assertTrue("chest tiers look identical",trims.add(combined.materials));
            }
        }
    }

    @Test public void pumpStorageAndSideDrillBadgesAreVisibleAndDistinct() throws Exception {
        var badges=new HashSet<Integer>();
        for(String item:new String[]{"pump","chest_2","chest_3","chest_5","side_drill"}) {
            try(var in=getClass().getResourceAsStream("/assets/titan/textures/item/"+item+".png")) {
                assertNotNull("missing icon "+item,in);
                var image=ImageIO.read(in);
                int opaque=0,hash=0;
                for(int y=0;y<image.getHeight();y++) for(int x=0;x<image.getWidth();x++) {
                    int rgb=image.getRGB(x,y);
                    if((rgb>>>24)==255) opaque++;
                    hash=hash*31+rgb;
                }
                int pixels=image.getHeight()*image.getWidth();
                assertTrue("badge silhouette missing",opaque>pixels/2 && opaque<pixels);
                assertTrue("duplicate icon "+item,badges.add(hash));
            }
        }
    }
    @Test public void fourAmberBeamsAtWorkAndFourRedWhenBroken() {
        var idle=new Probe();
        var working=new Probe();
        var broken=new Probe();
        broken.emergency=true;
        idle.paint(0,0,false);
        working.paint(0,0,true);
        broken.paint(0,0,false);
        assertEquals(0,idle.beams);
        assertEquals(4,working.beams);
        assertEquals(4,broken.beams);
        assertNotEquals(working.materials,broken.materials);
    }
    @Test public void cylinderBottomAndPrecisionPointHaveDrawableFaces() {
        var cap=new Probe();
        cap.drum(0,.31f,.2f,Metalwork.SHAFT,8);
        assertEquals(-.1f,cap.lowestCap,.0001f);
        var tip=new Probe();
        tip.upgrades=1<<5;
        tip.bit(0,1);
        assertEquals(-3.08f,tip.lowestFace,.0001f);
    }
    @Test public void wearStageIsBoundedAndReversible() {
        assertEquals(0,Equipment.wearStage(false,100,100));
        assertEquals(0,Equipment.wearStage(true,25,0));
        assertEquals(7,Equipment.wearStage(true,100,100));
        assertEquals(4,Equipment.wearStage(true,50,100));
        assertEquals(0,Equipment.wearStage(true,0,100));
    }
    @Test public void weatheringAccumulatesButLeavesLensesClear() throws Exception {
        try(var old=getClass().getResourceAsStream("/assets/titan/textures/variants.png");
            var worn=getClass().getResourceAsStream("/assets/titan/textures/weathering.png")) {
            assertNotNull("missing wear atlas",worn);
            var source=ImageIO.read(old);
            var atlas=ImageIO.read(worn);
            assertEquals(256,atlas.getWidth());
            assertEquals(8*256,atlas.getHeight());
            int last=-1;
            for(int stage=0;stage<8;stage++) {
                int changed=0;
                for(int x=0;x<256;x++) for(int y=0;y<256;y++) {
                    int pixel=atlas.getRGB(x,y+stage*256);
                    assertEquals(255,pixel>>>24);
                    if(pixel!=source.getRGB(x,y)) {
                        changed++;
                        assertFalse(y>=64 && y<128 && x>=192);
                    }
                }
                if(stage==0) assertEquals(0,changed);
                assertTrue("wear did not grow",changed>last);
                last=changed;
            }
        }
    }

    @Test public void wearIsLocalAndKeepsPolishedMetalIntact() throws Exception {
        try(var in=getClass().getResourceAsStream("/assets/titan/textures/weathering.png")) {
            var image=ImageIO.read(in);
            for(int tile=0;tile<16;tile++) {
                int severe=0;
                for(int x=0;x<64;x++) for(int y=0;y<64;y++) {
                    int px=tile%4*64+x, py=tile/4*64+y;
                    int start=image.getRGB(px,py), end=image.getRGB(px,py+7*256);
                    if(tile==2 || tile==6 || tile==7) assertEquals("polished shaft, seals or glass",start,end);
                    int delta=0;
                    for(int shift=0;shift<=16;shift+=8)
                        delta=Math.max(delta,Math.abs((start>>shift&255)-(end>>shift&255)));
                    if(delta>=42) severe++;
                    if(x>=12 && x<52 && y>=12 && y<52) assertTrue("speck in panel centre",delta<38);
                }
                assertTrue("broad loss of paint on tile "+tile,severe<4096*.09);
            }
        }
    }
}
