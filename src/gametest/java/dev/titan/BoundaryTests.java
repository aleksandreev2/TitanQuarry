package dev.titan;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public final class BoundaryTests {
    @GameTest(template="empty")
    public static void surveyMatchesEveryFirstLayerCell(GameTestHelper h) {
        var pos=new BlockPos(8,4,8);
        for(Direction front:Direction.Plane.HORIZONTAL) for(Direction dig:new Direction[]{Direction.DOWN,Direction.UP,front}) {
            h.setBlock(pos,Titan.FREE.get().defaultBlockState().setValue(CoreBlock.FRONT,front).setValue(CoreBlock.DIG,dig));
            var rig=(Rig)h.getBlockEntity(pos);
            for(int width:new int[]{5,6,9,15,21,33,127,128}) {
                rig.index=0;
                rig.width=width;
                var area=DigArea.preview(rig,width);
                h.assertTrue(area!=null,"missing survey for "+dig+" size "+width);
                Vec3 first=rig.target().getCenter();
                h.assertTrue(area.point(.5,.5,-.5).equals(first),"gold marker missed first block");
                h.assertTrue(area.point(.5,.5,0).equals(first.relative(dig.getOpposite(),.5)),"wrong exposed face");
                Vec3 lo=area.point(0,0,-.5), hi=area.point(width,width,-.5);
                h.assertTrue(lo.distanceToSqr(hi)==2*width*width,"incorrect footprint");
                for(int i=0;i<width*width;i++) {
                    rig.index=i;
                    Vec3 c=rig.target().getCenter();
                    if(c.x<Math.min(lo.x,hi.x) || c.x>Math.max(lo.x,hi.x) ||
                       c.y<Math.min(lo.y,hi.y) || c.y>Math.max(lo.y,hi.y) ||
                       c.z<Math.min(lo.z,hi.z) || c.z>Math.max(lo.z,hi.z)) h.fail("cut outside survey "+i);
                }
            }
        }
        // This geometry-only fixture ends at width 128. Left to deploy, its lamps
        // reach 65 blocks away and illuminate other tests after this one succeeds.
        h.setBlock(pos,Blocks.AIR);
        h.succeed();
    }

    @GameTest(template="empty")
    public static void evenSurveyDoesNotMoveTheMachine(GameTestHelper h) {
        var r=TierTests.place(h,"creative_quarry");
        var p=r.getBlockPos();
        var a=DigArea.preview(r,128);
        h.assertTrue(a!=null,"no preview for valid draft");
        h.assertTrue(a.point(0,0,0).equals(new Vec3(p.getX()-64,p.getY(),p.getZ())),"wrong left edge");
        h.assertTrue(a.point(128,128,0).equals(new Vec3(p.getX()+64,p.getY(),p.getZ()-128)),"wrong far edge");
        h.assertTrue(r.width==15 && !r.running && r.index==0,"survey changed the machine");
        h.assertTrue(DigArea.preview(r,129)==null && DigArea.preview(r,4)==null,"invalid draft shown");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void surveyEndsOnStartFoldOrProgress(GameTestHelper h) {
        var r=TierTests.place(h,"mini_quarry");
        h.assertTrue(DigArea.preview(r,5)!=null,"fixed size needs a survey too");
        r.command(0);
        h.assertTrue(DigArea.preview(r,5)==null,"started rig still marked");
        r.command(1);
        h.assertTrue(DigArea.preview(r,5)==null,"folded rig still marked");
        r.command(1);
        r.index=1;
        h.assertTrue(DigArea.preview(r,5)==null,"paused excavation marked as new");
        h.succeed();
    }
}
