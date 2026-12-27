package dev.titan;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public final class DrillWatchTests {
    private static final BlockPos CORE=new BlockPos(10,4,12);
    private static final BlockPos FIRST=CORE.offset(-2,-1,-1);

    private static Rig start(GameTestHelper h, Direction dig) {
        h.setBlock(CORE,Titan.SHORT.get().defaultBlockState().setValue(CoreBlock.DIG,dig));
        var r=(Rig)h.getBlockEntity(CORE);
        r.extension=Rig.DEPLOY;
        r.items.setStackInSlot(0,new ItemStack(Items.COAL));
        r.command(0);
        return r;
    }

    private static void ticks(Rig r,int count) {
        for(int i=0;i<count;i++) Rig.tick(r.getLevel(),r.getBlockPos(),r.getBlockState(),r);
    }

    @GameTest(template="empty",batch="titan_watch")
    public static void removingContainerResumesExactlyOnceAfterReload(GameTestHelper h) {
        var r=start(h,Direction.DOWN);
        h.setBlock(FIRST,Blocks.CHEST);
        h.setBlock(FIRST.east(),Blocks.STONE);
        h.setBlock(FIRST.east(2),Blocks.BEDROCK);
        ticks(r,24);
        h.assertBlockPresent(Blocks.CHEST,FIRST);
        h.assertTrue(r.fuel==0 && r.wear==0 && r.index==0,"waiting spent resources or advanced");
        r.load(r.saveWithoutMetadata());
        h.setBlock(FIRST,Blocks.AIR);
        ticks(r,55);
        h.assertTrue(!r.running && r.state==Rig.State.BEDROCK && r.index==2 && r.obstruction==null,
            "cleared container did not release the drill after reload");
        h.assertTrue(r.wear==1 && r.fuel==1520 && r.items.getStackInSlot(1).is(Items.COBBLESTONE)
            && r.items.getStackInSlot(1).getCount()==1,"resuming lost or duplicated a cut");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_watch")
    public static void tabletPauseDisarmsPendingRestart(GameTestHelper h) {
        var r=start(h,Direction.DOWN);
        h.setBlock(FIRST,Blocks.BARRIER);
        h.setBlock(FIRST.east(),Blocks.STONE);
        var player=h.makeMockSurvivalPlayer();
        var tablet=new ItemStack(Titan.TABLET.get());
        player.setItemInHand(InteractionHand.MAIN_HAND,tablet);
        TabletItem.bind(tablet,r);
        ticks(r,2);
        var view=TabletLink.snapshot(h.getLevel(),tablet,InteractionHand.MAIN_HAND);
        var entry=view.entries().get(0);
        h.assertTrue(entry.running() && entry.state()==Rig.State.BLOCKED,"tablet cannot pause a waiting drill");
        TabletLink.apply(player,view.tablet(),view.hand(),entry.id(),TabletLink.Action.PAUSE,"");
        h.setBlock(FIRST,Blocks.AIR);
        r.load(r.saveWithoutMetadata());
        ticks(r,45);
        h.assertTrue(!r.running && r.index==0 && r.fuel==0 && r.obstruction==null && r.state==Rig.State.READY,
            "unexpected restart after remote pause");
        h.assertBlockPresent(Blocks.STONE,FIRST.east());
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_watch")
    public static void foldingAbortsPendingRestart(GameTestHelper h) {
        var r=start(h,Direction.DOWN);
        h.setBlock(FIRST,Blocks.CHEST);
        ticks(r,2);
        h.assertTrue(h.absolutePos(FIRST).equals(r.obstruction),"missing obstacle coordinates");
        r.command(1);
        h.setBlock(FIRST,Blocks.STONE);
        ticks(r,5);
        r.command(1);
        ticks(r,60);
        h.assertTrue(!r.running && r.index==0 && r.obstruction==null && r.state==Rig.State.READY,
            "folding and re-opening restarted a previously blocked drill");
        h.assertBlockPresent(Blocks.STONE,FIRST);
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_watch")
    public static void deniedMaterialIsNotRetriedButReplacementIsRechecked(GameTestHelper h) {
        var r=start(h,Direction.DOWN);
        h.setBlock(FIRST,Blocks.STONE);
        h.setBlock(FIRST.east(),Blocks.BEDROCK);
        var spot=h.absolutePos(FIRST);
        var bus=MinecraftForge.EVENT_BUS;
        int[] attempts={0};
        Consumer<BlockEvent.BreakEvent> listener=e->{
            if(e.getLevel()==h.getLevel() && spot.equals(e.getPos())) {
                attempts[0]++;
                if(e.getState().is(Blocks.STONE)) e.setCanceled(true);
            }
        };
        bus.addListener(EventPriority.NORMAL,false,BlockEvent.BreakEvent.class,listener);
        try {
            ticks(r,45);
            r.load(r.saveWithoutMetadata());
            ticks(r,50);
            h.assertTrue(attempts[0]==1 && r.wear==0 && r.fuel==1600 && r.state==Rig.State.BLOCKED,
                "spammed a denied break or billed it");
            h.setBlock(FIRST,Blocks.DIRT);
            ticks(r,45);
            h.assertTrue(attempts[0]==2 && r.wear==1 && r.fuel==1520 && r.state==Rig.State.BEDROCK
                && r.items.getStackInSlot(1).is(Items.DIRT),"replacement was skipped or mined without another protection check");
        } finally { bus.unregister(listener); }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_watch")
    public static void backgroundPumpBlockDoesNotRetargetDrill(GameTestHelper h) {
        var r=start(h,Direction.DOWN);
        r.upgrades.insertItem(0,Upgrade.PUMP.stack(),false);
        r.index=25;
        var stone=CORE.offset(2,-2,-5);
        h.setBlock(stone,Blocks.STONE);
        h.setBlock(stone.west(),Blocks.BEDROCK);
        ticks(r,10);
        var pose=r.head(0);
        var wet=h.absolutePos(FIRST);
        var bus=MinecraftForge.EVENT_BUS;
        int[] attempts={0};
        Consumer<BlockEvent.BreakEvent> listener=e->{
            if(e.getLevel()==h.getLevel() && wet.equals(e.getPos())) {
                attempts[0]++;
                e.setCanceled(true);
            }
        };
        bus.addListener(EventPriority.NORMAL,false,BlockEvent.BreakEvent.class,listener);
        try {
            h.setBlock(FIRST,Blocks.LAVA);
            ticks(r,40);
            h.assertTrue(wet.equals(r.obstruction) && r.index==25 && r.phase==10 && attempts[0]==1 && pose.equals(r.head(0)),
                "background pump moved the head or retried a protected source");
            h.setBlock(FIRST,Blocks.AIR);
            ticks(r,35);
            h.assertTrue(r.index==26 && r.state==Rig.State.BEDROCK && r.wear==1 && r.lavaBuckets()==0,
                "removing a blocked source skipped or charged the wrong target");
        } finally { bus.unregister(listener); }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_watch")
    public static void removingPumpReleasesItsOwnWaitWithoutRemovingFluid(GameTestHelper h) {
        var r=start(h,Direction.DOWN);
        r.upgrades.insertItem(0,Upgrade.PUMP.stack(),false);
        h.setBlock(FIRST,Blocks.LAVA);
        h.setBlock(FIRST.east(),Blocks.STONE);
        h.setBlock(FIRST.east(2),Blocks.BEDROCK);
        var wet=h.absolutePos(FIRST);
        var bus=MinecraftForge.EVENT_BUS;
        Consumer<BlockEvent.BreakEvent> listener=e->{
            if(e.getLevel()==h.getLevel() && wet.equals(e.getPos())) e.setCanceled(true);
        };
        bus.addListener(EventPriority.NORMAL,false,BlockEvent.BreakEvent.class,listener);
        try {
            ticks(r,2);
            h.assertTrue(wet.equals(r.obstruction),"no protected liquid to wait on");
            r.upgrades.extractItem(0,1,false);
            ticks(r,45);
            h.assertBlockPresent(Blocks.LAVA,FIRST);
            h.assertTrue(!r.has(Upgrade.PUMP) && r.state==Rig.State.BEDROCK && r.lavaBuckets()==0
                && r.wear==1 && r.fuel==1520,"disabled pump still blocked drilling or credited protected fluid");
        } finally { bus.unregister(listener); }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_watch")
    public static void reloadedCutProgressBelongsToItsMaterial(GameTestHelper h) {
        var r=start(h,Direction.DOWN);
        h.setBlock(FIRST,Blocks.STONE);
        h.setBlock(FIRST.east(),Blocks.BEDROCK);
        ticks(r,18);
        r.load(r.saveWithoutMetadata());
        ticks(r,1);
        h.assertTrue(r.phase==19,"unchanged material lost progress across reload");
        var save=r.saveWithoutMetadata();
        h.setBlock(FIRST,Blocks.DIRT);
        r.load(save);
        ticks(r,1);
        h.assertBlockPresent(Blocks.DIRT,FIRST);
        h.assertTrue(r.wear==0 && r.fuel==1600,"reloaded cut was applied to another material");
        ticks(r,30);
        h.assertTrue(r.state==Rig.State.BEDROCK && r.wear==1 && r.items.getStackInSlot(1).is(Items.DIRT),
            "replacement was not mined after reload");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_watch")
    public static void newBlockDoesNotInheritAlmostFinishedCut(GameTestHelper h) {
        var r=start(h,Direction.DOWN);
        h.setBlock(FIRST,Blocks.STONE);
        h.setBlock(FIRST.east(),Blocks.BEDROCK);
        ticks(r,19);
        h.setBlock(FIRST,Blocks.DIRT);
        ticks(r,1);
        h.assertBlockPresent(Blocks.DIRT,FIRST);
        h.assertTrue(r.wear==0 && r.fuel==1600,"replacement used the previous block's cutting progress");
        ticks(r,30);
        h.assertTrue(r.state==Rig.State.BEDROCK && r.wear==1 && r.fuel==1520
            && r.items.getStackInSlot(1).is(Items.DIRT),"replacement lost its own cut");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_watch")
    public static void changedDestinationStopsApproachImmediately(GameTestHelper h) {
        var r=start(h,Direction.NORTH);
        var far=CORE.offset(2,5,-4);
        h.setBlock(far,Blocks.STONE);
        h.setBlock(far.west(),Blocks.BEDROCK);
        ticks(r,4);
        var pose=r.head(0);
        h.setBlock(far,Blocks.CHEST);
        ticks(r,1);
        h.assertTrue(r.state==Rig.State.BLOCKED && r.running && r.fuel==0 && pose.equals(r.head(0)),
            "carriage kept moving toward a new obstacle");
        h.setBlock(far,Blocks.AIR);
        ticks(r,30);
        h.assertTrue(!r.running && r.state==Rig.State.BEDROCK && r.fuel==0 && r.wear==0,
            "bedrock must remain a permanent stop after a cleared obstacle");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_watch")
    public static void removedDestinationRedirectsInFlightWithoutJump(GameTestHelper h) {
        var r=start(h,Direction.NORTH);
        var far=CORE.offset(2,5,-4);
        h.setBlock(far,Blocks.STONE);
        h.setBlock(far.west(),Blocks.DIRT);
        h.setBlock(far.west(2),Blocks.BEDROCK);
        ticks(r,4);
        var before=r.head(0);
        h.setBlock(far,Blocks.AIR);
        ticks(r,1);
        var after=r.head(0);
        h.assertTrue(r.index==76 && r.state==Rig.State.SEEKING && r.fuel==0,"travel to a missing block continued");
        h.assertTrue(Math.abs(after.x()-before.x())<.6 && Math.abs(after.z()-before.z())<.6
            && Math.abs(after.y()+after.lift()-before.y()-before.lift())<.6,"replan teleported the carriage");
        ticks(r,52);
        h.assertTrue(r.index==77 && r.wear==1 && r.state==Rig.State.BEDROCK
            && r.items.getStackInSlot(1).is(Items.DIRT),"retargeting skipped or duplicated a block");
        h.succeed();
    }
}
