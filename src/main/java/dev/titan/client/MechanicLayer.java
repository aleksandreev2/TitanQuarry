package dev.titan.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.titan.Mechanic;
import dev.titan.Titan;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3fc;

/** Baked accessories follow the resident villager's animated head and arms. */
@Mod.EventBusSubscriber(modid=Titan.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class MechanicLayer extends RenderLayer<Villager,VillagerModel<Villager>> {
    private static final ResourceLocation SKIN=ResourceLocation.fromNamespaceAndPath(Titan.ID,"textures/rig.png");
    private static final int IRON=0,GOLD=1,CHROME=2,STEEL=3,BRASS=4,RUBBER=6,LENS=7;
    private final ModelPart helmet,visor,coat,sleeves,upperArm,forearm;

    public static void attach(int id) {
        var level=Minecraft.getInstance().level;
        if (level!=null && level.getEntity(id) instanceof Villager villager) Mechanic.mark(villager);
    }

    @SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers event) {
        if (event.getEntityRenderer(EntityType.VILLAGER) instanceof VillagerRenderer renderer)
            renderer.addLayer(new MechanicLayer(renderer));
    }

    private MechanicLayer(LivingEntityRenderer<Villager,VillagerModel<Villager>> parent) {
        super(parent);
        var hat=CubeListBuilder.create();
        var glass=CubeListBuilder.create();
        var apron=CubeListBuilder.create();
        var gloves=CubeListBuilder.create();
        // Stamped yellow hard hat, raised central rib, miner's lamp and goggle strap.
        box(hat,GOLD,0,-9.1f,0,9.6f,3.8f,9.6f);
        box(hat,GOLD,0,-11.13f,0,2.4f,.6f,9);
        box(hat,BRASS,0,-7.35f,-.8f,10.4f,.73f,11.2f);
        box(hat,RUBBER,0,-9,-4.99f,3.45f,2.7f,.79f);
        box(hat,IRON,0,-9,-5.43f,2.74f,2.14f,.37f);
        box(hat,LENS,0,-9,-5.7f,2.08f,1.45f,.26f);
        box(hat,RUBBER,0,-4.1f,0,9.27f,1.55f,9.29f);
        box(hat,BRASS,0,-3.7f,-4.85f,2.45f,.75f,.63f);
        // Long work apron over the robe. Crossed arms keep their normal animation.
        box(apron,STEEL,0,9.9f,0,9.46f,20.9f,7.45f);
        box(apron,RUBBER,0,10.76f,0,9.9f,2.09f,7.96f);
        box(apron,BRASS,0,10.8f,-4.17f,2.7f,1.78f,.45f);
        box(apron,IRON,0,10.8f,-4.43f,1.54f,.83f,.21f);
        box(apron,RUBBER,0,15.5f,-3.85f,5.35f,4.21f,.49f);
        box(apron,BRASS,0,13.64f,-4.14f,5.46f,.6f,.25f);
        box(apron,GOLD,0,18.77f,0,9.61f,.71f,7.62f);
        box(apron,BRASS,0,19.48f,0,9.62f,.48f,7.63f);
        box(gloves,RUBBER,0,4,0,8.38f,4.29f,4.33f);
        for(int sign:new int[]{-1,1}) {
            box(hat,RUBBER,sign*2.41f,-3.79f,-4.89f,3.93f,3.2f,1.06f);
            box(hat,BRASS,sign*2.41f,-3.79f,-5.42f,3.52f,2.76f,.37f);
            box(glass,LENS,sign*2.41f,-3.79f,-5.66f,2.88f,2.08f,.23f);
            box(hat,CHROME,sign*2.41f-.67f,-4.35f,-5.83f,.87f,.4f,.15f);
            box(hat,STEEL,sign*4.85f,-4.26f,0,1.31f,4.68f,3.7f);
            box(hat,GOLD,sign*5.57f,-4.26f,0,.43f,3.28f,2.64f);
            box(apron,BRASS,sign*2.96f,4.9f,0,1.43f,11.03f,7.72f);
            box(apron,GOLD,sign*2.96f,2.43f,-3.97f,1.33f,1.08f,.29f);
            box(apron,BRASS,sign*5.01f,11.68f,0,1.48f,4.42f,4.05f);
            box(gloves,STEEL,sign*6,2,0,4.34f,8.49f,4.33f);
            box(gloves,GOLD,sign*6,.25f,0,4.46f,1.26f,4.4f);
            box(gloves,BRASS,sign*3.36f,4,0,1.27f,4.43f,4.57f);
        }
        // Retaining loop for the shaft, empty while the mechanic works.
        for(int side:new int[]{-1,1}) box(apron,RUBBER,1.6f+side*1.1f,10.7f,5.4f,.45f,2.1f,3.4f);
        box(apron,BRASS,1.6f,10.7f,7.1f,2.68f,2.13f,.54f);
        box(apron,CHROME,1.6f,10.7f,7.42f,.67f,.67f,.14f);
        box(apron,IRON,-5.13f,13.29f,-2.43f,.85f,7.96f,.75f);
        box(apron,CHROME,-5.13f,16.98f,-2.43f,2.21f,1.06f,.88f);
        for(int i:new int[]{-1,1}) box(apron,CHROME,-5.13f+i*.74f,17.83f,-2.43f,.73f,1.23f,.88f);
        helmet=bake(hat);
        visor=bake(glass);
        coat=bake(apron);
        sleeves=bake(gloves);
        var shoulder=CubeListBuilder.create();
        box(shoulder,STEEL,0,1.88f,0,4.11f,7.48f,4.18f);
        box(shoulder,GOLD,0,.18f,0,4.24f,1.17f,4.31f);
        box(shoulder,BRASS,0,.87f,0,4.22f,.28f,4.29f);
        var hand=CubeListBuilder.create();
        box(hand,STEEL,0,.89f,0,3.93f,4.52f,4.02f);
        box(hand,RUBBER,0,4.92f,0,4.14f,4.69f,4.28f);
        box(hand,BRASS,0,2.86f,0,4.25f,1.31f,4.42f);
        box(hand,CHROME,0,2.86f,-2.28f,1.08f,.75f,.26f);
        upperArm=bake(shoulder);
        forearm=bake(hand);
    }

    // Centre coordinates in model pixels, sampling the corresponding 64px tile of the machine atlas.
    private static void box(CubeListBuilder b,int tile,float x,float y,float z,float w,float h,float d) {
        b.texOffs(tile%4*64+12,tile/4*64+16).addBox(x-w/2,y-h/2,z-d/2,w,h,d);
    }

    private static ModelPart bake(CubeListBuilder b) {
        var mesh=new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("gear",b,PartPose.ZERO);
        return LayerDefinition.create(mesh,256,128).bakeRoot();
    }

    // The same model renders every villager. Store only the fields changed for a single draw.
    @Mod.EventBusSubscriber(modid=Titan.ID,value=Dist.CLIENT)
    public static final class Work {
        private record Saved(VillagerModel<?> model,boolean crossed,float bodyY,float bodyZ,
                             float bodyTilt,float headY,float headZ,HammerPose motion) {
            void restore() {
                model.root().getChild("arms").visible=crossed;
                var body=model.root().getChild("body");
                body.y=bodyY;
                body.z=bodyZ;
                body.xRot=bodyTilt;
                model.getHead().y=headY;
                model.getHead().z=headZ;
            }
        }
        private static Saved current;
        private static void reset() {
            if(current!=null) current.restore();
            current=null;
        }
        @SubscribeEvent(priority=EventPriority.LOWEST)
        public static void before(RenderLivingEvent.Pre<?,?> event) {
            if(!(event.getRenderer() instanceof VillagerRenderer renderer)) return;
            reset(); // Also covers a previous draw cancelled by another handler.
            if(!(event.getEntity() instanceof Villager v) || v.isBaby() || v.isInvisible() || !Mechanic.trained(v)) return;
            float t=Mechanic.swing(v,event.getPartialTick());
            if(t<0) return;
            var target=Mechanic.destination(v);
            float distance=target==null ? 1.1f : (float)Math.hypot(target.getX()+.5-v.getX(),target.getZ()+.5-v.getZ());
            var motion=HammerPose.at(t,distance);
            var model=renderer.getModel();
            var head=model.getHead();
            var body=model.root().getChild("body");
            var arms=model.root().getChild("arms");
            current=new Saved(model,arms.visible,body.y,body.z,body.xRot,head.y,head.z,motion);
            arms.visible=false;
            body.xRot=motion.lean();
            // Rotate about the hips, keeping the feet planted and the head at the collar.
            body.y=head.y=12-12*(float)Math.cos(body.xRot);
            body.z=head.z=-12*(float)Math.sin(body.xRot);
        }
        @SubscribeEvent(priority=EventPriority.HIGHEST)
        public static void after(RenderLivingEvent.Post<?,?> event) {
            if(current!=null && event.getRenderer().getModel()==current.model) reset();
        }
    }

    private void arm(PoseStack pose,VertexConsumer buffer,int light,int overlay,HammerPose motion,boolean right) {
        float upper=right ? motion.upper() : motion.freeArm();
        float lower=right ? motion.forearm() : motion.freeWrist();
        pose.translate((right ? HammerPose.GRIP_X : -HammerPose.GRIP_X)/16,2f/16,0);
        pose.mulPose(Axis.XP.rotation(upper-motion.lean()));
        upperArm.render(pose,buffer,light,overlay);
        pose.translate(0,HammerPose.BONE/16,0);
        pose.mulPose(Axis.XP.rotation(lower-upper));
        forearm.render(pose,buffer,light,overlay);
        pose.translate(0,HammerPose.BONE/16,0);
        pose.mulPose(Axis.XP.rotation(-lower));
    }

    private static void hammer(PoseStack pose,VertexConsumer buffer,int light,int overlay) {
        var transform=pose.last();
        for(var f:HammerModel.FACES) {
            var finish=f.finish();
            int illumination=finish.lit ? LightTexture.FULL_BRIGHT : light;
            float u=(finish.tile%4*64+32)/256f, v=(finish.tile/4*64+32)/128f;
            float du=finish.lit ? .02f : .069f, dv=du*2;
            vertex(transform,buffer,illumination,overlay,f.a(),f.normal(),u-du,v-dv,finish.tint);
            vertex(transform,buffer,illumination,overlay,f.b(),f.normal(),u-du,v+dv,finish.tint);
            vertex(transform,buffer,illumination,overlay,f.c(),f.normal(),u+du,v+dv,finish.tint);
            vertex(transform,buffer,illumination,overlay,f.d(),f.normal(),u+du,v-dv,finish.tint);
        }
    }

    private static void vertex(PoseStack.Pose pose,VertexConsumer buffer,int light,int overlay,
                              Vector3fc p,Vector3fc normal,float u,float v,int tint) {
        buffer.vertex(pose.pose(),p.x()/16,p.y()/16,p.z()/16)
            .color(tint>>16,tint>>8&255,tint&255,255).uv(u,v).overlayCoords(overlay).uv2(light)
            .normal(pose.normal(),normal.x(),normal.y(),normal.z()).endVertex();
    }

    @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,Villager v,
            float swing,float amount,float partial,float age,float yaw,float pitch) {
        if (v.isInvisible() || v.isBaby() || !Mechanic.trained(v)) return;
        var buffer=buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN));
        int overlay=LivingEntityRenderer.getOverlayCoords(v,0);
        HammerPose motion=Work.current==null || Work.current.model!=getParentModel() ? null : Work.current.motion;
        pose.pushPose();
        getParentModel().root().getChild("body").translateAndRotate(pose);
        coat.render(pose,buffer,light,overlay);
        if(motion==null) {
            pose.translate(1.6f/16,9.6f/16,6.1f/16);
            pose.mulPose(Axis.YP.rotationDegrees(90));
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.scale(.72f,.72f,.72f);
            hammer(pose,buffer,light,overlay);
        }
        pose.popPose();
        if(motion==null) {
            pose.pushPose();
            getParentModel().root().getChild("arms").translateAndRotate(pose);
            sleeves.render(pose,buffer,light,overlay);
            pose.popPose();
        }
        pose.pushPose();
        getParentModel().getHead().translateAndRotate(pose);
        helmet.render(pose,buffer,light,overlay);
        visor.render(pose,buffer,light,overlay,.14f,.76f,1,1);
        pose.popPose();
        if(motion!=null) {
            pose.pushPose();
            getParentModel().root().getChild("body").translateAndRotate(pose);
            pose.pushPose();
            arm(pose,buffer,light,overlay,motion,false);
            pose.popPose();
            arm(pose,buffer,light,overlay,motion,true);
            pose.mulPose(Axis.YP.rotation(-motion.yaw()));
            pose.mulPose(Axis.XP.rotation(motion.tilt()));
            hammer(pose,buffer,light,overlay);
            pose.popPose();
        }
    }
}
