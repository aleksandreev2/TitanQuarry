package dev.titan;

import dev.titan.client.*;
import java.io.File;
import java.util.function.BiConsumer;
import net.minecraft.client.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.BlockHitResult;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid=Titan.ID,value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class TabletDemo {
    private static int hammerHits;
    private static net.minecraft.client.resources.sounds.SoundInstance sample;
    private static int particles;
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void heard(net.minecraftforge.client.event.sound.PlaySoundEvent event) {
        if(Boolean.getBoolean("titan.tablet") && event.getSound()!=null
           && event.getSound().getLocation().equals(net.minecraft.sounds.SoundEvents.ANVIL_LAND.getLocation())) {
            hammerHits++;
            sample=event.getSound();
        }
    }
    private static void hammer(Minecraft mc) {
        server(mc,(p,r)->ModEffects.play(p.serverLevel(),CORE,net.minecraft.sounds.SoundEvents.ANVIL_LAND,
            net.minecraft.sounds.SoundSource.BLOCKS,.6f,1));
    }
    private static final BlockPos CORE=new BlockPos(0,-53,0);
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;
    static void build(ServerPlayer p) {
        IndustryDemo.build(p);
        var l=p.serverLevel();
        l.setDayTime(11600);
        var r=(Rig)l.getBlockEntity(CORE);
        r.open=true; r.extension=Rig.DEPLOY;
        r.restoreWear(2350);
        r.upgrades.setStackInSlot(0,Upgrade.TURBINE.stack());
        r.items.setStackInSlot(0,new ItemStack(Items.COAL,28));
        for(int i=1;i<9;i++) r.items.setStackInSlot(i,new ItemStack(Items.IRON_ORE,64));
        r.command(0);
        p.getInventory().setItem(7,new ItemStack(Titan.TABLET.get()));
        p.teleportTo(l,2.15,-52.2,3.8,159,11);
    }
    private static void extras(ServerPlayer p,Rig main) {
        var l=p.serverLevel();
        int x=26;
        for(var b:new CoreBlock[]{Titan.SHORT.get(),Titan.SUPER.get(),Titan.GIANT.get()}) {
            var pos=CORE.offset(x,0,x-26);
            l.setBlockAndUpdate(pos,b.defaultBlockState());
            var rig=(Rig)l.getBlockEntity(pos);
            rig.extension=Rig.DEPLOY;
            rig.state=Rig.State.READY;
            if(x==26) rig.restoreWear(rig.tier.life);
            else if(x==42) rig.command(0);
            else rig.items.setStackInSlot(0,new ItemStack(Items.COAL,21));

            x+=16;
        }
        p.getInventory().setChanged();
    }
    private static void server(Minecraft mc,BiConsumer<ServerPlayer,Rig> action) {
        var server=mc.getSingleplayerServer();
        server.execute(()->action.accept(server.getPlayerList().getPlayers().get(0),
            (Rig)server.overworld().getBlockEntity(CORE)));
    }
    private static void shot(Minecraft mc,String id) throws Exception {
        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            img.writeToFile(new File("tablet-"+id+".png"));
        }
        System.out.println("Tablet frame "+id+" "+mc.screen+" volume="+ModVolume.gain());
    }
    private static void click(Minecraft mc,int x,int y) {
        var s=mc.screen;
        boolean settings=s instanceof TitanSettingsScreen;
        int px=(s.width-(settings?306:314))/2+x, py=(s.height-(settings?214:228))/2+y;
        s.mouseClicked(px,py,0);
        s.mouseReleased(px,py,0);
    }
    private static void check(boolean result,String reason) {
        if(!result) throw new AssertionError(reason);
    }
    static void tick(Minecraft mc,int t) throws Exception {
        if(t<24 && mc.screen instanceof TitanSettingsScreen) mc.setScreen(null);
        mc.getToasts().clear();
        if(t==4) {
            mc.options.fov().set(67);
            mc.options.hideGui=false;
            mc.player.getInventory().selected=7;
        }
        if(t==25) mc.gameMode.useItem(mc.player,HAND);
        if(t==34) { shot(mc,"empty"); mc.screen.onClose(); }
        if(t==41) mc.gameMode.useItemOn(mc.player,HAND,
            new BlockHitResult(CORE.getCenter().add(0,0,.49),Direction.SOUTH,CORE,false));
        if(t==50) {
            shot(mc,"pair");
            check(TabletItem.read(mc.player.getMainHandItem()).size()==1,"pair did not reach client");
            server(mc,TabletDemo::extras);
        }
        if(t==59) server(mc,(p,r)->{
            for(int x=26;x<=58;x+=16)
                TabletItem.bind(p.getItemInHand(HAND),(Rig)p.serverLevel().getBlockEntity(CORE.offset(x,0,x-26)));
        });
        if(t==68) mc.gameMode.useItem(mc.player,HAND);
        if(t==78) {
            shot(mc,"control");
            check(((TabletScreen)mc.screen).view().entries().size()==4,"four links expected");
            var s=(TabletScreen)mc.screen;
            var single=s.view();
            var many=new java.util.ArrayList<>(single.entries());
            many.add(single.entries().get(0));
            s.update(new TabletLink.View(single.tablet(),single.hand(),many));
            check(pageButtons(s)==2,"missing controls for five quarries");
            s.update(single);
            check(pageButtons(s)==0,"unused page controls for four quarries");
            click(mc,152,205);
            for(char c:"Северный рудник".toCharArray()) mc.screen.charTyped(c,0);
        }
        if(t==85) { shot(mc,"rename"); mc.screen.keyPressed(257,0,0); }
        if(t==94) {
            var row=((TabletScreen)mc.screen).view().entries().get(0);
            check(row.name().equals("Северный рудник"),"rename failed");
            click(mc,56,163);
        }
        if(t==97) click(mc,148,182);
        if(t==105) {
            var entry=((TabletScreen)mc.screen).view().entries().get(3);
            check(entry.running(),"remote start failed "+entry);
            click(mc,148,182);
        }
        if(t==112) {
            check(!((TabletScreen)mc.screen).view().entries().get(3).running(),"remote pause failed");
            click(mc,53,45);
        }
        if(t==119) { shot(mc,"panel"); mc.screen.onClose(); }
        if(t==137) shot(mc,"hand");
        if(t==140) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.options.fov().set(32);
            server(mc,(p,r)->{ if(r.running) r.command(0); });
        }
        if(t==150) shot(mc,"third");
        if(t==153) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.fov().set(67);
        }
        if(t==157) TitanSettings.request(TitanSettings.Action.OPEN);
        if(t==165) { click(mc,221,163); hammer(mc); }
        if(t==170) check(hammerHits==1 && Math.abs(sample.getVolume()-.3f)<.01f,"hammer gain");
        if(t==170) { shot(mc,"volume"); check(Math.abs(ModVolume.gain()-.5f)<.02f,"volume"); click(mc,130,158); }
        if(t==171) {
            hammer(mc);
            particles=Integer.parseInt(mc.particleEngine.countParticles());
            server(mc,(p,r)->ModEffects.destroy(p.serverLevel(),CORE.above(),
                net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()));
        }
        if(t==175) {
            int added=Integer.parseInt(mc.particleEngine.countParticles())-particles;
            System.out.println("Tablet muted particles "+added);
            check(added>=24,"no debris while muted");
        }
        if(t==177) check(hammerHits==1,"muted hammer still audible");
        if(t==177) { shot(mc,"muted"); check(ModVolume.gain()==0,"mute"); click(mc,130,158); }
        if(t==182) {
            check(Math.abs(ModVolume.gain()-.5f)<.02f,"restore");
            click(mc,292,163);
            mc.screen.onClose();
            mc.player.getInventory().selected=6;
        }
        if(t==187) {
            server(mc,(p,r)->{ if(r.running) r.command(0); r.restoreWear(0); });
            mc.options.hideGui=true;
        }
        if(t==198) shot(mc,"fresh");
        if(t==202) server(mc,(p,r)->r.restoreWear(r.tier.life/2));
        if(t==215) shot(mc,"half");
        if(t==218) server(mc,(p,r)->r.restoreWear(r.tier.life-1));
        if(t==231) shot(mc,"worn");
        if(t==242) mc.options.hideGui=false;
        if(t==254) server(mc,(p,r)->r.restoreWear(r.tier.life));
        if(t==274) shot(mc,"alert");
        if(t==280) { mc.player.getInventory().selected=7; mc.gameMode.useItem(mc.player,HAND); }
        if(t==290) {
            shot(mc,"broken");
            check(((TabletScreen)mc.screen).view().entries().get(0).remaining()==0,"stale wear");
            click(mc,251,203);
        }
        if(t==295) { shot(mc,"unlink"); click(mc,153,205); }
        if(t==305) {
            check(((TabletScreen)mc.screen).view().entries().size()==3,"unlink failed");
            mc.screen.onClose();
            server(mc,(p,r)->{
                p.setItemInHand(InteractionHand.OFF_HAND,p.getMainHandItem());
                p.setItemInHand(HAND,ItemStack.EMPTY);
                p.getInventory().setChanged();
            });
        }
        if(t==318) {
            shot(mc,"left");
            mc.gameMode.useItem(mc.player,InteractionHand.OFF_HAND);
        }
        if(t==329) {
            var view=((TabletScreen)mc.screen).view();
            check(view.hand()==InteractionHand.OFF_HAND && view.entries().size()==3,"offhand UI");
            server(mc,(p,r)->p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY));
        }
        if(t==341) {
            check(mc.screen==null,"removed tablet left stale UI");
            System.out.println("Tablet checks passed");
            mc.stop();
        }
    }
    private static long pageButtons(TabletScreen screen) {
        return screen.children().stream().filter(widget->widget instanceof net.minecraft.client.gui.components.Button b
            && b.getWidth()==23 && b.visible).count();
    }
}
