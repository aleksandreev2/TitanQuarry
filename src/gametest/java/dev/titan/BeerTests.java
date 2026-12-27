package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static net.minecraft.world.effect.MobEffects.*;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public final class BeerTests {
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;

    private static Player player(GameTestHelper h) {
        Player p=h.makeMockSurvivalPlayer();
        p.setNoGravity(true);
        p.setPos(h.absolutePos(new BlockPos(4,4,4)).getCenter());
        return p;
    }

    private static void ticks(Player p,int count) {
        for(int i=0;i<count;i++) p.tick();
    }

    private static void effect(GameTestHelper h,Player p,MobEffect type,int duration) {
        var e=p.getEffect(type);
        h.assertTrue(e!=null && e.getDuration()==duration && e.getAmplifier()==0,
            "Expected level I "+type.getDescriptionId()+" for "+duration+" ticks, got "+e);
    }

    private static void drink(GameTestHelper h,Player p) {
        var stack=new ItemStack(Titan.BEER.get());
        p.setItemInHand(HAND,stack);
        h.assertTrue(stack.use(p.level(),p,HAND).getResult().consumesAction(),"Cannot drink");
        ticks(p,32);
        h.assertTrue(p.getMainHandItem().is(Items.GLASS_BOTTLE),"Bottle missing");
    }

    @GameTest(template="empty", batch="titan_beer")
    public static void mechanicGiftUsesOneBottleWithoutDrinking(GameTestHelper h) {
        var p=player(h);
        var hand=InteractionHand.OFF_HAND;
        p.setItemInHand(hand,new ItemStack(Titan.BEER.get(),2));
        BeerItem.consume(p,hand);
        h.assertTrue(p.getOffhandItem().getCount()==1 && p.getInventory().countItem(Items.GLASS_BOTTLE)==1,"Gift stack and bottle");
        BeerItem.consume(p,hand);
        h.assertTrue(p.getOffhandItem().is(Items.GLASS_BOTTLE),"Last gift did not leave bottle in hand");
        h.assertTrue(!p.hasEffect(DIG_SPEED) && !p.hasEffect(SATURATION),"Gift applied drink buffs");
        p.getAbilities().instabuild=true;
        p.setItemInHand(hand,new ItemStack(Titan.BEER.get(),2));
        BeerItem.consume(p,hand);
        h.assertTrue(p.getOffhandItem().getCount()==2 && p.getInventory().countItem(Items.GLASS_BOTTLE)==1,"Creative gift consumed item");
        h.succeed();
    }

    @GameTest(template="empty", batch="titan_beer")
    public static void beerTimelineAcrossSave(GameTestHelper h) {
        Player p=player(h);
        var beer=new ItemStack(Titan.BEER.get(),2);
        h.assertTrue(beer.getMaxStackSize()==16 && beer.getUseAnimation()==UseAnim.DRINK,"Wrong mug or animation");
        p.setItemInHand(HAND,beer);
        p.getFoodData().setFoodLevel(20);
        h.assertTrue(beer.use(p.level(),p,HAND).getResult().consumesAction(),"Cannot drink at full hunger");
        ticks(p,31);
        h.assertTrue(!p.hasEffect(SATURATION) && beer.getCount()==2,"Early drink");
        p.tick();
        h.assertTrue(beer.getCount()==1 && p.getInventory().countItem(Items.GLASS_BOTTLE)==1,"Stack consumption failed");
        effect(h,p,SATURATION,2400);
        effect(h,p,DIG_SPEED,2400);
        p.getFoodData().setFoodLevel(8);
        ticks(p,480);
        h.assertTrue(p.getFoodData().getFoodLevel()==20,"Saturation did not refill food");
        Player restored=player(h);
        restored.load(p.saveWithoutId(new CompoundTag()));
        ticks(restored,1919);
        effect(h,restored,SATURATION,1);
        effect(h,restored,DIG_SPEED,1);
        h.assertTrue(!restored.hasEffect(CONFUSION),"Nausea started early");
        restored.tick();
        h.assertTrue(!restored.hasEffect(SATURATION) && !restored.hasEffect(DIG_SPEED),"Effects still active");
        effect(h,restored,CONFUSION,300);
        ticks(restored,300);
        h.assertTrue(!restored.hasEffect(CONFUSION),"Nausea did not expire");
        h.succeed();
    }

    @GameTest(template="empty", batch="titan_beer")
    public static void beerRefreshAndStrongerHaste(GameTestHelper h) {
        var p=player(h);
        p.addEffect(new MobEffectInstance(DIG_SPEED,6000,1));
        drink(h,p);
        ticks(p,500);
        long time=h.getLevel().getDayTime();
        try {
            h.getLevel().setDayTime(time+24000L);
            drink(h,p);
        } finally {
            h.getLevel().setDayTime(time);
        }
        effect(h,p,SATURATION,2400);
        ticks(p,2399);
        h.assertTrue(!p.hasEffect(CONFUSION),"First mug triggered stale nausea");
        p.tick();
        effect(h,p,CONFUSION,300);
        var speed=p.getEffect(DIG_SPEED);
        h.assertTrue(speed!=null && speed.getAmplifier()==1 && speed.getDuration()==3036,"Lost longer haste");
        h.succeed();
    }

    @GameTest(template="empty", batch="titan_beer")
    public static void milkCancelsBeerAndOtherEffectsDoNotScheduleIt(GameTestHelper h) {
        var p=player(h);
        drink(h,p);
        ticks(p,100);
        new ItemStack(Items.MILK_BUCKET).finishUsingItem(p.level(),p);
        p.tick();
        h.assertTrue(!p.hasEffect(SATURATION) && !p.hasEffect(DIG_SPEED),"Milk left buffs behind");
        p.addEffect(new MobEffectInstance(DIG_SPEED,2299));
        p.addEffect(new MobEffectInstance(SATURATION,2299));
        ticks(p,2299);
        h.assertTrue(!p.hasEffect(CONFUSION),"Nausea despite milk or from unrelated effects");
        h.succeed();
    }
}
