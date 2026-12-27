package dev.titan.client;

import dev.titan.ModEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

public final class EffectPlayer {
    public static void play(ModEffects.Sound event) {
        var level=Minecraft.getInstance().level;
        float gain=ModVolume.gain();
        if(level==null || gain<=0) return;
        var sound=ForgeRegistries.SOUND_EVENTS.getValue(event.sound());
        if(sound!=null) level.playLocalSound(event.pos(),sound,event.source(),event.volume()*gain,event.pitch(),false);
    }
    public static void destroy(ModEffects.Debris event) {
        var level=Minecraft.getInstance().level;
        if(level==null) return;
        var state=Block.stateById(event.state());
        float gain=ModVolume.gain();
        if(gain>0 && !state.isAir()) {
            var type=state.getSoundType(level,event.pos(),null);
            level.playLocalSound(event.pos(),type.getBreakSound(),SoundSource.BLOCKS,
                (type.getVolume()+1)*.5f*gain,type.getPitch()*.8f,false);
        }
        level.addDestroyBlockEffect(event.pos(),state);
    }
}
