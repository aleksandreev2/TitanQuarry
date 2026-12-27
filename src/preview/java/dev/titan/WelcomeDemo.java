package dev.titan;

import dev.titan.client.TitanSettingsScreen;
import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Use real first-join packets, persisted player data, and the same controls as a player. */
final class WelcomeDemo {
    private static boolean has(Minecraft mc,String key) {
        var title=Component.translatable("titan."+key).getString();
        return mc.screen!=null && mc.screen.children().stream().anyMatch(w->w instanceof Button b &&
            b.visible && b.getMessage().getString().equals(title));
    }
    private static void check(boolean ok,String message) { if(!ok) throw new AssertionError(message); }
    private static void click(Minecraft mc,int x,int y) {
        var s=mc.screen;
        int a=(s.width-306)/2+x,b=(s.height-214)/2+y;
        check(s.mouseClicked(a,b,0),"missed control "+x+" "+y);
        s.mouseReleased(a,b,0);
    }
    private static void shot(Minecraft mc,String name) throws Exception {
        try(var frame=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            frame.writeToFile(new File("welcome-"+name+".png"));
        }
    }
    static void page(Minecraft mc,int n) {
        check(mc.screen instanceof TitanSettingsScreen && mc.screen.getNarrationMessage().getString()
            .contains(Component.translatable("titan.intro."+n+".title").getString()),"missing step "+n);
        check(has(mc,"intro.skip") && !has(mc,"settings.give") && !has(mc,"intro.tab_admin"),"unrelated settings during lesson");
    }
    static void tick(Minecraft mc,int t) throws Exception {
        mc.getToasts().clear();
        if(t==24) {
            check(has(mc,"intro.skip"),"new players get the settings panel instead of a skippable welcome");
            page(mc,0);
            click(mc,59,194);
            check(mc.screen==null,"skip did not return to world");
        }
        if(t==32) TitanSettings.request(TitanSettings.Action.JOIN);
        if(t==44) {
            check(mc.screen==null,"skipped lesson repeated");
            TitanSettings.request(TitanSettings.Action.OPEN);
        }
        if(t==56) {
            check(has(mc,"intro.replay") && has(mc,"intro.tab_admin") && !has(mc,"settings.give"),"home tab");
            shot(mc,"main");
            click(mc,248,20);
            check(has(mc,"settings.give") && !has(mc,"intro.replay"),"admin tab");
        }
        if(t==63) {
            shot(mc,"world");
            click(mc,155,20);
            click(mc,205,122);
        }
        if(t>=111 && t<=367 && (t-111)%64==0) {
            int i=(t-111)/64;
            page(mc,i);
            shot(mc,"step-"+i);
        }
        if(t==127 || t==191 || t==255 || t==319) click(mc,250,194);
        if(t==154) click(mc,140,101);
        if(t==173) shot(mc,"iron");
        if(t==384) {
            click(mc,250,194);
            check(has(mc,"intro.replay"),"replay finish did not return to main tab");
            click(mc,205,122);
            mc.screen.keyPressed(GLFW.GLFW_KEY_RIGHT,0,0);
            page(mc,1);
            mc.screen.keyPressed(GLFW.GLFW_KEY_LEFT,0,0);
            page(mc,0);
            mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE,0,0);
            check(has(mc,"intro.replay"),"escape from replay");
            click(mc,244,20);
            click(mc,260,143);
        }
        if(t==395) {
            check(mc.player.getInventory().countItem(Titan.CREATIVE.get())==1,"cheats enabled but grant failed");
            System.out.println("Owner grant with cheats checked");
            var s=new TitanSettingsScreen(new TitanSettings.Reply(true,true,false,TitanSettings.Notice.NONE,64));
            mc.setScreen(s);
            check(!has(mc,"intro.tab_admin") && !has(mc,"settings.give") && has(mc,"intro.replay"),"guest sees admin action");
        }
        if(t==403) {
            shot(mc,"guest");
            System.out.println("Welcome checks passed");
            mc.stop();
        }
    }
}
