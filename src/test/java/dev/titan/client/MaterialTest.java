package dev.titan.client;

import java.io.IOException;
import java.util.HashSet;
import javax.imageio.ImageIO;
import org.junit.Test;

public class MaterialTest {
    @Test public void distinctOpaqueMetalFinishes() throws IOException {
        try (var stream=getClass().getResourceAsStream("/assets/titan/textures/rig.png")) {
            var atlas=ImageIO.read(stream);
            assert atlas.getWidth()==256 && atlas.getHeight()==128 : "expected eight 64px material tiles";
            var patterns=new HashSet<Integer>();
            for (int i=0;i<8;i++) {
                int hash=0, lo=255, hi=0;
                for(int x=0;x<64;x++) for(int y=0;y<64;y++) {
                    int pixel=atlas.getRGB((i%4)*64+x,(i/4)*64+y);
                    assert pixel>>>24==255;
                    hash=31*hash+pixel;
                    hi=Math.max(hi,pixel&255);
                    lo=Math.min(lo,pixel&255);
                }
                assert patterns.add(hash) : "duplicate material";
                if (i<6) assert hi-lo>65 : "missing highlights or shadows";
            }
        }
    }
}
