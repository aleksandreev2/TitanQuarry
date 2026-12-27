import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Run java tools/Weathering.java after Variants.java. Each row adds damage at the same sites. */
class Weathering {
    private static final String ROOT="src/main/resources/assets/titan/textures/";
    private static double field(int x,int y,int seed) {
        int n=x*16582207+y*198491317+seed*211928773;
        n=(n^(n>>>13))*1540483477;
        return ((n^(n>>>15))&65535)/65535.;
    }
    private static double noise(int x,int y,int seed,int scale) {
        int a=x/scale,b=y/scale;
        double u=x%scale/(double)scale,v=y%scale/(double)scale;
        return (1-v)*((1-u)*field(a,b,seed)+u*field(a+1,b,seed))
                +v*((1-u)*field(a,b+1,seed)+u*field(a+1,b+1,seed));
    }
    private static double smooth(double n) {
        n=Math.min(1,Math.max(0,n));
        return n*n*(3-2*n);
    }
    private static int mix(int from,int to,double amount) {
        int value=0;
        for(int i=0;i<=16;i+=8) {
            int a=from>>i&255,b=to>>i&255;
            value|=(int)Math.round(a+(b-a)*amount)<<i;
        }
        return value;
    }

    // Preserve the finish on polished shafts, rubber, optics and coloured attachments.
    // Restrict the patina to soft, continuous patches along folded seams. The underlying
    // grain still shows through, including on thin struts seen from several blocks away.
    private static int finish(int base,int stage,int tile,int x,int y) {
        if(stage==0 || tile==2 || tile==6 || tile==7) return base;
        double age=stage/7.;
        boolean paint=tile==1 || tile==4 || tile>=8;
        int edgeX=Math.min(x,63-x),edgeY=Math.min(y,63-y);
        double seam=1-smooth(Math.min(edgeX,edgeY)/(3+5*age));
        double corner=1-smooth(Math.max(edgeX,edgeY)/14.);
        double wash=noise(x,y,tile+18,17);
        double pocket=.54*noise(x,y,tile+41,11)+.30*noise(x,y,tile+3,5)+.16*wash;
        // Sun-faded enamel and dust on bare steel. No hard pixels in the broad faces.
        int muted=paint ? 0x776553 : tile==3 ? 0x382f2b : 0x514843;
        double haze=(paint ? .17 : .12)*smooth((wash+.18*age-.475)/.55)*age*age;
        int color=mix(base,muted,haze);
        double patch=smooth((pocket+.13*corner+.19*age-.665)/.30);
        double deposit=age*seam*(.09+.91*patch);
        int oxide=tile==3 ? 0x594039 : mix(0x695044,0x855539,wash);
        return mix(color,oxide,deposit*(paint ? .49 : .58));
    }
    public static void main(String[] args) throws Exception {
        var clean=ImageIO.read(new File(ROOT+"variants.png"));
        var atlas=new BufferedImage(256,2048,BufferedImage.TYPE_INT_RGB);
        for(int stage=0;stage<8;stage++) for(int tile=0;tile<16;tile++) {
            int left=tile%4*64,top=tile/4*64;
            for(int y=0;y<64;y++) for(int x=0;x<64;x++) {
                int color=finish(clean.getRGB(left+x,top+y),stage,tile,x,y);
                atlas.setRGB(left+x,stage*256+top+y,color);
            }
        }
        ImageIO.write(atlas,"png",new File(ROOT+"weathering.png"));
    }
}
