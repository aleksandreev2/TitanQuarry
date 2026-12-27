package dev.titan;

import dev.titan.client.TitanSettingsScreen;
import java.io.File;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;

/** Real deployment in a quarry. Probe the leading winch, side rail and far corner on the client. */
final class DeployDemo {
    private static final BlockPos CORE=new BlockPos(0,-53,0);
    private static final BlockPos[] PROBES={CORE.east(3),CORE.offset(5,0,-5),CORE.offset(5,0,-10),CORE.offset(-2,0,-7)};
    private static final int[] cleared={-1,-1,-1,-1};
    private static final ArrayList<CompletableFuture<Void>> photos=new ArrayList<>();
    private static boolean start,middle,sweep,far,open;

    static void build(ServerPlayer player) {
        var level=player.serverLevel();
        level.setDayTime(12100);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,level.getServer());
        var rng=new Random(171);
        // Stone benches and loose red sandstone in the path of the opening rails.
        for(int x=-24;x<=24;x++) for(int z=-30;z<=14;z++) {
            int distance=Math.min(Math.min(x+9,9-x),Math.min(z+14,5-z));
            int height=distance>0 ? -1 : Math.min(8,(-distance/3)*2+rng.nextInt(2));
            for(int y=-7;y<=height;y++) {
                int k=rng.nextInt(120);
                var b=distance<=0 ? y==2 || y==5 ? Blocks.GRANITE : k<5 ? Blocks.IRON_ORE :
                    k<12 ? Blocks.TUFF : k<22 ? Blocks.ANDESITE : Blocks.STONE :
                    k<2 ? Blocks.COPPER_ORE : k<12 ? Blocks.ANDESITE : Blocks.STONE;
                level.setBlock(CORE.offset(x,y,z),b.defaultBlockState(),2);
            }
        }
        for(int x=-11;x<=-5;x++) for(int z=-21;z<=-13;z++) {
            boolean entrance=x>=-9 && x<=-7 && z>-21;
            for(int y=0;y<5;y++) {
                var b=entrance && y<3 ? Blocks.AIR : y==3 ? Blocks.ANDESITE : Blocks.STONE;
                level.setBlock(CORE.offset(x,y,z),b.defaultBlockState(),2);
            }
        }
        for(int z:new int[]{-13,-16,-19}) {
            for(int y=0;y<3;y++) for(int x:new int[]{-10,-6})
                level.setBlock(CORE.offset(x,y,z),Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(),2);
            for(int x=-10;x<=-6;x++) level.setBlock(CORE.offset(x,3,z),Blocks.SPRUCE_PLANKS.defaultBlockState(),2);
        }
        for(int z=-20;z<4;z++) {
            level.setBlock(CORE.offset(-8,0,z),Blocks.RAIL.defaultBlockState(),2);
            if((z+12)%5==0) {
                level.setBlock(CORE.offset(-7,0,z),Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(),2);
                level.setBlock(CORE.offset(-7,1,z),Blocks.LANTERN.defaultBlockState(),2);
            }
        }
        var cart=new net.minecraft.world.entity.vehicle.MinecartChest(level,-7.5,-52.9,-2.5);
        level.addFreshEntity(cart);
        for(int i=0;i<=2;i++) {
            level.setBlock(CORE.offset(7,0,-11+i),Blocks.BARREL.defaultBlockState(),2);
            level.setBlock(CORE.offset(7,1,-11+i),i==2 ? Blocks.LANTERN.defaultBlockState() :
                Blocks.SPRUCE_PLANKS.defaultBlockState(),2);
        }
        for(int side:new int[]{-1,1}) {
            for(int x=3;x<=4;x++) level.setBlock(CORE.offset(x*side,0,0),Blocks.ORANGE_TERRACOTTA.defaultBlockState(),2);
            for(int z:new int[]{-4,-5,-6,-9,-10}) {
                level.setBlock(CORE.offset(5*side,0,z),Blocks.RED_SANDSTONE.defaultBlockState(),2);
                if(z==-5 || z==-10) level.setBlock(CORE.offset(5*side,1,z),Blocks.ORANGE_TERRACOTTA.defaultBlockState(),2);
            }
        }
        for(int x=-2;x<=1;x++) level.setBlock(CORE.offset(x,0,-10),Blocks.RED_SANDSTONE.defaultBlockState(),2);
        for(int x=-3;x<=0;x++) level.setBlock(CORE.offset(x,0,-7),Blocks.RED_SANDSTONE.defaultBlockState(),2);
        level.setBlock(CORE.offset(-2,1,-7),Blocks.ORANGE_TERRACOTTA.defaultBlockState(),2);
        level.setBlock(CORE.offset(-3,0,-6),Blocks.RED_SANDSTONE.defaultBlockState(),2);
        for(int x=1;x<=3;x++) level.setBlock(CORE.offset(x,0,-3),Blocks.RED_SANDSTONE.defaultBlockState(),2);
        level.setBlock(CORE.offset(3,0,-4),Blocks.ORANGE_TERRACOTTA.defaultBlockState(),2);
        player.getAbilities().flying=true;
        player.onUpdateAbilities();
        player.teleportTo(level,6.9,-43.8,6.3,149.5f,43.6f);
    }

    private static void shot(Minecraft mc,String name,Rig rig) {
        var image=Screenshot.takeScreenshot(mc.getMainRenderTarget());
        photos.add(CompletableFuture.runAsync(()->{
            try(image) { image.writeToFile(new File("deploy-"+name+".png")); }
            catch(java.io.IOException e) { throw new UncheckedIOException(e); }
        }));
        System.out.println("Deploy "+name+" extension="+rig.extension+" first clear="+Arrays.toString(cleared));
    }

    static void tick(Minecraft mc,int t) {
        if(mc.screen instanceof TitanSettingsScreen) mc.setScreen(null);
        mc.getToasts().clear();
        if(t==5) mc.options.fov().set(51);
        if(t==58) {
            for(var p:PROBES) if(mc.level.getBlockState(p).isAir()) throw new AssertionError("Missing test rock "+p);
            SlopeDemo.server(mc,p->{
                var level=p.serverLevel();
                level.setBlockAndUpdate(CORE,Titan.CORE.get().defaultBlockState());
                var rig=(Rig)level.getBlockEntity(CORE);
                rig.items.setStackInSlot(0,new ItemStack(Items.COAL,6));
                rig.command(0);
            });
        }
        if(t<59) return;
        if(!(mc.level.getBlockEntity(CORE) instanceof Rig rig)) {
            if(t>90) throw new AssertionError("Missing core");
            return;
        }
        for(int i=0;i<PROBES.length;i++) {
            if(cleared[i]<0 && mc.level.getBlockState(PROBES[i]).isAir()) cleared[i]=rig.extension;
        }
        if(!start && rig.extension>=19) { shot(mc,"start",rig); start=true; }
        if(!middle && rig.extension>=60) { shot(mc,"middle",rig); middle=true; }
        if(!sweep && rig.extension>=68) { shot(mc,"sweep",rig); sweep=true; }
        if(!far && rig.extension>=75) { shot(mc,"far",rig); far=true; }
        if(!open && rig.extension>=Rig.DEPLOY && rig.index>0) { shot(mc,"open",rig); open=true; }
        if(t==284) {
            for(var photo:photos) photo.join();
            // A bulk pass on placement would erase the middle and far rocks before either winch reached them.
            if(cleared[0]<5 || cleared[1]<40 || cleared[2]<60 || cleared[3]<48 ||
                    cleared[1]<=cleared[0] || cleared[2]<=cleared[1])
                throw new AssertionError("Rocks cleared out of step with deployment "+Arrays.toString(cleared));
            if(!open || !rig.running || rig.index==0) throw new AssertionError("Machine failed to finish opening "+rig.state);
            System.out.println("Deploy checks passed "+Arrays.toString(cleared)+" index="+rig.index);
            mc.stop();
        }
    }
}
