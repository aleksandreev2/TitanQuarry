package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public final class AirGapTests {
    private static final BlockPos PORT=new BlockPos(12,2,16);
    private static Rig start(GameTestHelper h) {
        h.setBlock(PORT,Titan.SHORT.get().defaultBlockState().setValue(CoreBlock.DIG,Direction.NORTH));
        var rig=(Rig)h.getBlockEntity(PORT);
        rig.extension=Rig.DEPLOY;
        rig.items.setStackInSlot(0,new ItemStack(Items.COAL));
        rig.command(0);
        return rig;
    }
    private static void tick(GameTestHelper h,Rig rig) {
        Rig.tick(h.getLevel(),rig.getBlockPos(),rig.getBlockState(),rig);
    }

    @GameTest(template="empty",batch="titan_air")
    public static void dryRunDoesNotBurnOrSpin(GameTestHelper h) {
        var rig=start(h);
        h.setBlock(PORT.offset(-2,1,-1),Titan.LIGHT.get());
        h.setBlock(PORT.offset(-1,1,-1),Blocks.WATER);
        tick(h,rig);
        h.assertTrue(rig.state!=Rig.State.CUTTING && rig.phase==0,"drilling air or a work light");
        h.assertTrue(rig.fuel==0 && rig.items.getStackInSlot(0).is(Items.COAL) && rig.wear==0,
            "started a fuel charge without a solid target");
        h.assertBlockPresent(Blocks.WATER,PORT.offset(-1,1,-1));
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_air")
    public static void lampsAndDrillFollowRealTravelAcrossEmptySlices(GameTestHelper h) {
        var rig=start(h);
        h.setBlock(PORT.offset(-2,1,-7),Blocks.STONE);
        tick(h,rig);
        h.assertTrue(rig.index>0 && rig.index<150 && rig.state==Rig.State.SEEKING,
            "unbounded search or first empty section not scanned");
        h.assertBlockPresent(Blocks.AIR,PORT.offset(2,5,-4));
        for(int i=0;i<8;i++) tick(h,rig);
        h.assertTrue(rig.head(0).y()<-1.5f,"drill stayed still despite a purely axial approach");
        h.assertTrue(rig.fuel==0 && rig.wear==0,"charged during approach");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_air")
    public static void firstSolidAcrossGapIsMinedExactlyOnce(GameTestHelper h) {
        var rig=start(h);
        // Layer four goes backwards, starting at the top right.
        var rock=PORT.offset(2,5,-4);
        h.setBlock(rock,Blocks.STONE);
        h.setBlock(rock.west(),Blocks.BEDROCK);
        for(int i=0;i<62 && rig.running;i++) {
            tick(h,rig);
            if(rig.state==Rig.State.CUTTING && rig.phase>0)
                h.assertTrue(rig.target().equals(h.absolutePos(rock)),"working against the wrong face");
        }
        h.assertBlockPresent(Blocks.AIR,rock);
        h.assertBlockPresent(Blocks.BEDROCK,rock.west());
        h.assertTrue(rig.index==76 && rig.state==Rig.State.BEDROCK && !rig.running,
            "skipped first obstacle or stalled in an air layer");
        h.assertTrue(rig.wear==1 && rig.fuel==1520 && rig.items.getStackInSlot(1).is(Items.COBBLESTONE)
            && rig.items.getStackInSlot(1).getCount()==1,"charged for empty space or duplicated a drop");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_air")
    public static void stopsBeforeAContainerAcrossAFluidGap(GameTestHelper h) {
        var rig=start(h);
        h.setBlock(PORT.offset(-2,1,-1),Blocks.WATER);
        var chest=PORT.offset(1,1,-1);
        h.setBlock(chest,Blocks.CHEST);
        for(int i=0;i<16 && rig.running;i++) tick(h,rig);
        h.assertTrue(rig.index==3 && rig.state==Rig.State.BLOCKED && rig.running
            && h.absolutePos(chest).equals(rig.obstruction),
            "air search skipped or failed to stop before a protected block");
        h.assertBlockPresent(Blocks.CHEST,chest);
        h.assertTrue(rig.fuel==0 && rig.items.getStackInSlot(0).is(Items.COAL),"charged before a protected block");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_air")
    public static void tipContactsActualSurfaceOnAllMounts(GameTestHelper h) {
        var origin=new BlockPos(12,4,12);
        for(Direction front:Direction.Plane.HORIZONTAL) {
            for(Direction dig:new Direction[]{Direction.UP,Direction.DOWN,front}) {
                var along=dig==front ? Direction.UP : front;
                var right=dig==Direction.UP ? front.getCounterClockWise() : front.getClockWise();
                for(int width:new int[]{5,6}) {
                    var mount=dig==front ? PORT : origin;
                    h.setBlock(mount,Titan.FREE.get().defaultBlockState().setValue(CoreBlock.FRONT,front)
                        .setValue(CoreBlock.DIG,dig));
                    var r=(Rig)h.getBlockEntity(mount);
                    r.width=width;
                    r.extension=Rig.DEPLOY;
                    r.command(0);
                    // Third slice, second row, x=1 on both odd and even frames.
                    var rock=mount.relative(dig,3).relative(along,2).relative(right);
                    h.setBlock(rock,Blocks.STONE);
                    var expected=h.absolutePos(rock).getCenter().relative(dig.getOpposite(),.5);
                    boolean touched=false;
                    for(int t=0;t<55;t++) {
                        tick(h,r);
                        if(r.state==Rig.State.CUTTING) {
                            var p=r.head(0);
                            var tip=r.getBlockPos().getCenter().relative(right,p.x()-(width==6?.5:0))
                                .relative(along,-p.z()).relative(dig,-p.y()-p.lift());
                            h.assertTrue(expected.distanceToSqr(tip)<1e-7 && r.target().equals(h.absolutePos(rock)),
                                "missed surface "+front+"/"+dig+"/"+width+" at "+tip+" expected "+expected);
                            h.assertBlockPresent(Blocks.STONE,rock);
                            touched=true;
                            break;
                        }
                    }
                    h.assertTrue(touched,"no contact "+front+"/"+dig+"/"+width);
                    tick(h,r);
                    h.assertBlockPresent(Blocks.AIR,rock);
                    h.setBlock(mount,Blocks.AIR);
                }
            }
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_air")
    public static void contactMatchesSlabHeightAndSurvivesReload(GameTestHelper h) {
        var position=PORT.offset(-2,-1,-1);
        h.setBlock(position,Blocks.STONE_SLAB);
        h.setBlock(PORT,Titan.SHORT.get().defaultBlockState());
        var rig=(Rig)h.getBlockEntity(PORT);
        rig.extension=Rig.DEPLOY;
        rig.items.setStackInSlot(0,new ItemStack(Items.COAL));
        rig.command(0);
        for(int i=0;i<18;i++) tick(h,rig);
        rig.load(rig.saveWithoutMetadata());
        var head=rig.head(0);
        h.assertTrue(Math.abs(head.y()+head.lift()+1)<.001,"drill floats above bottom slab: "+head);
        h.assertBlockPresent(Blocks.STONE_SLAB,position);
        tick(h,rig);
        tick(h,rig);
        h.assertBlockPresent(Blocks.AIR,position);
        h.assertTrue(Math.abs(rig.head(0).y()+rig.head(0).lift()+1)<.001,"bit jumped before retracting");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_air")
    public static void contactMatchesRecessedTrapdoorInTunnel(GameTestHelper h) {
        var rig=start(h);
        var rock=PORT.offset(2,5,-4);
        h.setBlock(rock,Blocks.IRON_TRAPDOOR.defaultBlockState()
            .setValue(TrapDoorBlock.OPEN,true).setValue(TrapDoorBlock.FACING,Direction.SOUTH));
        for(int i=0;i<45 && rig.state!=Rig.State.CUTTING;i++) tick(h,rig);
        var head=rig.head(0);
        h.assertTrue(rig.state==Rig.State.CUTTING && Math.abs(head.y()+head.lift()+4.3125)<.001,
            "missed thin back face in tunnel: "+head);
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_air")
    public static void smoothApproachCanPauseAndReload(GameTestHelper h) {
        var r=start(h);
        var rock=PORT.offset(2,5,-4);
        h.setBlock(rock,Blocks.STONE);
        var before=r.head(0);
        for(int i=0;i<6;i++) {
            tick(h,r);
            var now=r.head(0);
            h.assertTrue(Math.abs(now.x()-before.x())<1.2 && Math.abs(now.z()-before.z())<1.2,
                "teleported over an empty section");
            before=now;
        }
        h.assertTrue(before.x()>-2 && before.x()<2 && before.lift()>0,"no intermediate travel");
        r.command(0);
        r.load(r.saveWithoutMetadata());
        for(int i=0;i<5;i++) tick(h,r);
        h.assertTrue(r.head(0).equals(before),"pause or reload changed head position");
        r.command(0);
        for(int i=0;i<35 && h.getLevel().getBlockState(h.absolutePos(rock)).is(Blocks.STONE);i++) tick(h,r);
        h.assertBlockPresent(Blocks.AIR,rock);
        h.succeed();
    }
}
