import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;
import javax.imageio.ImageIO;

/** Run after Textures.java. The four columns also define the order of the renderer's trim materials. */
class Variants {
    private record Finish(String id,int paint,int shadow,int body,int edge,String[] stamp) {}
    private static final Finish[] TIERS={
        new Finish("mini_quarry",0x37d7c8,0x167773,0x444958,0xa3fff0,
            new String[]{"####"," ## "," ## "," ## ","####"}),
        new Finish("super_quarry",0xff6027,0x9b3219,0x494455,0xffb05a,
            new String[]{"##########"," ## ## ## "," ## ## ## "," ## ## ## ","##########"}),
        new Finish("colossus",0xae78ff,0x654496,0x3a3349,0xe6bdff,
            new String[]{"#### #   #"," ##  #   #"," ##  #   #"," ##   # # ","####   #  "}),
        new Finish("creative_quarry",0x67deff,0x34689a,0x9ebccc,0xf3ffff,
            new String[]{" ###    ### ","#   #  #   #","#    ##    #","#   #  #   #"," ###    ### "})
    };
    private static final String ROOT="src/main/resources/assets/titan/textures/";
    private static final int INK=0x171926;
    private static final Random noise=new Random(714398);
    private static final BufferedImage panel=new BufferedImage(32,32,BufferedImage.TYPE_INT_RGB);

    private static int shade(int c,int n) {
        return clamp((c>>16)+n)<<16 | clamp((c>>8&255)+n)<<8 | clamp((c&255)+n);
    }
    private static int clamp(int n) { return Math.max(0,Math.min(255,n)); }
    private static void write(BufferedImage image,String name) throws IOException {
        File file=new File(ROOT+name+".png");
        file.getParentFile().mkdirs();
        ImageIO.write(image,"png",file);
    }
    private static void rect(int x,int y,int w,int h,int rgb) {
        for(int j=y;j<y+h;j++) for(int i=x;i<x+w;i++) panel.setRGB(i,j,rgb);
    }
    private static void bevel(int x,int y,int w,int h,int c,int light,int dark) {
        rect(x,y,w,h,dark);
        rect(x,y,w-1,h-1,light);
        rect(x+1,y+1,w-2,h-2,c);
    }
    private static void casing(Finish f) {
        bevel(0,0,32,32,shade(f.body,-17),shade(f.body,54),INK);
        bevel(2,2,28,28,f.body,shade(f.body,31),shade(f.body,-32));
        for(int y=3;y<29;y++) for(int x=3;x<29;x++)
            panel.setRGB(x,y,shade(f.body,noise.nextInt(11)-5+(14-y)/3));
        for(int x:new int[]{0,26}) for(int y:new int[]{0,26}) {
            bevel(x,y,6,6,f.paint,f.edge,f.shadow);
            bevel(x+1,y+1,4,4,0x73727c,0xbfc3d0,0x342f38);
            rect(x+2,y+2,2,1,0x37313c);
        }
        for(int y:new int[]{2,28}) bevel(7,y,18,3,f.paint,f.edge,f.shadow);
    }

    private static void core(Finish f) throws IOException {
        String path="block/"+f.id+"_";
        casing(f);
        bevel(3,6,26,20,0x282530,INK,shade(f.body,42));
        bevel(5,8,22,8,0x0b434d,0x090e19,0x767486);
        for(int i=0;i<5;i++) {
            rect(7+i*4,10,2,4,0x29eef1);
            rect(7+i*4,10,2,1,0xbfffff);
        }
        int[] leds={0x8dec31,0xffb627,0xff523d};
        for(int i=0;i<3;i++) {
            bevel(6+i*7,17,6,6,leds[i],0x524955,0x15141e);
            rect(8+i*7,19,2,2,0xfff5bc);
        }
        for(int x:new int[]{1,29}) rect(x,9,2,14,f.paint);
        write(panel,path+"front");

        casing(f);
        bevel(4,7,24,18,0x2a2633,INK,shade(f.body,50));
        for(int y=9;y<=18;y+=3) bevel(6,y,20,3,INK,0x0e0c12,0x726d7b);
        for(int x=6;x<25;x+=4) {
            rect(x+1,21,2,1,f.paint);
            rect(x,22,2,1,f.paint);
        }
        for(int x:new int[]{1,29}) {
            rect(x,8,2,16,f.shadow);
            rect(x,8,2,12,f.paint);
        }
        write(panel,path+"side");

        casing(f);
        bevel(5,5,22,22,shade(f.body,-14),shade(f.body,-32),shade(f.body,42));
        rect(6,15,20,1,INK);
        rect(6,16,20,1,shade(f.body,38));
        for(int x:new int[]{7,21}) for(int y:new int[]{7,21})
            bevel(x,y,4,4,0x8e8790,0xd0cdd7,INK);
        for(int x:new int[]{2,27}) bevel(x,9,3,14,f.paint,f.edge,f.shadow);
        bevel(8,11,16,10,0x1c1e29,0x0c1018,0x6c7180);
        for(int y=0;y<f.stamp.length;y++) {
            String row=f.stamp[y];
            for(int x=0;x<row.length();x++) if(row.charAt(x)=='#')
                panel.setRGB(16-row.length()/2+x,13+y,y==0 ? f.edge : f.paint);
        }
        write(panel,path+"cap");
    }

    // Diagonal coordinates keep the striking faces and the grip on exact pixel boundaries.
    private static void hammer() throws IOException {
        var sprite=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<32;y++) for(int x=0;x<32;x++) {
            int u=x+y-30,v=x-y-10;
            int a=Math.abs(u), b=Math.abs(v), c=-1;
            if(v>=-34 && v<0 && a<=4) {
                c=u<=-2 ? 0xf1d2ac : u<1 ? 0xb47632 : 0x64351f;
                if(v<-14) {
                    c=u<=-2 ? 0x757486 : u<1 ? 0x41384a : 0x2b2535;
                    if((v+u+36)%6==0) c=INK;
                }
                if(v<=-30 || (v>=-17 && v<=-13) || v>=-10)
                    c=u<=-2 ? 0xffe074 : u<1 ? 0xf7a322 : 0xaf5715;
                if(v==-30 || v==-17 || v==-13 || v==-10 || a>=3 || v==-34) c=INK;
            }
            if(a<=14 && b<=(a>=10 ? 8 : 7)) {
                c=v>=4 ? 0xc9c6c4 : v>=0 ? 0x777483 : v>=-4 ? 0x504a5e : 0x343044;
                if(a>=10) c=v>=4 ? 0xfffaec : v>=1 ? 0xadabba : v>=-5 ? 0x7b778e : 0x413751;
                if((a>=6 && a<=8) || (a<6 && v>=4))
                    c=v>=5 ? 0xffe77a : v>=0 ? 0xffb22c : 0xbe5115;
                if(a==9 || a==14 || b==(a>=10 ? 8 : 7) || (a==13 && b>=7)) c=INK;
                if(a<=4 && b<=4 && a+b<=7) c=INK;
                if(a<=3 && b<=3 && a+b<=5) c=v>=2 ? 0xc8fffa : v>=0 ? 0x35eee9 : 0x1896a5;
                if(a<=1 && b<=1) c=0xdbfffb;
            }
            if(c!=-1) sprite.setRGB(x,y,0xff000000|c);
        }
        write(sprite,"item/hammer");
    }

    private static void coating(BufferedImage tile,Finish f,boolean frame) {
        int base=frame ? f.shadow : f.paint;
        int[] patches=new int[256];
        for(int i=0;i<patches.length;i++) patches[i]=noise.nextInt(21)-10;
        for(int y=0;y<64;y++) {
            int brush=noise.nextInt(7)-3+(30-y)/4;
            for(int x=0;x<64;x++) {
                int finish=brush+patches[(y/4)*16+x/4]+noise.nextInt(5)-2;
                int c=shade(base,finish);
                if(y<3 || x<2) c=shade(base,27+finish/2);
                if(y==0 || x==0) c=frame ? f.paint : f.edge;
                if(y>=60 || x>=62) c=shade(base,-35+finish/2);
                if(y==63 || x==63) c=shade(base,-62);
                tile.setRGB(x,y,c);
            }
        }
        for(int i=0;i<40;i++) {
            int x=2+noise.nextInt(52),y=2+noise.nextInt(56);
            int count=1+noise.nextInt(9);
            int c=shade(tile.getRGB(x,y)&0xffffff,noise.nextBoolean() ? 17 : -18);
            for(int j=0;j<count;j++) tile.setRGB(x+j,y,c);
        }
        for(int i=0;i<15;i++) {
            int x=1+noise.nextInt(56),y=(noise.nextBoolean() ? 0 : 56)+noise.nextInt(5);
            int count=1+noise.nextInt(5);
            for(int j=0;j<count;j++) {
                tile.setRGB(x+j,y,shade(f.shadow,-23));
                tile.setRGB(x+j,y+1,frame ? 0x8a8392 : 0xc4bec0);
            }
        }
    }

    public static void main(String[] args) throws IOException {
        var rig=ImageIO.read(new File(ROOT+"rig.png"));
        if(rig.getWidth()!=256 || rig.getHeight()!=128) throw new IOException("Expected 4 x 2 original tiles");
        var atlas=new BufferedImage(256,256,BufferedImage.TYPE_INT_RGB);
        atlas.setRGB(0,0,256,128,rig.getRGB(0,0,256,128,null,0,256),0,256);
        for(int i=0;i<TIERS.length;i++) {
            core(TIERS[i]);
            coating(atlas.getSubimage(i*64,128,64,64),TIERS[i],false);
            coating(atlas.getSubimage(i*64,192,64,64),TIERS[i],true);
        }
        write(atlas,"variants");
        hammer();
    }
}
