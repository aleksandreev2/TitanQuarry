package dev.titan;

import dev.titan.client.PanelScreen;
import dev.titan.client.TitanSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import java.io.File;
import java.util.*;
import java.util.function.BiConsumer;

/** Isolated workshop test. No handlers or test structures from this source set ship in the jar. */
@Mod.EventBusSubscriber(modid=Titan.ID,value=Dist.CLIENT)
public final class IndustryDemo {
    private static final BlockPos CORE=new BlockPos(0,-53,0);
    private static final Set<String> heard=new HashSet<>();
    private static final List<SoundInstance> loops=new ArrayList<>();
    private static int now;

    @SubscribeEvent public static void sound(PlaySoundEvent event) {
        if(!Boolean.getBoolean("titan.industry")) return;
        SoundInstance sample=event.getSound();
        if(sample!=null && sample.getLocation().getNamespace().equals(Titan.ID)) {
            var id=event.getName();
            heard.add(id);
            if(sample.isLooping()) loops.add(sample);
            System.out.println("Workshop audio "+now+" "+id);
        }
    }
    static void build(ServerPlayer p) {
        var l=p.serverLevel();
        l.setDayTime(12600);
        l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,l.getServer());
        l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());
        for(int x=-18;x<=18;x++) for(int z=-20;z<=12;z++) {
            boolean inside=Math.abs(x)<=2 && z<0 && z>=-5;
            Block floor=inside ? ((x+2*z)%4==0 ? Blocks.IRON_ORE : Blocks.STONE)
                : Math.abs(x)==5 || z==-8 || z==3 ? Blocks.YELLOW_TERRACOTTA
                : Math.abs(x)>8 || z<-10 || z>6 ? Blocks.GRASS_BLOCK
                : Math.abs(x)==4 || z==-7 || z==2 ? Blocks.POLISHED_BLACKSTONE : Blocks.POLISHED_ANDESITE;
            l.setBlock(CORE.offset(x,-1,z),floor.defaultBlockState(),2);
            if(inside) l.setBlock(CORE.offset(x,-2,z),Blocks.COPPER_ORE.defaultBlockState(),2);
            if(Math.abs(x)==7 && (z==-8 || z==1) || z==-10 && Math.abs(x)==4) {
                for(int y=0;y<4;y++) l.setBlock(CORE.offset(x,y,z),
                    (y==0 ? Blocks.DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICK_WALL).defaultBlockState(),2);
                l.setBlock(CORE.offset(x,4,z),Blocks.LANTERN.defaultBlockState(),2);
            } else if(Math.abs(x)==8 || z==-10)
                l.setBlock(CORE.offset(x,0,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState(),2);
        }
        l.setBlockAndUpdate(CORE,Titan.CORE.get().defaultBlockState());
        var r=(Rig)l.getBlockEntity(CORE);
        r.width=5;
        r.open=false;
        r.state=Rig.State.CLOSED;
        r.items.setStackInSlot(0,new ItemStack(Items.COAL,7));
        for(var kind:Upgrade.values()) p.getInventory().setItem(9+kind.ordinal(),kind.stack());
        p.getAbilities().flying=true;
        p.onUpdateAbilities();
        p.teleportTo(l,4.4,-50.1,6.1,155,23);
    }
    static void view(ViewportEvent.ComputeCameraAngles e,int t) {
        boolean close=t>=205 && t<282 || t>=344 && t<395;
        e.setYaw(close ? 160 : 155);
        e.setPitch(close ? 10 : 21);
    }
    private static void server(Minecraft mc,BiConsumer<ServerPlayer,Rig> action) {
        var server=mc.getSingleplayerServer();
        server.execute(()->action.accept(server.getPlayerList().getPlayers().get(0),
            (Rig)server.overworld().getBlockEntity(CORE)));
    }
    private static void shot(Minecraft mc,String id) throws Exception {
        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            img.writeToFile(new File("industry-"+id+".png"));
        }
        var r=(Rig)mc.level.getBlockEntity(CORE);
        System.out.println("Industry frame "+id+" mask="+r.upgradeMask()+" wear="+r.wear+" "+r.state);
    }
    private static void shift(Minecraft mc,Panel m,int slot) {
        mc.gameMode.handleInventoryMouseClick(m.containerId,slot,0,ClickType.QUICK_MOVE,mc.player);
    }
    static void tick(Minecraft mc,int t) throws Exception {
        now=t;
        if(mc.screen instanceof TitanSettingsScreen) mc.setScreen(null);
        if(t<60) mc.getToasts().clear();
        if(t==4) { mc.options.fov().set(57); mc.options.hideGui=true; }
        if(t==12) server(mc,(p,r)->NetworkHooks.openScreen(p,r,CORE));
        if(t==20) shot(mc,"sockets");
        if(t==22) {
            var m=((PanelScreen)mc.screen).getMenu();
            for(int i=0;i<4;i++) shift(mc,m,m.bagStart()+i);
        }
        if(t==34) {
            shot(mc,"panel");
            if(((Rig)mc.level.getBlockEntity(CORE)).upgradeMask()!=15) throw new AssertionError("client rack not synced");
        }
        if(t==37) mc.player.closeContainer();
        if(t==43) server(mc,(p,r)->r.command(0));
        if(t==137) shot(mc,"deploy");
        if(t==204 || t==343) server(mc,(p,r)->p.teleportTo(p.serverLevel(),2.35,-52.1,4.7,160,12));
        if(t==229) shot(mc,"running");
        if(t==252) server(mc,(p,r)->r.command(0));
        if(t==256) shot(mc,"steam");
        if(t==281 || t==394) server(mc,(p,r)->p.teleportTo(p.serverLevel(),4.4,-50.1,6.1,155,23));
        if(t==281) server(mc,(p,r)->{
            r.upgrades.setStackInSlot(2,Upgrade.FORTUNE.stack());
            r.restoreWear(5660);
            r.command(0);
        });
        if(t==301) shot(mc,"fortune");
        if(t==324) server(mc,(p,r)->{
            r.command(0);
            r.upgrades.setStackInSlot(2,Upgrade.SILK.stack());
            r.command(0);
        });
        if(t==337) shot(mc,"silk");
        if(t==346) server(mc,(p,r)->r.restoreWear(r.tier.life-1));
        if(t==375) {
            shot(mc,"broken");
            if(!((Rig)mc.level.getBlockEntity(CORE)).broken()) throw new AssertionError("expected breakdown");
        }
        if(t==395) server(mc,(p,r)->{
            r.restoreWear(0);
            r.command(0);
        });
        if(t==421) shot(mc,"repaired");
        if(t==442) server(mc,(p,r)->r.command(0));
        if(t==471) {
            for(var name:List.of("drive","drill","winch","start","lock","vent","breakdown","turbine"))
                if(!heard.contains("machine."+name)) throw new AssertionError("Missing audio "+name);
            for(var loop:loops) if(mc.getSoundManager().isActive(loop)) throw new AssertionError("stuck sound "+loop.getLocation());
            System.out.println("Industry audio verified, loops stopped");
        }
        if(t==475 || t==500) server(mc,(p,r)->{
            var state=r.getBlockState().setValue(CoreBlock.DIG,t==475 ? Direction.NORTH : Direction.UP);
            p.serverLevel().setBlockAndUpdate(CORE,state);
            if(t==500) r.command(0);
        });
        if(t==490) shot(mc,"wall");
        if(t==519) shot(mc,"ceiling");
    }
}
