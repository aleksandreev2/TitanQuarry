package dev.titan.client;

import dev.titan.DigArea;
import dev.titan.Rig;
import dev.titan.Titan;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A local survey of the last console opened by this player. Never loads terrain. */
@Mod.EventBusSubscriber(modid=Titan.ID,value=Dist.CLIENT)
public final class AreaPreview {
    public static final int SECONDS=45;
    private static final int DURATION=20*SECONDS;
    private static Rig selected;
    private static int remaining;

    static void select(Rig rig) {
        selected=rig;
        remaining=DURATION;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { selected=null; }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || selected==null) return;
        Minecraft mc=Minecraft.getInstance();
        if(!present(mc)) { selected=null; return; }
        if(mc.screen instanceof PanelScreen screen && screen.getMenu().rig==selected) remaining=DURATION;
        else if(!selected.open || !selected.canResize() || --remaining<=0) selected=null;
    }

    private static boolean present(Minecraft mc) {
        return selected!=null && !selected.isRemoved() && mc.level!=null && selected.getLevel()==mc.level
            && mc.player!=null && mc.player.isAlive();
    }

    private static DigArea current(Minecraft mc) {
        if(!present(mc) || mc.options.hideGui) return null;
        if(mc.screen==null) return DigArea.preview(selected,selected.width);
        if(mc.screen instanceof PanelScreen screen && screen.getMenu().rig==selected)
            return DigArea.preview(selected,screen.previewSide());
        return null;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var area=current(Minecraft.getInstance());
        if(area==null) return;
        float time=(selected.getLevel().getGameTime()%2400)+e.getPartialTick();
        new SurveyMesh(e.getPoseStack().last().pose(),e.getCamera().getPosition(),area,time).draw();
    }

    private static Component text(String key,Object... args) {
        return Component.translatable("titan.bounds."+key,args);
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Post e) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.screen!=null) return;
        var area=current(mc);
        if(area==null) return;
        var g=e.getGuiGraphics();
        var f=mc.font;
        String key=selected.dig().getAxis().isHorizontal() ? "wall" : selected.dig().getName();
        var name=text(key);
        var size=Component.translatable("titan.size",area.side(),area.side());
        var legend=text("legend");
        var timer=text("time",(remaining+19)/20);
        int width=68+f.width(name)+f.width(size)+f.width(legend)+f.width(text("time",SECONDS));
        int available=e.getWindow().getGuiScaledWidth();
        float zoom=Math.min(1f,(available-8f)/width);
        g.pose().pushPose();
        g.pose().translate((available-width*zoom)/2,0,0);
        g.pose().scale(zoom,zoom,1);
        int x=0;
        int y=8;
        g.fill(x,y,x+width,y+20,0xd9161720);
        g.fill(x+1,y+1,x+width-1,y+17,0xe32a2c39);
        g.fill(x+1,y+17,x+1+(width-2)*remaining/DURATION,y+19,WorkshopUi.AQUA);
        int l=x+8;
        g.drawString(f,name,l,y+5,WorkshopUi.IVORY,false);
        l+=f.width(name)+6;
        g.drawString(f,size,l,y+5,WorkshopUi.AQUA,false);
        l+=f.width(size)+9;
        g.fill(l,y+4,l+1,y+14,0xff676979);
        g.fill(l+9,y+5,l+17,y+13,WorkshopUi.GOLD);
        g.fill(l+11,y+7,l+15,y+11,0xff955111);
        g.drawString(f,legend,l+21,y+5,WorkshopUi.IVORY,false);
        int divider=l+30+f.width(legend);
        g.fill(divider,y+4,divider+1,y+14,0xff676979);
        g.drawString(f,timer,x+width-7-f.width(timer),y+5,WorkshopUi.MUTED,false);
        g.pose().popPose();
    }
}
