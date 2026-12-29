package dev.titan.client;

import dev.titan.SidePose;

/** Rim hoist and travelling portal. In portal space the shaft wall is Z=0 and the tunnel runs toward -Z. */
abstract class SideCarriage extends Drive {
    static final int SIDE_TRIM=0xf06d35;
    private static final float RIB_X=.399f, RIB_WIDTH=.103f, LAMP_RADIUS=.37f;
    int sideDirection=-1,sideTop,sideIndex;
    float sidePhase,sideDeployment;
    boolean sideCutting,nearSide;

    final void sideCarriage(int width,float open) {
        var pose=SidePose.at(width,sideDirection,sideTop,sideIndex,sidePhase,sideDeployment,open);
        if(pose==null) return;
        float half=width*.5f;
        push(0,0,-half-.5f);
        ry((1-pose.direction())*90);
        push(0,0,-half);
        boolean far=distant;
        if(nearSide) distant=false;
        cassette(pose.latch(),pose.drop());
        if(pose.size()>=.001f) portal(pose);
        distant=far;
        pop();
        pop();
    }

    private void cassette(float latch,float drop) {
        if(!visible(0,0,.1f,.96f,.55f,.5f)) return;
        push(0,-.01f,.04f);
        if(latch<1) scale(latch);
        box(0,0,0,1.42f,.51f,.19f,DARK);
        box(0,.232f,.022f,1.48f,.12f,.226f,SIDE_TRIM);
        box(0,-.245f,.022f,1.48f,.08f,.226f,IRON);
        for(int s=-1;s<=1;s+=2) {
            box(.644f*s,0,.096f,.124f,.46f,.12f,GOLD);
            pin(.644f*s,.125f,.159f,.038f);
            pin(.644f*s,-.125f,.159f,.038f);
            box(.513f*s,.245f,.063f,.115f,.061f,.156f,emergency ? ALARM : sideDirection<0 ? INK : GLOW);
        }
        if(!distant) {
            push(0,-.015f,.115f);
            rz(90);
            ry(drop*210);
            drum(0,.145f,1.08f,STEEL,10);
            for(int i=-3;i<=3;i++) drum(i*.129f,.152f,.057f,i==0 ? SIDE_TRIM : RIM,10);
            for(int s=-1;s<=1;s+=2) drum(s*.52f,.182f,.08f,BRASS,10);
            pop();
            warning(0,.237f,.14f,.733f,.092f,4);
        }
        pop();
    }

    private void portal(SidePose pose) {
        float size=pose.size(),drop=pose.drop(),height=pose.height(),post=pose.post();
        float x=pose.x(),y=pose.y(),depth=pose.depth();
        float spin=(sideIndex%4+sidePhase/14f)*270;
        // Keep the hangers inboard of the four vertical rack drives of the main drill.
        for(int s=-1;s<=1;s+=2) {
            float anchor=s*pose.anchor();
            box(anchor,-drop*.5f,.105f,.117f*size,drop+.12f*size,.142f*size,STEEL);
            box(anchor,-drop*.5f,.182f,.053f*size,drop+.09f*size,.032f*size,SHAFT);
            box(s*post*.5f,0,.034f,post,.133f*size,.126f*size,DARK);
            box(anchor,-drop,.11f,.248f*size,.235f*size,.294f*size,BRASS);
            // Two telescoping girders carry the portal into the cleared tunnel.
            float rail=depth-.11f;
            box(anchor,-drop,.11f+rail*.5f,.144f*size,.158f*size,Math.abs(rail)+.08f*size,STEEL);
            box(anchor,-drop+.078f*size,.11f+rail*.5f,.086f*size,.036f*size,Math.abs(rail)+.08f*size,SHAFT);
            float px=s*post;
            box(px,-drop-height*.5f,depth,.185f*size,height+.28f*size,.202f*size,DARK);
            box(px,-drop-height*.5f,depth+.094f*size,.107f*size,height+.28f*size,.072f*size,SILVER);
            if(!distant) for(float t=.35f;t<height;t+=.45f) {
                if(Math.abs(y+drop+t)>5) continue;
                box(px,-drop-t,depth+.139f,.136f,.068f,.049f,STEEL);
            }
            box(px,y,depth,.343f*size,.506f*size,.41f*size,BRASS);
            if(size>.95f) {
                // The moving lamps ride outside the tool envelope, leaving the wall clear.
                box(px,y,depth+.22f,.264f,.316f,.073f,DARK);
                box(px,y,depth+.264f,.202f,.19f,.063f,emergency ? ALARM : GLOW);
                if(!distant) {
                    box(px,y+.11f,depth+.266f,.24f,.048f,.124f,IRON);
                    box(px,y-.11f,depth+.266f,.24f,.048f,.124f,BRASS);
                    // The camera-facing flare can project through the cover when the
                    // carriage slides over a lamp. Only expose the part clear of the rib.
                    float gap=Math.abs(px-x)-(RIB_X+RIB_WIDTH*.5f)*size;
                    if(gap>0) halo(px,y,depth+.304f,Math.min(gap,LAMP_RADIUS),
                        .66f*ease(gap,0,LAMP_RADIUS));
                }
            }
        }
        box(0,-drop,depth,post*2+.25f*size,.173f*size,.186f*size,STEEL);
        if(height>.01f) box(0,-drop-height,depth,post*2+.25f*size,.146f*size,.165f*size,STEEL);
        if(height>1 && !distant) {
            for(int s=-1;s<=1;s+=2) {
                float px=s*post;
                strut(px,-drop-.46f,px-s*.46f,-drop,depth-.128f,.082f,.098f,GOLD);
                strut(px,-drop-height+.46f,px-s*.46f,-drop-height,depth-.128f,.082f,.098f,GOLD);
            }
        }
        box(0,y,depth,2*post,.278f*size,.245f*size,DARK);
        for(int s=-1;s<=1;s+=2)
            box(0,y+s*.115f*size,depth+.133f*size,2*post,.076f*size,.076f*size,GOLD);

        if(!visible(x,y,depth-1,1.4f,1.4f,1.9f)) return;
        push(x,y,depth);
        scale(size);
        gearbox(spin,pose.lift());
        pop();
        push(x,y,pose.tip()+size*3.08f*.54f);
        rx(90);
        scale(.54f*size);
        bit(spin,1);
        pop();
        if(sideCutting && !distant && sideDeployment>=1 && sidePhase>=10) {
            push(x,y,pose.face());
            rx(90);
            sparks(0,0,0,sidePhase,spin);
            pop();
        }
    }

    private void gearbox(float spin,float lift) {
        box(0,0,0,.81f,.704f,.676f,STEEL);
        box(0,0,.334f,.714f,.607f,.096f,INK);
        box(0,.346f,.053f,.836f,.096f,.72f,SIDE_TRIM);
        box(0,-.346f,.053f,.836f,.084f,.72f,BRASS);
        for(int s=-1;s<=1;s+=2) {
            box(s*RIB_X,0,.078f,RIB_WIDTH,.693f,.714f,GOLD);
            box(s*.361f,.248f,.431f,.121f,.087f,.051f,emergency ? ALARM : GLOW);
        }
        if(!distant) {
            gear(0,.018f,.439f,.245f,-spin/3,10);
            warning(0,-.342f,.433f,.699f,.087f,4);
        }
        push(0,0,-.31f);
        rx(90);
        int n=distant ? 6 : 12;
        drum(-.263f+lift*.5f,.176f,.614f-lift,SHAFT,n);
        drum(-.066f,.286f,.197f,DARK,n);
        drum(-.169f,.26f,.069f,SIDE_TRIM,n);
        pop();
    }
}
