package dev.titan;

public final class Travel {
    private float previous, current;
    private int lastWidth;

    /** A contact stop is authoritative. Do not interpolate through an obstacle on release. */
    public void hold(int width,int position) {
        previous=current=position;
        lastWidth=width;
    }

    /** Keep the local pose continuous across the server's occasional extension updates. */
    public void advance(int width,int position,boolean opening,int limit) {
        if (width!=lastWidth || Math.abs(position-current)>12) {
            previous=current=position;
            lastWidth=width;
            return;
        }
        previous=current;
        float direction=opening ? 1 : -1;
        float drift=(position-current)*direction-1;
        float delta=1+Math.max(-.35f,Math.min(.35f,drift*.19f));
        current=Math.max(0,Math.min(limit,current+direction*delta));
        if (Math.abs(current-position)<.025f) current=position;
    }
    public float sample(float partial,int fallback) {
        return lastWidth==0 ? fallback : previous+(current-previous)*partial;
    }
}
