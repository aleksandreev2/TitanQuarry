package dev.titan.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.titan.Titan;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The palm and cover share a moving grip, including during swing and equip. */
@Mod.EventBusSubscriber(modid=Titan.ID,value=Dist.CLIENT)
public final class GuideGrip {
    @SubscribeEvent(priority=EventPriority.LOW)
    public static void hold(RenderHandEvent event) {
        if(!event.getItemStack().is(Titan.GUIDE.get())) return;
        var mc=Minecraft.getInstance();
        var player=mc.player;
        if(player==null || player.isScoping() ||
                !(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        HumanoidArm arm=event.getHand()==InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean left=arm==HumanoidArm.LEFT;
        int side=left ? -1 : 1;
        float reach=Mth.sin(Mth.sqrt(event.getSwingProgress())*Mth.PI);
        float lift=Mth.sin(event.getSwingProgress()*Mth.TWO_PI);
        float equip=event.getEquipProgress();
        var pose=event.getPoseStack();
        event.setCanceled(true);
        pose.pushPose();
        try {
            pose.translate(side*(.459f-.150f*reach),-.224f+.068f*lift-.68f*equip,-.635f-.165f*reach);
            pose.mulPose(Axis.XP.rotationDegrees(-32*reach+14*equip));
            pose.mulPose(Axis.ZP.rotationDegrees(side*(6+12*reach)));
            if(!player.isInvisible()) arm(event,pose,player,renderer,side);
            pose.mulPose(Axis.YP.rotationDegrees(-9*side));
            pose.mulPose(Axis.XP.rotationDegrees(-52));
            pose.translate(-.056f*side,.115f,.033f);
            pose.scale(.35f,.35f,.35f);
            var context=left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
            mc.getItemRenderer().renderStatic(player,event.getItemStack(),context,left,pose,event.getMultiBufferSource(),
                mc.level,event.getPackedLight(),OverlayTexture.NO_OVERLAY,player.getId());
        } finally {
            pose.popPose();
        }
    }

    private static void arm(RenderHandEvent event,PoseStack pose,LocalPlayer player,PlayerRenderer renderer,int side) {
        boolean slim="slim".equals(player.getModelName());
        pose.pushPose();
        try {
            pose.mulPose(Axis.ZP.rotationDegrees(side*18));
            pose.mulPose(Axis.XP.rotationDegrees(-38));
            pose.mulPose(Axis.YP.rotationDegrees(175*side));
            pose.scale(.77f,.77f,.77f);
            // Model-space centres of the fists, relative to the root of the player renderer.
            pose.translate(side*(slim ? 5.5f : 6f)/16f,-(slim ? 12.5f : 12f)/16f,0);
            var buffer=event.getMultiBufferSource();
            if(side>0) renderer.renderRightHand(pose,buffer,event.getPackedLight(),player);
            else renderer.renderLeftHand(pose,buffer,event.getPackedLight(),player);
        } finally {
            pose.popPose();
        }
    }
}
