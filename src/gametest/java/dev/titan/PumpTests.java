package dev.titan;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public final class PumpTests {
    private static final BlockPos PORT=new BlockPos(10,4,12);
    private static final BlockPos FIRST=PORT.offset(-2,-1,-1);

    private static Rig setup(GameTestHelper h,boolean pump) {
        h.setBlock(PORT,Titan.SHORT.get().defaultBlockState());
        var rig=(Rig)h.getBlockEntity(PORT);
        if(pump) rig.upgrades.setStackInSlot(0,Upgrade.PUMP.stack());
        rig.extension=Rig.DEPLOY;
        rig.command(0);
        return rig;
    }
    private static void tick(Rig rig,int ticks) {
        for(int i=0;i<ticks;i++) Rig.tick(rig.getLevel(),rig.getBlockPos(),rig.getBlockState(),rig);
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void pumpStartsAcrossAirAndNeverCreditsFlow(GameTestHelper h) {
        var rig=setup(h,true);
        h.setBlock(FIRST.east(),Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL,4));
        h.setBlock(FIRST.east(2),Blocks.LAVA);
        h.setBlock(FIRST.east(3),Blocks.STONE);
        h.setBlock(FIRST.east(4),Blocks.BEDROCK);
        tick(rig,1);
        h.assertTrue(h.getLevel().getFluidState(h.absolutePos(FIRST.east())).isEmpty()
            && h.getLevel().getFluidState(h.absolutePos(FIRST.east(2))).isEmpty(),"liquid in path was skipped");
        h.assertTrue(rig.reserve()==250 && rig.wear==0,"only one source should count as a bucket");
        rig.load(rig.saveWithoutMetadata());
        tick(rig,50);
        h.assertTrue(rig.state==Rig.State.BEDROCK && rig.fuel==19920 && rig.wear==1
            && rig.reserve()==249,"source burned twice, disappeared on reload or air used fuel");
        h.assertTrue(rig.items.getStackInSlot(0).isEmpty() && rig.items.getStackInSlot(1).is(Items.COBBLESTONE),
            "pump created a bucket or discarded stone");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void waterAndFlowsGiveNoEnergyAndCannotReachPastObstacles(GameTestHelper h) {
        var rig=setup(h,true);
        h.setBlock(FIRST,Blocks.WATER);
        h.setBlock(FIRST.west(),Blocks.WATER);
        h.setBlock(FIRST.east(),Blocks.CHEST);
        h.setBlock(FIRST.east(2),Blocks.WATER);
        tick(rig,1);
        h.assertTrue(h.getLevel().getFluidState(h.absolutePos(FIRST)).isEmpty(),"water stayed in path");
        h.assertTrue(rig.reserve()==0 && rig.fuel==0 && rig.wear==0 && rig.state==Rig.State.BLOCKED,
            "got fuel from water, missed chest or incurred wear");
        h.assertBlockPresent(Blocks.WATER,FIRST.west());
        h.assertBlockPresent(Blocks.WATER,FIRST.east(2));
        h.assertBlockPresent(Blocks.CHEST,FIRST.east());
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void pumpRespectsCancelledBreak(GameTestHelper h) {
        var rig=setup(h,true);
        h.setBlock(FIRST,Blocks.LAVA);
        var target=rig.target();
        var bus=MinecraftForge.EVENT_BUS;
        Consumer<BlockEvent.BreakEvent> hook=e->{
            if(e.getLevel()==h.getLevel() && target.equals(e.getPos())) e.setCanceled(true);
        };
        bus.addListener(EventPriority.NORMAL,false,BlockEvent.BreakEvent.class,hook);
        try { tick(rig,1); }
        finally { bus.unregister(hook); }
        h.assertTrue(rig.state==Rig.State.BLOCKED && rig.index==0 && rig.reserve()==0,
            "pump skipped a claim or got fuel for a denied break");
        h.assertBlockPresent(Blocks.LAVA,FIRST);
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void waterloggedSlabStillCostsACut(GameTestHelper h) {
        var rig=setup(h,true);
        h.setBlock(FIRST,Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED,true));
        h.setBlock(FIRST.east(),Blocks.BEDROCK);
        rig.fuel=160;
        tick(rig,1);
        h.assertBlockPresent(Blocks.STONE_SLAB,FIRST);
        tick(rig,30);
        h.assertTrue(h.getLevel().getFluidState(h.absolutePos(FIRST)).isEmpty()
            && rig.fuel==80 && rig.wear==1 && rig.items.getStackInSlot(1).is(Items.STONE_SLAB),
            "pump left water or bypassed the normal harvest");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void pumpKeepsLoadedChargeAndPrioritizesRecoveredLava(GameTestHelper h) {
        var rig=setup(h,true);
        h.setBlock(FIRST,Blocks.LAVA);
        h.setBlock(FIRST.east(),Blocks.STONE);
        h.setBlock(FIRST.east(2),Blocks.STONE);
        h.setBlock(FIRST.east(3),Blocks.BEDROCK);
        rig.fuel=80;
        rig.items.setStackInSlot(0,new ItemStack(Items.COAL));
        tick(rig,1);
        h.assertTrue(rig.fuel==80 && rig.reserve()==271,"pump replaced a charge or forgot the reserve");
        tick(rig,70);
        h.assertTrue(rig.items.getStackInSlot(0).is(Items.COAL) && rig.wear==2 && rig.fuel==19920
            && rig.reserve()==269,"coal consumed before recovered lava");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void drainSharesOneBudgetAcrossNewFluidAndRefills(GameTestHelper h) {
        var rig=setup(h,true);
        for(int x=-2;x<=2;x++) for(int row=1;row<=5;row++) h.setBlock(PORT.offset(x,-1,-row),Blocks.LAVA);
        h.setBlock(FIRST.below(),Blocks.BEDROCK);
        h.setBlock(PORT.offset(2,-2,-5),Blocks.BEDROCK);
        tick(rig,1);
        h.assertTrue(rig.index>0 && rig.index<=8 && rig.reserve()==rig.index*250L,"unbounded or stalled pump");
        h.setBlock(FIRST,Blocks.LAVA);
        for(int n=0;n<10;n++) {
            var before=rig.lavaBuckets();
            tick(rig,1);
            h.assertTrue(rig.lavaBuckets()-before<=8,"two pumps spent more than the per-tick budget");
        }
        h.assertTrue(rig.state==Rig.State.BEDROCK && rig.reserve()==6500,"missed refill or double count");
        h.assertTrue(h.getLevel().getFluidState(h.absolutePos(FIRST)).isEmpty(),"refilled cell stayed wet");
        h.succeed();
    }

    private static Rig atFourthLayer(GameTestHelper h,boolean installed) {
        var rig=setup(h,installed);
        rig.index=3*25;
        rig.fuel=rig.capacity=1600;
        h.getLevel().setBlockAndUpdate(rig.target(),Blocks.STONE.defaultBlockState());
        return rig;
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void newFloodBehindDrillDrainsWithoutInterruptingCut(GameTestHelper h) {
        var rig=atFourthLayer(h,true);
        tick(rig,2);
        for(int x=-2;x<=2;x++) for(int row=1;row<=5;row++)
            h.setBlock(PORT.offset(x,-2,-row),Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,Math.abs(x)));
        h.setBlock(PORT.offset(-3,-2,-3),Blocks.WATER);
        h.setBlock(PORT.offset(0,0,-3),Blocks.WATER);
        h.setBlock(FIRST,Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED,true));
        tick(rig,10);
        for(int x=-2;x<=2;x++) for(int row=1;row<=5;row++)
            h.assertTrue(h.getLevel().getFluidState(rig.local(x,row,2)).isEmpty(),"shaft stayed flooded above the drill");
        h.assertTrue(h.getLevel().getFluidState(rig.local(0,3,0)).isEmpty(),"source left in the frame opening");
        h.assertBlockPresent(Blocks.WATER,PORT.offset(-3,-2,-3));
        h.assertBlockPresent(Blocks.STONE_SLAB,FIRST);
        h.assertTrue(rig.fuel==1600 && rig.lavaBuckets()==0 && rig.wear==0 && rig.index==75 && rig.phase==12,
            "draining water changed the mining transaction");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void bucketBehindMovingHeadCreditsTankExactlyOnce(GameTestHelper h) {
        var rig=atFourthLayer(h,true);
        rig.upgrades.setStackInSlot(1,Upgrade.TURBINE.stack());
        rig.upgrades.setStackInSlot(2,Upgrade.CHEST_5.stack());
        tick(rig,1);
        var source=PORT.offset(0,-2,-3);
        h.setBlock(source,Blocks.LAVA);
        h.setBlock(source.below(),Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL,8));
        tick(rig,6);
        h.assertTrue(h.getLevel().getFluidState(h.absolutePos(source)).isEmpty() &&
            h.getLevel().getFluidState(h.absolutePos(source.below())).isEmpty(),"late lava or falling flow left in shaft");
        h.assertTrue(rig.lavaBuckets()==1 && rig.getUpdateTag().getInt("LavaBuckets")==1
            && rig.fuel==1600 && rig.wear==0,"late source not credited to tank or flow counted");
        rig.load(rig.saveWithoutMetadata());
        tick(rig,5);
        h.assertTrue(rig.lavaBuckets()==1 && rig.reserve()==270,"source counted twice after reload");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void resumeDrainsRefillButPauseAndRemovedModuleDoNot(GameTestHelper h) {
        var rig=atFourthLayer(h,false);
        h.setBlock(FIRST,Blocks.WATER);
        tick(rig,3);
        h.assertBlockPresent(Blocks.WATER,FIRST);
        rig.command(0);
        rig.upgrades.setStackInSlot(0,Upgrade.PUMP.stack());
        tick(rig,5);
        h.assertBlockPresent(Blocks.WATER,FIRST);
        rig.command(0);
        tick(rig,4);
        h.assertTrue(h.getLevel().getFluidState(h.absolutePos(FIRST)).isEmpty(),"pump ignored previous layers after installation");
        rig.command(0);
        rig.upgrades.extractItem(0,1,false);
        h.setBlock(FIRST,Blocks.LAVA);
        rig.command(0);
        tick(rig,5);
        h.assertBlockPresent(Blocks.LAVA,FIRST);
        h.assertTrue(rig.lavaBuckets()==0,"removed module still collected fuel");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void wallPumpRevisitsTunnelWithoutDrainingThroughItsWalls(GameTestHelper h) {
        h.setBlock(PORT,Titan.SHORT.get().defaultBlockState().setValue(CoreBlock.DIG,Direction.EAST)
            .setValue(CoreBlock.FRONT,Direction.EAST));
        var rig=(Rig)h.getBlockEntity(PORT);
        rig.extension=Rig.DEPLOY;
        rig.index=75;
        rig.upgrades.setStackInSlot(0,Upgrade.PUMP.stack());
        rig.command(0);
        var world=h.getLevel();
        world.setBlockAndUpdate(rig.target(),Blocks.STONE.defaultBlockState());
        var source=rig.local(2,2,2);
        var beyond=rig.local(3,2,2);
        world.setBlockAndUpdate(source,Blocks.LAVA.defaultBlockState());
        world.setBlockAndUpdate(beyond,Blocks.LAVA.defaultBlockState());
        tick(rig,12);
        h.assertTrue(world.getFluidState(source).isEmpty() && world.getFluidState(beyond).isSource()
            && rig.reserve()==250 && rig.fuel>0,"late source could not prime a dry wall rig or crossed wall");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void cancelledRefillIsNeitherRemovedNorCredited(GameTestHelper h) {
        var rig=atFourthLayer(h,true);
        h.setBlock(FIRST,Blocks.LAVA);
        var source=h.absolutePos(FIRST);
        var bus=MinecraftForge.EVENT_BUS;
        Consumer<BlockEvent.BreakEvent> hook=e->{
            if(e.getLevel()==h.getLevel() && source.equals(e.getPos())) e.setCanceled(true);
        };
        bus.addListener(EventPriority.NORMAL,false,BlockEvent.BreakEvent.class,hook);
        try { tick(rig,6); }
        finally { bus.unregister(hook); }
        h.assertBlockPresent(Blocks.LAVA,FIRST);
        h.assertTrue(rig.state==Rig.State.BLOCKED && rig.running && source.equals(rig.obstruction)
            && rig.lavaBuckets()==0 && rig.index==75,
            "pump ignored protection on a previous layer");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void bucketPourHasPriorityInLongTunnel(GameTestHelper h) {
        var port=PORT.south(4);
        h.setBlock(port,Titan.SHORT.get().defaultBlockState().setValue(CoreBlock.DIG,Direction.NORTH));
        var rig=(Rig)h.getBlockEntity(port);
        rig.extension=Rig.DEPLOY;
        rig.index=12*25;
        rig.fuel=1600;
        rig.upgrades.insertItem(1,Upgrade.PUMP.stack(),false);
        rig.command(0);
        var world=h.getLevel();
        world.setBlockAndUpdate(rig.target(),Blocks.STONE.defaultBlockState());
        tick(rig,1);
        var player=h.makeMockSurvivalPlayer();
        var inside=rig.local(0,2,11);
        var outside=rig.local(-3,2,11);
        for(var pos:new BlockPos[]{outside,inside}) {
            var bucket=new ItemStack(Items.LAVA_BUCKET);
            h.assertTrue(((net.minecraft.world.item.BucketItem)bucket.getItem()).emptyContents(player,world,pos,null,bucket),
                "bucket could not place source");
        }
        tick(rig,1);
        h.assertTrue(world.getFluidState(inside).isEmpty() && world.getFluidState(outside).isSource()
            && rig.lavaBuckets()==1,"fresh bucket pour waited for a full tunnel scan or crossed the wall");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void connectedPoolOnWorkingFaceDrainsWithoutMiningWall(GameTestHelper h) {
        var rig=setup(h,true);
        rig.fuel=1600;
        h.setBlock(FIRST,Blocks.WATER);
        h.setBlock(FIRST.east(),Blocks.STONE);
        for(int z=1;z<=4;z++) h.setBlock(FIRST.north(z),Blocks.WATER);
        h.setBlock(FIRST.north().below(),Blocks.WATER);
        tick(rig,6);
        for(int z=0;z<=4;z++) h.assertTrue(h.getLevel().getFluidState(h.absolutePos(FIRST.north(z))).isEmpty(),
            "connected water on the current face was left for a later drill pass");
        h.assertBlockPresent(Blocks.STONE,FIRST.east());
        h.assertBlockPresent(Blocks.WATER,FIRST.north().below());
        h.assertTrue(rig.lavaBuckets()==0,"pump crossed into an untouched layer");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void workingFacePumpCanPrimeFromExposedSource(GameTestHelper h) {
        var rig=setup(h,true);
        h.setBlock(FIRST,Blocks.STONE);
        h.setBlock(FIRST.north(3),Blocks.LAVA);
        tick(rig,8);
        h.assertTrue(rig.fuel==20000 && rig.reserve()==250 && rig.phase>0,"unpowered drill ignored exposed lava on its face");
        h.assertTrue(h.getLevel().getFluidState(h.absolutePos(FIRST.north(3))).isEmpty(),"working face stayed wet");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void fullTankStillClearsRefillsAndDoesNotOverflow(GameTestHelper h) {
        var rig=atFourthLayer(h,true);
        var tag=rig.saveWithoutMetadata();
        tag.putInt("LavaBuckets",Rig.LAVA_LIMIT);
        rig.load(tag);
        h.setBlock(FIRST,Blocks.LAVA);
        tick(rig,4);
        h.assertTrue(h.getLevel().getFluidState(h.absolutePos(FIRST)).isEmpty()
            && rig.lavaBuckets()==Rig.LAVA_LIMIT && rig.fuel==1600,"full tank stopped pumping or overflowed");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void directLavaFillHasALimitAndSurvivesReload(GameTestHelper h) {
        var rig=setup(h,false);
        rig.command(0);
        var player=h.makeMockSurvivalPlayer();
        var hit=new BlockHitResult(rig.getBlockPos().getCenter(),Direction.SOUTH,rig.getBlockPos(),false);
        for(int n=0;n<65;n++) {
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LAVA_BUCKET));
            rig.getBlockState().use(h.getLevel(),player,InteractionHand.MAIN_HAND,hit);
            h.assertTrue(player.getMainHandItem().is(n<64 ? Items.BUCKET : Items.LAVA_BUCKET),
                "manual fill misplaced a bucket at "+n);
        }
        rig.load(rig.saveWithoutMetadata());
        h.assertTrue(rig.reserve()==16000,"64-bucket reserve missing after reload");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void reserveMovesWithDrillWithoutResettingWear(GameTestHelper h) {
        for(int damage:new int[]{0,17}) {
            var rig=setup(h,false);
            rig.restoreWear(damage);
            var player=h.makeMockSurvivalPlayer();
            player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.LAVA_BUCKET));
            var hit=new BlockHitResult(rig.getBlockPos().getCenter(),Direction.SOUTH,rig.getBlockPos(),false);
            rig.getBlockState().use(h.getLevel(),player,InteractionHand.OFF_HAND,hit);
            var drop=Block.getDrops(rig.getBlockState(),h.getLevel(),rig.getBlockPos(),rig).get(0);
            h.setBlock(PORT,Blocks.AIR);
            h.setBlock(PORT,Titan.SHORT.get().defaultBlockState());
            Titan.SHORT.get().setPlacedBy(h.getLevel(),h.absolutePos(PORT),rig.getBlockState(),player,drop);
            var restored=(Rig)h.getBlockEntity(PORT);
            h.assertTrue(restored.reserve()==250 && restored.wear==damage,
                "relocating the machine lost its tank or changed wear");
            h.setBlock(PORT,Blocks.AIR);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_pump")
    public static void lavaBucketWorksWithoutPumpAndIsReturnedOnce(GameTestHelper h) {
        var rig=setup(h,false);
        h.setBlock(FIRST,Blocks.LAVA);
        h.setBlock(FIRST.east(),Blocks.STONE);
        h.setBlock(FIRST.east(2),Blocks.BEDROCK);
        var pipe=rig.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP).orElseThrow(AssertionError::new);
        h.assertTrue(pipe.insertItem(0,new ItemStack(Items.LAVA_BUCKET),false).isEmpty()
            && pipe.extractItem(0,1,false).isEmpty() && rig.reserve()==250,"lava bucket not accepted or stolen");
        tick(rig,50);
        h.assertBlockPresent(Blocks.LAVA,FIRST);
        h.assertTrue(rig.fuel==19920 && rig.reserve()==249 && pipe.extractItem(0,1,false).is(Items.BUCKET)
            && pipe.extractItem(0,1,false).isEmpty(),"wrong burn time or bucket remainder");
        h.succeed();
    }
}
