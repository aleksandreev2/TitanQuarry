package dev.titan;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public final class TabletTests {
    @GameTest(template="empty",batch="titan_tablets")
    public static void craftsAnUnpairedHandheld(GameTestHelper h) {
        var id=ResourceLocation.fromNamespaceAndPath("titan","tablet");
        var recipe=h.getLevel().getRecipeManager().byKey(id).orElse(null);
        h.assertTrue(recipe!=null,"missing field tablet recipe");
        var tablet=recipe.getResultItem(h.getLevel().registryAccess());
        h.assertTrue(!tablet.isEmpty() && tablet.is(ForgeRegistries.ITEMS.getValue(id)) &&
            tablet.getMaxStackSize()==1 && !tablet.hasTag(),"tablets must start unpaired and not stack");
        h.succeed();
    }

    private static Rig place(GameTestHelper h,int x) {
        var pos=new BlockPos(x,3,10);
        h.setBlock(pos,Titan.CORE.get().defaultBlockState());
        return (Rig)h.getBlockEntity(pos);
    }

    @GameTest(template="empty",batch="titan_tablets")
    public static void commandsAreScopedToTheSelectedRigAndHeldTablet(GameTestHelper h) {
        var a=place(h,4);
        var b=place(h,15);
        var p=h.makeMockSurvivalPlayer();
        p.setPos(b.getBlockPos().getCenter().add(32,0,0));
        var tablet=new ItemStack(Titan.TABLET.get());
        p.setItemInHand(InteractionHand.OFF_HAND,tablet);
        h.assertTrue(TabletItem.bind(tablet,a)==TabletItem.Result.ADDED && TabletItem.bind(tablet,b)==TabletItem.Result.ADDED,
            "could not pair two machines");
        h.assertTrue(TabletItem.bind(tablet,a)==TabletItem.Result.DUPLICATE,"duplicate entry");
        var view=TabletLink.snapshot(h.getLevel(),tablet,InteractionHand.OFF_HAND);
        var id=view.entries().get(1).id();
        h.assertTrue(view.entries().size()==2 && view.entries().get(0).fuel()==0,"bad initial list");
        TabletLink.apply(p,view.tablet(),view.hand(),id,TabletLink.Action.START,"");
        TabletLink.apply(p,view.tablet(),view.hand(),id,TabletLink.Action.START,"");
        h.assertTrue(!a.running && b.running,"start toggled or affected another machine");
        TabletLink.apply(p,view.tablet(),view.hand(),UUID.randomUUID(),TabletLink.Action.FOLD,"");
        TabletLink.apply(p,UUID.randomUUID(),view.hand(),id,TabletLink.Action.PAUSE,"");
        TabletLink.apply(p,view.tablet(),InteractionHand.MAIN_HAND,id,TabletLink.Action.PAUSE,"");
        h.assertTrue(b.open && b.running,"unpaired command accepted");
        TabletLink.apply(p,view.tablet(),view.hand(),id,TabletLink.Action.PAUSE,"");
        h.assertTrue(!b.running && b.open,"could not pause remotely");
        TabletLink.apply(p,view.tablet(),view.hand(),id,TabletLink.Action.FOLD,"");
        h.assertTrue(!b.open,"could not fold remotely");
        TabletLink.apply(p,view.tablet(),view.hand(),id,TabletLink.Action.OPEN,"");
        h.assertTrue(b.open && !b.running,"opening started mining");
        b.restoreWear(b.tier.life);
        TabletLink.apply(p,view.tablet(),view.hand(),id,TabletLink.Action.START,"");
        h.assertTrue(!b.running,"started broken machine");
        p.setItemInHand(view.hand(),new ItemStack(Titan.TABLET.get()));
        TabletLink.apply(p,view.tablet(),view.hand(),id,TabletLink.Action.FOLD,"");
        h.assertTrue(b.open,"old command accepted after swapping tablets");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_tablets")
    public static void linkedNamesAndTelemetrySurviveReloadButNotReplacement(GameTestHelper h) {
        var r=place(h,8);
        var p=h.makeMockSurvivalPlayer();
        var tablet=new ItemStack(Titan.TABLET.get());
        TabletItem.bind(tablet,r);
        p.setItemInHand(InteractionHand.MAIN_HAND,tablet);
        r.items.setStackInSlot(0,new ItemStack(Items.COAL,2));
        r.items.setStackInSlot(1,new ItemStack(Items.GOLD_INGOT,55));
        r.index=87;
        r.wear=72;
        var v=TabletLink.snapshot(h.getLevel(),tablet,InteractionHand.MAIN_HAND);
        var e=v.entries().get(0);
        h.assertTrue(e.used()==1 && e.fuel()==64 && e.index()==87 && e.remaining()==8120,"stale telemetry");
        TabletLink.apply(p,v.tablet(),v.hand(),e.id(),TabletLink.Action.RENAME,"  Север  ");
        tablet=ItemStack.of(tablet.save(new net.minecraft.nbt.CompoundTag()));
        p.setItemInHand(v.hand(),tablet);
        r.load(r.saveWithoutMetadata());
        var saved=TabletLink.snapshot(h.getLevel(),tablet,v.hand()).entries().get(0);
        h.assertTrue(saved.status()==TabletLink.Status.ONLINE && saved.name().equals("Север") && saved.id().equals(e.id()),
            "save lost the link or local name");
        h.getLevel().removeBlock(r.getBlockPos(),false);
        var replacement=place(h,8);
        TabletLink.apply(p,v.tablet(),v.hand(),e.id(),TabletLink.Action.START,"");
        h.assertTrue(!replacement.running && TabletLink.snapshot(h.getLevel(),tablet,v.hand()).entries().get(0).status()
            ==TabletLink.Status.REMOVED,"old link controls a replacement");
        TabletLink.apply(p,v.tablet(),v.hand(),e.id(),TabletLink.Action.UNLINK,"");
        h.assertTrue(TabletLink.snapshot(h.getLevel(),tablet,v.hand()).entries().isEmpty(),"failed to remove stale link");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_tablets")
    public static void rackOfSixteenAndBreakdownRecipients(GameTestHelper h) {
        var p=h.makeMockSurvivalPlayer();
        var tablet=new ItemStack(Titan.TABLET.get());
        var a=place(h,3);
        TabletItem.bind(tablet,a);
        for(int x=4;x<=18;x++) TabletItem.bind(tablet,place(h,x));
        h.assertTrue(TabletItem.bind(tablet,place(h,19))==TabletItem.Result.FULL,"lost the first pairing when full");
        h.assertTrue(TabletItem.find(p,a)==null,"unrelated player alerted");
        p.getInventory().setItem(17,tablet);
        h.assertTrue(TabletItem.find(p,a)!=null,"tablet in bag missed the alert");
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.OFF_HAND,tablet);
        h.assertTrue(TabletItem.find(p,a)!=null,"off-hand missed alert");
        var list=TabletLink.snapshot(h.getLevel(),tablet,InteractionHand.OFF_HAND).entries();
        h.assertTrue(list.size()==16 && list.get(0).pos().equals(a.getBlockPos()),"wrong machine list");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_tablets")
    public static void snapshotsCrossDimensionsAndNeverLoadOfflineTargets(GameTestHelper h) {
        var world=h.getLevel();
        var other=world.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        var tablet=new ItemStack(Titan.TABLET.get());
        var rig=place(h,6);
        TabletItem.bind(tablet,rig);
        var links=TabletItem.read(tablet);
        var far=new BlockPos(1400000,65,-1712000);
        var offline=new TabletItem.Link(UUID.randomUUID(),"",world.dimension().location(),far,RigTier.MINI);
        links.add(offline);
        TabletItem.write(tablet,links);
        var view=TabletLink.snapshot(other,tablet,InteractionHand.MAIN_HAND);
        h.assertTrue(view.entries().get(0).status()==TabletLink.Status.ONLINE,"linked dimension ignored");
        h.assertTrue(view.entries().get(1).status()==TabletLink.Status.UNLOADED,"unloaded link not marked offline");
        var p=h.makeMockSurvivalPlayer();
        p.setItemInHand(view.hand(),tablet);
        TabletLink.apply(p,view.tablet(),view.hand(),offline.id(),TabletLink.Action.START,"");
        h.assertTrue(world.getChunkSource().getChunkNow(far.getX()>>4,far.getZ()>>4)==null,"remote start loaded a chunk");
        TabletLink.apply(p,view.tablet(),view.hand(),offline.id(),TabletLink.Action.RENAME,"Старый тоннель");
        h.assertTrue(TabletItem.read(tablet).get(1).name().equals("Старый тоннель"),"cannot rename offline");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_tablets")
    public static void loadedCoreOutsideSimulationWaitsButAcceptsCommands(GameTestHelper h) {
        var world=h.getLevel();
        // A one-off lookup creates a FULL chunk outside the GameTest ticking area.
        var pos=h.absolutePos(new BlockPos(1024,100,1024));
        var chunk=world.getChunkAt(pos);
        h.assertTrue(chunk.getFullStatus()==net.minecraft.server.level.FullChunkStatus.FULL &&
            !world.shouldTickBlocksAt(pos),"fixture needs a loaded non-ticking chunk");
        var old=chunk.getBlockState(pos);
        h.assertTrue(old.isAir(),"unexpected terrain in flat test world");
        try {
            chunk.setBlockState(pos,Titan.CORE.get().defaultBlockState(),false);
            var rig=(Rig)chunk.getBlockEntity(pos);
            rig.extension=Rig.DEPLOY;
            rig.command(0);
            rig.state=Rig.State.CUTTING;
            var player=h.makeMockSurvivalPlayer();
            var tablet=new ItemStack(Titan.TABLET.get());
            TabletItem.bind(tablet,rig);
            var nearby=place(h,8);
            nearby.extension=Rig.DEPLOY;
            nearby.command(0);
            nearby.state=Rig.State.CUTTING;
            TabletItem.bind(tablet,nearby);
            player.setItemInHand(InteractionHand.MAIN_HAND,tablet);
            var view=TabletLink.snapshot(world,tablet,InteractionHand.MAIN_HAND);
            h.assertTrue(view.entries().get(1).state()==Rig.State.CUTTING,"running local rig lost its live status");
            var e=view.entries().get(0);
            h.assertTrue(e.status()==TabletLink.Status.ONLINE && e.running() && e.state()==Rig.State.CHUNK,
                "loaded non-ticking quarry still reports active cutting");
            h.assertTrue(rig.state==Rig.State.CUTTING,"tablet mutated the suspended machine");
            var paused=TabletLink.apply(player,view.tablet(),view.hand(),e.id(),TabletLink.Action.PAUSE,"").entries().get(0);
            h.assertTrue(!paused.running() && paused.state()==Rig.State.READY,"remote pause ignored outside simulation");
            var started=TabletLink.apply(player,view.tablet(),view.hand(),e.id(),TabletLink.Action.START,"").entries().get(0);
            h.assertTrue(started.running() && started.state()==Rig.State.CHUNK,"start should wait for simulation");
        } finally {
            chunk.setBlockState(pos,old,false);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_tablets")
    public static void alarmResetsAfterRepairAndSurvivesSave(GameTestHelper h) {
        var rig=place(h,9);
        TabletItem.bind(new ItemStack(Titan.TABLET.get()),rig);
        h.assertTrue(!rig.getUpdateTag().hasUUID("TabletPairing"),"broadcast link token to unrelated clients");
        rig.restoreWear(rig.tier.life);
        Rig.tick(h.getLevel(),rig.getBlockPos(),rig.getBlockState(),rig);
        var saved=rig.saveWithoutMetadata();
        h.assertTrue(saved.getBoolean("FaultReported"),"did not register failure");
        rig.load(saved);
        h.assertTrue(rig.saveWithoutMetadata().getBoolean("FaultReported"),"would repeat alert on load");
        rig.restoreWear(0);
        Rig.tick(h.getLevel(),rig.getBlockPos(),rig.getBlockState(),rig);
        h.assertTrue(!rig.saveWithoutMetadata().getBoolean("FaultReported"),"repair did not reset alert");
        h.succeed();
    }
}
