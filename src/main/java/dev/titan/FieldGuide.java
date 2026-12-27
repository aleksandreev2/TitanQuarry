package dev.titan;

import dev.titan.client.GuideScreen;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Titan.ID)
public final class FieldGuide extends Item {
    private static final String DELIVERY="titan:field_guide";
    private static final byte PENDING=1, ISSUED=2;

    public FieldGuide() { super(new Properties().stacksTo(1)); }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        Player p=event.getEntity();
        if(!p.level().isClientSide) deliver(p);
    }

    @SubscribeEvent public static void retry(TickEvent.PlayerTickEvent event) {
        Player p=event.player;
        if(event.phase!=TickEvent.Phase.END || p.level().isClientSide || p.tickCount%20!=0 || !p.isAlive()) return;
        if(p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getByte(DELIVERY)==PENDING) deliver(p);
    }

    private static void deliver(Player p) {
        var root=p.getPersistentData();
        var saved=root.getCompound(Player.PERSISTED_NBT_TAG);
        if(saved.getByte(DELIVERY)==ISSUED) return;
        var bag=p.getInventory();
        var guide=Titan.GUIDE.get();
        boolean owned=bag.countItem(guide)>0 || p.getEnderChestInventory().countItem(guide)>0
            || p.containerMenu.getCarried().is(guide);
        // Inventory.add can report success while discarding an item in creative mode.
        boolean delivered=owned || (bag.getFreeSlot()>=0 && bag.add(new ItemStack(guide)));
        saved.putByte(DELIVERY,delivered ? ISSUED : PENDING);
        root.put(Player.PERSISTED_NBT_TAG,saved);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand) {
        if(level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->GuideScreen.openBook());
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand),level.isClientSide);
    }

    // Vanilla lets the block handle the click before dispatching useOn.
    @Override public InteractionResult useOn(UseOnContext context) {
        Player p=context.getPlayer();
        return p==null ? InteractionResult.PASS : use(context.getLevel(),p,context.getHand()).getResult();
    }

    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("titan.guide.use").withStyle(ChatFormatting.GOLD));
    }
}
