import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

/** Hand-drawn 32px workshop badges. Run with java tools/ModuleIcons.java. */
class ModuleIcons {
    static final int INK=0x171721,IRON=0x657185,ST=0x354055,HI=0xdaf0f5,GOLD=0xffb329,BRASS=0xb5631e;
    static final String[] names={"turbine","economizer","armor","separator","fortune","silk",
        "pump","chest_2","chest_3","chest_5","side_drill"};
    static BufferedImage img;
    static Graphics2D g;
    static void box(int x,int y,int w,int h,int c){g.setColor(new Color(c));g.fillRect(x,y,w,h);}
    static void oval(int x,int y,int w,int c){g.setColor(new Color(c));g.fillOval(x,y,w,w);}
    static void shape(int c,int... a){
        Polygon p=new Polygon();
        for(int i=0;i<a.length;i+=2)p.addPoint(a[i],a[i+1]);
        g.setColor(new Color(c)); g.fillPolygon(p);
    }
    static void draw(int i){
        shape(INK,1,8,7,2,25,2,31,8,31,25,26,30,6,30,1,25);
        shape(IRON,3,9,8,4,24,4,29,9,29,23,24,28,8,28,3,23);
        box(7,5,18,22,ST);box(4,9,24,14,ST);box(6,23,20,3,INK);
        box(8,3,16,2,HI);box(3,10,2,12,0xa5bdce); box(8,27,16,2,BRASS);
        for(int x:new int[]{5,24}) for(int y:new int[]{6,23}){box(x,y,3,3,INK);box(x,y,2,2,GOLD);}
        switch(i){
            case 0 -> {
                oval(5,5,23,INK);oval(6,6,20,0x1a818f);oval(7,7,18,0x122539);
                for(int j=0;j<6;j++){
                    shape(0x1c99a9,15,16,10,11,12,9,17,8,18,11,16,14);
                    shape(0x6df6ff,11,11,12,9,17,8,17,10,13,12);
                    g.rotate(Math.PI/3,16,16);
                }
                oval(12,12,8,INK);oval(13,13,6,GOLD);box(14,14,3,2,HI);
            }
            case 1 -> {
                for(int x:new int[]{6,19}){
                    box(x,8,7,16,INK);box(x+1,7,5,18,BRASS);
                    for(int y=9;y<24;y+=3){box(x,y,7,2,0xee8741);box(x+1,y,3,1,0xffdda0);}
                }
                box(11,5,10,22,INK); box(13,7,6,17,0x1b5b49);
                for(int y=11;y<=21;y+=4)box(13,y,6,3,0x6bf782);
                box(14,9,1,14,HI);box(13,24,6,1,GOLD);
            }
            case 2 -> {
                shape(INK,5,9,16,4,27,9,25,21,16,28,7,21);
                shape(0x80aac6,7,10,16,6,25,10,23,20,16,25,9,20);
                shape(HI,7,10,16,6,25,10,25,12,16,9,7,12);
                shape(0x405579,16,9,25,12,23,20,16,25);
                box(8,14,16,5,INK);
                for(int x=8;x<22;x+=6)shape(GOLD,x,19,x+3,14,x+6,14,x+3,19);
            }
            case 3 -> {
                box(6,6,20,15,INK);box(7,8,8,14,0xc52835);box(17,8,8,14,0x235acf);
                box(7,7,18,7,0xc63931);box(9,8,14,2,0xff8c74);box(17,11,8,3,0x477ffe);
                box(9,10,2,8,0xff594a);box(19,14,2,5,0x7ec3ff);box(14,14,4,8,ST);
                for(int x:new int[]{7,17}){box(x,20,8,4,HI);box(x,23,8,2,IRON);}
                box(14,25,4,2,GOLD);
            }
            case 4,5 -> {
                int c=i==4?0x28e4e5:0xd286ff,edge=i==4?0x168a9c:0x7142bd;
                box(8,6,16,5,INK);box(9,7,14,2,GOLD);box(11,10,10,3,IRON);
                if(i==4) {
                    shape(INK,4,15,10,11,22,11,28,15,16,28);
                    shape(c,6,16,11,12,21,12,26,16,16,26);
                    shape(edge,6,16,26,16,16,26);
                    shape(c,12,16,20,16,16,26);
                    shape(HI,12,16,16,12,20,16);
                    box(10,13,2,2,HI);
                } else {
                    shape(INK,7,11,25,11,16,29);
                    shape(edge,9,12,23,12,16,27);
                    shape(c,10,12,16,12,16,26);
                    shape(HI,14,12,16,12,16,22);
                    for(int x:new int[]{7,24}) {box(x,16,1,7,c);box(x-2,19,5,1,HI);}
                }
            }
            case 6 -> {
                // Shared manifold, opposite intake colours and an insulated outlet.
                box(6,7,20,6,INK);box(7,8,18,3,IRON);box(8,8,16,1,HI);
                box(12,4,8,9,INK);box(13,5,6,7,BRASS);box(12,5,8,2,GOLD);box(13,5,3,1,HI);
                for(int s:new int[]{-1,1}) {
                    int x=16+s*5;
                    int lit=s<0 ? 0x60efff : 0xffd44c,mid=s<0 ? 0x239de6 : 0xff7620,low=s<0 ? 0x164ea6 : 0xbf3416;
                    shape(INK,x,9,x+6,18,x+6,23,x+3,26,x-3,26,x-6,23,x-6,18);
                    shape(mid,x,12,x+5,19,x+5,22,x+2,25,x-2,25,x-5,22,x-5,19);
                    shape(low,x+4,18,x+5,19,x+5,22,x+2,25,x-2,25,x-4,23,x+1,23,x+4,21);
                    shape(lit,x,13,x,17,x-2,19,x-2,22,x-4,21,x-4,19);
                    box(x-3,19,2,2,HI);
                }
            }
            case 7,8,9 -> {
                int trim=i==7 ? 0x92cdef : i==8 ? 0xffc749 : 0xd29bff;
                int shadow=i==7 ? 0x386e91 : i==8 ? BRASS : 0x7536ae;
                box(5,7,22,19,INK); box(6,8,20,16,shadow);
                box(6,8,20,4,trim);box(7,8,18,1,HI);box(6,12,20,2,INK);
                box(13,10,6,5,INK);box(14,10,4,4,HI);box(15,12,2,2,IRON);
                box(8,14,16,11,INK);
                for(int x:new int[]{6,24}) {box(x,14,2,9,trim);box(x,22,2,2,IRON);}
                // Two-pixel strokes remain legible at Minecraft's 16px inventory size.
                for(int x:new int[]{10,14}) for(int y:new int[]{17,21}) box(x,y,2,2,trim);
                box(12,19,2,2,trim);
                for(int y=15;y<=23;y+=4) box(17,y,6,2,trim);
                box(i==9 ? 17 : 21,17,2,2,trim);
                box(i==7 ? 17 : 21,21,2,2,trim);
            }
            case 10 -> {
                // Left-facing auger with a stepped steel flute, brass collar and teal drive.
                box(18,7,10,18,INK);box(19,9,8,14,0x14636b);
                box(20,9,6,4,0x2cd5ca);box(21,9,4,1,HI);
                box(21,14,6,4,INK);box(21,15,4,2,0x91fcf1);
                box(20,19,6,2,0x199eab);
                box(14,6,7,20,INK);box(16,8,4,16,BRASS);
                box(16,9,4,11,GOLD);box(16,10,4,2,0xffeda7);
                shape(INK,2,15,15,7,17,7,17,25,15,25,2,17);
                shape(0x7492ae,4,16,15,10,15,22);
                shape(HI,4,16,15,10,15,16);
                for(int x:new int[]{8,12}){
                    int y=x==8 ? 13 : 11;
                    shape(ST,x,y,x+2,y-1,x+5,32-y+1,x+3,32-y);
                    box(x,y,2,2,0x94bbc8);
                }
                box(4,15,3,2,HI);
            }
        }
    }
    public static void main(String[] args) throws Exception {
        for(int i=0;i<names.length;i++){
            if(args.length!=0 && !java.util.Arrays.asList(args).contains(names[i])) continue;
            img=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
            g=img.createGraphics();draw(i);g.dispose();
            ImageIO.write(img,"png",new File("src/main/resources/assets/titan/textures/item/"+names[i]+".png"));
        }
    }
}
