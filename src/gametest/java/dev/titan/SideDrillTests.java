package dev.titan;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
public class SideDrillTests {
    private static final BlockPos PORT=new BlockPos(10,16,12);
    private static Rig place(GameTestHelper h,Direction front) {
        h.setBlock(PORT,Titan.SHORT.get().defaultBlockState().setValue(CoreBlock.FRONT,front));
        Rig r=(Rig)h.getBlockEntity(PORT);
        r.extension=Rig.DEPLOY;
        r.items.setStackInSlot(0,new ItemStack(Items.COAL,16));
        r.upgrades.insertItem(0,Upgrade.SIDE_DRILL.stack(),false);
        return r;
    }

    private static boolean cycle(GameTestHelper h,Rig r) {
        var player=h.makeMockSurvivalPlayer();
        player.setPos(r.getBlockPos().getCenter());
        return new Panel(1,player.getInventory(),r).clickMenuButton(player,-2);
    }

    private static void tick(Rig r,int n) {
        for(int i=0;i<n;i++) Rig.tick(r.getLevel(),r.getBlockPos(),r.getBlockState(),r);
    }

    private static void wall(GameTestHelper h,int distance) {
        for(int z=1;z<=5;z++) for(int depth=1;depth<=9;depth++)
            h.setBlock(PORT.offset(-distance,-depth,-z),depth<=2 ? Blocks.DIRT : Blocks.STONE);
    }

    @GameTest(template="empty",batch="titan_side")
    public static void wholeFaceNeedsAStoneRoofAndSpaceForBothHeads(GameTestHelper h) {
        var r=place(h,Direction.NORTH);
        wall(h,3);
        wall(h,4);
        var roof=PORT.offset(-4,-4,-3);
        h.setBlock(roof,Blocks.AIR);
        h.assertTrue(cycle(h,r),"could not point the second drill to the left");
        r.index=12*25;
        h.setBlock(PORT.offset(2,-14,-5),Blocks.BEDROCK);
        h.setBlock(PORT.offset(-2,-13,-1),Blocks.STONE);
        h.setBlock(PORT.offset(-1,-13,-1),Blocks.STONE);
        r.command(0);
        tick(r,15);
        h.assertBlockPresent(Blocks.STONE,PORT.offset(-3,-5,-1));
        h.assertTrue(!cycle(h,r),"changed direction while moving");
        tick(r,700);
        for(int z=1;z<=5;z++) {
            for(int depth=5;depth<=9;depth++) h.assertBlockPresent(Blocks.AIR,PORT.offset(-3,-depth,-z));
            h.assertBlockPresent(Blocks.STONE,PORT.offset(-3,-4,-z));
            h.assertBlockPresent(Blocks.DIRT,PORT.offset(-3,-2,-z));
            h.assertBlockPresent(Blocks.STONE,PORT.offset(-4,-5,-z));
        }
        h.assertTrue(r.wear==27 && r.items.getStackInSlot(1).getCount()==27,"both drills must deliver exactly once");
        h.assertTrue(r.fuel==1040,"fuel was not charged once per block");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_side")
    public static void lockedUntilEquippedAndPaused(GameTestHelper h) {
        var r=place(h,Direction.EAST);
        h.assertTrue(cycle(h,r),"missing panel control");
        r.command(0);
        h.assertTrue(!cycle(h,r),"redirected running drill");
        r.command(0);
        r.upgrades.extractItem(0,1,false);
        h.assertTrue(!cycle(h,r),"no module installed");
        h.setBlock(PORT,Titan.SHORT.get().defaultBlockState().setValue(CoreBlock.DIG,Direction.NORTH));
        var wall=(Rig)h.getBlockEntity(PORT);
        wall.upgrades.insertItem(0,Upgrade.SIDE_DRILL.stack(),false);
        h.assertTrue(!cycle(h,wall),"a wall-mounted machine must not bore through the surface");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_side")
    public static void tunnelLightFollowsTheClearedFaceAndRetracts(GameTestHelper h) {
        var r=place(h,Direction.NORTH);
        wall(h,3);
        wall(h,4);
        r.index=13*25;
        h.setBlock(PORT.offset(2,-14,-5),Blocks.BEDROCK);
        cycle(h,r);
        r.command(0);
        tick(r,548);
        var old=PORT.offset(-3,-9,-5);
        h.assertTrue(r.side.index()==25,"did not reach the second tunnel slice");
        h.assertBlockPresent(Titan.LIGHT.get(),old);
        tick(r,20);
        h.assertBlockPresent(Blocks.AIR,old);
        var lamp=PORT.offset(-3,-9,-4);
        h.assertBlockPresent(Titan.LIGHT.get(),lamp);
        r.command(1);
        tick(r,2);
        h.assertBlockPresent(Blocks.AIR,lamp);
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_side")
    public static void pausedAndSavedMidCutResumesWithSharedInventory(GameTestHelper h) {
        var r=place(h,Direction.NORTH);
        wall(h,3);
        r.index=13*25;
        h.setBlock(PORT.offset(2,-14,-5),Blocks.BEDROCK);
        var first=PORT.offset(-3,-5,-1);
        h.setBlock(first,Blocks.DIAMOND_ORE);
        r.upgrades.insertItem(1,Upgrade.SILK.stack(),false);
        cycle(h,r);
        r.command(0);
        tick(r,51);
        r.command(0);
        var copy=r.saveWithoutMetadata();
        tick(r,35);
        h.assertBlockPresent(Blocks.DIAMOND_ORE,first);
        r.load(copy);
        r.command(0);
        tick(r,9);
        h.assertTrue(r.side.index()==1 && r.items.getStackInSlot(1).is(Items.DIAMOND_ORE)
            && r.wear==1 && r.fuel==1520,"lost progress, Silk Touch or accounting across reload");
        r.command(0);
        r.upgrades.extractItem(0,1,false);
        h.assertTrue(r.side.top()==0 && r.side.direction()==-1,"uninstalled head kept its target");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_side")
    public static void fourHeadingsUseTheRotatedEvenWidthShaft(GameTestHelper h) {
        h.setBlock(PORT,Titan.FREE.get().defaultBlockState().setValue(CoreBlock.FRONT,Direction.EAST));
        var r=(Rig)h.getBlockEntity(PORT);
        r.width=6;
        r.index=12*36;
        r.upgrades.insertItem(0,Upgrade.SIDE_DRILL.stack(),false);
        // Facing east. Z ranges from -3 to 2, X from 1 to 6.
        int[][] expected={{1,-4},{7,-3},{6,3},{0,2}};
        for(var pair:expected) {
            h.assertTrue(cycle(h,r),"unavailable heading");
            h.assertTrue(r.side.target(r).equals(r.getBlockPos().offset(pair[0],0,pair[1])),"incorrect first cell");
        }
        h.assertTrue(cycle(h,r) && r.side.direction()==-1,"cannot turn side drill off");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_side")
    public static void vetoDoesNotConsumeOrTunnelPastClaim(GameTestHelper h) {
        var r=place(h,Direction.NORTH);
        wall(h,3);
        r.index=13*25;
        h.setBlock(PORT.offset(2,-14,-5),Blocks.BEDROCK);
        var denied=PORT.offset(-3,-5,-1);
        int[] attempts={0};
        Consumer<BlockEvent.BreakEvent> protect=e->{
            if(e.getPos().equals(h.absolutePos(denied))) { e.setCanceled(true); attempts[0]++; }
        };
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.NORMAL,false,BlockEvent.BreakEvent.class,protect);
        try {
            h.assertTrue(cycle(h,r),"side drill disabled");
            r.command(0);
            tick(r,200);
            h.assertTrue(attempts[0]==1 && r.wear==0 && r.reserve()==320,"veto retried or cost resources");
            h.assertBlockPresent(Blocks.STONE,denied);
            h.assertBlockPresent(Blocks.STONE,PORT.offset(-3,-5,-2));
        } finally { bus.unregister(protect); }
        h.succeed();
    }
}
