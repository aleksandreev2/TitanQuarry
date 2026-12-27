package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;

/** Replaceable light in an empty voxel, with no item, outline, collision or drops. */
final class WorkLight extends Block {
    WorkLight() {
        super(Properties.of().noCollission().noOcclusion().noLootTable().replaceable().instabreak()
            .pushReaction(PushReaction.DESTROY).lightLevel(s->15));
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override public VoxelShape getShape(BlockState s,BlockGetter level,BlockPos pos,CollisionContext ctx) {
        return Shapes.empty();
    }
    @Override public boolean propagatesSkylightDown(BlockState s,BlockGetter level,BlockPos pos) { return true; }
    @Override public float getShadeBrightness(BlockState s,BlockGetter level,BlockPos pos) { return 1; }

    @Override public void onPlace(BlockState s,Level level,BlockPos pos,BlockState old,boolean moved) {
        if (!level.isClientSide) level.scheduleTick(pos,this,60+level.random.nextInt(40));
    }

    // A source in a chunk unloaded during dismantling cleans itself up once it ticks again.
    @Override public void tick(BlockState s,ServerLevel level,BlockPos pos,RandomSource random) {
        if (LightGrid.get(level).claimed(pos)) level.scheduleTick(pos,this,60+random.nextInt(40));
        else LightGrid.clear(level,pos);
    }
}
