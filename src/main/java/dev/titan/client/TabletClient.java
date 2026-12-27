package dev.titan.client;

import dev.titan.*;
import dev.titan.TabletLink.*;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.titan.client.WorkshopUi.*;

@Mod.EventBusSubscriber(modid=Titan.ID,value=Dist.CLIENT)
public final class TabletClient {
    private static final ArrayDeque<Entry> alerts=new ArrayDeque<>();
    private static int age;

    public static void receive(boolean opening,View view) {
        var mc=Minecraft.getInstance();
        if(mc.player==null || !view.tablet().equals(TabletItem.identity(mc.player.getItemInHand(view.hand())))) return;
        if(opening) mc.setScreen(new TabletScreen(view));
        else if(mc.screen instanceof TabletScreen screen && screen.view().tablet().equals(view.tablet())
            && screen.view().hand()==view.hand()) screen.update(view);
    }
    public static void alert(Entry entry) {
        if(alerts.size()>=32) { alerts.removeFirst(); age=0; }
        alerts.addLast(entry);
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        alerts.clear();
        age=0;
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        if(mc.screen instanceof TabletScreen s && (mc.player==null || !mc.player.isAlive()
            || !s.view().tablet().equals(TabletItem.identity(mc.player.getItemInHand(s.view().hand()))))) s.onClose();
        if(!alerts.isEmpty() && mc.screen==null && !mc.options.hideGui && !mc.isPaused() && ++age>=100) {
            alerts.removeFirst();
            age=0;
        }
    }
    @SubscribeEvent public static void banner(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.screen!=null || mc.options.hideGui || alerts.isEmpty()) return;
        var e=alerts.peek();
        var pos=e.pos();
        Component world=switch(e.dimension()) {
            case "minecraft:overworld" -> Component.translatable("titan.tablet.ui.world");
            case "minecraft:the_nether" -> Component.translatable("titan.tablet.ui.nether");
            case "minecraft:the_end" -> Component.translatable("titan.tablet.ui.end");
            default -> Component.literal(e.dimension());
        };
        var g=event.getGuiGraphics();
        int x=g.guiWidth()-206, y=8;
        g.pose().pushPose();
        g.pose().translate(x,y,250);
        frame(g,0,0,198,43);
        g.fill(8,7,32,33,RECESS);
        g.renderItem(new ItemStack(Titan.HAMMER.get()),12,12);
        fit(g,mc.font,Component.translatable("titan.pair.alert",e.title()),37,10,153,RED);
        fit(g,mc.font,world.copy().append("  ·  "+pos.getX()+"  "+pos.getY()+"  "+pos.getZ()),37,23,153,IVORY);
        g.fill(9,35,9+180*(100-age)/100,37,GOLD);
        g.pose().popPose();
    }
}
