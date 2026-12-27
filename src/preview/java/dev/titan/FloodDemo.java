package dev.titan;

import dev.titan.client.TitanSettingsScreen;
import java.io.File;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.network.NetworkHooks;

/** Flood layers the drill has already passed. Use vanilla fluid ticks and real client sync. */
final class FloodDemo {
    private static final BlockPos WATER=new BlockPos(0,-53,0), LAVA=WATER.east(32);
    private static final ArrayList<String> errors=new ArrayList<>();

    private static volatile int spills;

    static void build(ServerPlayer player) {
        var level=player.serverLevel();
        level.setDayTime(12300);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,level.getServer());
        site(player,WATER,Blocks.WATER);
        site(player,LAVA,Blocks.LAVA);
        player.getAbilities().flying=true;
        player.onUpdateAbilities();
        move(player,WATER);
    }

    private static void move(ServerPlayer player,BlockPos site) {
        player.teleportTo(player.serverLevel(),site.getX()+2.6,-45.7,.35,144,70.5f);
    }

    private static void site(ServerPlayer player,BlockPos site,Block liquid) {
        var level=player.serverLevel();
        var rng=new java.util.Random(31);
        for(int x=-12;x<=12;x++) for(int z=-14;z<=7;z++) {
            boolean shaft=Math.abs(x)<=2 && z<=-1 && z>=-5;
            boolean shelf=x<=-6 || z<=-9 || x>=7;
            int floor=shaft ? -5 : shelf ? rng.nextInt(2)+1 : -1;
            for(int y=-7;y<=floor;y++) {
                int pattern=rng.nextInt(75);
                var rock=pattern==1 ? Blocks.GOLD_ORE : pattern==7 ? Blocks.IRON_ORE :
                    pattern<4 ? Blocks.ANDESITE : pattern==8 ? Blocks.GRANITE : Blocks.STONE;
                level.setBlock(site.offset(x,y,z),rock.defaultBlockState(),2);
            }
        }
        level.setBlockAndUpdate(site,Titan.SHORT.get().defaultBlockState());
        var rig=(Rig)level.getBlockEntity(site);
        rig.extension=Rig.DEPLOY;
        rig.index=100; // Four complete layers of 5 x 5. Start the drill in the fifth.
        rig.fuel=rig.capacity=1600;
        rig.items.setStackInSlot(0,new ItemStack(Items.COAL,58));
        rig.upgrades.insertItem(0,Upgrade.TURBINE.stack(),false);
        rig.upgrades.insertItem(1,Upgrade.PUMP.stack(),false);
        rig.upgrades.insertItem(2,Upgrade.CHEST_5.stack(),false);
        level.setBlockAndUpdate(site.offset(0,-4,-3),liquid.defaultBlockState());
    }

    private static void shot(Minecraft mc,String name) throws Exception {
        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            img.writeToFile(new File("flood-"+name+".png"));
        }
    }

    private static void check(Minecraft mc,BlockPos site,String stage,int expectedBuckets) {
        var rig=(Rig)mc.level.getBlockEntity(site);
        int wet=0;
        for(var cell:BlockPos.betweenClosed(site.offset(-2,-5,-5),site.offset(2,-1,-1)))
            if(!mc.level.getFluidState(cell).isEmpty()) wet++;
        var report=stage+" wet="+wet+" buckets="+rig.lavaBuckets()+" state="+rig.state+" index="+rig.index;
        System.out.println("Flood "+report);
        boolean before=expectedBuckets<0;
        if(!rig.has(Upgrade.PUMP) || !rig.has(Upgrade.TURBINE) ||
           (before ? wet<2 || rig.running || rig.lavaBuckets()!=0 :
           wet!=0 || rig.lavaBuckets()!=expectedBuckets || !rig.running || rig.index<=100 || rig.fuel<=0)) errors.add(report);
    }

    static void tick(Minecraft mc,int t) throws Exception {
        mc.getToasts().clear();
        if(mc.screen instanceof TitanSettingsScreen) mc.setScreen(null);
        if(t==5) mc.options.fov().set(60);
        if(t==172) SlopeDemo.server(mc,p->move(p,LAVA));
        boolean lava=t>=172;
        var site=lava ? LAVA : WATER;
        String name=lava ? "lava" : "water";
        switch(lava ? t-172 : t) {
            case 35 -> {
                check(mc,site,name+" before",-1);
                shot(mc,name);
                SlopeDemo.server(mc,p->((Rig)p.serverLevel().getBlockEntity(site)).command(0));
            }
            case 95 -> {
                check(mc,site,name+" drained",lava ? 1 : 0);
                shot(mc,name+"-drained");
                // Add a fresh source behind the moving drill without restarting the machine.
                SlopeDemo.server(mc,p->{
                    var level=p.serverLevel();
                    var pos=site.offset(1,-3,-2);
                    if(level.setBlockAndUpdate(pos,(lava ? Blocks.LAVA : Blocks.WATER).defaultBlockState())
                        && level.getFluidState(pos).isSource()) spills++;
                });
            }
            case 155 -> {
                check(mc,site,name+" refilled",lava ? 2 : 0);
                if(lava) SlopeDemo.server(mc,p->NetworkHooks.openScreen(p,(Rig)p.serverLevel().getBlockEntity(site),site));
            }
            case 169 -> {
                if(!lava) return;
                shot(mc,"tank");
                if(!(mc.player.containerMenu instanceof Panel panel) || panel.rig.lavaBuckets()!=2)
                    errors.add("tank not synchronized");
                if(spills!=2) errors.add("new sources placed: "+spills);
                if(!errors.isEmpty()) throw new AssertionError("Flood regression: "+errors);
                System.out.println("Flood checks passed");
                mc.stop();
            }
        }
    }
}
