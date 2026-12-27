package dev.titan.client;

import dev.titan.Upgrade;

/** Carriage, suspension, removable auger and local cutting effects. */
abstract class Drive extends Frame {
    final void housing(float spin,float lift,boolean forward) {
        if (!visible(0,0,0,2,2.45f,2)) return;
        box(0,.11f,0,1.54f,1.21f,1.17f,DARK);
        box(0,.31f,0,1.41f,1.12f,1.223f,STEEL);
        box(0,.222f,.623f,1.025f,1.025f,.117f,INK);
        box(0,.232f,.67f,.914f,.905f,.064f,DARK);
        box(0,.638f,0,1.94f,.243f,1.18f,STEEL);
        box(0,.843f,-.166f,1.215f,.179f,.853f,DARK);
        box(-.091f,.912f,.238f,.829f,.418f,.846f,IRON);
        box(-.091f,1.128f,.263f,.768f,.068f,.689f,RIM);
        box(-.091f,.916f,.675f,.714f,.329f,.057f,INK);
        for(int i=-2;i<=2;i++)
            box(-.091f+i*.121f,.915f,.721f,.062f,.271f,.052f,STEEL);
        for(int s=-1;s<=1;s+=2) {
            box(s*.749f,.54f,.03f,.349f,.596f,1.261f,GOLD);
            box(s*.759f,.78f,-.21f,.256f,.24f,.779f,BRASS);
            box(s*.744f,.87f,.289f,.337f,.094f,.618f,EDGE);
            box(s*.763f,.46f,.673f,.245f,.324f,.251f,DARK);
            box(s*.899f,-.153f,0,.312f,.53f,1.02f,STEEL);
            box(s*.905f,-.075f,.539f,.203f,.222f,.08f,IRON);
            pin(s*.905f,-.075f,.585f,.056f);
            pin(s*.759f,.738f,.665f,.045f);
            box(s*.513f,.809f,-.143f,.072f,.272f,.713f,IRON);
            for (int j=-2;j<=2;j++) box(s*.945f,.484f,j*.142f,.04f,.21f,.071f,DARK);
            // Telescoping piston. Both end bearings stay fixed to their respective housings.
            float stroke=.992f-lift, shift=.26f;
            float len=(float)Math.hypot(shift,stroke);
            push(s*.758f,.469f,.77f);
            rx(-(float)Math.toDegrees(Math.atan2(shift,stroke)));
            drum(-.124f,.143f,.294f,STEEL,10);
            drum(-.227f,.151f,.064f,RIM,10);
            drum(-len*.5f,.087f,len,SHAFT,12);
            drum(.008f-len,.124f,.39f,DARK,10);
            drum(.182f-len,.133f,.077f,IRON,10);
            pop();
            box(s*.758f,.483f,.764f,.256f,.202f,.214f,STEEL);
            pin(s*.758f,.497f,.878f,.062f);
        }
        gear(.149f,.351f,.785f,.333f,spin*.4f,12);
        gear(-.248f,.004f,.785f,.222f,15-spin*.6f,8);
        if(fitted(Upgrade.SEPARATOR)) separator(spin);
        if(fitted(Upgrade.ARMOR)) for(int side=-1;side<=1;side+=2) {
            float x=side*1.02f;
            box(x,.238f,0,.213f,1.17f,1.294f,PLATE);
            box(x,.246f,.682f,.212f,1.013f,.138f,DARK);
            for(int i=-1;i<=1;i++) box(x,.246f+i*.347f,.774f,.205f,.186f,.104f,PLATE);
        }
        push(0,1.147f,.19f);
        rx(-90);
        gear(0,0,0,.245f,-spin*.56f,10);
        pop();
        push(0,lift,0);
        box(0,-.465f,.681f,1.799f,.326f,.516f,STEEL);
        box(0,-.41f,.921f,.869f,.589f,.391f,BRASS);
        box(0,-.381f,1.097f,.832f,.475f,.111f,GOLD);
        warning(0,-.428f,1.153f,.823f,.239f,3);
        for (int s=-1;s<=1;s+=2) {
            box(s*.741f,-.483f,.914f,.399f,.424f,.448f,IRON);
            box(s*.741f,-.483f,1.142f,.318f,.294f,.055f,STEEL);
            pin(s*.741f,-.49f,1.18f,.088f);
            pin(s*.288f,-.217f,1.16f,.043f);
            box(s*.723f,-.711f,.986f,.204f,.061f,.18f,emergency ? ALARM : GLOW);
            halo(s*.723f,-.745f,.986f,.37f,.54f);
        }
        pop();
        if (forward) {
            box(0,-.677f,0,.844f,.4f,.893f,DARK);
            box(0,-.868f,-.11f,.714f,.157f,.767f,BRASS);
        }
    }

    private void separator(float spin) {
        // Bipolar lifting magnet with visible windings and travelling iron fragments.
        push(0,1.15f,.613f);
        box(0,.038f,0,1.36f,.163f,.478f,DARK);
        box(0,.119f,.122f,1.254f,.063f,.284f,SILVER);
        box(0,.891f,0,1.22f,.207f,.391f,STEEL);
        box(0,.892f,.208f,1.15f,.108f,.068f,IRON);
        for(int side=-1;side<=1;side+=2) {
            float x=side*.427f;
            int pole=side<0 ? RED_POLE : BLUE_POLE;
            // Rear yoke leaves a clear path for the chips between the pole shoes.
            box(x,.49f,-.254f,.167f,.907f,.17f,STEEL);
            box(x,.195f,-.172f,.24f,.186f,.185f,IRON);
            box(x,.145f,-.076f,.215f,.076f,.037f,BRASS);
            box(x,.662f,0,.387f,.635f,.419f,pole);
            box(x,.347f,0,.346f,.126f,.405f,SHAFT);
            box(x,.273f,0,.261f,.044f,.321f,INK);
            if(!distant) for(int i=0;i<3;i++)
                box(x,.483f+i*.079f,0,.412f,.04f,.448f,COPPER);
            box(x,.812f,.217f,.21f,.042f,.032f,SHAFT);
            if(side<0) box(x,.812f,.218f,.042f,.21f,.031f,SHAFT);
        }
        if(!distant) for(int i=0;i<5;i++) {
            float p=spin/550+i*.2f;
            p-=Math.floor(p);
            push((p-.5f)*.453f,.187f+.359f*sin(p*3.14159f),.132f);
            rz(234*p);
            box(0,0,0,.068f,.091f,.084f,i%2==0 ? RIM : SILVER);
            pop();
        }
        pop();
    }

    final void bit(float spin,float tool) {
        if (!visible(0,-1.9f,0,.8f,1.4f,.8f)) return;
        ry(spin);
        int n=distant ? 8 : 16;
        drum(-.79f,.421f,.231f,DARK,n);
        drum(-.846f,.46f,.117f,RIM,n);
        drum(-1.01f,.356f,.28f,STEEL,n);
        drum(-1.142f,.423f,.135f,GOLD,n);
        for(int i=0;i<8;i++) {
            ry(45);
            box(0,-1.14f,.422f,.042f,.046f,.028f,STEEL);
        }
        float body=-1.207f, reach=1.873f*tool;
        float end=body-reach;
        if(fitted(Upgrade.FORTUNE)) {
            crown(body,reach,n);
            return;
        }
        if(fitted(Upgrade.SILK)) {
            precision(body,reach,n);
            return;
        }
        band(body-.54f*reach,.302f,body,.323f,STEEL,n);
        band(end,.031f,body-reach*.54f,.302f,DARK,n);
        band(end,0,end,.035f,SHAFT,n);
        if (tool<.001f) return;
        // Sweep an actual continuous blade with a tapered core, raised cutting lip and inset teeth.
        int steps=distant ? 24 : 60;
        for (int i=0;i<steps;i++) {
            float a=i/(float)steps, b=(i+1f)/steps;
            float a0=a*TAU*2.75f, a1=b*TAU*2.75f;
            float ax=cos(a0),az=sin(a0),bx=cos(a1),bz=sin(a1);
            float r=.478f-.366f*ease(a,.37f,1.06f), s=.478f-.366f*ease(b,.37f,1.06f);
            float u=r*.53f,v=s*.53f;
            float y=body-a*reach*.925f, z=body-b*reach*.925f, h=.122f*tool;
            face(IRON,ax*r,y,az*r,ax*u,y,az*u,bx*v,z,bz*v,bx*s,z,bz*s);
            face(i%4==0 ? IRON : RIM,ax*r,y-h,az*r,ax*r,y,az*r,bx*s,z,bz*s,bx*s,z-h,bz*s);
            face(DARK,ax*u,y-h,az*u,ax*r,y-h,az*r,bx*s,z-h,bz*s,bx*v,z-h,bz*v);
            if (i%3==0) {
                push(ax*r,y-h*.67f,az*r);
                ry(-(float)Math.toDegrees(a0));
                box(.025f,0,0,.147f,.148f*tool,.126f,SHAFT);
                box(.006f,.073f*tool,0,.121f,.034f*tool,.112f,SILVER);
                pop();
            }
        }
    }

    private void crown(float y,float reach,int n) {
        // The tooth tips share the original point's contact plane, even while extending.
        float end=y-reach;
        band(y-.63f*reach,.319f,y,.353f,DARK,n);
        band(y-.81f*reach,.419f,y-.63f*reach,.319f,SILVER,n);
        band(y-.91f*reach,.448f,y-.81f*reach,.419f,DIAMOND,n);
        band(y-.91f*reach,.235f,y-.91f*reach,.448f,STEEL,n);
        band(y-.68f*reach,.235f,y-.91f*reach,.235f,INK,n);
        for(int i=0;i<8;i++) {
            ry(45);
            box(0,y-.318f*reach,.336f,.112f,.593f*reach,.082f,i%2==0 ? DIAMOND : IRON);
            box(0,end+.076f*reach,.354f,.21f,.129f*reach,.203f,DIAMOND);
            box(0,end+.018f*reach,.379f,.149f,.036f*reach,.174f,FROST);
            if(!distant) box(0,y-.766f*reach,.402f,.092f,.064f*reach,.048f,BRASS);
        }
    }

    private void precision(float y,float reach,int n) {
        band(y-.56f*reach,.268f,y,.312f,QUARTZ,n);
        band(y-.606f*reach,.183f,y-.56f*reach,.268f,SHAFT,n);
        band(y-.89f*reach,.092f,y-.606f*reach,.183f,STEEL,n);
        band(y-reach,0,y-.89f*reach,.092f,LASER,n);
        for(int i=0;i<3;i++) {
            float pos=y-(.212f+.12f*i)*reach;
            drum(pos,.331f,.054f*reach,DARK,n);
            drum(pos,.337f,.03f*reach,LASER,n);
        }
        for(int i=0;i<3;i++) {
            ry(120);
            box(0,y-.39f*reach,.351f,.115f,.749f*reach,.106f,QUARTZ);
            box(0,y-.736f*reach,.35f,.129f,.091f*reach,.134f,STEEL);
            box(0,y-.873f*reach,.35f,.026f,.183f*reach,.025f,LASER);
        }
        halo(0,y-.925f*reach,0,.195f,.78f);
    }

    final void sparks(float x,float y,float z,float phase,float spin) {
        float power=ease(phase,8,10)*(1-ease(phase,13,14));
        if (power<.01f) return;
        halo(x,y+.07f,z,.65f,power);
        pool(x,y+.012f,z,.83f,power,true);
        for(int i=0;i<13;i++) {
            float life=(phase-8)*.226f+i*.379f;
            life-=Math.floor(life);
            float r=.036f+life*(.46f+.08f*(i%5)), a=i*2.39996f+spin*.00093f;
            float h=.06f+life*(1-life)*(1.27f+.23f*(i%6));
            push(x+cos(a)*r,y+h,z+sin(a)*r);
            ry(-(float)Math.toDegrees(a));
            rz((float)Math.toDegrees(Math.atan2(1.5f-3f*life,.68f)));
            box(0,0,0,.104f*power,.021f,.022f,i%2==0 ? GLOW : LAMP);
            pop();
        }
    }
}
