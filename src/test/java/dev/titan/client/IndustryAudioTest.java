package dev.titan.client;

import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;
import static org.junit.Assert.*;

public final class IndustryAudioTest {
    @Test public void noStartOrVentWhenJoiningMidCut() {
        var cycle=new IndustryAudio.Cycle();
        cycle.update(160,true,true,false);
        assertFalse(cycle.started || cycle.vented || cycle.locked || cycle.failed);
        cycle.update(160,true,true,false);
        assertFalse(cycle.started || cycle.vented);
        cycle.update(160,true,false,false);
        assertTrue(cycle.vented);
        cycle.update(160,true,false,false);
        assertFalse(cycle.vented);
    }

    @Test public void latchFollowsRealMotionEvenIfUpdatesSkipTicks() {
        var cycle=new IndustryAudio.Cycle();
        cycle.update(35,true,false,false);
        assertTrue(cycle.moving);
        cycle.update(43,true,false,false);
        assertTrue(cycle.locked);
        cycle.update(43,true,false,false);
        assertFalse(cycle.locked);
        cycle.update(160,true,false,false);
        assertTrue(cycle.locked && !cycle.moving);
        cycle.update(159,false,false,false);
        assertTrue(cycle.moving && !cycle.locked);
        cycle.update(122,false,false,false);
        assertTrue(cycle.locked);
        cycle.update(0,false,false,false);
        assertTrue(cycle.locked && !cycle.moving);
    }

    @Test public void shutdownHasOneVentAndOneMechanicalFault() {
        var cycle=new IndustryAudio.Cycle();
        cycle.update(160,true,false,false);
        cycle.update(160,true,true,false);
        assertTrue(cycle.started);
        cycle.update(160,true,false,true);
        assertTrue(cycle.vented && cycle.failed);
        cycle.update(160,true,false,true);
        assertFalse(cycle.vented || cycle.failed);
        cycle.update(160,true,true,false);
        assertTrue(cycle.started && !cycle.failed);
        cycle.update(159,false,false,false);
        assertTrue(cycle.vented && cycle.moving);
    }

    @Test public void registeredEffectsHavePositionalAudioAndSubtitles() throws Exception {
        var root=Path.of("src/main/resources/assets/titan");
        var sounds=JsonParser.parseString(Files.readString(root.resolve("sounds.json"))).getAsJsonObject();
        for(String name:new String[]{"drive","drill","winch","start","lock","vent","breakdown","turbine"}) {
            var event=sounds.getAsJsonObject("machine."+name);
            assertEquals("titan.subtitle."+name,event.get("subtitle").getAsString());
            var samples=event.getAsJsonArray("sounds");
            assertTrue(samples.size()>0);
            for(var sample:samples) {
                var spec=sample.getAsJsonObject();
                var key=spec.get("name").getAsString();
                assertTrue(key.startsWith("titan:"));
                var file=root.resolve("sounds/"+key.substring(6)+".ogg");
                var bytes=Files.readAllBytes(file);
                assertEquals("OggS",new String(bytes,0,4,StandardCharsets.ISO_8859_1));
                int packet=27+Byte.toUnsignedInt(bytes[26]);
                assertEquals("vorbis",new String(bytes,packet+1,6,StandardCharsets.ISO_8859_1));
                assertEquals("3D sound requires mono: "+file,1,bytes[packet+11]);
                assertTrue(spec.get("attenuation_distance").getAsInt()<=32);
            }
        }
    }
}
