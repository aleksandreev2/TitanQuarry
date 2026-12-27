package dev.titan;

import dev.titan.client.SettingsClient;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Server-owned settings. All dimensions share the overworld's copy. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid=Titan.ID)
public final class TitanSettings extends SavedData {
    private static final String SEEN_KEY="titan:settings_seen";
    private static final String PROTOCOL="3";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath(Titan.ID,"settings"),
        ()->PROTOCOL,PROTOCOL::equals,PROTOCOL::equals);
    private boolean enabled=true;
    private int stackSize=StackRules.BASE;
    private record StackRequest(int count) {}

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void started(net.minecraftforge.event.server.ServerStartedEvent event) {
        StackRules.update(settings(event.getServer().overworld()).stackSize);
    }
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        StackRules.update(StackRules.BASE);
    }
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void joined(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if(event.getEntity() instanceof ServerPlayer player) settings(player.serverLevel()).inform(player,Notice.NONE);
    }

    public enum Action { JOIN, SEEN, OPEN, ENABLE, DISABLE, GIVE }
    public enum Notice { NONE, ENABLED, DISABLED, GRANTED, FULL, LOCKED, STACKED, INVALID, CHEATS_REQUIRED }
    record Access(boolean owner,boolean levelTwo,boolean worldCommands,boolean lanCommands) {
        boolean editable() { return owner || levelTwo; }
        // Owning a world allows configuration. A grant additionally needs /give
        // permissions and, for the host, world cheats or the temporary LAN override.
        boolean canGive() { return levelTwo && (!owner || worldCommands || lanCommands); }
    }
    public record Reply(boolean open,boolean wear,boolean editable,Notice notice,int stackSize,boolean welcome,boolean canGive) {
        public Reply(boolean open,boolean wear,boolean editable,Notice notice,int stackSize) {
            this(open,wear,editable,notice,stackSize,false,false);
        }
        public Reply(boolean open,boolean wear,boolean editable,Notice notice,int stackSize,boolean welcome) {
            this(open,wear,editable,notice,stackSize,welcome,false);
        }
        void encode(FriendlyByteBuf data) {
            data.writeBoolean(open);
            data.writeBoolean(wear);
            data.writeBoolean(editable);
            data.writeEnum(notice);
            data.writeVarInt(stackSize);
            data.writeBoolean(welcome);
            data.writeBoolean(canGive);
        }
        static Reply decode(FriendlyByteBuf data) {
            return new Reply(data.readBoolean(),data.readBoolean(),data.readBoolean(),
                data.readEnum(Notice.class),data.readVarInt(),data.readBoolean(),data.readBoolean());
        }
    }

    public static void register() {
        CHANNEL.messageBuilder(Action.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder((action,buf)->buf.writeEnum(action)).decoder(buf->buf.readEnum(Action.class))
            .consumerMainThread((action,ctx)->{
                var player=ctx.get().getSender();
                if (player!=null) settings(player.serverLevel()).handle(player,action);
            }).add();
        CHANNEL.messageBuilder(StackRequest.class,2,NetworkDirection.PLAY_TO_SERVER)
            .encoder((msg,buf)->buf.writeVarInt(msg.count())).decoder(buf->new StackRequest(buf.readVarInt()))
            .consumerMainThread((msg,ctx)->{
                var player=ctx.get().getSender();
                if(player==null) return;
                var settings=settings(player.serverLevel());
                int before=settings.stackSize;
                var notice=settings.setStackSize(player,msg.count());
                settings.inform(player,notice);
                if(settings.stackSize!=before) settings.broadcast(player);
            }).add();
        CHANNEL.messageBuilder(Reply.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Reply::encode).decoder(Reply::decode)
            .consumerMainThread((reply,ctx)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->SettingsClient.receive(reply))).add();
    }

    public static void requestStack(int count) { CHANNEL.sendToServer(new StackRequest(count)); }
    Notice setStackSize(ServerPlayer player,int count) {
        if(!access(player).editable()) return Notice.LOCKED;
        if(!StackRules.valid(count)) return Notice.INVALID;
        if(count!=stackSize) {
            stackSize=count;
            StackRules.update(count);
            setDirty();
        }
        return Notice.STACKED;
    }
    public static void request(Action action) { CHANNEL.sendToServer(action); }

    private static TitanSettings settings(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
            .computeIfAbsent(TitanSettings::load,TitanSettings::new,"titan_settings");
    }
    public static boolean wear(ServerLevel level) { return settings(level).enabled; }

    static TitanSettings load(CompoundTag data) {
        var settings=new TitanSettings();
        if (data.contains("Wear")) settings.enabled=data.getBoolean("Wear");
        int count=data.getInt("StackSize");
        if(StackRules.valid(count)) settings.stackSize=count;
        return settings;
    }

    @Override public CompoundTag save(CompoundTag data) {
        data.putBoolean("Wear",enabled);
        data.putInt("StackSize",stackSize);
        return data;
    }

    private static Access access(ServerPlayer player) {
        var server=player.serverLevel().getServer();
        return new Access(server.isSingleplayerOwner(player.getGameProfile()),player.hasPermissions(2),
            server.getWorldData().getAllowCommands(),server.getPlayerList().isAllowCheatsForAllPlayers());
    }
    private Reply reply(Access access,Notice notice,boolean open,boolean welcome) {
        return new Reply(open,enabled,access.editable(),notice,stackSize,welcome,access.canGive());
    }

    private void handle(ServerPlayer player,Action action) {
        boolean before=enabled;
        Reply reply=apply(player,action);
        if (reply==null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(()->player),reply);
        if(before!=enabled) broadcast(player);
    }

    private void inform(ServerPlayer p,Notice n) {
        CHANNEL.send(PacketDistributor.PLAYER.with(()->p),reply(access(p),n,false,false));
    }
    private void broadcast(ServerPlayer player) {
        for(ServerPlayer other:player.serverLevel().getServer().getPlayerList().getPlayers())
            if(other!=player) inform(other,Notice.NONE);
    }

    Reply apply(ServerPlayer player,Action action) {
        if (action==Action.JOIN || action==Action.SEEN) {
            // Keep the original per-player key. Only completion or an explicit skip
            // acknowledges the welcome, so a disconnect before SEEN can be retried.
            var root=player.getPersistentData();
            var persisted=root.getCompound(Player.PERSISTED_NBT_TAG);
            if (action==Action.SEEN) {
                persisted.putBoolean(SEEN_KEY,true);
                root.put(Player.PERSISTED_NBT_TAG,persisted);
                return null;
            }
            if (persisted.getBoolean(SEEN_KEY)) return null;
        }
        var access=access(player);
        if (action==Action.OPEN || action==Action.JOIN)
            return reply(access,Notice.NONE,true,action==Action.JOIN);
        // Check the sender on every mutation, including requests made after an operator is demoted.
        if (!access.editable()) return reply(access,Notice.LOCKED,false,false);
        Notice notice;
        if (action==Action.GIVE) {
            if(!access.canGive()) return reply(access,Notice.CHEATS_REQUIRED,false,false);
            var inventory=player.getInventory();
            // Creative-mode add() silently voids an item when the inventory is full.
            boolean added=inventory.getFreeSlot()>=0 && inventory.add(new ItemStack(Titan.CREATIVE.get()));
            notice=added ? Notice.GRANTED : Notice.FULL;
        } else {
            boolean next=action==Action.ENABLE;
            if (enabled!=next) {
                enabled=next;
                setDirty();
            }
            notice=enabled ? Notice.ENABLED : Notice.DISABLED;
        }
        return reply(access,notice,false,false);
    }
}
