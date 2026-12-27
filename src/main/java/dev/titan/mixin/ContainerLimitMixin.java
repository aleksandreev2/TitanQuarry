package dev.titan.mixin;

import dev.titan.StackRules;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(net.minecraft.world.Container.class)
public interface ContainerLimitMixin {
    // Mixin 0.8.5 cannot inject into an interface. Supply its default in both userdev and SRG.
    // Concrete containers that override the method keep their own limits.
    default int getMaxStackSize() { return StackRules.limit(); }
    default int m_6893_() { return StackRules.limit(); }
}
