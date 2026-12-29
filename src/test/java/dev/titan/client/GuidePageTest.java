package dev.titan.client;

import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class GuidePageTest {
    @Test public void walksFromCraftingToFirstOreThenServiceAndUpgrades() {
        var pages=GuidePage.values();
        assertEquals("start",pages[0].id);
        assertEquals("mini_quarry",pages[0].recipe);
        var ids=Arrays.stream(pages).map(p->p.id).toList();
        assertEquals(pages.length,new HashSet<>(ids).size());
        int prev=-1;
        for(String id:List.of("start","shaft","tunnel","bounds","fuel","storage","pause","stops",
                "hammer","mechanic","repair","titan","super","colossus","creative","modules","tablet","side_drill","beer","treat")) {
            int next=ids.indexOf(id);
            assertTrue(id,next>prev);
            prev=next;
        }
    }

    @Test public void tabletImmediatelyFollowsModulesAndOpensItsOwnRecipe() throws IOException {
        var page=GuidePage.values()[GuidePage.MODULES.ordinal()+1];
        assertEquals("tablet",page.id);
        assertEquals("tablet",page.recipe);
        try(var in=getClass().getResourceAsStream("/data/titan/recipes/"+page.recipe+".json")) {
            var recipe=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("titan:tablet",recipe.getAsJsonObject("result").get("item").getAsString());
        }
    }

    @Test public void everyChapterHasLocalizedInstructionsAndLinksToWorkshop() throws IOException {
        for(String lang:LanguageTest.LANGS) {
            try(var in=getClass().getResourceAsStream("/assets/titan/lang/"+lang+".json")) {
                var labels=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
                Set<String> recipes=new HashSet<>();
                for(var page:GuidePage.values()) {
                    recipes.add(page.recipe);
                    for(String sub:List.of("chapter."+page.chapter,page.id+".title",page.id+".body",
                            page.id+".tip",page.id+".caption")) {
                        var key="titan.guide."+sub;
                        assertTrue(lang+" "+key,labels.has(key) && !labels.get(key).getAsString().isBlank());
                    }
                }
                assertEquals(Set.of("mini_quarry","quarry","super_quarry","colossus","hammer","beer","creative_quarry","turbine","tablet","side_drill"),recipes);
                for(String key:List.of("titan.craft.tablet","titan.craft.tablet_open","item.titan.side_drill",
                        "titan.upgrade.side_drill","titan.craft.side_drill"))
                    assertTrue(lang+" "+key,labels.has(key) && !labels.get(key).getAsString().isBlank());
                for(String id:recipes) if(!id.equals("creative_quarry"))
                    assertNotNull(id,getClass().getResource("/data/titan/recipes/"+id+".json"));
            }
        }
    }
}
