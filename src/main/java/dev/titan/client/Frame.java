package dev.titan.client;

import dev.titan.Upgrade;
import dev.titan.Foundation;
import dev.titan.DeploymentMotion;

abstract class Frame extends Equipment {
    Foundation foundation;
    // The block itself is the anchor. Add depth and luminous glass to the pixel-art control panel.
    final void controls() {
        if (emergency ? !visible(0,0,.54f,1.6f,1.6f,1.6f) : !visible(0,0,.54f,.6f,.6f,.2f)) return;
        box(0,0,.504f,.772f,.592f,.041f,RIM);
        box(0,0,.53f,.725f,.548f,.029f,INK);
        box(0,.109f,.55f,.66f,.201f,.023f,STEEL);
        box(0,.109f,.566f,.596f,.158f,.018f,0x0b4246);
        for (int i=-2;i<=2;i++) box(i*.115f,.11f,.582f,.091f,.125f,.012f,emergency ? ALARM : 0x45ffff);
        if(emergency) halo(0,.11f,.64f,.87f,pulse());
        for (int i=-1;i<=1;i++) {
            box(.218f*i,-.125f,.552f,.167f,.167f,.059f,STEEL);
            box(.218f*i,-.125f,.59f,.139f,.139f,.04f,i==0 ? LAMP : i<0 ? 0x98ff37 : 0xff4e32);
            box(.218f*i,-.116f,.613f,.07f,.068f,.015f,GLOW);
        }
        for (int s=-1;s<=1;s+=2) for (int v=-1;v<=1;v+=2) {
            box(s*.416f,v*.416f,.462f,.195f,.195f,.153f,GOLD);
            pin(s*.414f,v*.414f,.532f,.039f);
        }
    }

    final void perimeter(float t,float span,float winchTurn,float spin,boolean active) {
        float lids=ease(t,0,.12f)*(1-ease(t,.75f,.89f));
        float reach=DeploymentMotion.reach(t,span);
        float run=DeploymentMotion.run(t,span);
        float wing=span*ease(t,.39f,.56f);
        float lock=ease(t,.527f,.69f);
        float hoist=ease(t,.078f,.185f)*(1-ease(t,.60f,.735f));
        float travel=146*(reach+run)+winchTurn;
        if(t>.24f && t<.585f) sweeper(t,reach,run);
        if (reach>.1f) contact(0,0,reach+.25f,.56f);
        if (lock>.95f) contact(0,-run,span+.25f,.56f);
        for (int s=-1;s<=1;s+=2) {
            if (reach>.1f) contact(s*reach,0,Math.min(reach,1.32f),1.03f);
            if (run>.1f) {
                contact(s*reach,-run*.5f,.56f,run*.5f+.34f);
                contact(s*reach,-run,1.32f,Math.min(run,1.03f));
            }
        }
        // The lift supports the drive until both halves of the bridge are locked.
        float support=ease(t,.577f,.798f)*(1-ease(t,.814f,.897f));
        if (support>.002f) {
            for (int s=-1;s<=1;s+=2) {
                push(s*.295f,.418f,-.08f);
                rx(-38);
                drum(.604f*support,.117f,1.208f*support,DARK,10);
                drum(1.77f*support,.076f,1.23f*support,SHAFT,10);
                drum(1.201f*support,.139f,.119f,BRASS,10);
                pop();
            }
        }
        if (hoist>.002f) {
            push(0,.06f+.75f*hoist,0);
            box(0,0,0,.78f,.81f,.66f,DARK);
            box(0,.369f,0,.81f,.08f,.68f,IRON);
            box(0,.005f,.335f,.70f,.63f,.045f,INK);
            gear(.088f,.073f,.41f,.217f,travel,10);
            gear(-.158f,-.147f,.41f,.148f,14-travel*10/7,7);
            pop();
        }
        for (int s=-1;s<=1;s+=2) {
            if (lids>.0001f) {
                push(.47f*s,.47f,0);
                rz(-s*122*lids);
                box(-s*.225f,0,0,.465f,.086f,.896f,GOLD);
                box(-s*.225f,-.047f,0,.324f,.041f,.714f,DARK);
                box(-s*.225f,.046f,0,.314f,.04f,.684f,STEEL);
                for (int k=-1;k<=1;k+=2) {
                    box(0,0,k*.324f,.102f,.143f,.184f,BRASS);
                    pin(0,0,k*.416f,.049f);
                }
                pop();
            }
            float x=reach*s;
            if (reach>.001f) {
                push(.5f*x,-.054f,0);
                rail(reach,span);
                pop();
                push(x,0,0);
                leg(s<0 ? 0 : 1,ease(t,.30f,.49f));
                winch(s,reach,travel,spin,active,ease(t,.148f,.325f));
                pop();
            }
            if (run>.001f) {
                push(x,-.054f,-run*.5f);
                ry(90);
                rail(run,2*span);
                pop();
                push(x,0,-run);
                leg(s<0 ? 2 : 3,ease(t,.545f,.735f));
                winch(s,run,-travel,spin,active,ease(t,.374f,.563f));
                pop();
            }
            // Each folded half telescopes out along the inside of its side rail before swinging shut.
            if (wing>.001f) {
                push(x-s*.49f*(1-lock),-.054f,-run);
                ry(s*90*(1-lock));
                push(-s*wing*.5f,0,0);
                rail(wing,span);
                pop();
                push(-s*wing,0,0);
                float catchSize=.13f*ease(t,.40f,.55f);
                box(0,0,0,catchSize,.56f,.54f,IRON);
                box(0,.293f,0,catchSize,.035f,.23f,GOLD);
                pop();
                pop();
            }
        }
    }

    // Both cutter halves telescope in from the travelling winches. Their helical
    // teeth turn with distance, so a blocked carriage also stops the cutters.
    private void sweeper(float t,float reach,float run) {
        float out=DeploymentMotion.drumOut(t);
        float end=reach-.72f, length=end*out;
        if(length<.01f || !visible(0,0,-run,end,.41f,.41f)) return;
        float r=DeploymentMotion.drumScale(out,run);
        int rings=Math.min(40,Math.max(4,Math.round(end/.34f)));
        float pitch=length/rings;
        for(int s=-1;s<=1;s+=2) {
            float centre=s*(end-length*.5f);
            if(!visible(centre,0,-run,length*.5f,.41f,.41f)) continue;
            push(centre,0,-run);
            rx(-146*run);
            push(0,0,0);
            rz(-90);
            drum(0,.245f*r,length,DARK,distant ? 6 : 12);
            float collar=Math.min(.16f,length*.16f);
            for(int k=-1;k<=1;k+=2) {
                float y=k*(length-collar)*.5f;
                drum(y,.288f*r,collar,GOLD,8);
                if(!distant) drum(y,.298f*r,collar*.30f,INK,8);
            }
            pop();
            if(!distant) for(int i=0;i<rings;i++) {
                float x=s*((i+.5f)*pitch-length*.5f);
                rx(s*27);
                if(!visible(x,0,0,pitch*.5f,.40f,.40f)) continue;
                for(int k=0;k<4;k++) {
                    rx(90);
                    box(x,-.267f*r,0,pitch*.82f,.105f*r,.17f*r,BRASS);
                    box(x,-.352f*r,0,pitch*.69f,.072f*r,.126f*r,SHAFT);
                }
            }
            pop();
        }
    }

    // Keep the ram on the digging axis even when the winch itself stays upright on a wall.
    private void leg(int corner,float deployed) {
        if(foundation==null || deployed<=0) return;
        float length=deployed*foundation.span(corner);
        if(length<.005f || !visible(0,-.5f-length*.5f,0,.46f,length*.5f+.1f,.46f)) return;
        float end=-.5f-length;
        float pad=Math.min(.21f,length);
        float stem=length-pad+.045f;
        box(0,-.455f-stem*.5f,0,.30f,stem,.30f,SHAFT);
        box(0,end+pad*.26f,0,.90f,pad*.52f,.90f,RUBBER);
        box(0,end+pad*.73f,0,.79f,pad*.54f,.79f,GOLD);
        if(distant || length<.34f) return;
        float barrel=(length-pad)*.58f;
        box(0,-.455f-barrel*.5f,0,.46f,barrel,.46f,STEEL);
        box(0,-.45f-barrel,0,.57f,.11f,.57f,BRASS);
        box(0,end+.243f,0,.49f,.094f,.49f,DARK);
        for(float y=.72f;y<barrel-.15f;y+=2.5f)
            box(0,-.455f-y,0,.52f,.09f,.52f,IRON);
    }

    private void rail(float length,float max) {
        if (!visible(0,0,0,length*.5f+.20f,.65f,.65f)) return;
        if (wall) rx(-90);
        box(0,.015f,0,length,.365f,.377f,DARK);
        box(0,-.241f,0,length,.194f,.48f,STEEL);
        box(0,-.334f,0,length,.049f,.505f,IRON);
        box(0,.178f,0,length,.059f,.39f,INK);
        for (int s=-1;s<=1;s+=2) {
            box(0,.198f,.193f*s,length,.137f,.134f,STEEL);
            box(0,.265f,.193f*s,length,.034f,.138f,RIM);
            box(0,-.146f,.232f*s,length,.051f,.065f,RIM);
            box(0,-.046f,.192f*s,length,.128f,.03f,STEEL);
        }
        int count=Math.max(2,Math.round(max/1.78f));
        float growth=ease(length/max,.02f,.4f);
        for(int i=1;i<count;i++) {
            float x=length*(i/(float)count-.5f);
            box(x,.183f,0,.075f*growth,.081f,.323f,IRON);
            if ((i&1)==0 || count==2) continue;
            box(x,-.021f,0,.238f*growth,.674f,.563f,STEEL);
            box(x,.305f,0,.247f*growth,.076f,.576f,SILVER);
            box(x,.355f,0,.108f*growth,.037f,.185f,IRON);
            for(int s=-1;s<=1;s+=2) {
                box(x,.127f,s*.302f,.095f*growth,.095f,.055f,SILVER);
                box(x,-.155f,s*.302f,.095f*growth,.095f,.055f,RIM);
            }
        }
        if (length<.58f) return;
        int plaques=max>5.5f ? 2 : 1;
        float unfold=ease(length/max,.3f,.9f);
        for(int i=0;i<plaques && unfold>.01f;i++) {
            float x=length*((i+.5f)/plaques-.5f);
            for (int s=-1;s<=1;s+=2) {
                push(x,0,s*.28f);
                if(s<0) ry(180);
                warning(0,0,0,Math.min(1.31f,max*.33f)*unfold,.322f,3);
                pop();
            }
        }
    }

    private void winch(int side,float travel,float turn,float spin,boolean active,float unfold) {
        // Include the full billboard around the lamp even if only its glow is on screen.
        if (!visible(0,0,0,3,3,3)) return;
        if (wall) rx(-90);
        float out=ease(travel,0,1.25f);
        if (out<.002f) return;
        float width=.69f+.85f*unfold;
        // The drum rises from between the feet, the stays open about the hub.
        float hub=.225f+.257f*unfold;
        push(0,0,0);
        if (out<1) scale(out);
        box(0,-.197f,0,width,.57f,1.27f,DARK);
        box(0,-.427f,0,width+.08f,.138f,1.315f,INK);
        box(0,.044f,0,width+.08f,.155f,1.33f,STEEL);
        box(0,.124f,0,width+.028f,.047f,1.325f,IRON);
        box(0,-.192f,.666f,width-.11f,.408f,.129f,STEEL);
        for(int k=-1;k<=1;k+=2) {
            float sx=k*width*.40f;
            box(sx,-.212f,.737f,.225f,.544f,.165f,DARK);
            pin(sx,-.214f,.819f,.065f);
            box(sx,.073f,.694f,.246f,.286f,.19f,GOLD);
            box(sx,.09f,.799f,.098f,.1f,.045f,BRASS);
            box(sx,hub-.013f,0,.239f,.797f,.854f,STEEL);
            box(sx,hub+.27f,0,.256f,.19f,.86f,IRON);
            float foot=sx+k*(.12f+.34f*unfold);
            strut(sx,hub+.293f,foot,.204f,.422f,.174f,.216f,GOLD);
            box(foot,.147f,.425f,.252f,.253f,.252f,BRASS);
            pin(foot,.194f,.552f,.079f);
            pin(sx,hub+.292f,.546f,.075f);
        }
        push(0,hub,.166f);
        rz(90);
        ry(turn);
        float spool=width*.73f;
        int n=distant ? 8 : 16;
        drum(0,.318f,spool,DARK,n);
        for (int i=0;i<9;i++) {
            float y=spool*((i+.5f)/9f-.5f);
            band(y-spool*.052f,.32f,y,.373f,STEEL,n);
            band(y,.373f,y+spool*.052f,.32f,i%3==1 ? SILVER : RIM,n);
        }
        for(int k=-1;k<=1;k+=2) {
            drum(k*spool*.486f,.422f,.071f,BRASS,n);
            drum(k*spool*.511f,.386f,.048f,GOLD,n);
            drum(k*width*.492f,.178f,.139f,DARK,8);
            drum(k*width*.55f,.116f,.07f,IRON,6);
        }
        pop();
        box(0,hub+.357f,-.141f,width*.92f,.231f,.537f,DARK);
        box(0,hub+.488f,-.104f,width*.79f,.073f,.548f,IRON);
        push(0,hub+.56f,-.115f);
        box(0,0,0,.52f,.116f,.491f,INK);
        box(0,.066f,0,.458f,.068f,.419f,BRASS);
        beacon(side,active,unfold);
        pop();
        if(fitted(Upgrade.ARMOR)) armor(width);
        pop();
    }
}
