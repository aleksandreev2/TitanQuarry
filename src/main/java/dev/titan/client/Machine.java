package dev.titan.client;

import dev.titan.PathPlan;
import dev.titan.LampLayout;
import dev.titan.Upgrade;

/** Local +X is right, -Z follows the rails, -Y always points into the rock. */
abstract class Machine extends SideCarriage {
    PathPlan.Head travellingHead;
    final void draw(int width,int index,float phase,float open,float spin,boolean active) {
        if (open<=0) return;
        float span=(width+1)*.5f, track=span-.707f;
        PathPlan.Head head=travellingHead==null ? PathPlan.head(width,index,phase,1) : travellingHead;
        float rise=ease(open,.585f,.80f), lower=ease(open,.825f,1);
        float depth=-(head.y()+.5f);
        float axle=2.58f*rise-depth*lower;
        perimeter(open,span,axle*135,spin,active);
        if(!wall && !ceiling && fitted(Upgrade.SIDE_DRILL)) sideCarriage(width,open);
        if (open<=.48f) return;

        float guides=ease(open,.48f,.69f);
        float across=ease(open,.615f,.835f);
        float route=ease(open,.795f,.972f);
        float limit=span-1.85f;
        float cx=Math.max(-limit,Math.min(limit,head.x()))*route;
        float cz=Math.max(-(width-.30f),Math.min(-1.61f,head.z()-(wall ? 1.23f : 0)));
        float z=-1.61f*rise+(cz+1.61f)*route;
        float lift=lower*head.lift();
        float floor=-depth*lower;
        for (int s=-1;s<=1;s+=2) {
            float x=track*s;
            rack(x,-.707f,axle,floor,guides);
            rack(x,-width-.293f,axle,floor,guides);
            float length=track*guides;
            if (length>.001f) for(int end=-1;end<=1;end+=2) {
                float pos=-span+end*(track-length*.5f);
                box(x,axle,pos,.27f,.31f,length,DARK);
                box(x,axle+.124f,pos,.203f,.153f,length,IRON);
                box(x,axle+.217f,pos,.156f,.066f,length,SHAFT);
                box(x-s*.144f,axle,pos,.056f,.107f,length,RIM);
                box(x,axle,pos-end*length*.45f,.296f,.361f,.121f,STEEL);
            }
            lamps(s,span,travellingHead==null ? index/(width*width)*lower : depth*lower);
        }

        // The two truss halves slide out of their end trucks and meet behind the rising gearbox.
        float bridgeZ=-1.61f+(cz+1.61f)*route;
        if (across>0) {
            push(0,axle,bridgeZ);
            if (wall) rx(-90);
            bridge(track,across);
            pop();
        }
        float liftOut=ease(open,.565f,.774f);
        if (liftOut<=.001f) return;
        float tool=ease(open,.735f,.996f);
        float dx=head.x()*route-cx, dz=head.z()*route-cz*route;
        float shaftAngle=spin+290*tool;
        push(cx,axle,z);
        if (wall) rx(-90);
        if (liftOut<1) scale(.045f+.955f*liftOut);
        housing(shaftAngle,lift,wall);
        pop();
        if (across>.001f) {
            push(0,axle,bridgeZ);
            if (wall) rx(-90);
            cable(cx,track,across,lift);
            pop();
        }
        if (tool<=.001f) return;
        // Full diameter from the first turn. Only the telescoping sleeve and helix advance.
        push(cx,axle+lift,z);
        box(dx*.5f,-.635f,0,.66f+Math.abs(dx),.154f,.59f,STEEL);
        box(dx,-.72f,dz*.5f,.63f,.164f,.56f+Math.abs(dz),BRASS);
        push(dx,0,dz);
        bit(shaftAngle,tool);
        pop();
        pop();
        if (active && open>=1 && phase>=10 && head.lift()<=.001f && !distant) {
            sparks(head.x(),head.y()+head.lift(),head.z(),phase,spin);
        }
    }

    private void rack(float x,float z,float y,float floor,float guides) {
        float top=Math.max(y+.19f,0), bottom=Math.min(0,floor-.36f*guides);
        float l=top-bottom, mid=(top+bottom)*.5f;
        if (l<.001f || !visible(x,mid,z,.5f,l*.5f+.5f,.5f)) return;
        float s=Math.signum(x);
        box(x,mid,z,.321f,l,.34f,STEEL);
        box(x-.129f*s,mid,z,.114f,l,.264f,DARK);
        box(x,mid,z+.145f,.197f,l,.087f,RIM);
        box(x,mid,z+.191f,.057f,l,.023f,DARK);
        float step=distant ? 1 : .25f;
        for (float p=bottom+.1f;p<top;p+=step) {
            if (Math.abs(p)>13 && Math.abs(p-y)>8) continue;
            box(x-.213f*s,p,z,.11f,Math.min(.116f,top-p),.193f,SHAFT);
        }
        for (float p=-.65f;p>bottom;p-=2.25f) {
            if (Math.abs(p)>20 && Math.abs(p-y)>12) continue;
            box(x,p,z,.43f,.146f,.453f,RIM);
            box(x,p,z+.238f,.072f,.081f,.051f,SILVER);
        }
        box(x,y,z,.43f,.38f,.418f,BRASS);
        box(x,y,z+.226f,.243f,.255f,.042f,DARK);
        pin(x,y,z+.262f,.062f);
    }

    private void lamps(int side,float span,float length) {
        boolean sideOpening=sideTop>0 && sideDirection==(side<0 ? 0 : 2);
        for (int pos=1;pos<=length+.5f;pos+=LampLayout.STEP) {
            if(sideOpening && pos>=sideTop && pos<sideTop+2*span-1) continue;
            if (pos>21 && length-pos>12 && Math.abs(pos-cameraDepth)>30) continue;
            float power=ease(length-pos,-.50f,0);
            if (power<.01f) continue;
            if (wall && visible(side*(span-2.02f),-pos,-.511f,1.7f,1.7f,.05f)) {
                // The lower rails catch warm spill on the tunnel floor.
                push(side*(span-2.02f),-pos,-.511f);
                ry(180);
                pool(0,0,0,1.63f,.48f*power,false);
                pop();
            }
            for (int row:LampLayout.rows((int)(2*span-1),wall)) {
                // The wall projection is wider than the lamp and the camera-facing flare.
                if (!visible(side*(span-.515f),-pos,-row,2.5f,2.5f,2.5f)) continue;
                push(side*(span-.515f),-pos,-row);
                ry(-side*90);
                pool(0,0,0,2.38f,power*.92f,false);
                if (wall) rz(side*90);
                box(0,.145f,.021f,.134f,.306f,.082f,DARK);
                box(0,.261f,.146f,.079f,.071f,.295f,IRON);
                box(0,.183f,.263f,.068f,.163f,.057f,BRASS);
                box(0,.127f,.259f,.328f,.074f,.329f,DARK);
                box(0,-.063f,.259f,.247f,.322f,.243f,emergency ? ALARM : GLOW);
                box(0,-.247f,.259f,.296f,.052f,.29f,BRASS);
                box(0,-.052f,.259f,.274f,.025f,.28f,BRASS);
                for(int k=-1;k<=1;k+=2) box(k*.117f,-.063f,.382f,.035f,.338f,.04f,BRASS);
                halo(0,-.06f,.3f,.98f,power);
                pop();
            }
        }
    }

    private void bridge(float track,float f) {
        if (!visible(0,0,0,track+.5f,.8f,.8f)) return;
        for (int s=-1;s<=1;s+=2) {
            float x=s*track;
            float len=track*f, mid=x-s*len*.5f;
            float gate=ease(f,0,.24f);
            if (gate<.0001f) continue;
            push(x,0,0);
            if (gate<1) scale(gate);
            box(0,0,0,.503f,1.05f,.822f,BRASS);
            box(0,0,.406f,.558f,.855f,.148f,GOLD);
            box(0,0,.493f,.389f,.658f,.052f,DARK);
            box(0,0,.527f,.244f,.539f,.037f,STEEL);
            for(int k=-1;k<=1;k+=2) {
                pin(0,k*.19f,.555f,.043f);
                box(0,k*.478f,0,.55f,.104f,.837f,GOLD);
            }
            pop();
            for(int k=-1;k<=1;k+=2) {
                box(mid,k*.381f,0,len,.174f,.516f,GOLD);
                box(mid,k*.381f,.267f,len,.089f,.031f,BRASS);
                box(mid,k*.447f,.27f,len,.032f,.037f,EDGE);
            }
            box(mid,.486f,0,len,.105f,.344f,DARK);
            box(mid,.549f,0,len,.057f,.225f,SILVER);
            int panels=Math.max(3,Math.round(track/.72f));
            float pitch=track/panels;
            for(int j=0;j<panels;j++) {
                float from=j*pitch;
                if(from>=len) break;
                float a=x-s*from, progress=clamp((len-from)/pitch);
                float b=a-s*pitch*progress;
                int dir=(j%2==0 ? 1 : -1);
                strut(a,-.316f*dir,b,(progress*2-1)*.316f*dir,0,.122f,.304f,GOLD);
                if (j==0) continue;
                box(a,0,.096f,.113f,.679f,.207f,BRASS);
                for (int k=-1;k<=1;k+=2) {
                    box(a,k*.371f,.293f,.217f,.165f,.034f,GOLD);
                    if(!distant) box(a,k*.371f,.319f,.051f,.054f,.034f,SILVER);
                }
                box(a,.575f,0,.052f,.032f,.246f,RIM);
            }
        }
    }

    private void cable(float x,float end,float f,float lift) {
        float from=x+.456f,to=end-.06f;
        float length=to-from;
        if (!visible((from+to)*.5f,.7f,-.165f,Math.abs(length)*.5f+.3f,.9f,.25f)) return;
        int links=Math.min(64,Math.max(8,(int)(length/.152f)));
        float y=1.042f;
        for(int i=0;i<links;i++) {
            float a=i/(float)links,b=(i+1f)/links;
            float next=1.042f-.354f*ease(b*length,0,Math.min(1.28f,length))
                +(.089f+lift*.29f)*sin(b*TAU)-.381f*ease(b,.89f,1);
            float w=length/links;
            push(from+length*(a+b)/2,(y+next)*.5f,-.165f);
            rz((float)Math.toDegrees(Math.atan2(next-y,w)));
            float link=(float)Math.hypot(next-y,w);
            float thickness=.204f*f;
            box(0,0,0,link+.016f,thickness,thickness,INK);
            box(0,0,0,link*.88f,thickness*1.12f,thickness*1.12f,i%7==0 ? GOLD : DARK);
            if (!distant) box(0,.01f,thickness*.57f,.045f*f,.043f*f,.023f*f,STEEL);
            pop();
            y=next;
        }
    }
}
