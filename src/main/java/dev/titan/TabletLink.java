package dev.titan;

import dev.titan.client.TabletClient;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** The client names a linked machine by ID. Only the server-held item supplies its location. */
public final class TabletLink {
    public static final int LIMIT=16, NAME_LIMIT=22;
    public enum Status { ONLINE, UNLOADED, REMOVED }
    public enum Action { REFRESH, START, PAUSE, OPEN, FOLD, RENAME, UNLINK }
    public record Entry(UUID id,String name,String dimension,BlockPos pos,RigTier tier,Status status,
                        Rig.State state,Direction dig,int width,int index,long fuel,int used,int remaining,
                        boolean wearOn,boolean running,boolean open,boolean servicing) {
        public Component title() {
            if(!name.isEmpty()) return Component.literal(name);
            return (switch(tier) {
                case MINI -> Titan.SHORT.get();
                case TITAN -> Titan.CORE.get();
                case SUPER -> Titan.SUPER.get();
                case COLOSSUS -> Titan.GIANT.get();
                case CREATIVE -> Titan.FREE.get();
            }).getName();
        }
        void encode(FriendlyByteBuf b) {
            b.writeUUID(id); b.writeUtf(name,NAME_LIMIT); b.writeUtf(dimension,256); b.writeBlockPos(pos);
            b.writeEnum(tier); b.writeEnum(status); b.writeEnum(state); b.writeEnum(dig);
            b.writeVarInt(width); b.writeVarInt(index); b.writeVarLong(fuel); b.writeVarInt(used);
            b.writeVarInt(remaining); b.writeBoolean(wearOn); b.writeBoolean(running);
            b.writeBoolean(open); b.writeBoolean(servicing);
        }
        static Entry decode(FriendlyByteBuf b) {
            return new Entry(b.readUUID(),b.readUtf(NAME_LIMIT),b.readUtf(256),b.readBlockPos(),
                b.readEnum(RigTier.class),b.readEnum(Status.class),b.readEnum(Rig.State.class),b.readEnum(Direction.class),
                b.readVarInt(),b.readVarInt(),b.readVarLong(),b.readVarInt(),b.readVarInt(),
                b.readBoolean(),b.readBoolean(),b.readBoolean(),b.readBoolean());
        }
    }
    public record View(UUID tablet,InteractionHand hand,List<Entry> entries) {}
    private record Reply(boolean opening,View view) {
        void encode(FriendlyByteBuf b) {
            b.writeBoolean(opening); b.writeUUID(view.tablet); b.writeEnum(view.hand);
            b.writeByte(view.entries.size());
            for(var e:view.entries) e.encode(b);
        }
        static Reply decode(FriendlyByteBuf b) {
            boolean opening=b.readBoolean();
            var id=b.readUUID();
            var hand=b.readEnum(InteractionHand.class);
            int size=b.readUnsignedByte();
            if(size>LIMIT) throw new IllegalArgumentException("Tablet link limit exceeded");
            List<Entry> entries=new ArrayList<>(size);
            for(int i=0;i<size;i++) entries.add(Entry.decode(b));
            return new Reply(opening,new View(id,hand,entries));
        }
    }
    private record Request(UUID tablet,InteractionHand hand,Action action,UUID target,String name) {
        void encode(FriendlyByteBuf b) {
            b.writeUUID(tablet); b.writeEnum(hand); b.writeEnum(action);
            if(action!=Action.REFRESH) b.writeUUID(target);
            if(action==Action.RENAME) b.writeUtf(name,NAME_LIMIT);
        }
        static Request decode(FriendlyByteBuf b) {
            var id=b.readUUID();
            var hand=b.readEnum(InteractionHand.class);
            var action=b.readEnum(Action.class);
            return new Request(id,hand,action,action==Action.REFRESH ? null : b.readUUID(),
                action==Action.RENAME ? b.readUtf(NAME_LIMIT) : "");
        }
    }

    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath(Titan.ID,"tablet"),()->"1","1"::equals,"1"::equals);
    static void register() {
        CHANNEL.messageBuilder(Request.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder(Request::encode).decoder(Request::decode)
            .consumerMainThread((m,ctx)->{
                var p=ctx.get().getSender();
                if(p==null) return;
                var view=apply(p,m.tablet,m.hand,m.target,m.action,m.name);
                if(view!=null) reply(p,false,view);
            }).add();
        CHANNEL.messageBuilder(Reply.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Reply::encode).decoder(Reply::decode)
            .consumerMainThread((m,ctx)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->TabletClient.receive(m.opening,m.view))).add();
        CHANNEL.messageBuilder(Entry.class,2,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Entry::encode).decoder(Entry::decode)
            .consumerMainThread((m,ctx)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->TabletClient.alert(m))).add();
    }
    public static void send(View view,Action action,UUID id,String name) {
        CHANNEL.sendToServer(new Request(view.tablet,view.hand,action,id,TabletItem.alias(name)));
    }
    private static void reply(ServerPlayer p,boolean opening,View view) {
        if(opening) p.inventoryMenu.broadcastChanges();
        CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Reply(opening,view));
    }
    static void open(ServerPlayer p,InteractionHand hand) {
        reply(p,true,snapshot(p.serverLevel(),p.getItemInHand(hand),hand));
    }
    static void notifyFailure(ServerLevel level,Rig rig) {
        for(var p:level.getServer().getPlayerList().getPlayers()) {
            var link=TabletItem.find(p,rig);
            if(link!=null) CHANNEL.send(PacketDistributor.PLAYER.with(()->p),live(link,rig));
        }
    }
    private static Entry live(TabletItem.Link link,Rig r) {
        int used=0;
        for(int i=1;i<r.items.getSlots();i++) if(!r.items.getStackInSlot(i).isEmpty()) used++;
        // A visible FULL chunk can be outside simulation distance. Keep the link
        // controllable while the server suspends block ticks and preserve the rig's own state.
        var state=r.state;
        if(r.running && !r.broken() && r.getLevel() instanceof ServerLevel level) {
            long chunk=ChunkPos.asLong(r.getBlockPos());
            if(!level.getWorldBorder().isWithinBounds(r.getBlockPos()) ||
                !level.getChunkSource().isPositionTicking(chunk) || !level.areEntitiesLoaded(chunk))
                state=Rig.State.CHUNK;
        }
        return new Entry(link.id(),link.name(),link.dimension().toString(),link.pos(),r.tier,Status.ONLINE,
            state,r.dig(),r.width,r.index,r.reserve(),used,r.remaining(),r.wearOn,r.running,r.open,r.inService());
    }
    private record Connection(Status status,Rig rig) {}
    private static Connection lookup(ServerLevel origin,TabletItem.Link link) {
        var world=origin.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,link.dimension()));
        // Do not add chunk tickets, request generation or wait on the server thread.
        var pos=link.pos();
        var chunk=world==null ? null : world.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null) return new Connection(Status.UNLOADED,null);
        if(chunk.getBlockEntity(pos) instanceof Rig rig && !rig.isRemoved() && rig.paired(link.id()))
            return new Connection(Status.ONLINE,rig);
        return new Connection(Status.REMOVED,null);
    }
    static View snapshot(ServerLevel origin,ItemStack tablet,InteractionHand hand) {
        var id=TabletItem.identify(tablet);
        List<Entry> rows=new ArrayList<>();
        for(var link:TabletItem.read(tablet)) {
            var connection=lookup(origin,link);
            rows.add(connection.rig!=null ? live(link,connection.rig)
                : new Entry(link.id(),link.name(),link.dimension().toString(),link.pos(),link.tier(),connection.status,
                    Rig.State.CLOSED,Direction.DOWN,link.tier().width,0,0,0,0,false,false,false,false));
        }
        return new View(id,hand,rows);
    }
    static View apply(Player p,UUID device,InteractionHand hand,UUID id,Action action,String name) {
        if(!(p.level() instanceof ServerLevel origin) || p.isSpectator() || !p.isAlive()) return null;
        var stack=p.getItemInHand(hand);
        if(!device.equals(TabletItem.identity(stack))) return null;
        if(action!=Action.REFRESH) {
            var links=TabletItem.read(stack);
            for(int i=0;i<links.size();i++) {
                var link=links.get(i);
                if(!link.id().equals(id)) continue;
                if(action==Action.UNLINK || action==Action.RENAME) {
                    if(action==Action.UNLINK) links.remove(i);
                    else links.set(i,new TabletItem.Link(id,TabletItem.alias(name),link.dimension(),link.pos(),link.tier()));
                    TabletItem.write(stack,links);
                    p.getInventory().setChanged();
                } else {
                    var r=lookup(origin,link).rig;
                    if(r!=null) switch(action) {
                        case START -> { if(!r.running && !r.broken()) r.command(0); }
                        case PAUSE -> { if(r.running) r.command(0); }
                        case OPEN -> { if(!r.open) r.command(1); }
                        case FOLD -> { if(r.open) r.command(1); }
                        default -> {}
                    }
                }
                break;
            }
        }
        return snapshot(origin,stack,hand);
    }
}
