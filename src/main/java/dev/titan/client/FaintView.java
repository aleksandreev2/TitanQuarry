package dev.titan.client;

import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.titan.BeerExcess;
import dev.titan.Titan;
import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.joml.Quaternionf;

/** A client pose only. The player and the server collision box never move. */
@Mod.EventBusSubscriber(modid=Titan.ID,value=Dist.CLIENT)
public final class FaintView {
    private record Rest(long start,Vec3 axis,float yaw,float slide,float length) {}
    private record Frame(PoseStack.Pose original,Vec3 label,float pitch,float pitchOld,float yaw,float yawOld) {}
    private static final Map<Player,Rest> REST=new MapMaker().weakKeys().makeMap();
    private static final Map<Player,Frame> FRAMES=new MapMaker().weakKeys().makeMap();

    private static float ease(float from,float to,float t) {
        float s=Mth.clamp((t-from)/(to-from),0,1);
        return s*s*(3-2*s);
    }

    private static float down(float t) {
        float fall=ease(0,1,Mth.square(Mth.clamp(t/17,0,1)));
        float rebound=t>17 && t<20 ? .022f*Mth.square(Mth.sin((t-17)*Mth.PI/3)) : 0;
        return (fall-rebound)*(1-ease(92,118,t));
    }

    private static float room(Player p,Vec3 dir) {
        for(int n=1;n<=17;n++) {
            var probe=p.position().add(dir.scale(n*.10));
            if(!p.level().noCollision(p,new AABB(probe,probe).inflate(.28,.25,.28).move(0,.30,0)))
                return .28f+(n-1)*.10f;
        }
        return 1.98f;
    }

    // Prefer falling back; shift the heels or turn sideways beside a wall.
    private static Rest rest(Player p,float t) {
        long start=p.level().getGameTime()-Mth.floor(t);
        Rest best=REST.get(p);
        if(best!=null && best.start()==start) return best;
        float score=-100;
        for(int turn:new int[]{0,90,-90,45,-45}) {
            float yaw=p.yBodyRot+turn;
            var dir=Vec3.directionFromRotation(0,yaw).scale(-1);
            float front=room(p,dir),back=room(p,dir.scale(-1));
            float length=Math.min(1,(front+back-.06f)/1.91f);
            float slide=Mth.clamp(.30f,1.91f*length-front,back-.04f);
            float candidate=length*10-slide-Math.abs(turn)*.004f;
            if(candidate>score) {
                best=new Rest(start,dir,yaw,slide,length);
                score=candidate;
            }
            if(turn==0 && length==1 && slide<.55f) break;
        }
        REST.put(p,best);
        return best;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void begin(RenderPlayerEvent.Pre e) {
        var p=e.getEntity();
        float partial=e.getPartialTick(), t=BeerExcess.elapsed(p,partial);
        if(t<0) return;
        Rest rest=rest(p,t);
        float f=down(t),angle=f*Mth.HALF_PI;
        float sweep=Mth.sin(angle);
        float wake=ease(68,86,t)*(1-ease(95,111,t));
        float lift=(.17f+.005f*Mth.sin(t*.18f)+.029f*wake)*sweep;
        var dir=rest.axis();
        var stack=e.getPoseStack();
        Vec3 label=dir.scale((1.20*rest.length()-rest.slide())*sweep)
            .add(0,-1.33f*(1-Mth.cos(angle)),0);
        FRAMES.put(p,new Frame(stack.last(),label,p.getXRot(),p.xRotO,p.yHeadRot,p.yHeadRotO));
        // Let the head start moving before the body. Restore the original look in Post
        // so this pose never steers the player or sends rotation packets.
        float settle=ease(0,16,t)*(1-ease(102,119,t));
        float pitch=10+25*wake+8*Mth.sin(Mth.PI*ease(0,15,t));
        p.setXRot(Mth.lerp(settle,p.getXRot(),pitch));
        p.xRotO=Mth.lerp(settle,p.xRotO,pitch);
        float turn=14-23*ease(68,89,t);
        p.yHeadRot=Mth.rotLerp(settle,p.yHeadRot,p.yBodyRot+turn);
        p.yHeadRotO=Mth.rotLerp(settle,p.yHeadRotO,p.yBodyRotO+turn);
        stack.pushPose();
        stack.translate(-dir.x*rest.slide()*sweep,lift,-dir.z*rest.slide()*sweep);
        stack.mulPose(new Quaternionf().rotationAxis(angle,(float)dir.z,0,(float)-dir.x));
        float body=Mth.rotLerp(partial,p.yBodyRotO,p.yBodyRot);
        stack.mulPose(Axis.YP.rotationDegrees(Mth.wrapDegrees(body-rest.yaw())*f));
        float sway=Mth.sin(f*Mth.PI)*(t<20 ? 6f : -3f);
        stack.mulPose(Axis.ZP.rotationDegrees(sway));
        stack.scale(1,Mth.lerp(f,1,rest.length()),1);
    }

    // The name is drawn before RenderPlayerEvent.Post. Restore its billboard axes,
    // leaving vanilla in control of team privacy, visibility and scoreboard text.
    @SubscribeEvent public static void name(RenderNameTagEvent e) {
        if(!(e.getEntity() instanceof Player p)) return;
        Frame frame=FRAMES.get(p);
        if(frame==null) return;
        var stack=e.getPoseStack();
        stack.last().pose().set(frame.original().pose());
        stack.last().normal().set(frame.original().normal());
        Vec3 d=frame.label();
        stack.translate(d.x,d.y,d.z);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void end(RenderPlayerEvent.Post e) {
        var p=e.getEntity();
        Frame frame=FRAMES.remove(p);
        if(frame==null) return;
        p.setXRot(frame.pitch());
        p.xRotO=frame.pitchOld();
        p.yHeadRot=frame.yaw();
        p.yHeadRotO=frame.yawOld();
        e.getPoseStack().popPose();
    }

    // Forge exposes camera angles but not translation. This is Camera.setPosition(Vec3)
    // in 1.20.1; the setter also updates block position for fog and lighting.
    private static final class CameraMove {
        static final Method SET=ObfuscationReflectionHelper.findMethod(Camera.class,"m_90581_",Vec3.class);
    }

    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles e) {
        Camera camera=e.getCamera();
        if(!(camera.getEntity() instanceof Player p)) return;
        float partial=(float)e.getPartialTick(),t=BeerExcess.elapsed(p,partial);
        if(t<0) return;
        float f=down(t);
        Vec3 feet=p.getPosition(partial);
        Vec3 original=camera.getPosition();
        Vec3 eye;
        if(!camera.isDetached()) {
            float waking=ease(68,92,t);
            float wobble=Mth.sin(t*.38f)*Mth.sin(Mth.PI*f);
            eye=new Vec3(original.x,Mth.lerp(f,original.y,feet.y+.32+.05*waking),original.z);
            e.setRoll(e.getRoll()+f*(62-17*waking)+wobble*5);
            e.setPitch(Mth.lerp(f,e.getPitch(),7f-6*waking)+wobble*4);
        } else {
            // Use vanilla's already mirrored view vector for both third-person modes.
            var rest=rest(p,t);
            var shift=rest.axis().scale((.86*rest.length()-rest.slide())*f).add(0,-.93*f,0);
            Vec3 focus=feet.add(0,p.getEyeHeight(),0).add(shift);
            eye=original.add(shift);
            var hit=p.level().clip(new ClipContext(focus,eye,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(hit.getType()!=HitResult.Type.MISS)
                eye=focus.add(eye.subtract(focus).normalize().scale(Math.max(0,focus.distanceTo(hit.getLocation())-.18)));
        }
        try { CameraMove.SET.invoke(camera,eye); }
        catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
    }

    @SubscribeEvent public static void hands(RenderHandEvent e) {
        var p=Minecraft.getInstance().player;
        if(p!=null && BeerExcess.isDown(p)) e.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void eyes(RenderGuiEvent.Post e) {
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.getCameraEntity()!=mc.player || !mc.options.getCameraType().isFirstPerson()) return;
        float t=BeerExcess.elapsed(mc.player,e.getPartialTick());
        if(t<0) return;
        float closed=ease(4,20,t)*(1-ease(68,92,t));
        if(closed<=0) return;
        GuiGraphics g=e.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0,0,600);
        try { eyelids(g,closed); }
        finally { g.pose().popPose(); }
    }

    private static void eyelids(GuiGraphics g,float closed) {
        int w=g.guiWidth(),h=g.guiHeight();
        if(closed>=.999f) {
            g.fill(0,0,w,h,0xff000000);
            return;
        }
        int y=Math.round(h*.51f*closed),feather=Math.max(1,Math.round(.13f*h*closed));
        int shade=Math.round(145*closed)<<24;
        g.fill(0,0,w,h,shade);
        g.fill(0,0,w,y,0xff000000);
        g.fillGradient(0,y,w,y+feather,0xff000000,0);
        g.fillGradient(0,h-y-feather,w,h-y,0,0xff000000);
        g.fill(0,h-y,w,h,0xff000000);
    }
}
