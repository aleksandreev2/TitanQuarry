package dev.titan;

import dev.titan.client.FaintControls;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** Animation time follows world ticks, independent of daylight, sleep and /time set. */
@Mod.EventBusSubscriber(modid=Titan.ID)
public final class BeerExcess {
    private static final String UNTIL="titan:down_until", SICK="titan:sick_until";
    public static final int DURATION=120;

    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath(Titan.ID,"faint"),()->"1","1"::equals,"1"::equals);
    private record Fall(int playerId,int left) {}

    static void register() {
        CHANNEL.messageBuilder(Fall.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg,b)->{ b.writeVarInt(msg.playerId); b.writeByte(msg.left); })
            .decoder(b->new Fall(b.readVarInt(),b.readUnsignedByte()))
            .consumerMainThread((msg,ctx)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->FaintControls.receive(msg.playerId,msg.left))).add();
    }

    public static float elapsed(Player p,float partialTick) {
        if(!p.isAlive() || p.isSpectator() || !p.getPersistentData().contains(UNTIL)) return -1;
        long left=p.getPersistentData().getLong(UNTIL)-p.level().getGameTime();
        return left>0 && left<=DURATION ? DURATION-left+partialTick : -1;
    }

    public static boolean isDown(Player p) { return elapsed(p,0)>=0; }

    public static void beginClient(Player p,int remaining) {
        if(p.level().isClientSide && remaining>0 && remaining<=DURATION)
            p.getPersistentData().putLong(UNTIL,p.level().getGameTime()+remaining);
    }

    static void collapse(Player p) {
        if(p.level().isClientSide || isDown(p)) return;
        p.getPersistentData().putLong(UNTIL,p.level().getGameTime()+DURATION);
        p.setSprinting(false);
        p.setShiftKeyDown(false);
        if(p instanceof ServerPlayer sp)
            CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->sp),new Fall(sp.getId(),DURATION));
    }

    private static void sync(ServerPlayer viewer,Player p) {
        if(isDown(p)) CHANNEL.send(PacketDistributor.PLAYER.with(()->viewer),
            new Fall(p.getId(),DURATION-(int)elapsed(p,0)));
    }

    @SubscribeEvent public static void track(PlayerEvent.StartTracking e) {
        if(e.getEntity() instanceof ServerPlayer sp && e.getTarget() instanceof Player other) sync(sp,other);
    }
    @SubscribeEvent public static void join(PlayerEvent.PlayerLoggedInEvent e) {
        if(e.getEntity() instanceof ServerPlayer sp) sync(sp,sp);
    }
    @SubscribeEvent public static void changeLevel(PlayerEvent.PlayerChangedDimensionEvent e) {
        if(e.getEntity() instanceof ServerPlayer sp) sync(sp,sp);
    }

    static void sick(Player p) {
        if(!(p.level() instanceof ServerLevel level)) return;
        p.getPersistentData().putLong(SICK,level.getGameTime()+16);
        ModEffects.play(level,p.blockPosition(),SoundEvents.PLAYER_BURP,SoundSource.PLAYERS,.7f,.59f);
        p.displayClientMessage(Component.translatable("titan.beer.sick"),true);
    }

    private static void spray(ServerLevel level,Player p,int age) {
        // Two short spurts with gravity. No item entities or changes to world blocks.
        Vec3 forward=Vec3.directionFromRotation(0,p.getYHeadRot());
        var mouth=p.getEyePosition().add(forward.scale(.34)).add(0,-.19-(isDown(p) ? age*.034 : 0),0);
        ModEffects.play(level,p.blockPosition(),SoundEvents.FOX_SPIT,SoundSource.PLAYERS,.7f,.68f);
        for(int i=0;i<6;i++) {
            var point=mouth.add(forward.scale(i*.13)).add(0,-.026*i*i,0);
            ParticleOptions particle=i%3==1 ? new ItemParticleOption(ParticleTypes.ITEM,new ItemStack(Items.MELON_SLICE))
                : ParticleTypes.ITEM_SLIME;
            level.sendParticles(particle,point.x,point.y,point.z,3,.046,.034,.046,.05);
        }
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END) return;
        var p=e.player;
        var data=p.getPersistentData();
        if(p.level() instanceof ServerLevel level && data.contains(SICK)) {
            int age=(int)(16+level.getGameTime()-data.getLong(SICK));
            if(age<0 || age>=16 || !p.isAlive()) data.remove(SICK);
            else if(age==2 || age==10) spray(level,p,age);
        }
        if(!data.contains(UNTIL)) return;
        int t=(int)elapsed(p,0);
        if(t<0) { data.remove(UNTIL); return; }
        // Preserve gravity, collisions, damage and external forces throughout the fall.
        p.setSprinting(false);
        if(p.level() instanceof ServerLevel level) {
            if(t==19 && p.onGround()) ModEffects.play(level,p.blockPosition(),SoundEvents.WOOL_FALL,SoundSource.PLAYERS,1,.58f);
            if(t==70) ModEffects.play(level,p.blockPosition(),SoundEvents.PLAYER_BREATH,SoundSource.PLAYERS,.95f,.77f);
            if(t==114) p.displayClientMessage(Component.translatable("titan.beer.awake"),true);
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void blockInteraction(PlayerInteractEvent e) {
        if(e.isCancelable() && isDown(e.getEntity())) {
            e.setCancellationResult(InteractionResult.FAIL);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void blockAttack(AttackEntityEvent e) {
        if(isDown(e.getEntity())) e.setCanceled(true);
    }
}
