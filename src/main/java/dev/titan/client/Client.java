package dev.titan.client;

import dev.titan.Titan;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=Titan.ID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class Client {
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(Titan.RIG.get(), RigRenderer::new);
    }
    @SubscribeEvent public static void screens(FMLClientSetupEvent e) {
        e.enqueueWork(() -> MenuScreens.register(Titan.PANEL.get(),PanelScreen::new));
    }
}
