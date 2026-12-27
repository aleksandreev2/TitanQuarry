package dev.titan.client;

import dev.titan.Upgrade;

/** Fixed power unit, front service modules and the four guarded warning beacons. */
abstract class Equipment extends Metalwork {
    static final int COPPER=0xf59048, TURBO=0x37cee3, GREEN=0x65e778, PLATE=0x9ebddd,
        RED_POLE=0xff3939, BLUE_POLE=0x447eff, DIAMOND=0x39f8ed, QUARTZ=0xe4ceff,
        ALARM=0xff1911, AMBER=0xff7305, LASER=0xcc64ff, FROST=0x9cffff;
    boolean ceiling,emergency;
    int upgrades;
    float clock;
    final boolean fitted(Upgrade part) { return (upgrades & part.bit())!=0; }
    static int wearStage(boolean enabled,int wear,int life) {
        return enabled && life>0 ? Math.round(7*clamp(wear/(float)life)) : 0;
    }
    final float pulse() { return .66f+.32f*cos(clock*TAU/20); }

    // Mounted before the mining axis and even-width rail offsets are applied.
    final void powerPack(float open,float spin) {
        float deploy=ease(open,.12f,.37f);
        if(deploy<=.001f || !visible(0,0,.45f,2.2f,1.6f,.9f)) return;
        push(0,0,0);
        if(deploy<1) scale(deploy);
        push(0,0,wall ? .72f : 0);
        if(ceiling) rx(180);
        float sign=ceiling ? -1 : 1;
        box(0,.514f,sign*.12f,.952f,.156f,wall ? 1.04f : .49f,STEEL);
        box(0,.598f,sign*.125f,.894f,.045f,.381f,BRASS);
        int n=distant ? 6 : 12;
        // Hollow, flared exhaust. The lip and valve centres are the particle emitters.
        push(-.295f,0,sign*.105f);
        drum(.683f,.151f,.176f,DARK,n);
        drum(.735f,.17f,.064f,COPPER,n);
        band(.76f,.109f,1.30f,.109f,STEEL,n);
        band(1.30f,.109f,1.36f,.146f,SHAFT,n);
        band(1.36f,.146f,1.36f,.091f,RIM,n);
        band(1.36f,.091f,1.23f,.086f,INK,n);
        band(1.23f,.086f,1.23f,0,INK,n);
        if(!distant) {
            for(int i=0;i<4;i++) drum(.84f+i*.084f,.123f,.027f,IRON,n);
            drum(1.217f,.122f,.052f,COPPER,n);
        }
        pop();
        push(.302f,0,sign*.165f);
        drum(.69f,.117f,.194f,COPPER,n);
        drum(.841f,.062f,.188f,SHAFT,n);
        drum(.823f,.154f,.042f,RED_POLE,n);
        band(.91f,.108f,.98f,.108f,STEEL,n);
        band(.91f,0,.91f,.108f,STEEL,n);
        band(.98f,.064f,.98f,0,INK,n);
        band(.98f,.109f,.98f,.064f,SHAFT,n);
        pop();
        box(0,.694f,sign*.128f,.425f,.084f,.09f,COPPER);
        pop();
        if(fitted(Upgrade.TURBINE)) turbine(spin);
        if(fitted(Upgrade.ECONOMIZER)) economizer();
        if(fitted(Upgrade.PUMP)) {
            bracket(-1,fitted(Upgrade.TURBINE));
            pump(spin);
            pop();
        }
        int drawers=Upgrade.multiplier(upgrades);
        if(drawers>1) {
            bracket(1,fitted(Upgrade.ECONOMIZER));
            locker(drawers);
            pop();
        }
        pop();
    }

    /** Put both units on the outer rail on a wall so the bit clears them on its lowest pass. */
    private void bracket(int side,boolean occupied) {
        if(wall) {
            if(!occupied) box(side*1.06f,-.045f,.355f,1.23f,.23f,.16f,STEEL);
            // Stand clear of the inboard shoe of the 5x5 frame, including its armour.
            box(side*1.648f,-.047f,.625f,.178f,.32f,.641f,STEEL);
            push(side*1.79f,-.263f,1.057f);
            scale(.665f);
            box(0,.31f,-.28f,.88f,.56f,.14f,DARK);
        } else {
            push(side*1.036f,ceiling ? -.51f : .575f,.192f);
            if(ceiling) { rx(180); ry(180); }
            int inward=ceiling ? side : -side;
            box(inward*.093f,-.072f,0,1.11f,.15f,.502f,STEEL);
            if(!occupied) {
                strut(inward*.46f,-.25f,-inward*.22f,-.035f,.174f,.097f,.09f,DARK);
            }
        }
        box(0,.004f,0,.894f,.085f,.537f,IRON);
    }

    private void pump(float spin) {
        int casing=0x289bdd;
        box(0,.371f,0,.85f,.666f,.406f,DARK);
        box(0,.7f,0,.871f,.086f,.464f,casing);
        for(int side=-1;side<=1;side+=2) {
            push(side*.353f,.374f,.216f);
            int fluid=side<0 ? FROST : LAMP;
            box(0,0,0,.106f,.562f,.099f,fluid);
            for(int end=-1;end<=1;end+=2) box(0,end*.264f,0,.14f,.099f,.145f,COPPER);
            if(!distant) {
                for(int i=-1;i<=1;i++) box(.03f,i*.106f,.052f,.047f,.027f,.025f,DARK);
                box(0,.392f,-.194f,.168f,.126f,.167f,STEEL);
                box(0,.448f,-.194f,.19f,.05f,.183f,COPPER);
            }
            pop();
        }
        push(0,.361f,.204f);
        if(distant) {
            box(0,0,0,.466f,.49f,.09f,casing);
        } else {
            push(0,0,0);
            rx(90);
            band(0,.288f,.097f,.288f,STEEL,12);
            band(.097f,.288f,.122f,.265f,SILVER,12);
            band(.122f,.265f,.122f,.218f,casing,12);
            band(.122f,.218f,.013f,.218f,INK,12);
            pop();
            rz(-spin*.73f);
            for(int i=0;i<4;i++) {
                rz(90);
                strut(.026f,0,.17f,.088f,.067f,.072f,.059f,casing);
            }
            rx(90);
            drum(.079f,.074f,.117f,COPPER,6);
        }
        pop();
    }

    private void locker(int drawers) {
        int trim=drawers==5 ? 0xd29bff : drawers==3 ? 0xffc749 : 0x92cdef;
        box(0,.36f,0,.83f,.658f,.467f,DARK);
        box(0,.708f,0,.878f,.104f,.525f,trim);
        box(0,.768f,0,.786f,.038f,.448f,STEEL);
        for(int s=-1;s<=1;s+=2) {
            box(s*.368f,.363f,.017f,.079f,.664f,.513f,IRON);
            box(s*.368f,.622f,.276f,.081f,.099f,.045f,trim);
        }
        if(distant) {
            box(0,.343f,.248f,.617f,.566f,.058f,trim);
            return;
        }
        float pitch=.605f/drawers;
        for(int i=0;i<drawers;i++) {
            float y=.05f+(i+.5f)*pitch;
            box(0,y,.248f,.63f,pitch-.02f,.067f,STEEL);
            box(0,y,.292f,.256f,.061f,.034f,INK);
            box(0,y+.015f,.317f,.208f,.026f,.048f,SILVER);
            box(-.238f,y,.283f,.081f,.045f,.03f,trim);
        }
    }

    private void turbine(float spin) {
        push(-1.065f,.104f,.36f);
        box(0,0,0,1.04f,.94f,.61f,DARK);
        box(0,0,.305f,.994f,.918f,.091f,TURBO);
        box(0,0,.361f,.912f,.867f,.074f,INK);
        box(.544f,0,0,.206f,.524f,.514f,COPPER);
        int n=distant ? 8 : 16;
        push(0,0,.39f);
        rx(90);
        band(0,.443f,.124f,.443f,STEEL,n);
        band(.124f,.443f,.16f,.402f,SHAFT,n);
        band(.16f,.402f,.16f,.361f,COPPER,n);
        band(.16f,.361f,.002f,.361f,DARK,n);
        pop();
        rz(spin*1.65f);
        for(int i=0;i<7;i++) {
            rz(360f/7);
            push(.207f,.061f,.449f);
            rz(25);
            rx(-22);
            box(0,0,0,.252f,.125f,.045f,i==0 ? TURBO : SILVER);
            if(!distant) box(.092f,0,0,.047f,.129f,.052f,TURBO);
            pop();
        }
        rx(90);
        drum(.482f,.127f,.109f,COPPER,n);
        drum(.553f,.075f,.046f,TURBO,6);
        pop();
    }

    private void economizer() {
        push(1.065f,.1f,.365f);
        box(0,0,0,1.04f,.934f,.592f,DARK);
        box(-.544f,0,0,.205f,.524f,.511f,COPPER);
        for(int s=-1;s<=1;s+=2) {
            box(0,s*.402f,.313f,.989f,.118f,.174f,STEEL);
            box(0,s*.404f,.426f,.887f,.063f,.065f,GREEN);
            push(s*.264f,0,.403f);
            int n=distant ? 6 : 10;
            drum(0,.153f,.681f,GREEN,n);
            for(int t=-1;t<=1;t+=2) drum(t*.28f,.175f,.106f,COPPER,n);
            if(!distant) for(int i=-2;i<=2;i++) drum(i*.087f,.168f,.038f,COPPER,n);
            pop();
        }
        box(0,0,.493f,.181f,.724f,.116f,RUBBER);
        for(int i=0;i<5;i++) box(0,-.238f+i*.116f,.556f,.113f,.072f,.027f,i<4 ? GREEN : BRASS);
        pop();
    }

    final void armor(float width) {
        box(0,-.176f,.829f,width+.14f,.646f,.182f,PLATE);
        box(0,-.171f,.929f,width-.056f,.475f,.064f,DARK);
        warning(0,-.191f,.976f,width*.62f,.203f,4);
        for(int s=-1;s<=1;s+=2) {
            float x=s*width*.433f;
            box(x,-.175f,.973f,.196f,.701f,.122f,IRON);
            for(int y=-1;y<=1;y+=2) box(x,-.175f+y*.209f,1.066f,.093f,.093f,.078f,PLATE);
            box(s*(width*.5f+.086f),-.153f,0,.142f,.683f,1.634f,PLATE);
        }
    }

    final void beacon(int side,boolean active,float unfold) {
        boolean sweeping=active || emergency;
        int lens=emergency ? ALARM : active ? AMBER : unfold>.6f ? GLOW : BRASS;
        if(distant) {
            box(0,.122f,0,.42f,.068f,.42f,STEEL);
            box(0,.348f,0,.366f,.384f,.366f,lens);
        } else {
            // A single continuous profile seated in the brass plate at y=.100.
            // The flat ledges carry four stays clear of the glass at all angles.
            band(.088f,.201f,.156f,.226f,STEEL,8);
            band(.156f,.226f,.156f,.18f,IRON,8);
            band(.156f,.18f,.456f,.18f,lens,8);
            band(.456f,.18f,.456f,.226f,DARK,8);
            band(.456f,.226f,.51f,.182f,STEEL,8);
            band(.51f,.182f,.552f,.132f,lens,8);
            band(.552f,.132f,.552f,0,lens,8);
            for(int x=-1;x<=1;x+=2) for(int z=-1;z<=1;z+=2)
                box(x*.144f,.306f,z*.144f,.022f,.3f,.022f,DARK);
        }
        if(unfold<=.01f) return;
        float power=unfold*(emergency ? pulse() : active ? .91f : .72f);
        if(!sweeping || distant) {
            halo(0,.306f,0,.86f,power);
            return;
        }
        // Only the reflector turns. The light spot and beam share its radial axis.
        push(0,.306f,0);
        ry(clock*(emergency ? 18 : 12)+side*53);
        halo(0,0,.17f,.89f,power);
        push(0,0,.186f);
        beam(power);
        pop();
        pop();
    }
}
