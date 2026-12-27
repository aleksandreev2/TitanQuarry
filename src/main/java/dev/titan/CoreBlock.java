package dev.titan;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;

public final class CoreBlock extends BaseEntityBlock {
    public static final DirectionProperty DIG = DirectionProperty.create("dig");
    public static final DirectionProperty FRONT = BlockStateProperties.HORIZONTAL_FACING;

    public final RigTier tier;
    public CoreBlock(RigTier tier) {
        super(Properties.of().strength(4,10).sound(SoundType.METAL).lightLevel(s -> 7).noOcclusion());
        this.tier=tier;
        registerDefaultState(stateDefinition.any().setValue(DIG,Direction.DOWN).setValue(FRONT,Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        b.add(DIG, FRONT);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction dig = c.getClickedFace().getOpposite();
        Direction forward = dig.getAxis().isVertical() ? c.getHorizontalDirection() : dig;
        return defaultBlockState().setValue(DIG,dig).setValue(FRONT,forward);
    }

    @Override public void appendHoverText(ItemStack stack, BlockGetter world, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("titan.spec",tier.maxWidth(),tier.maxWidth(),tier.slots)
            .withStyle(s->s.withColor(tier.color&0xffffff)));
        lines.add(Component.translatable("titan.speed",tier.ticks).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("titan.sockets",tier.modules).withStyle(ChatFormatting.AQUA));
        if(tier.creative()) lines.add(Component.translatable("titan.free").withStyle(ChatFormatting.AQUA));
        else {
            int wear=stack.hasTag() ? stack.getTag().getInt("TitanWear") : 0;
            lines.add(Component.translatable("titan.economy",1600/tier.cost).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("titan.life",tier.life-wear,tier.life).withStyle(ChatFormatting.GRAY));
            int lava=stack.hasTag() ? stack.getTag().getInt("TitanLavaBuckets") : 0;
            if(lava>0) lines.add(Component.translatable("titan.panel.tank",Math.min(lava,Rig.LAVA_LIMIT),
                Rig.LAVA_LIMIT).withStyle(ChatFormatting.GOLD));
        }
        lines.add(Component.translatable("titan.hint.place").withStyle(net.minecraft.ChatFormatting.GOLD));
        lines.add(Component.translatable("titan.hint.clearance").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("titan.hint.use").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    @Override public List<ItemStack> getDrops(BlockState state,LootParams.Builder builder) {
        var drops=super.getDrops(state,builder);
        if(builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof Rig rig) {
            for(var drop:drops) if(drop.is(asItem())) {
                if(rig.wear>0) drop.getOrCreateTag().putInt("TitanWear",rig.wear);
                if(rig.lavaBuckets()>0) drop.getOrCreateTag().putInt("TitanLavaBuckets",(int)rig.lavaBuckets());
            }
        }
        return drops;
    }

    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,LivingEntity entity,ItemStack stack) {
        super.setPlacedBy(level,pos,state,entity,stack);
        if(!level.isClientSide && stack.hasTag() && level.getBlockEntity(pos) instanceof Rig rig)
            rig.restorePlacement(stack.getTag());
    }

    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Rig(p,s); }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return createTickerHelper(t, Titan.RIG.get(), Rig::tick);
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                            InteractionHand hand, BlockHitResult hit) {
        if(player.getItemInHand(hand).is(Titan.TABLET.get()) ||
            (hand==InteractionHand.MAIN_HAND && player.getMainHandItem().isEmpty() && player.getOffhandItem().is(Titan.TABLET.get())))
            return InteractionResult.PASS;
        if(player.getItemInHand(hand).is(Items.LAVA_BUCKET) && level.getBlockEntity(pos) instanceof Rig machine &&
                machine.pourLava(player,hand)) return InteractionResult.sidedSuccess(level.isClientSide);
        if(player.getItemInHand(hand).is(Titan.HAMMER.get()) && level.getBlockEntity(pos) instanceof Rig target)
            return RepairHammer.repair(level,target,player,hand);
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof Rig rig)
            NetworkHooks.openScreen(sp,rig,pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!next.is(state.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel server)
            LightGrid.get(server).release(server,pos);
        if (!next.is(state.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof Rig rig) {
            popResource(level,pos,rig.payment.getStackInSlot(0));
            for(int i=0;i<rig.upgrades.getSlots();i++) popResource(level,pos,rig.upgrades.getStackInSlot(i));
            for (int i=0; i<rig.items.getSlots(); i++) popResource(level,pos,rig.items.getStackInSlot(i));
        }
        super.onRemove(state,level,pos,next,moved);
    }
}
