package dev.titan;

import dev.titan.client.EffectPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** Distinguish the mod's use of vanilla samples from ordinary world sounds at the same position. */
public final class ModEffects {
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath(Titan.ID,"effects"),()->"1","1"::equals,"1"::equals);
    public record Sound(BlockPos pos,ResourceLocation sound,SoundSource source,float volume,float pitch) {
        void encode(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeResourceLocation(sound); b.writeEnum(source);
            b.writeFloat(volume); b.writeFloat(pitch);
        }
        static Sound decode(FriendlyByteBuf b) {
            return new Sound(b.readBlockPos(),b.readResourceLocation(),b.readEnum(SoundSource.class),b.readFloat(),b.readFloat());
        }
    }
    public record Debris(BlockPos pos,int state) {
        void encode(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeVarInt(state); }
        static Debris decode(FriendlyByteBuf b) { return new Debris(b.readBlockPos(),b.readVarInt()); }
    }
    static void register() {
        CHANNEL.messageBuilder(Sound.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Sound::encode).decoder(Sound::decode)
            .consumerMainThread((m,ctx)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->EffectPlayer.play(m))).add();
        CHANNEL.messageBuilder(Debris.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Debris::encode).decoder(Debris::decode)
            .consumerMainThread((m,ctx)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->EffectPlayer.destroy(m))).add();
    }
    private static void send(Level level,BlockPos pos,int radius,Object event) {
        if(!level.isClientSide) CHANNEL.send(PacketDistributor.NEAR.with(()->new PacketDistributor.TargetPoint(
            pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,radius,level.dimension())),event);
    }
    static void play(Level level,BlockPos pos,SoundEvent sound,SoundSource source,float volume,float pitch) {
        send(level,pos,16,new Sound(pos,sound.getLocation(),source,volume,pitch));
    }
    static void play(Entity actor,SoundEvent sound,float volume,float pitch) {
        if(!actor.isSilent()) play(actor.level(),actor.blockPosition(),sound,actor.getSoundSource(),volume,pitch);
    }
    static void destroy(Level level,BlockPos pos,BlockState state) {
        send(level,pos,64,new Debris(pos,Block.getId(state)));
    }
}
