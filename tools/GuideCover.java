import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Original bound-book atlas for the inventory guide's 3D model. Run java tools/GuideCover.java. */
class GuideCover {
    static final BufferedImage atlas=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
    static final int INK=0x251d31, OXIDE=0x6f321b, HONEY=0xffb21c, GOLD=0xffda56, EDGE=0xffedaa,
        CORAL=0xe4660f, STEEL=0x413b52, RIM=0x73768f, GLINT=0xbbdae5, CLOTH=0x087388, AQUA=0x29d2c9;
    static void fill(int x,int y,int w,int h,int color) {
        for(int i=x;i<x+w;i++) for(int j=y;j<y+h;j++) atlas.setRGB(i,j,color|0xff000000);
    }
    public static void main(String[] args) throws Exception {
        fill(0,0,64,64,INK);
        // Hammered amber leather, inset border and metal guards on the opening edge.
        var grain=new java.util.Random(612);
        for(int i=0;i<2;i++) {
            int x=32*i;
            fill(x,0,24,30,OXIDE);
            fill(x,0,24,1,EDGE);
            fill(x+1,1,22,27,HONEY);
            for(int y=2;y<28;y++) for(int u=2;u<23;u++) {
                int d=(y+u/3)*2+grain.nextInt(14);
                fill(x+u,y,1,1,0xffc926-(d<<8)-(d/3));
            }
            fill(x+2,2,20,25,CORAL);
            fill(x+3,3,18,23,EDGE);
            fill(x+3,4,18,22,0xffaf19);
            for(int y:new int[]{0,24}) {
                fill(x+18,y,6,6,OXIDE); fill(x+17,y,7,5,INK);
                fill(x+18,y,6,4,STEEL); fill(x+18,y,6,1,RIM);
                fill(x+21,y+1,2,2,INK); fill(x+21,y+1,2,1,GLINT);
            }
            for(int y=2;y<=26;y+=2) fill(x+1,y,1,1,OXIDE);
            for(int u=5;u<=19;u++) fill(x+u,24,1,1,(u%4<2)?STEEL:EDGE);
        }
        // Embossed T with a hard shadow and worn top edge.
        fill(5,8,14,5,OXIDE); fill(10,12,5,10,OXIDE);
        fill(5,7,14,5,INK); fill(10,12,5,9,INK);
        fill(6,7,12,1,RIM); fill(6,8,12,3,STEEL);
        fill(11,11,3,9,STEEL); fill(11,11,1,8,RIM);
        fill(6,7,3,1,GLINT); fill(11,18,3,1,AQUA);
        // Steel binding, folded paper edges, brass hinge, woven bookmark and latch.
        for(int x=0;x<8;x++) {
            int c=new int[]{INK,STEEL,RIM,GLINT,RIM,STEEL,STEEL,INK}[x];
            fill(x,32,1,30,c);
            for(int y:new int[]{34,55}) {
                fill(x,y,1,5,OXIDE); fill(x,y,1,3,x<4?GOLD:HONEY); fill(x,y,1,1,EDGE);
            }
        }
        for(int y=0;y<8;y++) for(int x=0;x<30;x++)
            fill(10+x,32+y,1,1,new int[]{0xca9052,0xffe8b6,0xf6d38b,0xfef2d4,0xffe8ba,0xeece91,0xffefc2,0xb67443}[y]-(grain.nextInt(3)*0x040604));
        fill(10,42,30,2,CORAL); fill(10,42,30,1,HONEY);
        fill(10,46,5,10,CLOTH); fill(11,46,2,10,AQUA); fill(13,46,1,10,0x079ca3);
        fill(16,46,6,5,INK); fill(16,46,6,1,RIM); fill(17,47,5,3,STEEL);
        fill(18,47,2,2,GLINT); fill(18,48,2,1,RIM);
        ImageIO.write(atlas,"png",new File("src/main/resources/assets/titan/textures/item/guide_cover.png"));
    }
}
