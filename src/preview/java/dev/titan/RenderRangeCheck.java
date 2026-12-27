package dev.titan;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Exercise the registered renderer in an initialized client, without placing or loading blocks. */
final class RenderRangeCheck {
    static void verify(Minecraft mc) {
        for(Direction axis:new Direction[]{Direction.DOWN,Direction.UP}) {
            var core=new BlockPos(0,axis==Direction.DOWN ? 250 : -20,0);
            var rig=new Rig(core,Titan.CORE.get().defaultBlockState().setValue(CoreBlock.DIG,axis));
            rig.setLevel(mc.level);
            var renderer=mc.getBlockEntityRenderDispatcher().getRenderer(rig);
            var origin=core.getCenter();
            if(!renderer.shouldRender(rig,origin.add(255,0,0)) ||
                renderer.shouldRender(rig,origin.add(257,0,0)))
                throw new AssertionError("Unexpected controller range");
            rig.index=269*rig.width*rig.width;
            Vec3 bit=rig.target().getCenter();
            if(renderer.shouldRender(rig,bit)) throw new AssertionError("Folded rig visible at depth");
            rig.extension=Rig.DEPLOY;
            if(!renderer.shouldRender(rig,bit))
                throw new AssertionError("Drill disappeared beside camera, 270 layers from core, "+axis);
            if(renderer.shouldRender(rig,bit.add(300,0,0)))
                throw new AssertionError("Deep rig visible far outside the shaft");
        }
        System.out.println("Titan render range checked for deep shafts in both directions");
    }
}
