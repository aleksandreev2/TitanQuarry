package dev.titan;

import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** The order defines the compact render mask. Saved racks contain ordinary registered items. */
public enum Upgrade {
    TURBINE, ECONOMIZER, ARMOR, SEPARATOR, FORTUNE, SILK, PUMP, CHEST_2, CHEST_3, CHEST_5, SIDE_DRILL;

    public final String id=name().toLowerCase(Locale.ROOT);
    private RegistryObject<Item> item;

    static void register(DeferredRegister<Item> items) {
        for(var part:values()) part.item=items.register(part.id,()->new Part(part));
    }

    public int bit() { return 1<<ordinal(); }
    public ItemStack stack() { return new ItemStack(item.get()); }
    public static Upgrade of(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof Part part ? part.kind : null;
    }
    public boolean bitHead() { return this==FORTUNE || this==SILK; }
    public boolean storage() { return this==CHEST_2 || this==CHEST_3 || this==CHEST_5; }
    public static int multiplier(int mask) {
        return (mask & CHEST_5.bit())!=0 ? 5 : (mask & CHEST_3.bit())!=0 ? 3 : (mask & CHEST_2.bit())!=0 ? 2 : 1;
    }
    public Component effect() { return Component.translatable("titan.upgrade."+id); }

    private static final class Part extends Item {
        final Upgrade kind;
        Part(Upgrade kind) {
            super(new Properties().stacksTo(1));
            this.kind=kind;
        }
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
            lines.add(kind.effect().copy().withStyle(ChatFormatting.AQUA));
            if(kind.storage()) lines.add(Component.translatable("titan.panel.storage_conflict").withStyle(ChatFormatting.GOLD));
            if(kind.bitHead()) lines.add(Component.translatable("titan.panel.conflict").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("titan.upgrade.install").withStyle(ChatFormatting.GRAY));
        }
    }
}
