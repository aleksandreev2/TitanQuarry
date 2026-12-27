package dev.titan;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Titan.ID)
public final class BeerItem extends Item {
    private static final String TIMER="titan:beer_ticks";
    private static final String DAY="titan:beer_day", MUGS="titan:beer_mugs";
    private static final int BOOST=2400,AFTER=300;

    public BeerItem() { super(new Properties().stacksTo(16)); }

    @Override public int getUseDuration(ItemStack stack) { return 32; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        if(BeerExcess.isDown(player)) return InteractionResultHolder.fail(player.getItemInHand(hand));
        return ItemUtils.startUsingInstantly(level,player,hand);
    }

    private static ItemStack emptyMug(Player player,ItemStack stack) {
        return player.getAbilities().instabuild ? stack :
            ItemUtils.createFilledResult(stack,player,new ItemStack(Items.GLASS_BOTTLE));
    }

    /** A gift empties the mug, but the player did not drink it. */
    public static void consume(Player player,InteractionHand hand) {
        ItemStack stack=player.getItemInHand(hand);
        if(player.level().isClientSide || !stack.is(Titan.BEER.get())) return;
        player.setItemInHand(hand,emptyMug(player,stack));
    }

    @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity user) {
        if(level.isClientSide || !(user instanceof Player player)) return stack;
        if(player instanceof ServerPlayer server) {
            CriteriaTriggers.CONSUME_ITEM.trigger(server,stack);
            server.awardStat(Stats.ITEM_USED.get(this));
        }
        var data=player.getPersistentData();
        long day=Math.floorDiv(level.getDayTime(),24000L);
        int count=data.getLong(DAY)==day ? Math.min(3,data.getInt(MUGS)+1) : 1;
        data.putLong(DAY,day);
        data.putInt(MUGS,count);
        if(count==1) {
            player.addEffect(new MobEffectInstance(MobEffects.SATURATION,BOOST));
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED,BOOST));
            data.putInt(TIMER,BOOST);
        } else {
            int left=data.getInt(TIMER);
            data.remove(TIMER);
            removeBoost(player,MobEffects.SATURATION,left);
            removeBoost(player,MobEffects.DIG_SPEED,left);
            var food=player.getFoodData();
            food.setFoodLevel(Math.max(1,food.getFoodLevel()-6));
            food.setSaturation(0);
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION,600));
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,900,1));
            BeerExcess.sick(player);
            if(count>=3) BeerExcess.collapse(player);
        }
        player.gameEvent(GameEvent.DRINK);
        return emptyMug(player,stack);
    }

    // Vanilla merges matching effects. Keep stronger buffs and those with a different deadline.
    private static void removeBoost(Player player,MobEffect type,int left) {
        var effect=player.getEffect(type);
        if(left>0 && effect!=null && effect.getAmplifier()==0 && effect.getDuration()==left)
            player.removeEffect(type);
    }

    // Count only online ticks. Effects tick before drinking completes, so a new mug
    // starts counting on the following tick and replaces any previous deadline.
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        Player p=event.player;
        if(p.level().isClientSide) return;
        var data=p.getPersistentData();
        if(!data.contains(TIMER)) return;
        int left=data.getInt(TIMER);
        if(event.phase==TickEvent.Phase.START) {
            if(left<=0 || !p.isAlive() || (!p.hasEffect(MobEffects.SATURATION) && !p.hasEffect(MobEffects.DIG_SPEED)))
                data.remove(TIMER);
            else data.putInt(TIMER,left-1);
        } else if(left==0) {
            data.remove(TIMER);
            if(p.isAlive()) p.addEffect(new MobEffectInstance(MobEffects.CONFUSION,AFTER));
        }
    }

    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("titan.beer.boost").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("titan.beer.after").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("titan.beer.excess").withStyle(ChatFormatting.RED));
        lines.add(Component.translatable("titan.beer.faint").withStyle(ChatFormatting.RED));
        lines.add(Component.translatable("titan.beer.gift").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("titan.beer.rule").withStyle(ChatFormatting.GRAY));
    }
}
