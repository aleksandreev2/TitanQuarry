package dev.titan;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.gametest.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import java.util.function.Consumer;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public final class DeploymentTests {
    private static final BlockPos PORT=new BlockPos(10,4,12);
    private static Rig site(GameTestHelper h,Direction dig) {
        h.setBlock(PORT,Titan.SHORT.get().defaultBlockState().setValue(CoreBlock.DIG,dig));
        return (Rig)h.getBlockEntity(PORT);
    }
    private static void tick(Rig r,int count) {
        for(int i=0;i<count;i++) Rig.tick(r.getLevel(),r.getBlockPos(),r.getBlockState(),r);
    }
    private static boolean solid(GameTestHelper h,BlockPos pos) {
        return !h.getLevel().noCollision(null,new AABB(h.absolutePos(pos)).deflate(.38));
    }
    private static int countDrops(Rig r) {
        int total=0;
        for(int i=1;i<=r.tier.slots;i++) total+=r.items.getStackInSlot(i).getCount();
        return total;
    }
    private static void until(Rig r,int extension) {
        for(int i=0;i<300 && r.extension<extension;i++) tick(r,1);
        if(r.extension<extension) throw new AssertionError("stuck at "+r.extension+" "+r.state+" "+r.obstruction);
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void terrainBreaksOnContactNotAtPlacement(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        var front=PORT.offset(2,0,0);
        var middle=PORT.offset(-3,0,-3);
        var rear=PORT.offset(0,0,-6);
        for(var p:new BlockPos[]{front,middle,rear}) h.setBlock(p,Blocks.STONE);
        tick(r,9);
        h.assertTrue(r.extension==9 && countDrops(r)==0,"terrain deleted at placement before anything reached it");
        h.assertBlockPresent(Blocks.STONE,front);
        for(int i=0;i<35 && r.state!=Rig.State.CLEARING;i++) tick(r,1);
        h.assertTrue(r.extension>=12 && r.extension<42 && r.state==Rig.State.CLEARING,"no impact phase at the outrigger");
        h.assertBlockPresent(Blocks.STONE,front);
        int stage=r.extension;
        tick(r,1);
        h.assertTrue(r.extension==stage && countDrops(r)==0,"drum passed through stone before breaking it");
        until(r,48);
        h.assertTrue(countDrops(r)==1,"front rail did not collect its stone");
        h.assertBlockPresent(Blocks.STONE,middle);
        h.assertBlockPresent(Blocks.STONE,rear);
        until(r,68);
        h.assertTrue(countDrops(r)==2,"roller missed the middle of the shaft");
        h.assertBlockPresent(Blocks.STONE,rear);
        until(r,100);
        h.assertTrue(countDrops(r)==3 && r.index==0 && r.fuel==0 && r.wear==0,"wrong rear clearance transaction");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void foldCancelsImpactAndLeavesDistantTerrain(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        var near=PORT.offset(-2,0,0);
        var far=PORT.offset(1,1,-5);
        h.setBlock(near,Blocks.TERRACOTTA);
        h.setBlock(far,Blocks.TERRACOTTA);
        for(int i=0;i<50 && r.state!=Rig.State.CLEARING;i++) tick(r,1);
        h.assertTrue(r.state==Rig.State.CLEARING,"expected contact before breaking");
        r.command(1);
        tick(r,60);
        h.assertBlockPresent(Blocks.TERRACOTTA,near);
        h.assertBlockPresent(Blocks.TERRACOTTA,far);
        h.assertTrue(!r.open && r.extension==0 && countDrops(r)==0,"folding kept clearing");
        r.command(1);
        until(r,48);
        r.load(r.saveWithoutMetadata());
        h.assertBlockPresent(Blocks.TERRACOTTA,far);
        until(r,160);
        h.assertTrue(countDrops(r)==2,"reload duplicated drops or skipped an obstacle");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void changedBlockDuringImpactIsRechecked(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        var p=PORT.offset(2,0,-4);
        h.setBlock(p,Blocks.ANDESITE);
        for(int i=0;i<100 && r.state!=Rig.State.CLEARING;i++) tick(r,1);
        h.assertTrue(r.state==Rig.State.CLEARING && r.extension>45,"unexpected contact timing");
        int stage=r.extension;
        h.setBlock(p,Blocks.CHEST);
        tick(r,12);
        h.assertTrue(r.extension==stage && r.state==Rig.State.OBSTRUCTED && countDrops(r)==0,
            "cleared a replacement based on stale terrain");
        h.assertBlockPresent(Blocks.CHEST,p);
        h.setBlock(p,Blocks.AIR);
        until(r,160);
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void advancingCrossbarCollidesOnlyWhilePassing(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        var middle=PORT.offset(0,0,-3);
        tick(r,40);
        h.assertTrue(!solid(h,middle),"early ghost scraper");
        until(r,65);
        h.assertTrue(solid(h,middle),"walked through the travelling crossbar");
        until(r,92);
        h.assertTrue(!solid(h,middle),"old scraper collision remained");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void wallAndEvenCeilingKeepFarCellsUntilContact(GameTestHelper h) {
        for(var dig:new Direction[]{Direction.NORTH,Direction.UP}) {
            h.setBlock(PORT,Titan.FREE.get().defaultBlockState().setValue(CoreBlock.DIG,dig));
            var r=(Rig)h.getBlockEntity(PORT);
            r.width=6;
            var near=r.local(-2,0,0);
            var far=r.local(3,6,0);
            var world=h.getLevel();
            world.setBlockAndUpdate(near,Blocks.STONE.defaultBlockState());
            world.setBlockAndUpdate(far,Blocks.STONE.defaultBlockState());
            until(r,44);
            h.assertTrue(world.getBlockState(near).isAir() && world.getBlockState(far).is(Blocks.STONE),
                "contact out of order on "+dig);
            until(r,160);
            h.assertTrue(!world.getBlockState(far).is(Blocks.STONE) && countDrops(r)==2,"wrong clearance on "+dig);
            h.setBlock(PORT,Blocks.AIR);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void frameClearsMesaAndLowCeilingDuringOpening(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        var rail=PORT.offset(3,0,-3);
        var roof=PORT.offset(-1,3,-2);
        var floor=PORT.offset(-1,-1,-2);
        var outside=PORT.offset(5,0,-3);
        h.setBlock(rail,Blocks.ORANGE_TERRACOTTA);
        h.setBlock(roof,Blocks.STONE);
        h.setBlock(floor,Blocks.STONE);
        h.setBlock(outside,Blocks.DIRT);
        tick(r,176);
        h.assertTrue(r.extension==160 && !r.running,"deployment stalled");
        h.assertTrue(h.getLevel().getBlockState(h.absolutePos(rail)).isAir(),"rail hidden by terrain");
        h.assertBlockPresent(Blocks.AIR,roof);
        h.assertBlockPresent(Blocks.STONE,floor);
        h.assertBlockPresent(Blocks.DIRT,outside);
        h.assertTrue(r.index==0 && r.wear==0 && r.fuel==0,"clearing advanced mining");
        int drops=0;
        for(int i=1;i<=r.tier.slots;i++) drops+=r.items.getStackInSlot(i).getCount();
        h.assertTrue(drops==2,"clearing lost or doubled drops");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void roomForTravellingWinchAndUpperBridge(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        var winch=PORT.offset(-1,0,1);
        var light=PORT.offset(1,2,0);
        var bridge=PORT.offset(3,3,-3);
        var output=PORT.south();
        h.setBlock(winch,Blocks.DIRT);
        h.setBlock(light,Blocks.ANDESITE);
        h.setBlock(bridge,Blocks.STONE);
        h.setBlock(output,Blocks.CHEST);
        tick(r,170);
        h.assertBlockPresent(Blocks.AIR,winch);
        h.assertBlockPresent(Blocks.AIR,light);
        h.assertBlockPresent(Blocks.AIR,bridge);
        h.assertBlockPresent(Blocks.CHEST,output);
        h.assertTrue(r.extension==160,"chest by the controls interfered with opening");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void protectedObstacleWaitsAndResumes(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        var rail=PORT.offset(3,0,-3);
        h.setBlock(rail,Blocks.CHEST);
        tick(r,185);
        h.assertBlockPresent(Blocks.CHEST,rail);
        h.assertTrue(r.extension>45 && r.extension<68 && r.state==Rig.State.OBSTRUCTED,"frame ignored the arrival of the winch");
        h.setBlock(rail,Blocks.AIR);
        tick(r,195);
        h.assertTrue(r.extension==160 && r.state==Rig.State.READY,"no retry after obstacle was removed");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void movingObstacleOntoAlreadyCheckedRailStillPreventsOpening(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        var left=PORT.offset(-3,0,-3);
        var right=PORT.offset(3,0,-3);
        h.setBlock(right,Blocks.CHEST);
        tick(r,82);
        int stopped=r.extension;
        h.assertTrue(r.state==Rig.State.OBSTRUCTED && h.absolutePos(right).equals(r.obstruction),"right rail not blocked");
        h.setBlock(left,Blocks.CHEST);
        h.setBlock(right,Blocks.AIR);
        tick(r,40);
        h.assertBlockPresent(Blocks.CHEST,left);
        h.assertTrue(r.extension==stopped && stopped>45 && r.state==Rig.State.OBSTRUCTED && h.absolutePos(left).equals(r.obstruction),
            "frame deployed through a chest placed on an earlier rail during the wait");
        h.setBlock(left,Blocks.AIR);
        tick(r,190);
        h.assertTrue(r.extension==160 && r.state==Rig.State.READY && r.obstruction==null,"frame stuck after both rails cleared");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void solidRailsButOpenCentreAndNoGhosts(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        var rail=PORT.offset(3,0,-3);
        h.assertTrue(!solid(h,rail),"phantom rail before opening");
        tick(r,165);
        h.assertTrue(solid(h,rail),"no side rail collision");
        h.assertTrue(solid(h,PORT.offset(-2,0,0)),"walked through front rail");
        h.assertTrue(solid(h,PORT.offset(-3,0,-6)),"walked through winch");
        h.assertTrue(!solid(h,PORT.offset(0,0,-3)),"invisible wall across work area");
        var player=h.makeMockSurvivalPlayer();
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(rail)).add(1,0,0));
        player.move(MoverType.SELF,new Vec3(-2,0,0));
        h.assertTrue(player.getX()>h.absolutePos(rail).getX()+1,"player crossed rail");
        r.command(1);
        tick(r,165);
        h.assertTrue(!solid(h,rail),"phantom rail after folding");
        r.command(1);
        tick(r,165);
        h.setBlock(PORT,Blocks.AIR);
        h.assertTrue(!solid(h,rail),"phantom rail after removal");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void wallChecksRoomInFrontOfRock(GameTestHelper h) {
        var r=site(h,Direction.NORTH);
        var rail=PORT.offset(-3,3,0);
        var above=PORT.offset(1,4,3);
        var face=PORT.offset(1,4,-1);
        h.setBlock(rail,Blocks.DIRT);
        h.setBlock(above,Blocks.STONE);
        h.setBlock(face,Blocks.STONE);
        tick(r,172);
        h.assertBlockPresent(Blocks.AIR,above);
        h.assertBlockPresent(Blocks.AIR,rail);
        h.assertBlockPresent(Blocks.STONE,face);
        h.assertTrue(solid(h,rail),"wall rail is intangible");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void deniedFrameHitWaitsForMaterialChange(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        var p=PORT.offset(0,0,-3);
        var farther=PORT.offset(1,0,-5);
        h.setBlock(p,Blocks.STONE);
        h.setBlock(farther,Blocks.STONE);
        int[] attempts={0};
        Consumer<BlockEvent.BreakEvent> deny=e->{
            if(e.getPos().equals(h.absolutePos(p)) && e.getState().is(Blocks.STONE)) {
                attempts[0]++;
                e.setCanceled(true);
            }
        };
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.NORMAL,false,BlockEvent.BreakEvent.class,deny);
        try {
            tick(r,149);
            h.assertTrue(attempts[0]==1 && r.state==Rig.State.OBSTRUCTED && countDrops(r)==0,
                "drum kept striking a protected block");
            h.assertBlockPresent(Blocks.STONE,p);
            h.assertBlockPresent(Blocks.STONE,farther);
            h.setBlock(p,Blocks.TERRACOTTA);
            until(r,160);
            h.assertTrue(countDrops(r)==2,"drum failed to resume after protected material changed");
        } finally { bus.unregister(deny); }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void clearanceIsBoundedAndRespectsCapacity(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        for(int i=1;i<=9;i++) r.items.setStackInSlot(i,new ItemStack(Items.GRAVEL,64));
        for(int x=-2;x<=2;x++) for(int f=1;f<=5;f++) h.setBlock(PORT.offset(x,0,-f),Blocks.STONE);
        tick(r,80);
        for(int i=0;i<22;i++) {
            h.assertTrue(r.extension>0 && r.extension<68 && r.state==Rig.State.FULL,
                "unstable full hold at "+r.extension+" "+r.state);
            h.assertBlockPresent(Blocks.STONE,PORT.offset(0,0,-1));
            tick(r,1);
        }
        r.items.setStackInSlot(1,ItemStack.EMPTY);
        for(int i=0;i<36 && r.items.getStackInSlot(1).isEmpty();i++) tick(r,1);
        int n=r.items.getStackInSlot(1).getCount();
        h.assertTrue(n>0 && n<=8,"terrain removal exceeded the per-tick budget");
        tick(r,220);
        h.assertTrue(r.extension==160 && r.items.getStackInSlot(1).getCount()==25,"storage recovery lost drops");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void bedrockStopsTheFrameButReplacingItWithOreAllowsOpening(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        var pos=PORT.offset(-3,0,-1);
        h.setBlock(pos,Blocks.BEDROCK);
        tick(r,65);
        int stopped=r.extension;
        h.assertTrue(r.state==Rig.State.OBSTRUCTED && h.absolutePos(pos).equals(r.obstruction),"missing coordinates");
        h.assertBlockPresent(Blocks.BEDROCK,pos);
        h.assertTrue(stopped>0 && stopped<49,"frame passed through bedrock");
        h.setBlock(pos,Blocks.DIAMOND_ORE);
        until(r,160);
        h.assertBlockPresent(Blocks.AIR,pos);
        h.assertTrue(countDrops(r)==1 && r.items.getStackInSlot(1).is(Items.DIAMOND),
            "did not recover exactly one diamond after the bedrock was removed");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void wallRollerCollectsOreOnlyAtContactAndWithStorageSpace(GameTestHelper h) {
        var r=site(h,Direction.NORTH);
        var ore=PORT.offset(1,4,0);
        var behind=ore.north();
        h.setBlock(ore,Blocks.DEEPSLATE_IRON_ORE);
        h.setBlock(behind,Blocks.DIAMOND_ORE);
        for(int i=1;i<=r.tier.slots;i++) r.items.setStackInSlot(i,new ItemStack(Items.GRAVEL,64));
        until(r,44);
        h.assertBlockPresent(Blocks.DEEPSLATE_IRON_ORE,ore);
        for(int i=0;i<60 && r.state!=Rig.State.CLEARING;i++) tick(r,1);
        h.assertTrue(r.state==Rig.State.CLEARING,"wall frame did not strike the ore");
        h.assertBlockPresent(Blocks.DEEPSLATE_IRON_ORE,ore);
        tick(r,20);
        h.assertTrue(r.state==Rig.State.FULL,"roller did not wait for storage space");
        h.assertBlockPresent(Blocks.DEEPSLATE_IRON_ORE,ore);
        r.items.setStackInSlot(1,ItemStack.EMPTY);
        until(r,160);
        h.assertBlockPresent(Blocks.AIR,ore);
        h.assertBlockPresent(Blocks.DIAMOND_ORE,behind);
        var drop=r.items.getStackInSlot(1);
        h.assertTrue(drop.is(Items.RAW_IRON) && drop.getCount()==1 && r.index==0,
            "lost or duplicated the ore drop or excavated beyond the frame");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_deploy")
    public static void pumpAndChestOccupyTheirOwnBrackets(GameTestHelper h) {
        var r=site(h,Direction.DOWN);
        tick(r,170);
        var c=r.getBlockPos().getCenter();
        var left=AABB.ofSize(c.add(-1,1,.19),.22,.22,.22);
        var right=AABB.ofSize(c.add(1,1,.19),.22,.22,.22);
        var level=h.getLevel();
        h.assertTrue(level.noCollision(null,left) && level.noCollision(null,right),"phantom modules");
        r.upgrades.insertItem(0,Upgrade.PUMP.stack(),false);
        r.upgrades.insertItem(1,Upgrade.CHEST_3.stack(),false);
        tick(r,1);
        h.assertTrue(!level.noCollision(null,left) && !level.noCollision(null,right),"missing bracket contacts");
        r.upgrades.extractItem(0,1,false);
        tick(r,1);
        h.assertTrue(level.noCollision(null,left) && !level.noCollision(null,right),"stale bracket after removal");
        h.succeed();
    }
    @GameTest(template="empty",batch="titan_deploy")
    public static void evenCeilingAndGantryCollisionsUseTheDiggingBasis(GameTestHelper h) {
        h.setBlock(PORT,Titan.FREE.get().defaultBlockState().setValue(CoreBlock.DIG,Direction.UP));
        var r=(Rig)h.getBlockEntity(PORT);
        r.width=6;
        var rail=PORT.offset(4,0,-3);
        h.setBlock(rail,Blocks.ANDESITE);
        tick(r,170);
        h.assertBlockPresent(Blocks.AIR,rail);
        h.assertTrue(solid(h,rail) && solid(h,PORT.offset(-3,0,-3)),"mirrored even-width perimeter misaligned");
        h.assertTrue(!solid(h,PORT.offset(-4,0,-3)),"phantom outside even-width perimeter");
        var b=h.absolutePos(PORT).getCenter().add(0,-2.58,-1.61);
        h.assertTrue(!h.getLevel().noCollision(null,AABB.ofSize(b,.15,.15,.15)),"walked through raised bridge");
        h.succeed();
    }
}
