package dev.titan;

/** Shared by the rendered fixtures and server-side light sources. */
public final class LampLayout {
    private LampLayout() {}
    public static final int STEP=3;
    private static final int[][] SHAFT=new int[129][], TUNNEL=new int[129][];
    static {
        for(int width=5;width<=128;width++) {
            int intervals=Math.max(1,(width-3+6)/7);
            SHAFT[width]=width==5 ? new int[]{3} : spaced(2,width-1,intervals);
            TUNNEL[width]=width<=11 ? new int[]{Math.max(5,width-1)} :
                spaced(5,width-3,Math.max(1,(width-8+7)/8));
        }
    }
    private static int[] spaced(int from,int to,int intervals) {
        var rows=new int[intervals+1];
        for(int i=0;i<=intervals;i++) rows[i]=from+Math.round((to-from)*i/(float)intervals);
        return rows;
    }
    public static int[] rows(int width,boolean wall) { return (wall ? TUNNEL : SHAFT)[width]; }
}
