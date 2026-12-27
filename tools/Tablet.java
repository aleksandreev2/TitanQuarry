import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Rebuild the Titan field terminal with java tools/Tablet.java. Units are thousandths of a block. */
class Tablet {
    static final Path ROOT=Path.of("src/main/resources/assets/titan");
    static final Path MODEL=ROOT.resolve("models/item");
    static final Path TEX=ROOT.resolve("textures/item");
    static final int INK=0x141321,RUBBER=0x272835,IRON=0x485263,STEEL=0x8495a1,
            CHROME=0xd3e6e5,GOLD=0xffb324,BRASS=0xb85417,LIP=0xffdb69,
            AQUA=0x5cfff4,AMBER=0xff8020,ALERT=0xe14532,SCREEN=-1;
    static final StringBuilder points=new StringBuilder();
    static final Map<Integer,StringBuilder> faces=new LinkedHashMap<>();
    static int count;

    static int point(int x,int y,int z) {
        points.append("v ").append((x+500)/1000f).append(' ').append((y+500)/1000f).append(' ')
              .append((z+500)/1000f).append('\n');
        return ++count;
    }
    static void quad(int paint,int a,int b,int c,int d) {
        faces.computeIfAbsent(paint,key->new StringBuilder()).append("f ").append(a).append("/1 ")
                .append(b).append("/2 ").append(c).append("/3 ").append(d).append("/4\n");
    }
    static void cap(int start,int paint,boolean front) {
        for(int[] f:new int[][]{{0,1,2,7},{7,2,3,6},{6,3,4,5}})
            if(front) quad(paint,start+f[0],start+f[1],start+f[2],start+f[3]);
            else quad(paint,start+f[3],start+f[2],start+f[1],start+f[0]);
    }
    // A closed clipped-corner solid with a separate, light-catching bevel.
    static void plate(int x,int y,int z,int w,int h,int depth,int cut,int bevel,int face,int rim,int side) {
        int a=w/2,b=h/2,base=count+1;
        if(cut<=0 || a<=cut || b<=cut || bevel>=depth) throw new IllegalArgumentException();
        int layers=bevel>0?3:2;
        for(int i=0;i<layers;i++) {
            int inset=i==2 ? bevel : 0;
            int s=a-inset,t=b-inset,k=Math.max(1,cut-inset/2);
            int d=z+(i==0 ? -depth : i==1 ? -bevel : 0);
            point(x-s+k,y-t,d); point(x+s-k,y-t,d);
            point(x+s,y-t+k,d); point(x+s,y+t-k,d);
            point(x+s-k,y+t,d); point(x-s+k,y+t,d);
            point(x-s,y+t-k,d); point(x-s,y-t+k,d);
            if(i==0) continue;
            int offset=base+(i-1)*8;
            for(int j=0;j<8;j++) {
                int p=offset+j,q=offset+(j+1)%8;
                quad(i==1 ? side : rim,p,q,q+8,p+8);
            }
        }
        cap(base,side,false);
        cap(base+8*(layers-1),face,true);
    }
    static void block(int x,int y,int z,int w,int h,int d,int paint) {
        int a=w/2,b=h/2,i=count+1;
        for(int c:new int[]{z-d,z}) {
            point(x-a,y-b,c); point(x+a,y-b,c); point(x+a,y+b,c); point(x-a,y+b,c);
        }
        quad(paint,i+3,i+2,i+1,i);
        quad(paint,i+4,i+5,i+6,i+7);
        for(int j=0;j<4;j++) {
            int p=i+j,q=i+(j+1)%4;
            quad(paint,p,q,q+4,p+4);
        }
    }
    static void bolt(int x,int y,int z) {
        plate(x,y,z,28,28,9,8,2,STEEL,CHROME,INK);
        block(x,y,z+1,14,5,2,RUBBER);
    }
    static void body() {
        // Sealed magnesium frame and two layers of black rubber around the display.
        plate(0,0,46,860,610,100,58,12,IRON,STEEL,RUBBER);
        plate(0,0,61,840,586,31,45,8,IRON,CHROME,INK);
        plate(0,0,75,808,556,24,34,8,RUBBER,STEEL,INK);
        plate(-38,-3,84,660,454,17,21,6,STEEL,IRON,INK);
        plate(-38,-3,90,648,438,12,14,4,INK,RUBBER,INK);
        int a=point(-344,-207,91),b=point(268,-207,91),c=point(268,201,91),d=point(-344,201,91);
        quad(SCREEN,a,b,c,d);
        // Rubber side grips have clear finger openings. Recessed bands wrap all the way round.
        for(int s:new int[]{-1,1}) {
            int x=s*538;
            plate(x,0,49,78,432,98,22,8,IRON,STEEL,RUBBER);
            for(int j=-3;j<=3;j++) block(x,j*39,56,86,23,112,INK);
            for(int t:new int[]{-1,1}) {
                plate(s*466,t*211,59,218,78,122,23,9,IRON,STEEL,INK);
                plate(x,t*173,65,92,49,124,9,4,BRASS,GOLD,BRASS);
                // Wraparound corner bumpers with inset screws and black relief grooves.
                plate(s*368,t*260,99,162,114,172,32,10,GOLD,LIP,BRASS);
                plate(s*409,t*163,97,70,111,164,19,6,GOLD,LIP,BRASS);
                bolt(s*388,t*254,106);
                for(int i=0;i<3;i++) block(s*(329+i*15),t*285,101,8,22,4,BRASS);
            }
        }
        // Guarded navigation pad, brass crown and raised indicator keys.
        plate(336,-12,89,84,318,26,18,4,IRON,STEEL,INK);
        for(int i=0;i<3;i++) {
            plate(336,99-i*59,103,61,41,20,8,3,i==0 ? AQUA : i==1 ? GOLD : ALERT,CHROME,INK);
            block(336,99-i*59,105,26,5,3,INK);
            if(i==0) block(336,99,106,5,24,4,INK);
        }
        plate(336,-106,105,72,72,19,21,6,INK,STEEL,INK);
        plate(336,-106,115,47,47,15,14,3,GOLD,LIP,BRASS);
        for(int i=-3;i<=3;i++) block(i*24,249,80,13,26,12,INK);
        for(int i=0;i<3;i++) block(162+i*31,249,81,19,12,12,i==0?AQUA:i==1?AMBER:STEEL);
        block(-205,248,79,93,16,9,INK);
        block(-235,248,84,19,10,9,AQUA);
        block(-131,-253,80,201,28,9,INK);
        for(int i=0;i<6;i++) {
            int left=-225+i*31;
            quad(GOLD,point(left,-264,82),point(left+15,-264,82),
                point(left+28,-242,82),point(left+13,-242,82));
        }
        for(int x:new int[]{-265,260}) for(int y:new int[]{-249,248}) bolt(x,y,81);
        block(136,-251,80,179,22,9,INK);
        for(int i=0;i<7;i++) block(67+i*21,-251,83,9,12,5,STEEL);
        // External whip antenna, two sealed function keys and a serviceable back cover.
        plate(-239,348,18,43,136,38,13,4,RUBBER,IRON,INK);
        block(-239,321,31,60,59,62,STEEL);
        block(-239,339,33,62,12,66,GOLD);
        for(int x:new int[]{84,183}) block(x,313,24,81,24,56,x==84?AMBER:STEEL);
        plate(0,0,-46,718,538,28,57,6,IRON,STEEL,IRON);
        plate(0,0,-70,604,397,28,36,7,INK,STEEL,RUBBER);
        plate(0,0,-91,242,242,18,65,5,STEEL,IRON,INK);
        plate(0,0,-107,222,222,6,62,3,STEEL,STEEL,BRASS);
        plate(0,0,-110,209,209,6,58,3,STEEL,STEEL,INK);
        block(0,50,-105,168,38,17,GOLD);
        block(0,-16,-105,46,119,17,GOLD);
        for(int s:new int[]{-1,1}) {
            for(int i=-3;i<=3;i++) block(s*213,i*34,-95,92,16,10,STEEL);
            for(int t:new int[]{-1,1}) {
                block(s*213,t*218,-68,140,36,18,BRASS);
                block(s*213,t*221,-85,125,20,6,GOLD);
                plate(s*317,t*217,-68,34,34,13,9,3,IRON,STEEL,INK);
                block(s*317,t*217,-79,16,6,5,STEEL);
            }
        }
    }
    static BufferedImage canvas;
    static void pixel(int x,int y,int color) { canvas.setRGB(x,y,0xff000000|color); }
    static void rect(int x,int y,int w,int h,int color) {
        for(int j=0;j<h;j++) for(int i=0;i<w;i++) pixel(x+i,y+j,color);
    }
    static void line(int x,int y,int a,int b,int color) {
        int n=Math.max(Math.abs(a-x),Math.abs(b-y));
        for(int i=0;i<=n;i++) {
            float t=i/(float)Math.max(n,1);
            pixel(x+Math.round((a-x)*t),y+Math.round((b-y)*t),color);
        }
    }
    static void emblem(int x,int y,int color) {
        rect(x,y,9,2,color);
        rect(x+3,y+1,3,7,color);
    }
    static void display() throws IOException {
        canvas=new BufferedImage(192,128,BufferedImage.TYPE_INT_RGB);
        int sky=0x062535,blue=0x13acae,cyan=0x52ffed,ice=0xdeffff,deep=0x0b4654;
        rect(0,0,192,128,0x04151e);
        rect(2,2,188,13,0x0d4351);
        rect(2,2,18,13,GOLD);
        emblem(7,5,INK);
        // Five-pixel Cyrillic foundry lettering.
        int[] text={31,4,4,4,4,17,19,21,25,17,31,4,4,4,4,14,17,31,17,17,17,17,31,17,17};
        for(int i=0;i<text.length;i++) for(int x=0;x<5;x++) if((text[i]&(16>>x))!=0)
            rect(25+(i/5)*12+x*2,4+i%5*2,2,2,ice);
        for(int i=0;i<4;i++) rect(144+i*4,11-2*i,3,2*i+2,cyan);
        rect(165,4,19,9,ice); rect(166,5,17,7,INK); rect(184,6,2,5,ice);
        for(int i=0;i<4;i++) rect(167+i*4,6,3,5,0x9aff78);
        rect(2,17,136,98,sky);
        for(int x=6;x<138;x+=8) line(x,18,x,114,0x0b3644);
        for(int y=19;y<115;y+=8) line(3,y,136,y,0x0b3644);
        for(int x:new int[]{5,134}) for(int y:new int[]{20,111}) {
            line(x,y,x+(x==5?8:-8),y,blue);
            line(x,y,x,y+(y==20?8:-8),blue);
        }
        // A cutaway into the pit. Receding depth contours are dimmer than the rim.
        for(int x=14;x<=126;x++) {
            int rise=Math.abs(x-70)/2;
            line(x,24+rise,x,108-rise,x<70 ? 0x083940 : 0x062d3d);
        }
        for(int layer=0;layer<5;layer++) {
            int y=52+layer*7;
            int color=layer==0?ice:layer==4?blue:0x116e7b;
            line(14,y,70,y-28,color); line(70,y-28,126,y,color);
            line(14,y,70,y+28,color); line(70,y+28,126,y,color);
        }
        for(int x=14;x<=126;x+=14) {
            int y=80-Math.abs(x-70)/2;
            line(x,y,x,y+28,(x-14)%56==0 ? cyan : 0x119197);
            if(x!=14 && x!=126) line(x,24+Math.abs(x-70)/2,x,52+Math.abs(x-70)/2,0x126979);
        }
        for(int k=0;k<3;k++) {
            line(14,52-k,70,24-k,cyan); line(70,24-k,126,52-k,cyan);
            line(14,52+k,70,80+k,cyan); line(70,80+k,126,52+k,cyan);
        }
        for(int[] p:new int[][]{{14,52},{70,24},{126,52},{70,80}}) {
            rect(p[0]-4,p[1]-4,9,9,INK); rect(p[0]-3,p[1]-3,7,7,GOLD);
            rect(p[0]-2,p[1]-2,5,2,0xffffbd);
        }
        // Lattice crane, hoist, cutting helix and contact sparks.
        for(int x:new int[]{42,98}) {
            int y=x==42?25:53;
            rect(x-2,y,5,14,BRASS);rect(x-1,y,2,14,LIP);
        }
        for(int y=-2;y<=5;y++) line(41,25+y,99,54+y,INK);
        for(int x=42;x<98;x+=8) {
            int y=25+(x-42)/2;
            line(x,y+4,x+4,y,GOLD);line(x+4,y,x+8,y+8,GOLD);
        }
        line(41,23,99,52,LIP); line(41,29,99,58,GOLD);
        rect(59,32,23,19,INK);rect(61,33,19,16,GOLD);
        rect(63,30,15,5,LIP); rect(64,37,13,8,0x814318);
        for(int i=0;i<4;i++) rect(65+3*i,38,2,6,INK);
        rect(66,49,9,13,0x125967); rect(69,49,3,13,ice);
        rect(63,59,15,7,BRASS); rect(64,59,13,4,LIP);
        for(int i=0;i<24;i++) {
            int w=Math.min(5,(25-i)/2);
            rect(70-w,66+i,w*2+1,1,0x116373);
            line(70-w,66+i,70,66+i,blue);
            for(int j=-w;j<=w;j++) if((i+(j+5)/2)%6<2) pixel(70+j,66+i,ice);
        }
        line(63,94,77,94,AMBER);rect(68,89,5,5,LIP);
        for(int s:new int[]{-1,1}) {
            line(70+s*6,91,70+s*12,88,GOLD);
            line(70+s*8,94,70+s*16,94,AMBER);
        }
        // Live-panel visual language, with no hard-coded gameplay readings.
        for(int i=0;i<3;i++) {
            int top=17+33*i;
            int accent=i==1 ? GOLD : cyan;
            rect(141,top,49,31,0x0a3540);
            rect(144,top+3,4,4,accent);
            rect(151,top+4,18,2,0x52858b);
            rect(175,top+4,11,2,0x52858b);
            for(int j=0;j<9;j++) {
                int v=4+(int)(12*Math.abs(Math.sin(j*.39+2*i)));
                rect(145+5*j,top+27-v,3,v,accent);
            }
        }
        for(int i=0;i<23;i++) rect(3+8*i,118,6,5,i<5 ? GOLD : i%3==0 ? blue:deep);
        for(int y=0;y<128;y+=3) for(int x=0;x<192;x++) {
            int c=canvas.getRGB(x,y);
            pixel(x,y,(c&0xfcfcfc)-((c&0xf8f8f8)>>>3));
        }
        ImageIO.write(canvas,"png",TEX.resolve("tablet_screen.png").toFile());
    }
    static void icon() throws IOException {
        canvas=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
        rect(6,1,4,7,INK);rect(7,2,2,4,STEEL);
        rect(4,6,24,21,INK);
        rect(5,7,22,19,IRON);rect(6,7,20,1,CHROME);
        for(int s:new int[]{0,1}) {
            rect(s*30,9,2,15,INK);
            rect(s*30,11,1,10,STEEL);
            for(int y:new int[]{8,21}) {
                rect(s*26,y,6,4,INK);rect(s*26+1,y+1,5,2,STEEL);
                int x=s*19+4;
                rect(x,y-1,5,5,BRASS);rect(x,y-1,5,3,GOLD);
                rect(x+1,y-1,3,1,LIP);
            }
        }
        rect(6,9,18,15,INK);rect(7,10,16,13,0x064047);
        rect(8,11,14,2,AQUA);rect(8,11,2,9,0x19aeae);
        rect(20,11,2,9,0x19aeae);
        rect(12,12,6,5,GOLD);rect(13,12,4,1,LIP);
        rect(14,17,2,4,CHROME);rect(13,18,4,1,STEEL);
        rect(11,21,8,1,AQUA);rect(14,20,2,2,GOLD);
        rect(25,13,2,2,AQUA);rect(25,16,2,2,ALERT);
        rect(25,19,2,2,GOLD);
        ImageIO.write(canvas,"png",TEX.resolve("tablet.png").toFile());
    }
    static void saveMesh() throws IOException {
        StringBuilder obj=new StringBuilder("mtllib tablet.mtl\no Titan_Terminal\nvt 0 0\nvt 1 0\nvt 1 1\nvt 0 1\n").append(points);
        try(var mtl=Files.newBufferedWriter(MODEL.resolve("tablet.mtl"))) {
            for(var entry:faces.entrySet()) {
                int color=entry.getKey();
                String id=color==SCREEN ? "display" : "metal_"+Integer.toHexString(color);
                obj.append("usemtl ").append(id).append('\n').append(entry.getValue());
                mtl.write("newmtl "+id+"\n");
                if(color==SCREEN) mtl.write("Ka 1 1 1\nKd 1 1 1\nmap_Kd #screen\n\n");
                else {
                    mtl.write(color==AQUA || color==AMBER ? "Ka 1 1 1\n" : "Ka 0 0 0\n");
                    mtl.write(String.format(Locale.ROOT,"Kd %.5f %.5f %.5f%nmap_Kd #skin%n%n",
                            (color>>16)/255.,(color>>8&255)/255.,(color&255)/255.));
                }
            }
        }
        Files.writeString(MODEL.resolve("tablet.obj"),obj);
    }
    public static void main(String[] args) throws IOException {
        body();
        saveMesh();
        display();
        icon();
    }
}
