package dev.titan;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registry only. Sound instances and playback belong to the physical client. */
public final class IndustrySounds {
    private static final DeferredRegister<SoundEvent> EVENTS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Titan.ID);
    public static final RegistryObject<SoundEvent> DRIVE=event("drive"), DRILL=event("drill"),
        WINCH=event("winch"), START=event("start"), LOCK=event("lock"), VENT=event("vent"),
        BREAKDOWN=event("breakdown"), TURBINE=event("turbine");

    private IndustrySounds() {}
    private static RegistryObject<SoundEvent> event(String name) {
        String id="machine."+name;
        return EVENTS.register(id,()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Titan.ID,id)));
    }
    public static void register(IEventBus bus) { EVENTS.register(bus); }
}
