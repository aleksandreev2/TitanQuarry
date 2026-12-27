package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static net.minecraft.world.effect.MobEffects.*;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public final class BeerExcessTests {
    private static final InteractionHand MAIN=InteractionHand.MAIN_HAND;

    private static Player player(GameTestHelper h) {
        var p=h.makeMockSurvivalPlayer();
        p.setNoGravity(true);
        p.setPos(h.absolutePos(new BlockPos(4,4,4)).getCenter());
        return p;
    }

    private static void drink(GameTestHelper h,Player p) {
        var mug=new ItemStack(Titan.BEER.get());
        p.setItemInHand(MAIN,mug);
        h.assertTrue(mug.use(p.level(),p,MAIN).getResult().consumesAction(),"Drinking did not start");
        for(int i=0;i<32;i++) p.tick();
        h.assertTrue(p.getMainHandItem().is(Items.GLASS_BOTTLE),"Mug was not consumed");
    }

    @GameTest(template="empty", batch="titan_beer")
    public static void secondMugCancelsBoostAndDelayedNausea(GameTestHelper h) {
        var p=player(h);
        drink(h,p);
        drink(h,p);
        h.assertTrue(!p.hasEffect(SATURATION) && !p.hasEffect(DIG_SPEED),"Beer buffs remained");
        var sick=p.getEffect(CONFUSION);
        var weak=p.getEffect(WEAKNESS);
        h.assertTrue(sick!=null && sick.getAmplifier()==0 && sick.getDuration()==600,"Expected nausea I for 30 seconds");
        h.assertTrue(weak!=null && weak.getAmplifier()==1 && weak.getDuration()==900,"Expected weakness II for 45 seconds");
        h.assertTrue(p.getFoodData().getFoodLevel()==14 && p.getFoodData().getSaturationLevel()==0,"Incorrect hunger penalty");
        h.assertTrue(!BeerExcess.isDown(p),"Second mug caused collapse");
        // An independent haste source must not keep the first beer's deadline alive.
        p.addEffect(new MobEffectInstance(DIG_SPEED,3200,1));
        for(int i=0;i<2400;i++) p.tick();
        h.assertTrue(!p.hasEffect(CONFUSION),"First mug caused a second wave of nausea");
        h.succeed();
    }

    @GameTest(template="empty", batch="titan_beer")
    public static void milkAndSaveDoNotResetDrinks(GameTestHelper h) {
        var first=player(h);
        drink(h,first);
        new ItemStack(Items.MILK_BUCKET).finishUsingItem(first.level(),first);
        first.tick();
        var second=player(h);
        second.load(first.saveWithoutId(new CompoundTag()));
        second.getFoodData().setFoodLevel(4);
        drink(h,second);
        h.assertTrue(second.hasEffect(WEAKNESS) && second.getFoodData().getFoodLevel()==1,"Lost count or hunger underflow");
        drink(h,second);
        h.assertTrue(BeerExcess.isDown(second),"Third mug did not cause collapse");
        var mug=new ItemStack(Titan.BEER.get());
        second.setItemInHand(MAIN,mug);
        h.assertTrue(mug.use(second.level(),second,MAIN).getResult()==InteractionResult.FAIL &&
            !second.isUsingItem() && mug.getCount()==1,"Unconscious player drank another mug");
        h.succeed();
    }

    @GameTest(template="empty", batch="titan_beer")
    public static void sunriseResetsCountAndGiftDoesNotCount(GameTestHelper h) {
        var p=player(h);
        long original=h.getLevel().getDayTime();
        try {
            h.getLevel().setDayTime(23999);
            p.setItemInHand(MAIN,new ItemStack(Titan.BEER.get()));
            BeerItem.consume(p,MAIN);
            drink(h,p);
            h.assertTrue(!p.hasEffect(WEAKNESS) && p.hasEffect(SATURATION),"Gift counted as drinking");
            h.getLevel().setDayTime(24000);
            drink(h,p);
            h.assertTrue(!p.hasEffect(WEAKNESS) && p.hasEffect(SATURATION),"First mug at sunrise caused excess");
            drink(h,p);
            h.assertTrue(p.hasEffect(WEAKNESS) && !BeerExcess.isDown(p),"Incorrect count on second day");
        } finally {
            h.getLevel().setDayTime(original);
        }
        h.succeed();
    }

    @GameTest(template="empty", batch="titan_beer")
    public static void excessPreservesOtherHaste(GameTestHelper h) {
        var p=player(h);
        p.addEffect(new MobEffectInstance(DIG_SPEED,6000,1));
        drink(h,p);
        drink(h,p);
        var haste=p.getEffect(DIG_SPEED);
        h.assertTrue(haste!=null && haste.getAmplifier()==1 && haste.getDuration()==5936,"Removed unrelated haste");
        h.assertTrue(!p.hasEffect(SATURATION) && p.hasEffect(WEAKNESS),"Own boost survived excess");
        h.succeed();
    }
}
