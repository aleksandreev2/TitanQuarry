package dev.titan.client;

/** Radians and model pixels. The villager's hips are fixed 12 px below the head. */
record HammerPose(float lean,float upper,float forearm,float tilt,float yaw,float freeArm,float freeWrist) {
    static final float BONE=5.25f, GRIP_X=-6.25f;
    private static final HammerPose READY=angles(4,-42,-115,-55,19,-18,-58);
    private static final HammerPose HIGH=angles(-5,-121,-171,-102,11,-36,-73);

    private static HammerPose angles(float lean,float upper,float forearm,float tilt,float yaw,float open,float wrist) {
        float r=(float)Math.PI/180;
        return new HammerPose(r*lean,r*upper,r*forearm,r*tilt,r*yaw,r*open,r*wrist);
    }
    private static float smooth(float t) { return t*t*(3-2*t); }
    private HammerPose blend(HammerPose end,float t) {
        float u=1-t;
        return new HammerPose(u*lean+t*end.lean,u*upper+t*end.upper,u*forearm+t*end.forearm,
            u*tilt+t*end.tilt,u*yaw+t*end.yaw,u*freeArm+t*end.freeArm,u*freeWrist+t*end.freeWrist);
    }
    private static HammerPose impact(float distance) {
        // Two equal length bones flex the elbow to put the bottom of the head on the top plane.
        float lean=.245f, yaw=.735f;
        double reach=Math.max(14.5,Math.min(18.75,(distance-.25)*16/.9375));
        double y=24.016-16/.9375-HammerModel.END-(12-10*Math.cos(lean));
        double z=10*Math.sin(lean)+HammerModel.REACH*Math.cos(yaw)-reach;
        double a=Math.atan2(z,y), b=Math.acos(Math.min(1,Math.hypot(y,z)/(2*BONE)));
        return new HammerPose(lean,(float)(a+b),(float)(a-b),0,yaw,.52f,-.41f);
    }
    static HammerPose at(float tick,float distance) {
        float t=tick%16;
        if(t<6) return READY.blend(HIGH,smooth(t/6));
        if(t<6.5f) return HIGH;
        var hit=impact(distance);
        if(t<11) {
            float down=(t-6.5f)/4.5f;
            return HIGH.blend(hit,down*down);
        }
        // Rebound immediately after the server's impact cue. Settle before lifting again.
        float lift=t<12.4f ? .56f*smooth((t-11)/1.4f) :
            t<13.4f ? .56f-.24f*smooth(t-12.4f) : .32f+.68f*smooth((t-13.4f)/2.6f);
        return hit.blend(READY,lift);
    }
}
