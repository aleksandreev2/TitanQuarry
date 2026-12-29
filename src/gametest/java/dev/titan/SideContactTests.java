package dev.titan;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public class SideContactTests {
    private static final BlockPos PORT=new BlockPos(10,16,12);

    private static Rig place(GameTestHelper h,int width,Direction front) {
        h.setBlock(PORT,Titan.FREE.get().defaultBlockState().setValue(CoreBlock.FRONT,front));
        var rig=(Rig)h.getBlockEntity(PORT);
        rig.width=width;
        rig.index=14*width*width;
        rig.extension=Rig.DEPLOY;
        rig.upgrades.insertItem(0,Upgrade.SIDE_DRILL.stack(),false);
        return rig;
    }

    /** Restore a paused quarry at a known face, keeping the primary head fixed. */
    private static void pose(Rig rig,int direction,int index,int deployment) {
        var side=new CompoundTag();
        side.putInt("Direction",direction);
        side.putInt("Top",5);
        side.putInt("Deployment",deployment);
        side.putInt("Index",index);
        side.putInt("Phase",rig.cutTicks());
        var tag=new CompoundTag();
        tag.put("SideDrill",side);
        rig.side.load(tag,rig);
        Rig.tick(rig.getLevel(),rig.getBlockPos(),rig.getBlockState(),rig);
    }

    private static AABB sample(Rig rig,double x,double y,double z) {
        return AABB.ofSize(rig.getBlockPos().getCenter().add(x,y,z),.08,.08,.08);
    }
    private static boolean hit(Rig rig,double x,double y,double z) {
        // Query only the machine index, so the distant test can span unloaded chunks.
        return FrameContacts.add(rig.getLevel(),sample(rig,x,y,z),List.of())!=null;
    }

    @GameTest(template="empty",batch="titan_side_contacts")
    public static void bitTracksTheSelectedWallOnAnEvenWidthEastFacingShaft(GameTestHelper h) {
        var rig=place(h,6,Direction.EAST);
        // First bore cells for left, forward, right and back. Sample just behind each face.
        double[][] tips={{1,-3.3},{6.3,-3},{6,2.3},{.7,2}};
        for(int i=0;i<4;i++) {
            pose(rig,i,0,SideDrill.DEPLOY);
            var p=tips[i];
            h.assertTrue(hit(rig,p[0],-5,p[1]),"missing cutting bit for heading "+i);
            var previous=tips[(i+3)%4];
            h.assertTrue(!hit(rig,previous[0],-5,previous[1]),"ghost after steering "+i);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_side_contacts")
    public static void movingHeadLeavesTheOpeningWalkableAndClearsOnRemoval(GameTestHelper h) {
        var rig=place(h,5,Direction.NORTH);
        pose(rig,0,12,0);
        h.assertTrue(!hit(rig,-1.8,-7,-3),"parked bit already obstructs the shaft");
        pose(rig,0,12,SideDrill.DEPLOY);
        h.assertTrue(!rig.getLevel().noCollision(null,sample(rig,-1.8,-7,-3)),"can walk through the drill");
        h.assertTrue(hit(rig,-.44,-7,-3),"missing gearbox");
        h.assertTrue(hit(rig,-.44,-7,-4.4),"missing crossbeam");
        h.assertTrue(hit(rig,-.44,-8,-.77),"missing vertical rail");
        h.assertTrue(!hit(rig,-.44,-8,-3),"empty space inside the portal is solid");
        pose(rig,0,13,SideDrill.DEPLOY);
        h.assertTrue(!hit(rig,-1.8,-7,-3) && hit(rig,-1.8,-7,-4),"cached cutting bit did not move");
        rig.upgrades.extractItem(0,1,false);
        Rig.tick(rig.getLevel(),rig.getBlockPos(),rig.getBlockState(),rig);
        h.assertTrue(!hit(rig,-1.8,-7,-4) && !hit(rig,-.44,-8,-.77),"uninstalled drill still collides");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_side_contacts")
    public static void distantGuideAndBitFollowTheTunnelAndFoldAway(GameTestHelper h) {
        var rig=place(h,5,Direction.NORTH);
        pose(rig,0,12,SideDrill.DEPLOY);
        h.assertTrue(!hit(rig,-66,-7,-3),"distant cutter present before extension");
        pose(rig,0,64*25+12,SideDrill.DEPLOY);
        h.assertTrue(hit(rig,-66,-7,-3),"cutter outside the original spatial bucket is missing");
        h.assertTrue(hit(rig,-36,-5,-4.5),"overhead girder is not solid");
        h.assertTrue(!hit(rig,-36,-7,-4.5),"empty tunnel occupied by phantom machinery");
        rig.command(1);
        for(int t=0;t<Rig.DEPLOY;t++) Rig.tick(rig.getLevel(),rig.getBlockPos(),rig.getBlockState(),rig);
        h.assertTrue(!hit(rig,-66,-7,-3) && !hit(rig,-36,-5,-4.5),"folded drill left distant contacts");
        h.succeed();
    }
}
