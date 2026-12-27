package dev.titan.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.Test;
import static org.junit.Assert.*;

public class MeshVisibilityTest {
    private final Matrix4f base=new Matrix4f().translate(0,0,-8);
    private final Matrix4f projection=new Matrix4f().setPerspective((float)Math.toRadians(70),16f/9,.05f,512);
    private final MachineView view=new MachineView(projection,new Matrix4f(),base);

    @Test public void cameraBetweenParallelFacesSeesNeitherOfThem() {
        // Looking straight down a rail: only its near (+Z) end can contribute pixels.
        assertEquals(1,view.faces(base,0,0,0,.42f,.46f,2));
        // Eye is inside the horizontal extent of the beam, below its bottom face.
        assertEquals(1|32,view.faces(base,3,1,0,14,.25f,.25f));
        // Eye is inside an opaque box. Its outward-facing triangles are all behind it.
        assertEquals(0,view.faces(base,0,0,8,.5f,.5f,.5f));
    }

    @Test public void rotatingAndScalingKeepsFacingSurfaces() {
        Matrix4f wall=new Matrix4f(base).rotateX((float)Math.PI/2).scale(.25f);
        assertEquals(16,view.faces(wall,0,0,0,.2f,1,.2f));
        Matrix4f thin=new Matrix4f(base).translate(.27f,0,0).scale(.5f);
        assertEquals(1|4,view.faces(thin,0,0,0,1,.5f,.5f));
        Matrix4f enlarged=new Matrix4f(base).translate(.27f,0,0).scale(2);
        assertEquals(1,view.faces(enlarged,0,0,0,1,.5f,.5f));
    }

    @Test public void rotatingDrumShowsItsNearSideAndKeepsUnknownPasses() {
        Matrix4f rotated=new Matrix4f(base).rotateY((float)Math.PI/2);
        Vector3f near=new Vector3f(0,0,1),far=new Vector3f(0,0,-1);
        assertTrue(view.planeVisible(rotated,-.4f,0,0,near));
        assertFalse(view.planeVisible(rotated,.4f,0,0,far));
        var shadow=new MachineView(new Matrix4f().setOrtho(-4,4,-4,4,.05f,512),new Matrix4f(),rotated);
        assertTrue(shadow.planeVisible(rotated,.4f,0,0,far));
    }
}
