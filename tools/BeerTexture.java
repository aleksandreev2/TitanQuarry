import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Original 32px inventory sprite. Run with java tools/BeerTexture.java [--preview]. */
class BeerTexture {
    private static final String[] MUG = {
        "................................",
        "........#####...................",
        ".......#######..###.............",
        "...#######WWW######.............",
        "..######WWWWWW######............",
        ".###WWWWWWWWWWWQWW###...........",
        ".##WWWWQWWWWWWQQWWW##...........",
        ".##WWWWQQQWWWWWWWWQQ##..........",
        ".##WWQWWWWWQQWWQQQQQ##..........",
        ".##QQQQWQQQSSQQQQSSQ##..........",
        ".##SSQSSSSS+SQQQSOOS########....",
        ".##W+SQ+YYYYOQQSOODB#########...",
        ".##W+YS+YYYYSQQSOODB##WWWWBB##..",
        ".##B+WW+YY+YYSQSOODB##BBBBBBK##.",
        ".##B+WW+YY+YYQQSOOOB######BBK##.",
        ".##B+WW+YYYYYSS+OYOB##....#BK##.",
        ".##B+WW+YYY++OOOOOOB##....#WK##.",
        ".##B+WW+YY++OOO+OODB##....#WK##.",
        ".##B+WW++++OOOYYOODB##....#BK##.",
        ".##B++++OOOOOOYYOODB##....#BK##.",
        ".##B+OOOQOOOOOOOOODB##..##BBK##.",
        ".##BOWWOOOOOOOO+ODDB#####BBKK##.",
        ".##BOWWOOOO+OOODDDDB##BBBBKK##..",
        ".##BDOOOOOOOOODDDDDK##BBKKK##...",
        ".##BDDDDDDDDDDDDDDKK########....",
        ".##WBKKKKKKKKKKKKKKB######......",
        ".##WWWWWBBBBBBBBBWWB##..........",
        ".##WBBKKKBBBKKKBBWBK##..........",
        ".##KKKKKKKKKKKKKKKKK##..........",
        "..###################...........",
        "...#################............",
        "................................"
    };

    private static int color(char pixel) {
        return switch (pixel) {
            case '.' -> 0;
            case '#' -> 0xff251c2a;
            case 'K' -> 0xff5d6076;
            case 'B' -> 0xffa1bfcd;
            case 'W' -> 0xfffffff0;
            case 'Q' -> 0xffffe6a7;
            case 'S' -> 0xffd19a61;
            case 'Y' -> 0xffffcd38;
            case '+' -> 0xffffa615;
            case 'O' -> 0xffe77012;
            case 'D' -> 0xff98391b;
            default -> throw new IllegalArgumentException("Unknown pixel "+pixel);
        };
    }

    public static void main(String[] args) throws Exception {
        var sprite=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<32;y++) {
            if(MUG[y].length()!=32) throw new IllegalStateException("Wrong width at row "+y);
            for(int x=0;x<32;x++) sprite.setRGB(x,y,color(MUG[y].charAt(x)));
        }
        File output=new File("src/main/resources/assets/titan/textures/item/beer.png");
        output.getParentFile().mkdirs();
        ImageIO.write(sprite,"png",output);
        if(args.length>0 && args[0].equals("--preview")) {
            var large=new BufferedImage(384,384,BufferedImage.TYPE_INT_ARGB);
            for(int y=0;y<384;y++) for(int x=0;x<384;x++)
                large.setRGB(x,y,sprite.getRGB(x/12,y/12));
            File preview=new File(".tools/beer-art.png");
            preview.getParentFile().mkdirs();
            ImageIO.write(large,"png",preview);
        }
    }
}
