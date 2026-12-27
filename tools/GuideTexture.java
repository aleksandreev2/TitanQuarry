import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Run with java tools/GuideTexture.java [--preview]. */
class GuideTexture {
    private static final String[] GUIDE = {
        "................................",
        ".................#######........",
        "..............######WWO##.......",
        "...........######WWWQYO##.......",
        "........######WWWQQWKDO##.......",
        ".....######WWWQQQYYKLQO###......",
        "..######WWWQQQYYYYYYAAAO##......",
        ".####BBBQQQYYYYYYYYLLLAO##......",
        ".##BBKK##QYYYYYYLLL###AO##......",
        ".##BKLL##QYYYLLL######AAO##.....",
        ".##QY+O##QLLL######QQQAAO##.....",
        ".##QY+O##QL########QAAAAO##.....",
        "..##BKLK##L##QQL###AAAAA+O##....",
        "..##BKLK##QQQQAAL###A++++O##....",
        "..##BKLK##QAAAAAL###A++++O##....",
        "...##BKLKK#QAAAAL###+++WKDO##...",
        "...##BKLKK#QAAAAL###+++KLQO##...",
        "...##BKLKK#QAAAAL####+++++O##...",
        "....##BKLKK#QA+++L###++++OOO##..",
        "....##BKLKK#Q++++QQQQOOOODDD##..",
        "....##QY+OO#Q+++++OOODDDDSSS##..",
        ".....##QY+OO#QQOOODDDDSSSQQQ##..",
        ".....##BKLLK#QODDDSS###QQWWW##..",
        ".....##BBKLK##DSSSQ#CTt#WQSS##..",
        "......##BKLK##SQQWW#CTt#SSD###..",
        "......##BBKL##QWWQS#CTt#D###....",
        "......###BBB##QQSSD#CTt###......",
        ".......######SSSDD##CTt#........",
        ".......##KKKKDDD####C#t#........",
        "........#########..#C#t#........",
        "..........###......##.##........",
        "................................"
    };

    private static int color(char pixel) {
        return switch (pixel) {
            case '.' -> 0;
            case '#' -> 0xff221b2c;
            case 'L' -> 0xff3a3448;
            case 'K' -> 0xff5d6076;
            case 'B' -> 0xffa1bfcd;
            case 'W' -> 0xfffffff0;
            case 'Q' -> 0xffffe6a7;
            case 'S' -> 0xffc7925d;
            case 'Y' -> 0xffffd545;
            case 'A' -> 0xffffb921;
            case '+' -> 0xffff9915;
            case 'O' -> 0xffdf6713;
            case 'D' -> 0xff90361c;
            case 'C' -> 0xff78ffff;
            case 'T' -> 0xff05b9c4;
            case 't' -> 0xff057d94;
            default -> throw new IllegalArgumentException("Unknown pixel "+pixel);
        };
    }

    public static void main(String[] args) throws Exception {
        var sprite=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<32;y++) {
            if(GUIDE[y].length()!=32) throw new IllegalStateException("Wrong width at row "+y);
            for(int x=0;x<32;x++) sprite.setRGB(x,y,color(GUIDE[y].charAt(x)));
        }
        File output=new File("src/main/resources/assets/titan/textures/item/field_guide.png");
        output.getParentFile().mkdirs();
        ImageIO.write(sprite,"png",output);
        if(args.length>0 && args[0].equals("--preview")) {
            var large=new BufferedImage(384,384,BufferedImage.TYPE_INT_ARGB);
            for(int y=0;y<384;y++) for(int x=0;x<384;x++)
                large.setRGB(x,y,sprite.getRGB(x/12,y/12));
            File preview=new File(".tools/field-guide-art.png");
            preview.getParentFile().mkdirs();
            ImageIO.write(large,"png",preview);
        }
    }
}
