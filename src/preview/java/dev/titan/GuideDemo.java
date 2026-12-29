package dev.titan;

import dev.titan.client.GuideScreen;
import dev.titan.client.TitanSettingsScreen;
import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.inventory.ClickType;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.glfw.GLFW;

/** First login, reading by hand, all pages, contents and workshop round trips. */
final class GuideDemo {
    private static HumanoidArm rendered;
    private static void arm(RenderArmEvent event) {
        var player=event.getPlayer();
        var hand=event.getArm()==player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if(player.getItemInHand(hand).is(Titan.GUIDE.get())) rendered=event.getArm();
    }
    private static final String[] PAGES={"start","shaft","tunnel","bounds","fuel","storage","pause","stops","hammer",
        "mechanic","repair","titan","super","colossus","creative","modules","tablet","side_drill","beer","treat"};
    private static void click(Minecraft mc,int x,int y) {
        var s=mc.screen;
        int w=s instanceof TitanSettingsScreen ? 306 : 312;
        int h=s instanceof TitanSettingsScreen ? 214 : s instanceof GuideScreen ? 224 : 220;
        if(s==null || !s.mouseClicked((s.width-w)/2+x,(s.height-h)/2+y,0))
            throw new AssertionError("Missing button at "+x+","+y+" in "+s);
    }
    private static void shot(Minecraft mc,String name) throws Exception {
        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            img.writeToFile(new File("titan-guide-"+name+".png"));
        }
        System.out.println("Guide "+name+" "+mc.screen);
    }
    private static void open(Minecraft mc) {
        if(mc.player.getInventory().countItem(Titan.GUIDE.get())!=1 ||
                !mc.player.getMainHandItem().is(Titan.GUIDE.get())) throw new AssertionError("Expected one guide in hand");
        mc.gameMode.useItem(mc.player,InteractionHand.MAIN_HAND);
        if(!(mc.screen instanceof GuideScreen)) throw new AssertionError("Book did not open");
    }
    static void tick(Minecraft mc,int t) throws Exception {
        if(t<65) mc.getToasts().clear();
        if(t==24) {
            if(!(mc.screen instanceof TitanSettingsScreen)) throw new AssertionError("No welcome screen");
            shot(mc,"welcome");
            mc.screen.onClose();
            mc.options.hideGui=false;
            mc.options.fov().set(68);
            mc.player.setMainArm(HumanoidArm.RIGHT);
            MinecraftForge.EVENT_BUS.addListener(GuideDemo::arm);
        }
        // Let the item name fade so the grip is visible in both screenshots.
        if(t<55) return;
        t-=30;
        if(t==30 || t==39) {
            var wanted=t==30 ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
            shot(mc,t==30 ? "hand" : "hand-left");
            if(rendered!=wanted) throw new AssertionError("Guide has no visible "+wanted+" arm, got "+rendered);
            rendered=null;
            mc.player.setMainArm(wanted.getOpposite());
        }
        if(t==40) open(mc);
        if(t>=45 && t<45+PAGES.length*5 && (t-45)%5==0) {
            int i=(t-45)/5;
            if(!(mc.screen instanceof GuideScreen)) throw new AssertionError("Lost book at "+i);
            shot(mc,PAGES[i]);
            if(PAGES[i].equals("tablet") || PAGES[i].equals("side_drill")) click(mc,96,90); // Live recipe output.
            else if(i+1<PAGES.length) click(mc,258,204);
        }
        if(t==128 || t==133) {
            shot(mc,t==128 ? "tablet-recipe" : "side-drill-recipe");
            click(mc,160,115); // Verify the full workshop grid accepts ingredient selection.
            click(mc,270,20);
            if(!(mc.screen instanceof GuideScreen)) throw new AssertionError("Lost guide page at "+t);
            click(mc,258,204);
        }
        if(t==146) click(mc,194,20);
        if(t==151) shot(mc,"index");
        if(t==153) click(mc,61,172);
        if(t==158) shot(mc,"selected");
        if(t==160) click(mc,58,176);
        if(t==163) {
            shot(mc,"recipe");
            click(mc,187,20);
        }
        if(t==164) click(mc,68,47);
        if(t==165) shot(mc,"upgrades");
        if(t==166) click(mc,270,20);
        if(t==168) {
            if(!(mc.screen instanceof GuideScreen)) throw new AssertionError("Lost book after workshop");
            mc.screen.onClose();
        }
        if(t==172) open(mc);
        if(t==177) shot(mc,"bookmark");
        if(t==179) click(mc,158,202);
        if(t==189) {
            if(!(mc.screen instanceof TitanSettingsScreen)) throw new AssertionError("No settings from book");
            click(mc,50,170);
        }
        if(t==192) mc.screen.keyPressed(GLFW.GLFW_KEY_HOME,0,0);
        if(t==195) click(mc,24,73);
        if(t==203) shot(mc,"mini");
        if(t==206 || t==208) mc.screen.onClose();
        if(t==211) {
            if(!(mc.screen instanceof TitanSettingsScreen)) throw new AssertionError("Esc did not return to settings");
            click(mc,50,170);
            mc.getWindow().setWindowed(960,720);
        }
        if(t==218) mc.screen.keyPressed(GLFW.GLFW_KEY_RIGHT,0,0);
        if(t==225) shot(mc,"compact");
        if(t==227) {
            mc.getWindow().setWindowed(1280,720);
            mc.setScreen(null);
            mc.gameMode.handleInventoryMouseClick(0,36+mc.player.getInventory().selected,40,ClickType.SWAP,mc.player);
            rendered=null;
        }
        if(t==242) {
            shot(mc,"offhand");
            if(!mc.player.getOffhandItem().is(Titan.GUIDE.get()) || rendered!=HumanoidArm.LEFT)
                throw new AssertionError("Guide missing from off hand");
            mc.gameMode.useItem(mc.player,InteractionHand.OFF_HAND);
            if(!(mc.screen instanceof GuideScreen)) throw new AssertionError("Off-hand guide did not open");
            System.out.println("Guide checks complete");
            mc.stop();
        }
    }
}
