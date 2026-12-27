package dev.titan;

/** A machine's grade is defined by its registered block, never by client data or an item tag. */
public enum RigTier {
    MINI(5,20,80,9,2048,0x37d7c8,0),
    TITAN(9,14,50,27,8192,0xffbb32,-1),
    SUPER(21,8,32,54,32768,0xff722d,1),
    COLOSSUS(33,4,20,108,131072,0xc493ff,2),
    CREATIVE(15,2,0,216,0,0x67deff,3);

    public final int width,ticks,cost,slots,life,color,paint,modules;
    RigTier(int width,int ticks,int cost,int slots,int life,int color,int paint) {
        this.modules=3+ordinal();
        this.width=width;
        this.ticks=ticks;
        this.cost=cost;
        this.slots=slots;
        this.life=life;
        this.color=0xff000000|color;
        this.paint=paint;
    }
    public int travelTicks(int base) {
        return Math.max(2,(base*(20-ordinal()*3)+19)/20);
    }
    public boolean creative() { return this==CREATIVE; }
    public int maxWidth() { return creative() ? 128 : this==TITAN ? 15 : width; }
    public boolean allows(int side) {
        if(side<5 || side>maxWidth()) return false;
        return creative() || side==5 || side==9 || side==15 || side==21 || side==33;
    }
    public int next(int side) {
        int candidate=switch(side) { case 5 -> 9; case 9 -> 15; case 15 -> 21; case 21 -> 33; default -> 5; };
        return allows(candidate) ? candidate : 5;
    }
}
