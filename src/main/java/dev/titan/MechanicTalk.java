package dev.titan;

import dev.titan.client.MechanicScreen;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** Only opening an interaction may create a screen. A late answer cannot reopen it. */
@Mod.EventBusSubscriber(modid=Titan.ID)
public record MechanicTalk(int id,boolean open,boolean trade,boolean wear,Component text) {
    public enum Topic { GUIDE, DIAGNOSIS, PRICE, STORY, TRADE, LEAVE }
    private record Question(int id,Topic topic) {}
    private record Listener(WeakReference<Player> visitor,long until) {}
    private static final Map<Villager,Listener> LISTENING=new WeakHashMap<>();

    private static void listen(Villager v,Player player) {
        LISTENING.put(v,new Listener(new WeakReference<>(player),v.level().getGameTime()+600));
    }

    // Keep the villager facing the visitor while they read, without disabling AI or claiming
    // a vanilla trading session. A service call or danger always takes precedence.
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.START || LISTENING.isEmpty()) return;
        LISTENING.entrySet().removeIf(entry->{
            var v=entry.getKey();
            var p=entry.getValue().visitor().get();
            if(p==null || p.isSpectator() || !p.isAlive() || !v.isAlive() || p.level()!=v.level() ||
                    v.level().getServer()!=event.getServer() || v.level().getGameTime()>=entry.getValue().until() ||
                    v.distanceToSqr(p)>36 || v.isTrading() || v.isSleeping() || v.isOnFire() || v.isInWater() ||
                    v.hurtTime>0 || RepairCall.reserved(v) || v.getBrain().isActive(Activity.PANIC) ||
                    v.getBrain().isActive(Activity.HIDE)) return true;
            v.getNavigation().stop();
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            v.getBrain().setMemoryWithExpiry(MemoryModuleType.LOOK_TARGET,new EntityTracker(p,true),2);
            return false;
        });
    }

    static void register(SimpleChannel channel) {
        channel.messageBuilder(MechanicTalk.class,2,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((r,b)->{
                b.writeVarInt(r.id);
                b.writeBoolean(r.open);
                b.writeBoolean(r.trade);
                b.writeBoolean(r.wear);
                b.writeComponent(r.text);
            })
            .decoder(b->new MechanicTalk(b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readBoolean(),b.readComponent()))
            .consumerMainThread((r,ctx)->MechanicScreen.receive(r))
            .add();
        channel.messageBuilder(Question.class,3,NetworkDirection.PLAY_TO_SERVER)
            .encoder((q,b)->{ b.writeVarInt(q.id); b.writeEnum(q.topic); })
            .decoder(b->new Question(b.readVarInt(),b.readEnum(Topic.class)))
            .consumerMainThread((q,ctx)->{
                var p=ctx.get().getSender();
                if(p==null) return;
                var r=answer(p,q.id,q.topic);
                if(r!=null) send(p,r);
                else if(q.topic!=Topic.LEAVE && !p.isSpectator() && p.containerMenu==p.inventoryMenu)
                    send(p,new MechanicTalk(q.id,false,false,TitanSettings.wear(p.serverLevel()),Mechanic.line("too_far")));
            }).add();
    }

    public void ask(Topic topic) { Mechanic.SYNC.sendToServer(new Question(id,topic)); }

    private static void send(ServerPlayer p,MechanicTalk reply) {
        Mechanic.SYNC.send(PacketDistributor.PLAYER.with(()->p),reply);
    }

    static void open(ServerPlayer p,Villager v,Component greeting) {
        listen(v,p);
        send(p,new MechanicTalk(v.getId(),true,!v.getOffers().isEmpty(),TitanSettings.wear(p.serverLevel()),greeting));
    }

    static void refuseBeer(ServerPlayer player,Villager villager) {
        if(!RepairCall.reserved(villager)) listen(villager,player);
        send(player,new MechanicTalk(villager.getId(),true,false,TitanSettings.wear(player.serverLevel()),
            Component.translatable("titan.beer.refusal")));
    }

    static MechanicTalk answer(Player p,int id,Topic topic) {
        if(!(p.level() instanceof ServerLevel level) || !(level.getEntity(id) instanceof Villager v)) return null;
        if(topic==Topic.LEAVE) {
            var focus=LISTENING.get(v);
            if(focus!=null && focus.visitor().get()==p) LISTENING.remove(v);
            return null;
        }
        if(!p.isAlive() || p.isSpectator() || p.containerMenu!=p.inventoryMenu ||
            !v.isAlive() || !Mechanic.trained(v) || v.isBaby() ||
            v.distanceToSqr(p)>36 || !p.hasLineOfSight(v)) return null;
        boolean wear=TitanSettings.wear(level);
        if(v.isTrading() || v.isSleeping())
            return new MechanicTalk(id,false,false,wear,Mechanic.line("busy"));
        boolean offers=!v.getOffers().isEmpty();
        if(topic==Topic.TRADE) {
            if(offers && !p.isSecondaryUseActive() && (p.getMainHandItem().isEmpty() || p.getMainHandItem().is(Titan.HAMMER.get()))) {
                v.mobInteract(p,InteractionHand.MAIN_HAND);
                if(v.getTradingPlayer()==p) return null;
            }
            return new MechanicTalk(id,false,offers,wear,Mechanic.line("trade_busy"));
        }
        listen(v,p);
        Component line=switch(topic) {
            case GUIDE -> Mechanic.line(wear ? "guide" : "off");
            case DIAGNOSIS -> diagnose(level,v);
            case PRICE -> Mechanic.line(wear ? Mechanic.next(v,"price") : "off");
            case STORY -> Mechanic.line(Mechanic.next(v,"story"));
            default -> throw new IllegalArgumentException();
        };
        return new MechanicTalk(id,false,offers,wear,line);
    }

    // Only inspect loaded chunks on an explicit question. Never reveal inventory contents.
    private static Component diagnose(ServerLevel level,Villager v) {
        int radius=RepairCall.RANGE;
        var pos=v.blockPosition();
        Rig best=null;
        double limit=radius*radius;
        for(int x=(pos.getX()-radius)>>4;x<=(pos.getX()+radius)>>4;x++)
            for(int z=(pos.getZ()-radius)>>4;z<=(pos.getZ()+radius)>>4;z++) {
                var chunk=level.getChunkSource().getChunkNow(x,z);
                if(chunk==null) continue;
                for(var be:chunk.getBlockEntities().values()) {
                    if(!(be instanceof Rig r) || r.isRemoved()) continue;
                    double d=v.distanceToSqr(r.getBlockPos().getCenter());
                    if(d<=limit) { best=r; limit=d; }
                }
            }
        if(best==null) return Mechanic.line("report.none");
        return Component.translatable("titan.mechanic.report."+advice(best),best.getBlockState().getBlock().getName());
    }

    private static String advice(Rig r) {
        if(!r.open) return "closed";
        if(r.waitingForRoom()) return switch(r.state) {
            case OBSTRUCTED -> "site";
            case FULL -> "full";
            case CHUNK -> "chunk";
            default -> "opening";
        };
        if(r.extension<Rig.DEPLOY) return "opening";
        if(r.inService()) return "working";
        if(r.broken()) return r.wantsService() ? "path" : "payment";
        return switch(r.state) {
            case EMPTY -> "fuel";
            case FULL -> "full";
            case CHUNK -> "chunk";
            case BEDROCK, END -> "end";
            case BLOCKED -> "blocked";
            default -> r.running ? "running" : "ready";
        };
    }
}
