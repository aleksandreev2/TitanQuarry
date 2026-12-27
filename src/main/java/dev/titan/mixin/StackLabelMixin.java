package dev.titan.mixin;

import dev.titan.StackRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

@Mixin(GuiGraphics.class)
public abstract class StackLabelMixin {
    @Inject(method={"renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
        "m_280302_"},at=@At("HEAD"),cancellable=true,remap=false)
    private void titan$label(Font font,ItemStack stack,int x,int y,String text,CallbackInfo info) {
        int n=stack.getCount();
        if(n<100 || text!=null) return;
        GuiGraphics g=(GuiGraphics)(Object)this;
        g.renderItemDecorations(font,stack,x,y,"");
        String value=n<10000 ? String.valueOf(n) : n<1000000 ? n/1000+"k" :
            n<1000000000 ? n/1000000+"M" : n/1000000000+"B";
        int width=font.width(value);
        float scale=Math.min(1,16f/Math.max(1,width));
        var p=g.pose();
        p.pushPose();
        p.translate(x+17-width*scale,y+16-7*scale,200);
        p.scale(scale,scale,1);
        g.drawString(font,value,0,0,0xffffff,true);
        p.popPose();
        info.cancel();
    }
}
