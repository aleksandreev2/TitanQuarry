package dev.titan.mixin;

import dev.titan.StackRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import io.netty.handler.codec.DecoderException;

/** Header 0/1 is vanilla. Header 2 prefixes a normal single item, retaining Forge's share-tag rules. */
@Mixin(FriendlyByteBuf.class)
public abstract class StackPacketMixin {
    @Inject(method="writeItemStack",at=@At("HEAD"),cancellable=true,remap=false)
    private void titan$write(ItemStack stack,boolean limited,CallbackInfoReturnable<FriendlyByteBuf> result) {
        int count=stack.getCount();
        if(count<=Byte.MAX_VALUE) return;
        FriendlyByteBuf data=(FriendlyByteBuf)(Object)this;
        data.writeByte(2);
        data.writeVarInt(count);
        result.setReturnValue(data.writeItemStack(stack.copyWithCount(1),limited));
    }
    @Inject(method={"readItem","m_130267_"},at=@At("HEAD"),cancellable=true,remap=false)
    private void titan$read(CallbackInfoReturnable<ItemStack> result) {
        FriendlyByteBuf data=(FriendlyByteBuf)(Object)this;
        if(data.getByte(data.readerIndex())!=2) return;
        data.skipBytes(1);
        int count=data.readVarInt();
        if(count<128 || count>StackRules.MAX*5 || data.getByte(data.readerIndex())!=1)
            throw new DecoderException("Invalid extended item count");
        var stack=data.readItem();
        if(stack.getCount()!=1) throw new DecoderException("Missing extended item");
        stack.setCount(count);
        result.setReturnValue(stack);
    }
}
