import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/** Pixel materials for the block model and tintable metal on the moving assembly. */
class Textures {
    static final BufferedImage img=new BufferedImage(32,32,BufferedImage.TYPE_INT_RGB);
    static final Random rng=new Random(9238);
    static void rect(int x,int y,int w,int h,int rgb,int grain) {
        for (int row=y;row<y+h;row++) for (int col=x;col<x+w;col++) {
            int d=rng.nextInt(2*grain+1)-grain;
            img.setRGB(col,row,rgb+d*0x010101);
        }
    }
    static void bevel(int x,int y,int w,int h,int body,int top,int bottom) {
        rect(x,y,w,h,bottom,0);
        rect(x,y,w-1,h-1,top,0);
        rect(x+1,y+1,w-2,h-2,body,3);
    }
    static void save(String name) throws Exception {
        File f=new File("src/main/resources/assets/titan/textures/"+name+".png");
        f.getParentFile().mkdirs();
        ImageIO.write(img,"png",f);
    }
    static int clamp(int c) { return Math.min(255,Math.max(0,c)); }
    static int tint(int rgb,int offset) {
        return clamp((rgb>>16)+offset)<<16 | clamp((rgb>>8&255)+offset)<<8 | clamp((rgb&255)+offset);
    }
    /** Two rows of 64px tiles. The U axis follows the long side of a rolled beam. */
    static void metals() throws Exception {
        var atlas=new BufferedImage(256,128,BufferedImage.TYPE_INT_RGB);
        var rand=new Random(42180);
        int[] base={0x847c83,0xffb51a,0xc8c3c0,0x4a4651,0xc97618,0x706974,0x221f29,0xffefae};
        for(int i=0;i<8;i++) {
            var tile=atlas.getSubimage(i%4*64,i/4*64,64,64);
            int[] patches=new int[16*16];
            for(int j=0;j<patches.length;j++) patches[j]=rand.nextInt(23)-11;
            for(int y=0;y<64;y++) {
                int grain=rand.nextInt(9)-4;
                for(int x=0;x<64;x++) {
                    int band=patches[y/4*16+x/4];
                    int wear=grain+rand.nextInt(7)-3+band+(30-y)/4;
                    if(i==2) { // Rolled chrome, narrow highlight beside the reflected dark band.
                        int[] strip={-32,-8,7,18,34,55,33,5,-16,-48,-54,-41,-16,11,21,-24};
                        wear=strip[y/4]+grain+band/3;
                    } else if(i==5) {
                        wear+=rand.nextInt(15)-7;
                    } else if(i==6) {
                        wear=band/3+((x+y/3)%8<2 ? -8 : 2)+(y<12 ? 7 : 0);
                    } else if(i==7) {
                        int edge=Math.min(Math.min(x,63-x),Math.min(y,63-y));
                        tile.setRGB(x,y,edge<4 ? 0xff9918 : edge<9 ? 0xffc13a :
                            edge>16 && (x/8+y/8)%3!=1 ? 0xfffdeb : tint(base[i],band));
                        continue;
                    }
                    int c=tint(base[i],wear);
                    if(i<6) {
                        if(y==0 || x==0) c=tint(base[i],62+grain);
                        else if(y<3 || x<2) c=tint(base[i],29+band);
                        if(x>=62 || y>=60) c=tint(base[i],-33+grain);
                        if(x==63 || y==63) c=tint(base[i],-64);
                    }
                    tile.setRGB(x,y,c);
                }
            }
            if(i>=6) continue;
            for(int j=0;j<54;j++) {
                int x=rand.nextInt(53)+2,y=rand.nextInt(57)+3;
                int length=rand.nextInt(8)+1;
                int stroke=tint(tile.getRGB(x,y)&0xffffff,rand.nextBoolean() ? 14 : -16);
                for(int p=0;p<length;p++) tile.setRGB(x+p,y,stroke);
            }
            if(i==2) continue;
            // Abrasion is concentrated at the lips, with a dark primer and bare metal centre.
            for(int j=0;j<16;j++) {
                int x=rand.nextInt(57)+1, y=rand.nextBoolean() ? rand.nextInt(5) : 57+rand.nextInt(5);
                int length=rand.nextInt(5)+1;
                for(int p=0;p<length;p++) {
                    tile.setRGB(x+p,y,i==1 || i==4 ? 0x975623 : tint(base[i],-36));
                    tile.setRGB(x+p,y+1,i==1 || i==4 ? 0xb5a99b : tint(base[i],53));
                }
            }
        }
        ImageIO.write(atlas,"png",new File("src/main/resources/assets/titan/textures/rig.png"));
    }
    public static void main(String[] args) throws Exception {
        for (String face:new String[]{"front","side","cap"}) {
            bevel(0,0,32,32,0x45434b,0x948b90,0x191b26);
            bevel(2,2,28,28,0x585660,0x78737a,0x282733);
            for (int x:new int[]{0,26}) for (int y:new int[]{0,26}) {
                bevel(x,y,6,6,0xe6981d,0xffd45d,0x8e4a1c);
                bevel(x+2,y+2,2,2,0x827364,0xcd9244,0x784721);
            }
            if (face.equals("front")) {
                bevel(4,7,24,18,0x22202a,0x17161f,0x908690);
                bevel(6,9,20,6,0x0b595e,0x373e46,0x56535c);
                for (int i=0;i<5;i++) {
                    rect(7+i*4,10,2,4,0x31edee,4);
                    rect(7+i*4,10,2,1,0x9fffff,0);
                }
                int[] lamps={0x8dec31,0xffb627,0xff523d};
                for (int j=0;j<3;j++) {
                    bevel(6+j*7,17,6,6,0x15151c,0x524955,0x15141e);
                    rect(7+j*7,18,4,4,lamps[j],0);
                    rect(8+j*7,19,2,2,0xfff5bc,0);
                }
            } else if (face.equals("side")) {
                bevel(5,8,22,16,0x393845,0x292832,0x928b90);
                for (int y=10;y<=19;y+=3) {
                    rect(7,y,18,2,0x191923,2);
                    rect(7,y+2,18,1,0x716a71,4);
                }
                rect(10,26,12,2,0x28262b,2);
                for (int x=11;x<23;x+=4) {
                    rect(x,26,2,1,0xf2aa1a,0);
                    rect(x-1,27,2,1,0xf2aa1a,0);
                }
            } else {
                bevel(5,5,22,22,0x53505b,0x2e2a36,0x827c89);
                rect(6,15,20,1,0x36333d,1);
                rect(6,16,20,1,0x766e77,2);
                for (int x:new int[]{8,21}) bevel(x,13,3,6,0xa1978e,0xc9bbaf,0x413d49);
            }
            save("block/"+face);
        }
        metals();
        var glow=new BufferedImage(96,96,BufferedImage.TYPE_INT_RGB);
        for(int x=0;x<96;x++) for(int y=0;y<96;y++) {
            double d=Math.hypot(x-47.5,y-47.5)/47.5;
            double intensity=Math.pow(Math.max(0,1-d*d),3)/(1+6*d*d);
            glow.setRGB(x,y,0x010101*(int)Math.round(255*intensity));
        }
        ImageIO.write(glow,"png",new File("src/main/resources/assets/titan/textures/radiance.png"));
        var foot=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
        for (int x=0;x<64;x++) for (int y=0;y<64;y++) {
            double u=(x-31.5)/31.5, v=(y-31.5)/31.5;
            double edge=Math.pow(Math.abs(u),6)+Math.pow(Math.abs(v),4);
            int a=(int)Math.round(118*Math.pow(Math.max(0,1-edge),3));
            foot.setRGB(x,y,(a<<24)|0x100d1a);
        }
        ImageIO.write(foot,"png",new File("src/main/resources/assets/titan/textures/foot.png"));
    }
}
