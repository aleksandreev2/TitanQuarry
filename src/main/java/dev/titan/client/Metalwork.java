package dev.titan.client;

/** Small local-coordinate construction kit. Turned parts have their axle along Y. */
abstract class Metalwork {
    static final int DARK=0x403c48, STEEL=0x6c6570, RIM=0xa49898, SHAFT=0xede4d8,
        GOLD=0xffb822, BRASS=0xca7311, RUBBER=0x211f29, LAMP=0xff9324, GLOW=0xfff5bd,
        EDGE=0xffda62, IRON=0x827b83, INK=0x15151e, SILVER=0xc8bfc1, GASKET=0x302c34;
    static final float TAU=(float)(Math.PI*2);
    // Reuse the same rim for each layer of a drum, pin or gear, including the closing vertex.
    private static final float[][] RINGS=new float[25][];
    static {
        for(int n=3;n<RINGS.length;n++) RINGS[n]=rim(n);
    }
    private static float[] rim(int sides) {
        float[] points=new float[sides*2];
        for(int i=1;i<=sides;i++) {
            float angle=i*TAU/sides;
            points[2*i-2]=cos(angle);
            points[2*i-1]=sin(angle);
        }
        return points;
    }
    boolean wall, distant;
    void beam(float strength) {}
    float cameraDepth;
    boolean visible(float x,float y,float z,float halfWidth,float halfHeight,float halfDepth) { return true; }
    abstract void push(float x,float y,float z);
    abstract void rx(float angle);
    abstract void ry(float angle);
    abstract void rz(float angle);
    abstract void scale(float s);
    abstract void pop();
    abstract void box(float x,float y,float z,float w,float h,float d,int color);
    abstract void face(int color,float ax,float ay,float az,float bx,float by,float bz,
                        float cx,float cy,float cz,float dx,float dy,float dz);
    abstract void halo(float x,float y,float z,float radius,float strength);
    abstract void pool(float x,float y,float z,float radius,float strength,boolean ground);
    abstract void contact(float x,float z,float halfWidth,float halfDepth);

    static float sin(float radians) { return (float)Math.sin(radians); }
    static float cos(float radians) { return (float)Math.cos(radians); }
    static float clamp(float f) { return Math.max(0,Math.min(1,f)); }

    // Quintic easing brings velocity and acceleration to zero at both mechanical stops.
    static float ease(float t,float start,float end) {
        float x=clamp((t-start)/(end-start));
        return x*x*x*(10+x*(6*x-15));
    }

    /** Frustum wall or horizontal annulus, depending on the two profile points. */
    final void band(float y0,float r0,float y1,float r1,int color,int sides) {
        float[] points=sides>=3 && sides<RINGS.length ? RINGS[sides] : rim(sides);
        float ca=1,sa=0;
        for (int i=0;i<points.length;i+=2) {
            float cb=points[i], sb=points[i+1];
            // Duplicate C, not the apex A. The face normal uses the two edges from A.
            if(r0==0) face(color,0,y0,0,ca*r1,y1,sa*r1,cb*r1,y1,sb*r1,cb*r1,y1,sb*r1);
            else face(color,ca*r0,y0,sa*r0,ca*r1,y1,sa*r1,cb*r1,y1,sb*r1,cb*r0,y0,sb*r0);
            ca=cb; sa=sb;
        }
    }

    final void drum(float y,float radius,float height,int color,int sides) {
        if (!visible(0,y,0,radius,height*.5f,radius)) return;
        float top=y+height*.5f,bottom=y-height*.5f;
        band(bottom,0,bottom,radius,color,sides);
        band(bottom,radius,top,radius,color,sides);
        band(top,radius,top,0,color,sides);
    }

    final void pin(float x,float y,float z,float r) {
        if (distant) return;
        push(x,y,z);
        rx(90);
        drum(0,r*1.22f,.038f,GASKET,8);
        drum(.03f,r,.054f,SILVER,6);
        pop();
    }

    final void gear(float x,float y,float z,float r,float a,int teeth) {
        push(x,y,z);
        rz(a);
        rx(90);
        int n=teeth*2;
        band(-.054f,r*.8f,.04f,r*.8f,RIM,n);
        band(.04f,r*.8f,.06f,r*.74f,SHAFT,n);
        band(.06f,r*.74f,.06f,r*.59f,SILVER,n);
        band(.06f,r*.59f,-.048f,r*.59f,STEEL,n);
        for(int i=0;i<teeth;i++) {
            ry(360f/teeth);
            box(0,.008f,.85f*r,2.45f*r/teeth,.093f,.255f*r,SILVER);
        }
        for(int i=0;i<3;i++) {
            box(0,0,0,r*.133f,.087f,r*1.38f,IRON);
            ry(60);
        }
        drum(.035f,r*.33f,.106f,SILVER,12);
        drum(.096f,r*.187f,.038f,DARK,6);
        pop();
    }

    // Trim the diagonal paint at the plate edges instead of using protruding rotated blocks.
    final void warning(float x,float y,float z,float w,float h,int count) {
        box(x,y,z,w,h,.035f,INK);
        float pitch=w/(count+.35f);
        for(int i=0;i<count;i++) {
            float l=x-w*.5f+pitch*(i+.04f), r=l+pitch*.55f, a=pitch*.68f;
            float top=y+h*.495f,bot=y-h*.495f;
            face(GOLD,l,bot,z+.019f,r,bot,z+.019f,r+a,top,z+.019f,l+a,top,z+.019f);
        }
    }

    /** A hinge-to-hinge rectangular strut in the local XY plane. */
    final void strut(float x1,float y1,float x2,float y2,float z,float thick,float depth,int color) {
        push((x1+x2)*.5f,(y1+y2)*.5f,z);
        rz((float)Math.toDegrees(Math.atan2(y2-y1,x2-x1)));
        box(0,0,0,(float)Math.hypot(y2-y1,x2-x1),thick,depth,color);
        pop();
    }
}
