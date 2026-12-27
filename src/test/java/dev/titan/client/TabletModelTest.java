package dev.titan.client;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import javax.imageio.ImageIO;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.Test;
import static org.junit.Assert.*;

public class TabletModelTest {
    private static java.io.InputStream asset(String path) {
        var stream=TabletModelTest.class.getResourceAsStream("/assets/titan/"+path);
        assertNotNull("Missing "+path,stream);
        return stream;
    }
    @Test public void thirdPersonKeepsNearGripInPalm() throws Exception {
        try(var json=new InputStreamReader(asset("models/item/tablet.json"),StandardCharsets.UTF_8)) {
            var display=JsonParser.parseReader(json).getAsJsonObject().getAsJsonObject("base").getAsJsonObject("display");
            for(String hand:new String[]{"left","right"}) {
                var transform=display.getAsJsonObject("thirdperson_"+hand+"hand");
                float sign=hand.equals("left") ? -1 : 1;
                var t=transform.getAsJsonArray("translation");
                var r=transform.getAsJsonArray("rotation");
                float size=transform.getAsJsonArray("scale").get(0).getAsFloat();
                // ItemTransform.apply mirrors translation X and rotations Y/Z for the left arm.
                var q=new Quaternionf().rotationXYZ((float)Math.toRadians(r.get(0).getAsFloat()),
                    (float)Math.toRadians(r.get(1).getAsFloat()*sign),
                    (float)Math.toRadians(r.get(2).getAsFloat()*sign));
                var grip=new Vector3f(sign*.538f,0,0).mul(size).rotate(q);
                grip.add(sign*t.get(0).getAsFloat()/16,t.get(1).getAsFloat()/16,t.get(2).getAsFloat()/16);
                assertTrue("grip outside "+hand+" hand: "+grip,grip.length()<.128f);
            }
        }
    }

    @Test public void modelAndScreenLoadInBothHands() throws Exception {
        try(var json=new InputStreamReader(asset("models/item/tablet.json"),StandardCharsets.UTF_8)) {
            var model=JsonParser.parseReader(json).getAsJsonObject();
            var base=model.getAsJsonObject("base");
            assertTrue(base.get("emissive_ambient").getAsBoolean());
            assertEquals("titan:models/item/tablet.obj",base.get("model").getAsString());
            assertTrue(model.getAsJsonObject("perspectives").has("gui"));
            var display=base.getAsJsonObject("display");
            for(String hand:new String[]{"left","right"}) {
                assertTrue(display.has("thirdperson_"+hand+"hand"));
                var transform=display.getAsJsonObject("firstperson_"+hand+"hand");
                var t=transform.getAsJsonArray("translation");
                var r=transform.getAsJsonArray("rotation");
                float size=transform.getAsJsonArray("scale").get(0).getAsFloat();
                float direction=hand.equals("left") ? -1 : 1;
                var q=new Quaternionf().rotationXYZ((float)Math.toRadians(r.get(0).getAsFloat()),
                    (float)Math.toRadians(r.get(1).getAsFloat()*direction),
                    (float)Math.toRadians(r.get(2).getAsFloat()*direction));
                assertTrue("display facing away",new Vector3f(0,0,1).rotate(q).z>.7);
                double min=1,max=-1;
                try(var input=asset("models/item/tablet.obj")) {
                    for(String row:new String(input.readAllBytes(),StandardCharsets.UTF_8).split("\\R")) {
                        if(!row.startsWith("v ")) continue;
                        String[] v=row.split(" ");
                        var point=new Vector3f(Float.parseFloat(v[1]),Float.parseFloat(v[2]),Float.parseFloat(v[3]));
                        point.sub(.5f,.5f,.5f).mul(size).rotate(q);
                        point.add(direction*(.56f+t.get(0).getAsFloat()/16),-.52f+t.get(1).getAsFloat()/16,
                            -.72f+t.get(2).getAsFloat()/16);
                        double h=-point.z*Math.tan(Math.toRadians(35));
                        assertTrue("clipped near camera",point.z<-.20f);
                        assertTrue("outside 16:9 view "+point,Math.abs(point.x)<h*16/9 && Math.abs(point.y)<h);
                        min=Math.min(min,point.x*9/(16*h));
                        max=Math.max(max,point.x*9/(16*h));
                    }
                }
                assertTrue("tablet too small to read",(max-min)/2>.27);
            }
        }
    }
    @Test public void tactileBodyAndLitPanel() throws Exception {
        try(var input=asset("models/item/tablet.obj"); var material=asset("models/item/tablet.mtl")) {
            var vertices=new ArrayList<Vector3f>();
            float min=1,max=0;
            int faces=0;
            for(var line:new String(input.readAllBytes(),StandardCharsets.UTF_8).split("\\R")) {
                var a=line.split(" ");
                if(line.startsWith("v ")) {
                    var point=new Vector3f(Float.parseFloat(a[1]),Float.parseFloat(a[2]),Float.parseFloat(a[3]));
                    vertices.add(point);
                    min=Math.min(min,point.z);
                    max=Math.max(max,point.z);
                } else if(line.startsWith("f ")) {
                    assertTrue(a.length==4 || a.length==5);
                    var p=new Vector3f[3];
                    for(int i=0;i<3;i++) p[i]=vertices.get(Integer.parseInt(a[i+1].split("/")[0])-1);
                    assertTrue(p[1].sub(p[0],new Vector3f()).cross(p[2].sub(p[0],new Vector3f())).lengthSquared()>1e-16);
                    faces++;
                }
            }
            assertTrue(max-min>.13 && faces>100 && faces<2500);
            var mtl=new String(material.readAllBytes(),StandardCharsets.UTF_8);
            assertTrue(mtl.contains("map_Kd #screen") && mtl.contains("Ka 1 1 1"));
        }
        try(var icon=asset("textures/item/tablet.png"); var display=asset("textures/item/tablet_screen.png")) {
            var stamp=ImageIO.read(icon);
            var panel=ImageIO.read(display);
            assertEquals(32,stamp.getWidth());
            assertEquals(0,stamp.getRGB(0,0)>>>24);
            assertTrue(panel.getWidth()>=128 && panel.getHeight()>=64);
        }
    }
}
