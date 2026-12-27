package dev.titan;

/** Shared travel of the physical outriggers, winches and temporary clearing drum. */
public final class DeploymentMotion {
    private DeploymentMotion() {}

    private static float ease(float t,float start,float end) {
        float x=Math.max(0,Math.min(1,(t-start)/(end-start)));
        return x*x*x*(10+x*(6*x-15));
    }
    public static float reach(float t,float span) { return span*ease(t,.035f,.30f); }
    public static float run(float t,float span) { return 2*span*ease(t,.265f,.545f); }
    public static float drumOut(float t) { return ease(t,.24f,.29f)*(1-ease(t,.545f,.585f)); }
    public static float drumScale(float out,float run) { return ease(out,0,.18f)*(.32f+.68f*ease(run,.07f,.96f)); }

    // Front columns are visited centre-out. Count a cell when the leading winch
    // reaches its near face, allowing for the half-block shift of even machines.
    static int frontColumns(float t,int width) {
        if(t<.06f) return 0;
        float x=reach(t,(width+1)*.5f);
        float tip=x+.82f*ease(x,0,1.25f);
        int pairs=(int)(tip+((width&1)==0 ? 1 : .5f));
        return Math.min(width+4,2*pairs+(width&1));
    }

    static int lastRow(float t,int width,boolean wall) {
        // On walls the beacon rotates into the direction of travel.
        float z=run(t,(width+1)*.5f);
        return (int)(z+(wall ? 2.08f : 1.18f));
    }
}
