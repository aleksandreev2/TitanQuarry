package dev.titan;

import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.network.NetworkHooks;
import dev.titan.client.PanelScreen;
import dev.titan.client.MechanicScreen;

/** A real breakdown and repair, staged only in the disposable preview world. */
final class RepairDemo {
    private static int id;
    private static final BlockPos CORE=new BlockPos(0,-53,0);
    private static boolean working;
    private static int last=-1;
    private static float lastYaw=55, yaw=55;
    static void build(ServerPlayer p,Rig r) {
        var level=p.serverLevel();
        level.setDayTime(11100);
        for(int x=-3;x<=5;x++) for(int z=1;z<=10;z++) {
            level.setBlockAndUpdate(CORE.offset(x,0,z),Blocks.AIR.defaultBlockState());
            if(Math.abs(x)<2) level.setBlockAndUpdate(CORE.offset(x,-1,z),Blocks.STONE_BRICKS.defaultBlockState());
        }
        for(int z:new int[]{3,7}) {
            level.setBlockAndUpdate(CORE.offset(-3,0,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            level.setBlockAndUpdate(CORE.offset(-3,1,z),Blocks.LANTERN.defaultBlockState());
        }
        level.setBlockAndUpdate(CORE.offset(-3,0,4),Blocks.CRAFTING_TABLE.defaultBlockState());
        level.setBlockAndUpdate(CORE.offset(-3,0,5),Blocks.ANVIL.defaultBlockState());
        for(int z=-6;z<11;z+=2) {
            for(int y=0;y<4;y++) level.setBlockAndUpdate(CORE.offset(-7,y,z),Blocks.SPRUCE_LOG.defaultBlockState());
            for(int y=3;y<8;y++) for(int a=-1;a<=1;a++) for(int b=-1;b<=1;b++)
                level.setBlockAndUpdate(CORE.offset(-7+a,y,z+b),Blocks.SPRUCE_LEAVES.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true));
        }
        p.getAbilities().flying=false;
        p.onUpdateAbilities();
        p.teleportTo(level,3.9,-53,4.0,65,4);
        r.open=true;
        r.extension=Rig.DEPLOY;
        r.index=40;
        r.state=Rig.State.READY;
        p.getInventory().setItem(9,new ItemStack(Items.EMERALD,4));
        r.items.setStackInSlot(1,new ItemStack(Items.DIRT,40));
        r.restoreWear(r.tier.life-1);
        r.command(0);
        var v=EntityType.VILLAGER.create(level);
        v.setNoAi(true);
        v.setAge(0);
        v.moveTo(.5,-53,5.5,180,0);
        v.setYHeadRot(180);
        v.setYBodyRot(180);
        level.addFreshEntity(v);
        id=v.getId();
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Titan.HAMMER.get()));
    }
    static void view(ViewportEvent.ComputeCameraAngles e,int time) {
        float angle=lastYaw+(yaw-lastYaw)*(float)e.getPartialTick();
        e.setYaw(time<210 ? 75 : angle);
        e.setPitch(time<210 ? 5 : 6-3*PathPlan.smooth((angle-55)/25));
    }
    private static void shot(Minecraft mc,String name) throws Exception {
        try(var frame=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            frame.writeToFile(new File("titan-repair-"+name+".png"));
        }
    }
    private static void server(Minecraft mc,java.util.function.Consumer<ServerPlayer> op) {
        var s=mc.getSingleplayerServer();
        s.execute(()->op.accept(s.getPlayerList().getPlayers().get(0)));
    }
    private static void open(ServerPlayer p) {
        NetworkHooks.openScreen(p,(Rig)p.serverLevel().getBlockEntity(CORE),CORE);
    }
    private static void choose(Minecraft mc,int y) {
        if(!(mc.screen instanceof MechanicScreen s) || !s.mouseClicked((s.width-306)/2+242,(s.height-214)/2+y,0))
            throw new AssertionError("Missing dialogue choice at "+y+" in "+mc.screen);
    }
    static void tick(Minecraft mc,int t) throws Exception {
        if(t==20) {
            mc.options.fov().set(54);
            server(mc,p->p.interactOn(p.serverLevel().getEntity(id),InteractionHand.MAIN_HAND));
        }
        if(t==30) choose(mc,195);
        if(t==34) server(mc,p->{
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            p.interactOn(p.serverLevel().getEntity(id),InteractionHand.MAIN_HAND);
        });
        if(t==60) shot(mc,"talk");
        if(t==86) choose(mc,91);
        if(t==115) shot(mc,"guide");
        if(t==148) choose(mc,116);
        if(t==180) shot(mc,"report");
        if(t==205) choose(mc,195);
        if(t==207) server(mc,p->{
            p.teleportTo(p.serverLevel(),4.04,-53,-.18,70,4);
            open(p);
        });
        if(t==222 && mc.screen instanceof PanelScreen s)
            mc.gameMode.handleInventoryMouseClick(s.getMenu().containerId,s.getMenu().bagStart(),0,
                net.minecraft.world.inventory.ClickType.QUICK_MOVE,mc.player);
        if(t==238) shot(mc,"before");
        if(t==250) {
            mc.player.closeContainer();
            mc.setScreen(new Screen(Component.empty()) {
                @Override public boolean isPauseScreen(){return false;}
            });
        }
        if(t==261) server(mc,p->{
            var v=(Villager)p.serverLevel().getEntity(id);
            v.setNoAi(false);
        });
        if(t==270) shot(mc,"walk");
        if(mc.level.getEntity(id) instanceof Villager v) {
            lastYaw=yaw;
            float bearing=(float)Math.toDegrees(Math.atan2(mc.player.getX()-v.getX(),v.getZ()-mc.player.getZ()));
            float desired=working ? 72 : Math.min(72,bearing+19);
            yaw+=Math.max(-1.6f,Math.min(1.6f,(desired-yaw)*.32f));
            int swing=(int)Math.floor(Mechanic.swing(v,0));
            if(swing>=0) {
                if(!working) System.out.println("Repair start "+t+" distance "+v.position());
                working=true;
                if(swing!=last && (swing==6 || swing==11 || swing==12 || swing==22 || swing==27 || swing==28 || swing==43 || swing==54))
                    shot(mc,"swing-"+swing);
            }
            last=swing;
        }
        if(t%30==0) server(mc,p->{
            var r=(Rig)p.serverLevel().getBlockEntity(CORE);
            var v=(Villager)p.serverLevel().getEntity(id);
            System.out.println("Repair tick "+t+" "+r.state+" "+r.inService()+" "+r.remaining()+" "+r.payment.getStackInSlot(0)+" "+v.position());
        });
        if(t==381) shot(mc,"done");
        if(t==393) server(mc,RepairDemo::open);
        if(t==416) shot(mc,"after");
        if(t==452) server(mc,p->{
            var r=(Rig)p.serverLevel().getBlockEntity(CORE);
            if(r.broken() || r.payment.getStackInSlot(0).getCount()!=3 || !r.running)
                throw new AssertionError("Payment or resume failed");
            System.out.println("Dialogue, payment and resume verified");
        });
        // Exercise the other two topics and the vanilla merchant transition after recording.
        if(t==454) mc.player.closeContainer();
        if(t==457) server(mc,p->{
            var v=(Villager)p.serverLevel().getEntity(id);
            v.setNoAi(true);
            v.moveTo(.5,-53,1.5,180,0);
            v.setVillagerData(v.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.TOOLSMITH));
            p.interactOn(v,InteractionHand.MAIN_HAND);
        });
        if(t==467) choose(mc,166);
        if(t==477) shot(mc,"story");
        if(t==479) choose(mc,141);
        if(t==488) shot(mc,"price");
        if(t==492 && mc.screen instanceof MechanicScreen s)
            s.mouseClicked((s.width-306)/2+160,(s.height-214)/2+195,0);
        if(t==506) {
            shot(mc,"trade");
            if(!(mc.screen instanceof net.minecraft.client.gui.screens.inventory.MerchantScreen))
                throw new AssertionError("Trade button missed merchant screen");
            System.out.println("Workshop trade verified");
        }
    }
}
