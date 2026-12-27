package dev.titan.client;

import com.google.common.collect.MapMaker;
import dev.titan.*;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Localized speech, anchored above the mechanic and depth-tested like the model. */
@Mod.EventBusSubscriber(modid=Titan.ID,value=Dist.CLIENT)
public final class WorkSpeech {
    private record Reply(Component text,long until) {}
    private static final Map<Villager,Reply> REPLIES=new MapMaker().weakKeys().makeMap();

    public static void receive(int id,BlockPos target,int elapsed,int line) {
        var level=Minecraft.getInstance().level;
        if(level!=null && level.getEntity(id) instanceof Villager v) {
            Mechanic.mark(v);
            Mechanic.motion(v,target,elapsed,line);
            // Even an offer just before the last blow needs time to be read.
            var text=Mechanic.treatLine(line);
            if(text!=null) REPLIES.put(v,new Reply(text,level.getGameTime()+50));
            else if(elapsed>=0) REPLIES.remove(v);
        }
    }

    @SubscribeEvent public static void speak(RenderLivingEvent.Post<?,?> event) {
        if(!(event.getEntity() instanceof Villager v) || v.isInvisible()) return;
        float t=Mechanic.swing(v,event.getPartialTick());
        var reply=REPLIES.get(v);
        if(reply!=null && v.level().getGameTime()>=reply.until()) {
            REPLIES.remove(v);
            reply=null;
        }
        if(t<0 && reply==null) return;
        var mc=Minecraft.getInstance();
        if(mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(v.position())>20*20) return;
        var text=reply!=null ? reply.text() : Mechanic.treatLine(Mechanic.quip(v));
        if(text==null) text=Component.translatable("titan.mechanic.hammer."+Mechanic.quip(v));
        var lines=mc.font.split(text,156);
        var p=event.getPoseStack();
        p.pushPose();
        p.translate(0,v.getBbHeight()+.89f,0);
        p.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        p.scale(-.021f,-.021f,.021f);
        int y=-11*(lines.size()-1);
        for(var line:lines) {
            mc.font.drawInBatch(line,-mc.font.width(line)/2f,y,0xffffe19b,false,p.last().pose(),
                event.getMultiBufferSource(),Font.DisplayMode.NORMAL,0xd41a1510,0xf000f0);
            y+=11;
        }
        p.popPose();
    }
}
