package dev.titan;

/** Shared portal geometry for client artwork and world collisions. The wall is local Z=0. */
public record SidePose(int direction,float latch,float drop,float size,float anchor,float post,
                       float height,float x,float y,float face,float depth,float lift) {
    private static float ease(float t,float start,float end) {
        float a=Math.max(0,Math.min(1,(t-start)/(end-start)));
        return a*a*a*(10+a*(6*a-15));
    }

    /** Both open amounts are normalized. Phase is measured in nominal cut ticks. */
    public static SidePose at(int width,int direction,int top,int index,float phase,float deployment,float open) {
        float latch=ease(open,.70f,.85f);
        if(latch<.001f) return null;
        float progress=top>0 && direction>=0 ? Math.min(deployment,ease(open,.84f,1)) : 0;
        float spread=ease(progress,.02f,.57f);
        float lower=ease(progress,.47f,.94f);
        float drop=top*ease(progress,0,.62f);
        float size=ease(progress,.01f,.52f);
        float half=width*.5f;
        var head=PathPlan.head(width,index,phase,1);
        float face=(head.y()+.5f)*lower;
        return new SidePose(direction<0 ? 1 : direction,latch,drop,size,
            (half-1)*spread,(half-.27f)*spread,(width-1)*lower,
            head.x()*spread,-drop+(head.z()+1)*lower,face,face+2.06f*size,head.lift());
    }

    public float tip() { return face+size*lift; }
}
