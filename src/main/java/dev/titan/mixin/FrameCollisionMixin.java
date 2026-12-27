package dev.titan.mixin;

import dev.titan.FrameContacts;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/** Attach the extended LevelAccessor default without replacing a method on Level. */
@Mixin(Level.class)
public abstract class FrameCollisionMixin implements FrameContacts.Host {}
