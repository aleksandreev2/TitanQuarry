package dev.titan;

import com.mojang.blaze3d.platform.InputConstants;
import dev.titan.client.MechanicScreen;
import dev.titan.client.TitanSettingsScreen;
import java.io.File;
import java.util.function.Consumer;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.event.ViewportEvent;
import org.lwjgl.glfw.GLFW;

/** Client-only visual regression scene. Requires -Ppreview -Pbeer. */
final class BeerDemo {
    private static int id;
    private static boolean given;
    private static final InteractionHand MAIN=InteractionHand.MAIN_HAND, OFF=InteractionHand.OFF_HAND;
    static void build(ServerPlayer p,Rig r) {
        var level=p.serverLevel();
        var v=level.getEntitiesOfClass(Villager.class,new AABB(r.getBlockPos()).inflate(10)).get(0);
        id=v.getId();
        v.moveTo(.5,-53,1.5,-65,0);
        v.setYHeadRot(-65);
        v.setYBodyRot(-65);
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(level,3.3,-53,3.2,120,6);
        r.payment.setStackInSlot(0,new ItemStack(Items.EMERALD,2));
    }
    static void view(ViewportEvent.ComputeCameraAngles e) {
        boolean front=Minecraft.getInstance().options.getCameraType()==CameraType.THIRD_PERSON_FRONT;
        e.setYaw(front ? 146 : 124);
        e.setPitch(front ? 12 : 5);
    }
    private static void server(Minecraft mc,Consumer<ServerPlayer> op) {
        var s=mc.getSingleplayerServer();
        s.execute(()->op.accept(s.getPlayerList().getPlayers().get(0)));
    }
    private static void shot(Minecraft mc,String name) throws Exception {
        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            img.writeToFile(new File("titan-beer-"+name+".png"));
        }
        System.out.println("Beer "+name+" "+mc.screen);
    }
    private static void click(Minecraft mc,int w,int h,int x,int y) {
        var s=mc.screen;
        if(s==null || !s.mouseClicked((s.width-w)/2+x,(s.height-h)/2+y,0))
            throw new AssertionError("Missing button at "+x+","+y+" in "+s);
    }
    private static void swap(ServerPlayer p) {
        ItemStack a=p.getItemInHand(MAIN);
        p.setItemInHand(MAIN,p.getItemInHand(OFF));
        p.setItemInHand(OFF,a);
    }
    private static void drink(Minecraft mc,int t,int start,int expected) {
        if(t<start || t>start+45) return;
        var stack=mc.player.getMainHandItem();
        int left=stack.is(Titan.BEER.get()) ? stack.getCount() : 0;
        // Even with a slow recording frame, wait for the server to finish the sip.
        mc.options.keyUse.setDown(left>expected);
        if(t==start+45 && left!=expected)
            throw new AssertionError("Expected "+expected+" mugs after drinking, got "+left);
    }
    static void tick(Minecraft mc,int t) throws Exception {
        if(t<15 && mc.screen instanceof TitanSettingsScreen) mc.setScreen(null);
        if(t<150) mc.getToasts().clear();
        if(t==15) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.fov().set(62);
            mc.options.hideGui=false;
            server(mc,p->{
                p.interactOn(p.serverLevel().getEntity(id),MAIN);
                p.setItemInHand(MAIN,new ItemStack(Titan.BEER.get(),5));
            });
        }
        if(t==22) mc.setScreen(null);
        if(t==34) shot(mc,"hand");
        if(t==36 || t==49) server(mc,BeerDemo::swap);
        if(t==47) shot(mc,"left");
        if(t==51) server(mc,p->p.teleportTo(p.serverLevel(),3.3,-53,3.2,-34,-12));
        if(t==55) {
            mc.options.fov().set(39);
            mc.options.hideGui=true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        if(t==64) shot(mc,"third");
        if(t==68) {
            mc.options.hideGui=false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.fov().set(62);
            server(mc,p->p.teleportTo(p.serverLevel(),3.3,-53,3.2,124,5));
        }
        if(t==75) KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_L));
        if(t==85) click(mc,306,214,57,194);
        if(t==90) click(mc,312,220,69,172);
        if(t==94) click(mc,312,220,161,115);
        if(t==100) shot(mc,"recipe");
        if(t==105) mc.setScreen(null);
        if(t==106) server(mc,p->((Villager)p.serverLevel().getEntity(id)).setNoAi(false));
        if(t>106 && t<160) server(mc,p->{
            var v=(Villager)p.serverLevel().getEntity(id);
            if(!given && Mechanic.swing(v,0)>=0) {
                v.getRandom().setSeed(0);
                p.interactOn(v,MAIN);
                given=Mechanic.treatedToday(v);
                System.out.println("Beer accepted="+given);
            }
        });
        if(t==146) shot(mc,"gift");
        if(t==180) server(mc,p->{
            var r=(Rig)p.serverLevel().getBlockEntity(new net.minecraft.core.BlockPos(0,-53,0));
            System.out.println("Beer repair "+r.remaining()+" payment "+r.payment.getStackInSlot(0));
            if(r.broken() || r.payment.getStackInSlot(0).getCount()!=2)
                throw new AssertionError("Free repair did not finish");
            var v=(Villager)p.serverLevel().getEntity(id);
            v.setNoAi(true);
            v.moveTo(.5,-53,1.5,-65,0);
            v.setYHeadRot(-65);
            v.setYBodyRot(-65);
            p.interactOn(v,MAIN);
        });
        if(t==194) {
            shot(mc,"refusal");
            if(!(mc.screen instanceof MechanicScreen) || mc.player.getMainHandItem().getCount()!=4)
                throw new AssertionError("Missing refusal or extra mug consumed");
        }
        if(t==202) mc.screen.onClose();
        if(t==204) server(mc,p->p.teleportTo(p.serverLevel(),3.3,-53,3.2,149,-12));
        drink(mc,t,205,3);
        if(t==226) shot(mc,"sip");
        if(t==252) {
            if(!mc.player.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SPEED) ||
                    !mc.player.hasEffect(net.minecraft.world.effect.MobEffects.SATURATION))
                throw new AssertionError("Missing beer effects");
            mc.setScreen(new InventoryScreen(mc.player));
        }
        if(t==260) shot(mc,"effects");
        if(t==264) {
            mc.setScreen(null);
            server(mc,p->p.teleportTo(p.serverLevel(),3.6,-53,5.4,-51,-20));
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.options.fov().set(48);
        }
        drink(mc,t,273,2);
        drink(mc,t,329,1);
        drink(mc,t,500,0);
        if(t==317) shot(mc,"sick");
        if(t==375) shot(mc,"fall");
        if(t==411) {
            shot(mc,"down");
            if(!BeerExcess.isDown(mc.player)) throw new AssertionError("Third mug, no fall");
            mc.options.keyUp.setDown(true);
        }
        if(t==431) {
            mc.options.keyUp.setDown(false);
            if(mc.player.distanceToSqr(3.6,-53,5.4)>.02) throw new AssertionError("Moved while down");
        }
        if(t==450) shot(mc,"stirring");
        if(t==464) shot(mc,"rising");
        if(t==490) {
            if(BeerExcess.isDown(mc.player)) throw new AssertionError("Stuck after fall");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.fov().set(65);
            server(mc,p->p.teleportTo(p.serverLevel(),3.6,-53,5.4,149,7));
        }
        if(t==570) shot(mc,"blackout");
        if(t==619) shot(mc,"floor");
        if(t==638) shot(mc,"up");
        if(t==663) {
            shot(mc,"awake");
            if(BeerExcess.isDown(mc.player) || !mc.player.getMainHandItem().is(Items.GLASS_BOTTLE))
                throw new AssertionError("Control not returned or mug count wrong");
        }
        if(t==671) mc.options.keyUp.setDown(true);
        if(t==679) {
            mc.options.keyUp.setDown(false);
            if(mc.player.distanceToSqr(3.6,-53,5.4)<.1) throw new AssertionError("Could not walk after waking");
            System.out.println("Beer controls restored");
        }
    }
}
