package dev.titan.client;

import dev.titan.BeerExcess;
import dev.titan.Titan;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Titan.ID,value=Dist.CLIENT)
public final class FaintControls {
    public static void receive(int id,int remaining) {
        var mc=Minecraft.getInstance();
        if(mc.level!=null && mc.level.getEntity(id) instanceof Player p)
            BeerExcess.beginClient(p,remaining);
    }

    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if(!BeerExcess.isDown(event.getEntity())) return;
        var keys=event.getInput();
        keys.forwardImpulse=keys.leftImpulse=0;
        keys.jumping=keys.shiftKeyDown=keys.up=keys.down=keys.left=keys.right=false;
    }

    @SubscribeEvent public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        var p=Minecraft.getInstance().player;
        if(p!=null && BeerExcess.isDown(p)) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }
}
