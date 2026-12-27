package dev.titan;

import dev.titan.client.PanelScreen;
import dev.titan.client.TitanSettingsScreen;
import java.io.File;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.network.NetworkHooks;
import org.lwjgl.glfw.GLFW;

/** Client-only rehearsal in the disposable world created by -Ppreview -Pbounds. */
final class BoundaryDemo {
    private static final BlockPos SHAFT=new BlockPos(0,-53,0), WALL=new BlockPos(24,-53,0);
    static void build(ServerPlayer player) {
        var l=player.serverLevel();
        l.setDayTime(2200);
        l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,l.getServer());
        l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());
        var rng=new java.util.Random(107);
        for(int x=-22;x<44;x++) for(int z=-26;z<=14;z++) {
            boolean paving=(x>14 && z>=0) || Math.abs(x)==7 && z>=-12 || z==-12 && Math.abs(x)<=7;
            l.setBlock(new BlockPos(x,-54,z),(paving ? Blocks.STONE_BRICKS : Blocks.GRASS_BLOCK).defaultBlockState(),2);
            if(x<12 && (Math.abs(x)>=9 || z<-14) && z<4 && rng.nextInt(21)==0) {
                int h=4+rng.nextInt(4);
                for(int y=0;y<h;y++) l.setBlock(new BlockPos(x,y-53,z),Blocks.SPRUCE_LOG.defaultBlockState(),2);
                for(int y=2;y<=h;y++) for(int a=-2;a<=2;a++) for(int b=-2;b<=2;b++) {
                    if((y<h && a==0 && b==0) || Math.abs(a)+Math.abs(b)>(y>=h-1 ? 1 : 3)) continue;
                    l.setBlock(new BlockPos(x+a,y-53,z+b),Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true),2);
                }
            }
            if(!paving && x<11 && (Math.abs(x)>=6 || z<=-11) && rng.nextInt(11)==0)
                l.setBlock(new BlockPos(x,-53,z),(rng.nextBoolean() ? Blocks.POPPY : Blocks.GRASS).defaultBlockState(),2);
        }
        for(int a=-14;a<=14;a++) for(int y=0;y<=14;y++) {
            int r=rng.nextInt(23);
            var b=r==0 ? Blocks.COAL_ORE : r==1 ? Blocks.IRON_ORE : r<5 ? Blocks.ANDESITE : Blocks.STONE;
            if(Math.abs(a)==7 || y==12) b=Blocks.STRIPPED_SPRUCE_LOG;
            else if(Math.abs(a)>7 || y==0) b=Blocks.DEEPSLATE_BRICKS;
            l.setBlock(WALL.offset(a,y,-1),b.defaultBlockState(),2);
        }
        for(int a:new int[]{-7,7}) {
            for(int z:new int[]{-12,1}) {
                var p=SHAFT.offset(a,0,z);
                l.setBlockAndUpdate(p,Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                l.setBlockAndUpdate(p.above(),Blocks.LANTERN.defaultBlockState());
            }
            for(int y:new int[]{2,8}) {
                var p=WALL.offset(a,y,0);
                l.setBlockAndUpdate(p,Blocks.SPRUCE_PLANKS.defaultBlockState());
                l.setBlockAndUpdate(p.above(),Blocks.LANTERN.defaultBlockState());
            }
        }
        for(var p:new BlockPos[]{SHAFT,WALL}) {
            l.setBlockAndUpdate(p,Titan.CORE.get().defaultBlockState().setValue(CoreBlock.DIG,p==SHAFT ? Direction.DOWN : Direction.NORTH));
            var r=(Rig)l.getBlockEntity(p);
            r.width=5;
            r.items.setStackInSlot(0,new ItemStack(Items.COAL,4));
            r.restoreWear(0);
        }
        player.getAbilities().flying=true;
        player.onUpdateAbilities();
        player.getInventory().add(new ItemStack(Titan.ITEM.get()));
        player.getInventory().add(new ItemStack(Titan.HAMMER.get()));
        player.getInventory().selected=3;
        player.teleportTo(l,4.25,-48.65,4.35,157,37);
    }
    static void view(ViewportEvent.ComputeCameraAngles e,int t) {
        e.setYaw(t<211 ? 157 : 180);
        e.setPitch(t<211 ? 34 : t<423 ? -17 : t<495 ? -8 : -76);
    }
    private static void server(Minecraft mc,Consumer<ServerPlayer> action) {
        var s=mc.getSingleplayerServer();
        s.execute(()->action.accept(s.getPlayerList().getPlayers().get(0)));
    }
    private static void open(Minecraft mc,BlockPos pos) {
        server(mc,p->NetworkHooks.openScreen(p,(Rig)p.serverLevel().getBlockEntity(pos),pos));
    }
    private static void click(Minecraft mc,int x,int y) {
        if(!(mc.screen instanceof PanelScreen panel) || !panel.mouseClicked((panel.width-310)/2+x,(panel.height-234)/2+y,0))
            throw new AssertionError("Missing survey control at "+x+","+y);
    }
    private static void shot(Minecraft mc,String id) throws Exception {
        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            img.writeToFile(new File("titan-bounds-"+id+".png"));
        }
        System.out.println("Survey frame "+id+" screen="+mc.screen);
    }
    static void tick(Minecraft mc,int t) throws Exception {
        if(mc.screen instanceof TitanSettingsScreen) mc.setScreen(null);
        if(t==5) {
            mc.options.hideGui=false;
            mc.options.fov().set(63);
            mc.player.getInventory().selected=3;
        }
        if(t==23) open(mc,SHAFT);
        if(t==49 || t==234) click(mc,55,132);
        if(t==64) shot(mc,"controls");
        if(t==74) click(mc,97,216);
        if(t==98 || t==268) {
            var r=(Rig)mc.level.getBlockEntity(t==98 ? SHAFT : WALL);
            if(mc.screen!=null || r.width!=9 || r.running || r.index!=0)
                throw new AssertionError("Survey must close without starting");
        }
        if(t==106) shot(mc,"shaft");
        if(t==177) shot(mc,"deployed");
        if(t==189) server(mc,p->((Rig)p.serverLevel().getBlockEntity(SHAFT)).command(0));
        if(t==205) shot(mc,"started");
        if(t==211) {
            mc.options.fov().set(85);
            server(mc,p->p.teleportTo(p.serverLevel(),24.5,-51.65,7.85,180,-17));
        }
        if(t==220) open(mc,WALL);
        if(t==247) mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE,0,0);
        if(t==267) shot(mc,"tunnel");
        if(t==362) shot(mc,"tunnel-frame");
        if(t==402) open(mc,WALL);
        if(t==412) click(mc,55,132);
        if(t==421) click(mc,97,216);
        if(t==423) server(mc,p->p.teleportTo(p.serverLevel(),24.5,-49,13,180,-8));
        if(t==435) shot(mc,"large");
        if(t==450) server(mc,p->{
            var l=p.serverLevel();
            l.setBlockAndUpdate(WALL,Titan.FREE.get().defaultBlockState().setValue(CoreBlock.DIG,Direction.NORTH));
            var r=(Rig)l.getBlockEntity(WALL);
            r.resize(128);
            p.teleportTo(l,24.5,-51.65,7.85,180,-8);
        });
        // The client needs the replacement block and tier before the new container packet.
        if(t==457) open(mc,WALL);
        if(t==463) click(mc,97,216);
        if(t==464) server(mc,p->p.teleportTo(p.serverLevel(),24.5,-6,94,180,-8));
        if(t==475 && (!(mc.level.getBlockEntity(WALL) instanceof Rig r) || r.width!=128))
            throw new AssertionError("Missing maximum-size rig");
        if(t==476) shot(mc,"max");
        if(t==480) server(mc,p->p.serverLevel().removeBlock(WALL,false));
        if(t==492) shot(mc,"removed");
        if(t==495) server(mc,p->{
            var l=p.serverLevel();
            var up=WALL.offset(0,7,0);
            for(int a=-4;a<=4;a++) for(int z=0;z<=6;z++)
                l.setBlockAndUpdate(up.offset(a,1,z),Blocks.STONE.defaultBlockState());
            l.setBlockAndUpdate(up,Titan.SHORT.get().defaultBlockState().setValue(CoreBlock.DIG,Direction.UP).setValue(CoreBlock.FRONT,Direction.SOUTH));
            p.teleportTo(l,24.5,-52,4.4,180,-69);
        });
        if(t==505) open(mc,WALL.above(7));
        if(t==516) click(mc,97,216);
        if(t==533) shot(mc,"ceiling");
        if(t==540) server(mc,p->((Rig)p.serverLevel().getBlockEntity(WALL.above(7))).command(1));
        if(t==554) shot(mc,"folded");
    }
}
