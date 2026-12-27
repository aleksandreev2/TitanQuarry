package dev.titan.client;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import org.junit.Test;
import static org.junit.Assert.*;

/** Check the resource output that will be bundled, including the regional Spanish variants. */
public final class LanguageTest {
    static final List<String> LANGS=List.of("ru_ru","en_us","hy_am","es_es","es_ar","es_cl","es_ec","es_mx","es_uy","es_ve");
    private static final Pattern FORMAT=Pattern.compile("%(?:s|%)");

    private Map<String,String> labels(String code) throws IOException {
        var stream=getClass().getResourceAsStream("/assets/titan/lang/"+code+".json");
        assertNotNull("Missing locale "+code,stream);
        var values=new TreeMap<String,String>();
        try(var json=new JsonReader(new InputStreamReader(stream,StandardCharsets.UTF_8))) {
            json.beginObject();
            while(json.hasNext()) {
                String key=json.nextName();
                assertEquals(code+" "+key,JsonToken.STRING,json.peek());
                String value=json.nextString();
                assertFalse(code+" empty "+key,value.isBlank());
                assertFalse(code+" invalid UTF-8 "+key,value.contains("\uFFFD"));
                assertNull(code+" duplicate "+key,values.put(key,value));
                assertFalse(code+" bad format "+key,FORMAT.matcher(value).replaceAll("").contains("%"));
            }
            json.endObject();
            assertEquals(JsonToken.END_DOCUMENT,json.peek());
        }
        return values;
    }
    private static long count(String s,char token) { return s.chars().filter(c->c==token).count(); }
    @Test public void allStringsIncludeArgumentsAndLineBreaks() throws IOException {
        var source=labels("ru_ru");
        for(String code:LANGS) {
            var table=labels(code);
            assertEquals(code,source.keySet(),table.keySet());
            for(var e:source.entrySet()) {
                String name=code+" "+e.getKey(), a=e.getValue(), b=table.get(e.getKey());
                assertEquals(name,FORMAT.matcher(a).results().filter(m->m.group().equals("%s")).count(),
                    FORMAT.matcher(b).results().filter(m->m.group().equals("%s")).count());
                assertEquals(name,count(a,'%'),count(b,'%'));
                assertEquals(name,count(a,'\n'),count(b,'\n'));
                if(!code.equals("ru_ru"))
                    assertFalse(name+" untranslated",b.codePoints().anyMatch(c->c>=0x400 && c<=0x4ff));
            }
        }
    }
    @Test public void regionalMinecraftTermsArePreserved() throws IOException {
        assertTrue(labels("ru_ru").get("titan.settings.stacks_title").contains("стака"));
        assertTrue(labels("en_us").get("titan.state.bedrock").toLowerCase(Locale.ROOT).contains("bedrock"));
        assertTrue(labels("hy_am").get("titan.state.bedrock").toLowerCase(Locale.ROOT).contains("բեդրոկ"));
        for(String code:LANGS) {
            if(!code.startsWith("es_")) continue;
            var table=labels(code);
            var bucket=switch(code) {
                case "es_es" -> "cubo";
                case "es_mx","es_ec" -> "cubeta";
                default -> "balde";
            };
            assertTrue(code,table.get("titan.guide.fuel.body").toLowerCase(Locale.ROOT).contains(bucket));
            String base=Set.of("es_ar","es_mx","es_uy").contains(code) ? "piedra madre" : "piedra base";
            assertTrue(code,table.get("titan.state.bedrock").toLowerCase(Locale.ROOT).contains(base));
        }
    }
}
