package dev.titan.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.titan.Titan;
import dev.titan.TitanSettings;
import dev.titan.TitanSettings.Action;
import dev.titan.TitanSettings.Reply;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid=Titan.ID,value=Dist.CLIENT)
public final class SettingsClient {
    static final KeyMapping KEY=new KeyMapping("key.titan.settings",KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_L,KeyMapping.CATEGORY_MISC);
    private static boolean joined;
    private static Reply pending;
    @SubscribeEvent public static void exactCount(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
        int n=event.getItemStack().getCount();
        if(n>=10000) event.getToolTip().add(Component.translatable("titan.stack_total",n)
            .withStyle(net.minecraft.ChatFormatting.AQUA));
    }

    @Mod.EventBusSubscriber(modid=Titan.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Keys {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event) { event.register(KEY); }
    }

    static boolean sharedKey(Minecraft mc) {
        var advancements=mc.options.keyAdvancements;
        return !KEY.isUnbound() && KEY.getKey().equals(advancements.getKey())
            && KEY.getKeyModifier()==KeyModifier.NONE && advancements.getKeyModifier()==KeyModifier.NONE;
    }

    static Component binding() {
        Component text=KEY.getTranslatedKeyMessage();
        if(KEY.getKey().equals(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_L)) &&
            KEY.getKeyModifier()==KeyModifier.NONE && !text.getString().equalsIgnoreCase("L"))
            return Component.literal("L / ").append(text);
        return text;
    }

    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
        if(!Minecraft.getInstance().hasSingleplayerServer()) dev.titan.StackRules.update(64);
        joined=false;
        pending=null;
        GuideScreen.resetBookmark();
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        // Run before Minecraft handles the default advancement key, without rewriting user bindings.
        if (event.phase!=TickEvent.Phase.START) return;
        Minecraft mc=Minecraft.getInstance();
        if (mc.player==null || mc.level==null || mc.screen!=null || mc.getOverlay()!=null) return;
        if (pending!=null) {
            mc.setScreen(new TitanSettingsScreen(pending));
            pending=null;
            return;
        }
        boolean pressed=false;
        while (KEY.consumeClick()) pressed=true;
        if (pressed && sharedKey(mc)) {
            if (Screen.hasShiftDown()) return;
            while (mc.options.keyAdvancements.consumeClick()) { }
        }
        if (pressed || !joined) {
            joined=true;
            TitanSettings.request(pressed ? Action.OPEN : Action.JOIN);
        }
    }

    public static void receive(Reply reply) {
        var mc=Minecraft.getInstance();
        if (mc.getConnection()==null) return;
        if(!mc.hasSingleplayerServer()) dev.titan.StackRules.update(reply.stackSize());
        Screen origin=mc.screen instanceof RecipesScreen recipes ? recipes.parent : mc.screen;
        if(origin instanceof StackScreen stacks) origin=stacks.parent;
        if(origin instanceof GuideScreen guide) origin=guide.parent;
        if(origin instanceof TitanSettingsScreen settings) settings.update(reply);
        else if(pending!=null) {
            // A settings broadcast may arrive while the loading overlay is still up.
            pending=new Reply(true,reply.wear(),reply.editable(),reply.notice(),reply.stackSize(),
                pending.welcome() || reply.welcome(),reply.canGive());
        } else if(reply.open()) pending=reply;
    }
}
