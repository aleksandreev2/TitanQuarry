package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public final class GuideTests {
    private static Player player(GameTestHelper h) {
        var p=h.makeMockSurvivalPlayer();
        p.setNoGravity(true);
        p.setPos(h.absolutePos(new BlockPos(4,4,4)).getCenter());
        return p;
    }

    private static void login(Player p) {
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(p));
    }

    @GameTest(template="empty",batch="titan_guide")
    public static void firstGuideSurvivesSaveAndRespawn(GameTestHelper h) {
        var guide=Titan.GUIDE.get();
        var p=player(h);
        var existing=new CompoundTag();
        existing.putBoolean("titan:settings_seen",true);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG,existing);
        login(p);
        h.assertTrue(p.getInventory().countItem(guide)==1,"Missing guide on existing save");
        p.getInventory().clearContent();
        var rejoin=player(h);
        rejoin.load(p.saveWithoutId(new CompoundTag()));
        login(rejoin);
        h.assertTrue(rejoin.getInventory().isEmpty(),"Second guide after reload");
        var persisted=rejoin.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        h.assertTrue(persisted.getBoolean("titan:settings_seen"),"Overwrote earlier settings");
        var respawn=player(h);
        respawn.getPersistentData().put(Player.PERSISTED_NBT_TAG,persisted.copy());
        login(respawn);
        h.assertTrue(respawn.getInventory().isEmpty(),"Another guide after death");
        var other=player(h);
        login(other);
        h.assertTrue(other.getInventory().countItem(guide)==1,"Another player lost their guide");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_guide")
    public static void previouslyOwnedGuideCountsEvenWhenRenamed(GameTestHelper h) {
        var p=player(h);
        var guide=Titan.GUIDE.get();
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(guide).setHoverName(Component.literal("Notes")));
        login(p);
        h.assertTrue(p.getInventory().countItem(guide)==1,"Duplicated off-hand guide");
        p.getInventory().clearContent();
        login(p);
        h.assertTrue(p.getInventory().isEmpty(),"Missing delivery record for existing guide");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_guide")
    public static void fullInventoryDefersGuideWithoutLosingItems(GameTestHelper h) {
        for(boolean creative:new boolean[]{false,true}) {
            var p=player(h);
            p.getAbilities().instabuild=creative;
            var bag=p.getInventory();
            for(int i=0;i<36;i++) bag.setItem(i,new ItemStack(Items.DIRT,64));
            login(p);
            for(int t=0;t<25;t++) p.tick();
            h.assertTrue(bag.countItem(Items.DIRT)==2304,"Overwrote existing stack");
            bag.setItem(25,ItemStack.EMPTY);
            for(int t=0;t<25;t++) p.tick();
            h.assertTrue(bag.getItem(25).is(Titan.GUIDE.get()),"Pending guide not delivered");
            bag.setItem(25,ItemStack.EMPTY);
            for(int t=0;t<25;t++) p.tick();
            h.assertTrue(bag.getItem(25).isEmpty(),"Repeated guide delivery");
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_guide")
    public static void opensInBothHandsWithoutInterceptingBlocks(GameTestHelper h) {
        var p=player(h);
        var stone=new BlockPos(4,3,4);
        h.setBlock(stone,Blocks.STONE);
        var pos=h.absolutePos(stone);
        var hit=new BlockHitResult(pos.getCenter(),Direction.UP,pos,false);
        for(var hand:InteractionHand.values()) {
            var stack=new ItemStack(Titan.GUIDE.get());
            p.setItemInHand(hand,stack);
            h.assertTrue(stack.getMaxStackSize()==1,"Guide should not stack");
            h.assertTrue(stack.use(p.level(),p,hand).getResult().consumesAction(),"Guide not usable in air");
            var ctx=new UseOnContext(p,hand,hit);
            h.assertTrue(!stack.onItemUseFirst(ctx).consumesAction(),"Guide intercepts block interaction");
            h.assertTrue(stack.useOn(ctx).consumesAction(),"Guide not usable on stone");
            h.assertTrue(stack.getCount()==1,"Guide disappeared after reading");
        }
        h.assertBlockPresent(Blocks.STONE,stone);
        h.succeed();
    }
}
