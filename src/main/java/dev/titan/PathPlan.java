package dev.titan;

public final class PathPlan {
    public record Cell(int x, int forward, int depth) {}
    public record Head(float x, float y, float z, float lift) {}
    public static Head head(int width, int index, float phase, float unfolded) {
        Cell prev=cell(width,Math.max(0,index-1)), next=cell(width,index);
        float t=smooth(phase/8f);
        float lift=.31f * (smooth(phase/3f)-smooth((phase-6)/4f));
        float x=prev.x+(next.x-prev.x)*t+((width&1)==0 ? .5f : 0);
        float z=-(prev.forward+(next.forward-prev.forward)*t);
        float y=.5f-prev.depth-(next.depth-prev.depth)*t;
        return new Head(x*unfolded,y*unfolded,z*unfolded,lift*unfolded);
    }

    /** Move across a gap above the last exposed plane, then lower at the destination. */
    public static Head approach(int width,int from,int to,float progress) {
        var a=cell(width,from);
        var b=cell(width,to);
        float span=(float)Math.hypot(b.x-a.x,b.forward-a.forward);
        float turn=(span+.5f)/(span+b.depth-a.depth+1);
        float along=smooth(progress/turn),lower=smooth((progress-turn)/(1-turn));
        float x=a.x+(b.x-a.x)*along+((width&1)==0 ? .5f : 0);
        float z=-a.forward-(b.forward-a.forward)*along;
        float y=.5f-a.depth-(b.depth-a.depth)*lower;
        float lift=.38f*smooth(progress*5)*(1-lower);
        return new Head(x,y,z,lift);
    }

    public static int approachTicks(int width,int from,int to) {
        var a=cell(width,from);
        var b=cell(width,to);
        double span=Math.hypot(b.x-a.x,b.forward-a.forward);
        return Math.max(4,(int)Math.ceil((span+b.depth-a.depth+1)*1.5));
    }

    /** Map a travelling head to the nearest cell for the moving work light. */
    static int nearest(int width,Head head) {
        int layer=Math.round(-head.y-.5f),row=Math.round(-head.z)-1;
        int col=Math.round(head.x+(width-1)*.5f);
        int offset=row*width+((row&1)==0 ? col : width-col-1);
        int area=width*width;
        return layer*area+((layer&1)==0 ? offset : area-offset-1);
    }
    private PathPlan() {}

    /** Walk the same serpentine path backwards on alternate layers. */
    public static Cell cell(int width, int index) {
        int area = width * width;
        int layer = index / area;
        int at = index % area;
        if ((layer & 1) != 0) at = area - at - 1;
        int row = at / width;
        int col = at % width;
        return new Cell(((row & 1) == 0 ? col : width - col - 1) - width/2, row+1, layer+1);
    }

    public static int afterCut(int fuel) {
        return Math.max(0, fuel - 50);
    }

    public static float smooth(float x) {
        x = Math.max(0, Math.min(1, x));
        return x*x*(3-2*x);
    }
}
