package dev.titan;

import com.google.gson.JsonParser;
import dev.titan.client.GuideScreen;
import dev.titan.client.MechanicScreen;
import dev.titan.client.PanelScreen;
import dev.titan.client.TitanSettingsScreen;
import java.io.File;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.glyphs.SpecialGlyphs;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.network.NetworkHooks;
import org.lwjgl.glfw.GLFW;

/** Client-only integration test. Use the same language reload path as the vanilla language screen. */
final class LocaleDemo {
    private static final String[] CODES=System.getProperty("titan.locales","").isBlank()
        ? "en_us,en_gb,es_es,es_ar,es_cl,es_ec,es_mx,es_uy,es_ve,hy_am,ru_ru".split(",")
        : System.getProperty("titan.locales").split(",");
    private static int index,step,mechanic;
    private static CompletableFuture<Void> loading;
    private static Component retained;
    static void build(ServerPlayer player) {
        CapacityDemo.build(player);
        var level=player.serverLevel();
        var v=EntityType.VILLAGER.create(level);
        v.moveTo(5,-53,5,90,0);
        v.setNoAi(true);
        Mechanic.mark(v);
        level.addFreshEntity(v);
        mechanic=v.getId();
        var r=(Rig)level.getBlockEntity(CapacityDemo.SITE);
        r.items.setStackInSlot(2,new ItemStack(Items.COAL,196));
        r.items.setStackInSlot(3,new ItemStack(Items.DIAMOND,55));
        r.items.setStackInSlot(0,new ItemStack(Items.COAL,12));
    }
    private static void verify(Minecraft mc,String code) throws Exception {
        // English variants use Minecraft's normal en_us fallback, not a duplicate resource.
        String source=code.startsWith("en_")?"en_us":code;
        var id=ResourceLocation.fromNamespaceAndPath(Titan.ID,"lang/"+source+".json");
        var lang=Language.getInstance();
        var method=Font.class.getDeclaredMethod("getFontSet",ResourceLocation.class);
        method.setAccessible(true);
        FontSet set=(FontSet)method.invoke(mc.font,Style.DEFAULT_FONT);
        var missing=new TreeSet<Integer>();
        try(var in=mc.getResourceManager().getResourceOrThrow(id).openAsReader()) {
            var all=JsonParser.parseReader(in).getAsJsonObject();
            for(var entry:all.entrySet()) {
                String k=entry.getKey(),s=entry.getValue().getAsString();
                if(!s.equals(lang.getOrDefault(k))) throw new AssertionError(code+" fallback "+k+" "+lang.getOrDefault(k));
                Object[] args=new Object[(s.length()-s.replace("%s","").length())/2];
                Arrays.fill(args,"317");
                String shown=Component.translatable(k,args).getString();
                if(!shown.equals(s.replace("%s","317").replace("%%","%")))
                    throw new AssertionError(code+" unresolved argument "+k+" "+shown);
                shown.codePoints().filter(c->c>32 && set.getGlyphInfo(c,false)==SpecialGlyphs.MISSING).forEach(missing::add);
            }
            if(!missing.isEmpty()) throw new AssertionError(code+" missing glyphs "+missing);
            if(!retained.getString().equals(all.get("titan.settings.title").getAsString()))
                throw new AssertionError(code+" stale component after language change");
            System.out.println("Language checked "+code+" labels="+all.size()+" glyphs OK, retained title="+retained.getString());
        }
    }
    private static void click(Minecraft mc,int w,int h,int x,int y) {
        var s=mc.screen;
        int a=(s.width-w)/2+x,b=(s.height-h)/2+y;
        if(!s.mouseClicked(a,b,0)) throw new AssertionError("Missed button "+s);
        s.mouseReleased(a,b,0);
    }
    private static void shot(Minecraft mc,String part) throws Exception {
        if(mc.screen==null) throw new AssertionError("No screen "+part);
        try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(new File("locale-"+CODES[index]+"-"+part+".png"));
        }
    }
    static void tick(Minecraft mc,int time) throws Exception {
        mc.getToasts().clear();
        if(time<32) {
            if(mc.screen instanceof TitanSettingsScreen) mc.setScreen(null);
            if(time==20) {
                retained=Component.translatable("titan.settings.title");
                retained.getString();
                SlopeDemo.server(mc,p->{
                    var r=(Rig)p.serverLevel().getBlockEntity(CapacityDemo.SITE);
                    if(r.running) r.command(0);
                });
            }
            return;
        }
        String code=CODES[index];
        if(step==0) {
            var manager=mc.getLanguageManager();
            if(manager.getLanguage(code)==null) throw new AssertionError("Not a language in this client "+code);
            manager.setSelected(code);
            mc.options.languageCode=code;
            loading=mc.reloadResourcePacks();
            step++;
            return;
        }
        if(!loading.isDone()) return;
        loading.join();
        switch(++step) {
            case 3 -> {
                verify(mc,code);
                if(!Set.of("en_us","es_es","es_mx","hy_am","ru_ru").contains(code)) { next(mc); return; }
                TitanSettings.request(TitanSettings.Action.OPEN);
            }
            case 14 -> { shot(mc,"settings"); click(mc,306,214,245,20); }
            case 17 -> { shot(mc,"world"); click(mc,306,214,146,194); }
            case 19 -> { shot(mc,"stacks"); mc.screen.onClose(); }
            case 23 -> click(mc,306,214,56,194);
            case 27,31 -> click(mc,312,220,180,20);
            case 35 -> click(mc,312,220,161,111);
            case 39 -> { shot(mc,"pump"); mc.setScreen(null); GuideScreen.openBook(); }
            case 43 -> {
                mc.screen.keyPressed(GLFW.GLFW_KEY_HOME,0,0);
                for(int i=0;i<4;i++) mc.screen.keyPressed(GLFW.GLFW_KEY_RIGHT,0,0);
            }
            case 48 -> {
                shot(mc,"guide");
                mc.screen.keyPressed(GLFW.GLFW_KEY_RIGHT,0,0);
            }
            case 53 -> {
                shot(mc,"storage");
                mc.setScreen(null);
                SlopeDemo.server(mc,p->NetworkHooks.openScreen(p,
                    (Rig)p.serverLevel().getBlockEntity(CapacityDemo.SITE),CapacityDemo.SITE));
            }
            case 65 -> {
                if(!(mc.screen instanceof PanelScreen)) throw new AssertionError("Missing quarry panel");
                shot(mc,"panel");
                mc.player.closeContainer();
            }
            case 71 -> MechanicScreen.receive(new MechanicTalk(mechanic,true,true,true,
                    Component.translatable("titan.mechanic.greeting.2")));
            case 77 -> {
                if(!(mc.screen instanceof MechanicScreen)) throw new AssertionError("Missing mechanic");
                shot(mc,"mechanic");
                mc.screen.onClose();
                TitanSettings.request(TitanSettings.Action.OPEN);
            }
            case 87 -> click(mc,306,214,205,122);
            case 96,107,118,129,140 -> {
                int page=(step-96)/11;
                WelcomeDemo.page(mc,page);
                shot(mc,"intro-"+page);
                click(mc,306,214,250,194);
            }
            case 142 -> {
                mc.screen.onClose();
                next(mc);
            }
        }
    }
    private static void next(Minecraft mc) {
        step=0;
        if(++index==CODES.length) {
            System.out.println("Language checks passed "+index);
            mc.stop();
        }
    }
}
