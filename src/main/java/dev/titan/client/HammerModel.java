package dev.titan.client;

import java.util.ArrayList;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import static dev.titan.client.HammerModel.Finish.*;

/** Model pixels. The wrist grips the origin, the shaft extends forward along -Z. */
final class HammerModel {
    static final float REACH=8.4f, END=5.47f;
    enum Finish {
        STEEL(0,0xfffaff), POLISHED(2,0xffffff), DARK(3,0xf0eeff), BRONZE(4,0xffffee),
        GOLD(1,0xffffdf), LEATHER(6,0xfccec2), GEM(7,0x13e5ff), GLINT(7,0xc0ffff);
        final int tile,tint;
        final boolean lit;
        Finish(int tile,int tint) { this.tile=tile; this.tint=tint; lit=tile==7; }
    }
    record Face(Vector3fc a,Vector3fc b,Vector3fc c,Vector3fc d,Vector3fc normal,Finish finish) {}
    static final Face[] FACES=new HammerModel().faces.toArray(Face[]::new);
    private final ArrayList<Face> faces=new ArrayList<>();
    private HammerModel() {
        for(int side:new int[]{-1,1}) {
            // One half of the forged head, from the centre out to the striking face.
            new Profile((x,y,z)->new Vector3f(side*x,side*y,z-REACH),.71f,0,2.7f)
                .to(DARK,1.80f,2.7f)
                .to(BRONZE,1.96f,2.96f).to(GOLD,2.08f,3.06f)
                .to(BRONZE,3.01f,3.06f).to(GOLD,3.21f,2.82f)
                .to(LEATHER,3.26f,2.62f).to(DARK,3.55f,2.62f)
                .to(STEEL,3.72f,2.96f).to(POLISHED,3.88f,3.10f)
                .to(STEEL,4.96f,3.10f).to(POLISHED,END,2.59f)
                .cap(STEEL);
            // A diamond socket in each cheek. Both cuts tilt toward the middle of the stone.
            new Profile((x,y,z)->new Vector3f(side*y,-side*(x-z)*.7071f,(x+z)*.7071f-REACH),
                        .53f,2.66f,1.64f)
                .to(LEATHER,2.96f,1.64f).to(GOLD,3.20f,1.46f)
                .to(BRONZE,3.20f,1.28f).to(DARK,2.90f,1.14f)
                .to(GEM,3.10f,.84f).cap(GLINT);
        }
        // Inner steel shank, knurled brass ferrules, leather grip and weighted pommel.
        new Profile((x,y,z)->new Vector3f(x,-z,y),.57f,-5.85f,1.58f)
            .to(GOLD,-5.36f,1.58f).to(BRONZE,-5.08f,1.27f)
            .to(STEEL,-3.71f,1.04f).to(GOLD,-3.5f,1.26f)
            .to(BRONZE,-3.02f,1.26f).to(DARK,-2.88f,1.07f)
            .to(LEATHER,2.81f,1.07f).to(GOLD,2.97f,1.28f)
            .to(BRONZE,3.48f,1.28f).to(DARK,3.62f,1.18f)
            .to(STEEL,3.84f,1.42f).to(DARK,4.43f,1.42f)
            .to(POLISHED,4.65f,1.17f).cap(STEEL);
    }

    private void face(Finish finish,Vector3fc a,Vector3fc b,Vector3fc c,Vector3fc d) {
        var normal=b.sub(a,new Vector3f()).cross(d.sub(a,new Vector3f())).normalize();
        faces.add(new Face(a,b,c,d,normal,finish));
    }

    @FunctionalInterface private interface Axis {
        Vector3fc point(float x,float y,float z);
    }

    /** Join successive clipped-square sections, baking vertices and normals only once. */
    private final class Profile {
        private final Axis axis;
        private final float bevel;
        private Vector3fc[] edge;
        Profile(Axis axis,float bevel,float y,float radius) {
            this.axis=axis;
            this.bevel=bevel;
            edge=ring(y,radius);
        }
        private Vector3fc[] ring(float y,float r) {
            float s=r*bevel;
            return new Vector3fc[]{
                axis.point(r,y,-s),axis.point(r,y,s),axis.point(s,y,r),axis.point(-s,y,r),
                axis.point(-r,y,s),axis.point(-r,y,-s),axis.point(-s,y,-r),axis.point(s,y,-r)};
        }
        Profile to(Finish finish,float y,float radius) {
            var next=ring(y,radius);
            for(int i=0;i<8;i++) {
                int j=(i+1)%8;
                face(finish,edge[i],next[i],next[j],edge[j]);
            }
            edge=next;
            return this;
        }
        void cap(Finish finish) {
            face(finish,edge[3],edge[2],edge[1],edge[0]);
            face(finish,edge[7],edge[4],edge[3],edge[0]);
            face(finish,edge[7],edge[6],edge[5],edge[4]);
        }
    }
}
