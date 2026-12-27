package dev.titan.mixin;

import dev.titan.StackRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;

@Mixin(net.minecraft.server.network.ServerGamePacketListenerImpl.class)
public abstract class CreativeLimitMixin {
    @ModifyConstant(method={"handleSetCreativeModeSlot","m_5964_"},constant=@Constant(intValue=64),remap=false)
    private int titan$creativeLimit(int vanilla,ServerboundSetCreativeModeSlotPacket packet) {
        return packet.getItem().getMaxStackSize();
    }
}
