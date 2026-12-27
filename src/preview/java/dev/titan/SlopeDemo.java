package dev.titan;

import dev.titan.client.TitanSettingsScreen;
import java.io.File;
import java.util.function.Consumer;
import net.minecraft.client.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

/** Interactive-client QA only. Hot deployment in terracotta, camera inspection and a recessed tunnel. */
final class SlopeDemo {
    static final BlockPos SITE=new BlockPos(0,-53,0), WALL=SITE.offset(0,0,31);
    static void build(ServerPlayer p) {
        var l=p.serverLevel();
        l.setDayTime(10300);
        l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,l.getServer());
        l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());
        for(int x=-20;x<=20;x++) for(int z=-24;z<=17;z++) {
            int height=(int)Math.floor(-1.9-x*.39-z*.23+Math.cos(.42*z)*.64);
            if(x==0 && z==0) height=-1;
            int mesa=Math.abs(x)>13 || z<-15 ? 5 : 0;
            for(int y=-7;y<=height+mesa;y++) {
                var b=y==height+mesa ? Blocks.ORANGE_TERRACOTTA : y%5==0 ? Blocks.TERRACOTTA
                    : y%3==0 ? Blocks.YELLOW_TERRACOTTA : y%4==0 ? Blocks.WHITE_TERRACOTTA : Blocks.RED_TERRACOTTA;
                l.setBlock(SITE.offset(x,y,z),b.defaultBlockState(),2);
            }
        }
        l.setBlockAndUpdate(SITE.offset(3,0,-2),Blocks.CHEST.defaultBlockState());
        l.setBlockAndUpdate(SITE,Titan.CORE.get().defaultBlockState());
        var r=(Rig)l.getBlockEntity(SITE);
        r.items.setStackInSlot(0,new ItemStack(Items.COAL,12));
        r.command(0);
        for(int x=-10;x<=10;x++) for(int z=-10;z<=9;z++) {
            int top=z<=-4 ? 10 : -1;
            for(int y=-7;y<=top;y++)
                l.setBlock(WALL.offset(x,y,z),(y==-1 || y==5 ? Blocks.TERRACOTTA :
                    y==2 ? Blocks.RED_TERRACOTTA : Blocks.ORANGE_TERRACOTTA).defaultBlockState(),2);
        }
        l.setBlockAndUpdate(WALL,Titan.SHORT.get().defaultBlockState().setValue(CoreBlock.DIG,Direction.NORTH));
        var wall=(Rig)l.getBlockEntity(WALL);
        wall.items.setStackInSlot(0,new ItemStack(Items.COAL,12));
        p.getAbilities().flying=true;
        p.onUpdateAbilities();
        p.teleportTo(l,8,-46.7,9,151,26);
    }
    static void server(Minecraft mc,Consumer<ServerPlayer> c) {
        var s=mc.getSingleplayerServer();
        s.execute(()->c.accept(s.getPlayerList().getPlayers().get(0)));
    }
    static void shot(Minecraft mc,String name) throws Exception {
        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            img.writeToFile(new File("slope-"+name+".png"));
        }
        var r=(Rig)mc.level.getBlockEntity(SITE);
        System.out.println("Slope frame "+name+" "+r.state+" ext="+r.extension+" feet="+
            r.foundation.span(0)+","+r.foundation.span(1)+","+r.foundation.span(2)+","+r.foundation.span(3));
    }
    static void tick(Minecraft mc,int t) throws Exception {
        if(mc.screen instanceof TitanSettingsScreen) mc.setScreen(null);
        mc.getToasts().clear();
        if(t==5) mc.options.fov().set(56);
        if(t==12) {
            shot(mc,"before");
            server(mc,p->{
                p.teleportTo(p.serverLevel(),2,-51,4.2,161,32);
                NetworkHooks.openScreen(p,(Rig)p.serverLevel().getBlockEntity(SITE),SITE);
            });
        }
        if(t==102) {
            if(!(mc.player.containerMenu instanceof Panel panel) || panel.hint()!=Panel.Hint.OBSTRUCTED)
                throw new AssertionError("missing clearance warning");
            shot(mc,"hold");
            mc.player.closeContainer();
            server(mc,p->p.teleportTo(p.serverLevel(),8,-46.7,9,151,26));
        }
        if(t==103) server(mc,p->p.serverLevel().removeBlock(SITE.offset(3,0,-2),false));
        if(t==130) shot(mc,"unfold");
        if(t==255) {
            shot(mc,"site");
            var r=(Rig)mc.level.getBlockEntity(SITE);
            if(r.extension<160 || r.foundation.span(1)==0) throw new AssertionError("site did not clear or no support");
            var bounds=new AABB(SITE.offset(5,0,-5)).deflate(.37);
            if(mc.level.noCollision(null,bounds)) throw new AssertionError("client is missing contacts");
            server(mc,p->p.teleportTo(p.serverLevel(),6,-52.8,4.3,171,1));
        }
        if(t==259) mc.options.fov().set(36);
        if(t==272) shot(mc,"beacon");
        if(t==275) server(mc,p->p.teleportTo(p.serverLevel(),8,-51.4,5,141,15));
        if(t==278) mc.options.fov().set(65);
        if(t==293) {
            shot(mc,"legs");
            server(mc,p->{
                p.teleportTo(p.serverLevel(),6,-51.5,40,150,-8);
                ((Rig)p.serverLevel().getBlockEntity(WALL)).command(0);
            });
        }
        if(t==308) {
            shot(mc,"tunnel");
            server(mc,p->p.teleportTo(p.serverLevel(),-1.75,-50.25,30.12,-103,-15));
        }
        if(t==310) mc.options.fov().set(52);
        if(t>=315 && t<356) {
            var w=(Rig)mc.level.getBlockEntity(WALL);
            if(w.state==Rig.State.CUTTING && w.phase==w.cutTicks()-2) {
                shot(mc,w.index==75 ? "contact" : "second");
                System.out.println("Tunnel contact "+w.target()+" at "+w.head(0));
            }
        }
        if(t==360) {
            var w=(Rig)mc.level.getBlockEntity(WALL);
            if(w.wear<1 || w.index<76) throw new AssertionError("no contact after three empty layers");
            System.out.println("Slope checks passed");
            mc.stop();
        }
    }
}
