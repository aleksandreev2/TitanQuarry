package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public final class FoundationTests {
    private static Rig rig(GameTestHelper h,Direction dig) {
        return new Rig(h.absolutePos(new BlockPos(10,7,12)),Titan.FREE.get().defaultBlockState()
            .setValue(CoreBlock.DIG,dig).setValue(CoreBlock.FRONT,Direction.NORTH));
    }

    @GameTest(template="empty",batch="titan_foundation")
    public static void fourFeetRetractIndependentlyAndResumeAfterLoad(GameTestHelper h) {
        var rig=rig(h,Direction.DOWN);
        rig.width=5;
        h.setBlock(new BlockPos(7,6,12),Blocks.STONE);
        h.setBlock(new BlockPos(13,5,12),Blocks.STONE);
        h.setBlock(new BlockPos(7,4,6),Blocks.STONE);
        h.setBlock(new BlockPos(13,3,6),Blocks.STONE);
        h.setBlock(new BlockPos(13,6,12),Titan.LIGHT.get());
        h.setBlock(new BlockPos(7,5,6),Blocks.WATER);
        var legs=new Foundation();
        h.assertTrue(legs.scan(h.getLevel(),rig),"no feet extended over uneven ground");
        for(int i=0;i<4;i++) h.assertTrue(legs.span(i)==i,"wrong floor at corner "+i);
        var save=new CompoundTag();
        legs.save(save);
        legs=new Foundation();
        legs.load(save);
        h.assertTrue(!legs.scan(h.getLevel(),rig),"unchanged supports sent updates after load");
        h.setBlock(new BlockPos(13,6,6),Blocks.STONE);
        h.assertTrue(legs.scan(h.getLevel(),rig) && legs.span(3)==0,"right rear foot clips raised ground");
        h.succeed();
    }
    @GameTest(template="empty",batch="titan_foundation")
    public static void evenTunnelAndInvertedLegsUseTheirOwnMountingAxes(GameTestHelper h) {
        var legs=new Foundation();
        var wall=rig(h,Direction.NORTH);
        wall.width=6;
        h.setBlock(new BlockPos(6,7,9),Blocks.STONE);
        h.setBlock(new BlockPos(13,14,8),Blocks.STONE);
        legs.scan(h.getLevel(),wall);
        h.assertTrue(legs.span(0)==2 && legs.span(3)==3,"wall legs missed even-width corners");
        var ceiling=rig(h,Direction.UP);
        ceiling.width=6;
        h.setBlock(new BlockPos(14,12,12),Blocks.STONE);
        legs.scan(h.getLevel(),ceiling);
        h.assertTrue(legs.span(0)==4 && legs.span(1)==0,"ceiling feet mirrored or hanging in air");
        h.succeed();
    }
}
