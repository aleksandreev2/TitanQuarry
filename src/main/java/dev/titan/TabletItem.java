package dev.titan;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Links travel with the physical tablet. They never hold a reference to a level or block entity. */
public final class TabletItem extends Item {
    private static final String ID="TitanDevice", LINKS="TitanLinks";
    enum Result { ADDED, DUPLICATE, FULL }
    record Link(UUID id,String name,ResourceLocation dimension,BlockPos pos,RigTier tier) {
        boolean at(Rig rig) {
            return pos.equals(rig.getBlockPos()) && dimension.equals(rig.getLevel().dimension().location());
        }
        CompoundTag tag() {
            var t=new CompoundTag();
            t.putUUID("Rig",id);
            t.putString("Name",name);
            t.putString("Dimension",dimension.toString());
            t.putLong("Pos",pos.asLong());
            t.putByte("Tier",(byte)tier.ordinal());
            return t;
        }
    }
    public TabletItem() { super(new Properties().stacksTo(1).rarity(Rarity.UNCOMMON)); }

    public static UUID identity(ItemStack stack) {
        var data=stack.getTag();
        return stack.is(Titan.TABLET.get()) && data!=null && data.hasUUID(ID) ? data.getUUID(ID) : null;
    }
    static UUID identify(ItemStack stack) {
        UUID current=identity(stack);
        if(current!=null) return current;
        UUID fresh=UUID.randomUUID();
        stack.getOrCreateTag().putUUID(ID,fresh);
        return fresh;
    }
    static List<Link> read(ItemStack stack) {
        List<Link> links=new ArrayList<>();
        if(identity(stack)==null) return links;
        var list=stack.getTag().getList(LINKS,Tag.TAG_COMPOUND);
        for(int i=0;i<Math.min(TabletLink.LIMIT,list.size());i++) {
            var t=list.getCompound(i);
            var dim=ResourceLocation.tryParse(t.getString("Dimension"));
            int tier=t.getByte("Tier");
            if(!t.hasUUID("Rig") || !t.contains("Pos",Tag.TAG_LONG) || dim==null || dim.toString().length()>256
                || tier<0 || tier>=RigTier.values().length) continue;
            links.add(new Link(t.getUUID("Rig"),alias(t.getString("Name")),dim,
                BlockPos.of(t.getLong("Pos")),RigTier.values()[tier]));
        }
        return links;
    }
    static String alias(String text) {
        String clean=net.minecraft.SharedConstants.filterText(text).strip();
        int end=Math.min(clean.length(),TabletLink.NAME_LIMIT);
        if(end>0 && Character.isHighSurrogate(clean.charAt(end-1))) end--;
        return clean.substring(0,end);
    }
    static void write(ItemStack stack,List<Link> links) {
        var list=new ListTag();
        for(var link:links) list.add(link.tag());
        stack.getOrCreateTag().put(LINKS,list);
    }
    static Result bind(ItemStack stack,Rig rig) {
        identify(stack);
        var links=read(stack);
        for(var link:links) if(link.at(rig) && rig.paired(link.id())) return Result.DUPLICATE;
        // Re-pairing a rebuilt machine replaces its stale entry, even on a full tablet.
        links.removeIf(link->link.at(rig));
        if(links.size()>=TabletLink.LIMIT) return Result.FULL;
        links.add(new Link(rig.pair(), "",rig.getLevel().dimension().location(),rig.getBlockPos(),rig.tier));
        write(stack,links);
        return Result.ADDED;
    }
    static Link find(Player p,Rig rig) {
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++) {
            var stack=inv.getItem(i);
            if(!stack.is(Titan.TABLET.get())) continue;
            for(var link:read(stack)) if(link.at(rig) && rig.paired(link.id())) return link;
        }
        return null;
    }
    @Override public InteractionResult useOn(UseOnContext use) {
        var level=use.getLevel();
        if(!(level.getBlockEntity(use.getClickedPos()) instanceof Rig rig)) return InteractionResult.PASS;
        if(use.getPlayer() instanceof ServerPlayer p && !p.isSpectator()) {
            var stack=use.getItemInHand();
            var result=bind(stack,rig);
            p.getInventory().setChanged();
            p.displayClientMessage(Component.translatable("titan.pair."+result.name().toLowerCase(Locale.ROOT),
                rig.getDisplayName(),read(stack).size(),TabletLink.LIMIT),true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if(player instanceof ServerPlayer p && !p.isSpectator()) TabletLink.open(p,hand);
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("titan.pair.count",read(stack).size(),TabletLink.LIMIT).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("titan.pair.tip").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("titan.pair.watch").withStyle(ChatFormatting.GRAY));
    }
}
