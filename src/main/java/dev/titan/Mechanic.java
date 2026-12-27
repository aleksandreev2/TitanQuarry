package dev.titan;

import com.google.common.collect.MapMaker;
import dev.titan.client.MechanicLayer;
import dev.titan.client.WorkSpeech;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** An additional role. The villager keeps its profession, stock, reputation and equipment. */
@Mod.EventBusSubscriber(modid=Titan.ID)
public final class Mechanic {
    private static final String FLAG="titan:mechanic";
    private static final String LAST_BEER=FLAG+"_beer_day";
    // Two extra line ids keep the offer, animation speed and late-tracking snapshot together.
    private static final int WIN_LINE=8,LOSE_LINE=9;
    static final SimpleChannel SYNC=NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath(Titan.ID,"mechanic"),()->"3","3"::equals,"3"::equals);

    // Forge persistent data is not synced. Send only an entity id, after vanilla spawn or training.
    private record Uniform(int id) {}
    private record Stroke(int id,BlockPos target,int elapsed,int line) {}
    private record Motion(BlockPos target,long since,int progress,int line) {}
    // Entity.equals compares network IDs. Weak identity keys keep integrated server and client
    // instances separate, so a late animation packet cannot change the server's clock.
    private static final Map<Villager,Motion> MOTION=new MapMaker().weakKeys().makeMap();
    static {
        SYNC.messageBuilder(Uniform.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg,buf)->buf.writeVarInt(msg.id()))
            .decoder(buf->new Uniform(buf.readVarInt()))
            .consumerMainThread((msg,ctx)->MechanicLayer.attach(msg.id()))
            .add();
        SYNC.messageBuilder(Stroke.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((s,b)->{ b.writeVarInt(s.id()); b.writeBlockPos(s.target()); b.writeByte(s.elapsed()); b.writeByte(s.line()); })
            .decoder(b->new Stroke(b.readVarInt(),b.readBlockPos(),b.readByte(),b.readByte()))
            .consumerMainThread((s,ctx)->WorkSpeech.receive(s.id(),s.target(),s.elapsed(),s.line()))
            .add();
        MechanicTalk.register(SYNC);
    }

    private Mechanic() {}

    public static boolean trained(Villager v) { return v.getPersistentData().getBoolean(FLAG); }
    public static void mark(Villager v) { v.getPersistentData().putBoolean(FLAG,true); }

    public static void motion(Villager v,BlockPos target,int elapsed,int line) {
        if(elapsed<0) MOTION.remove(v);
        else MOTION.put(v,new Motion(target,v.level().getGameTime(),elapsed,line));
    }
    public static float swing(Villager v,float partialTick) {
        var task=MOTION.get(v);
        if(task==null) return -1;
        float delta=v.level().getGameTime()-task.since()+partialTick;
        float elapsed=task.progress()+delta*(task.line()==WIN_LINE ? 2 : 1);
        return elapsed>=0 && elapsed<RepairCall.DURATION ? elapsed : -1;
    }
    public static BlockPos destination(Villager v) {
        var task=MOTION.get(v);
        return task==null || swing(v,0)<0 ? null : task.target();
    }
    public static int quip(Villager v) {
        var task=MOTION.get(v);
        return task==null ? 0 : task.line();
    }
    public static Component treatLine(int line) {
        return switch(line) {
            case WIN_LINE -> Component.translatable("titan.beer.treat.win");
            case LOSE_LINE -> Component.translatable("titan.beer.treat.lose");
            default -> null;
        };
    }
    static void hammer(Villager v,BlockPos target) {
        var data=v.getPersistentData();
        int last=data.getInt(FLAG+"_hammer");
        int line=last==0 ? v.getRandom().nextInt(8) : (last+v.getRandom().nextInt(7))%8;
        data.putInt(FLAG+"_hammer",line+1);
        motion(v,target,0,line);
        SYNC.send(PacketDistributor.TRACKING_ENTITY.with(()->v),new Stroke(v.getId(),target,0,line));
    }
    static void finish(Villager v) {
        if(MOTION.remove(v)!=null && !v.isRemoved())
            SYNC.send(PacketDistributor.TRACKING_ENTITY.with(()->v),new Stroke(v.getId(),BlockPos.ZERO,-1,0));
    }

    @SubscribeEvent public static void track(PlayerEvent.StartTracking e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof Villager v && trained(v)) {
            SYNC.send(PacketDistributor.PLAYER.with(()->p),new Uniform(v.getId()));
            var target=destination(v);
            if(target!=null) SYNC.send(PacketDistributor.PLAYER.with(()->p),
                new Stroke(v.getId(),target,(int)swing(v,0),quip(v)));
        }
    }

    static boolean treatedToday(Villager v) {
        var data=v.getPersistentData();
        return data.contains(LAST_BEER) && data.getLong(LAST_BEER)==Math.floorDiv(v.level().getDayTime(),24000L);
    }

    private static void offerBeer(Player p,Villager v,InteractionHand hand) {
        if(treatedToday(v)) {
            if(p instanceof ServerPlayer sp) MechanicTalk.refuseBeer(sp,v);
            return;
        }
        var target=destination(v);
        var result=target!=null && v.level().hasChunkAt(target) && v.level().getBlockEntity(target) instanceof Rig rig
            ? rig.offerBeer(v) : RepairCall.Offer.IDLE;
        if(result==RepairCall.Offer.IDLE || result==RepairCall.Offer.BUSY) {
            p.displayClientMessage(Component.translatable(result==RepairCall.Offer.IDLE
                ? "titan.beer.treat.idle" : "titan.beer.treat.busy"),true);
            return;
        }
        v.getPersistentData().putLong(LAST_BEER,Math.floorDiv(v.level().getDayTime(),24000L));
        int elapsed=(int)swing(v,0), line=result==RepairCall.Offer.WIN ? WIN_LINE : LOSE_LINE;
        motion(v,target,elapsed,line);
        SYNC.send(PacketDistributor.TRACKING_ENTITY.with(()->v),new Stroke(v.getId(),target,elapsed,line));
        BeerItem.consume(p,hand);
        ModEffects.play(v,SoundEvents.GENERIC_DRINK,.7f,.94f);
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Villager v) ||
            !v.isAlive() || e.getEntity().isSpectator()) return;
        var p=e.getEntity();
        var stack=e.getItemStack();
        boolean hammer=stack.is(Titan.HAMMER.get());
        boolean mechanic=trained(v);
        if(mechanic && stack.is(Titan.BEER.get())) {
            e.setCancellationResult(InteractionResult.sidedSuccess(v.level().isClientSide));
            e.setCanceled(true);
            if(!v.level().isClientSide) offerBeer(p,v,e.getHand());
            return;
        }
        if(e.getHand()!=InteractionHand.MAIN_HAND) return;
        boolean talk=mechanic && stack.isEmpty();
        if (!hammer && !talk) return;
        e.setCancellationResult(InteractionResult.sidedSuccess(v.level().isClientSide));
        e.setCanceled(true);
        if (v.level().isClientSide) return;
        if (v.isBaby() || v.isSleeping() || v.isTrading()) {
            p.displayClientMessage(line(v.isBaby() ? "child" : "busy"),true);
            return;
        }
        if (!mechanic) {
            mark(v);
            if (!v.hasCustomName()) v.setCustomName(line("name"));
            if (!p.getAbilities().instabuild) stack.shrink(1);
            SYNC.send(PacketDistributor.TRACKING_ENTITY.with(()->v),new Uniform(v.getId()));
            ModEffects.play(v,SoundEvents.ANVIL_USE,.6f,1.12f);
        }
        if(p instanceof ServerPlayer sp) {
            String greeting=!mechanic ? "arrival" : hammer ? "spare" : next(v,"greeting");
            MechanicTalk.open(sp,v,line(greeting));
        }
    }

    static MutableComponent line(String key) {
        return Component.translatable("titan.mechanic."+key);
    }

    static String next(Villager v,String topic) {
        String key=FLAG+"_"+topic;
        var data=v.getPersistentData();
        int last=data.getInt(key);
        int index=last==0 ? v.getRandom().nextInt(4) : (last+v.getRandom().nextInt(3))%4;
        data.putInt(key,index+1);
        return topic+"."+index;
    }
}
