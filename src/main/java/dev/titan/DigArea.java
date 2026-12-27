package dev.titan;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The exposed face of the first layer. The first cell occupies [0,1] on both axes. */
public record DigArea(Vec3 origin,Vec3 across,Vec3 along,Vec3 normal,int side) {
    @Nullable public static DigArea preview(Rig rig,int side) {
        if(!rig.open || !rig.canResize() || !rig.tier.allows(side)) return null;
        // Sample the same local transform used by Rig.target, including the ceiling mirror.
        var c=PathPlan.cell(side,0);
        var first=rig.local(c.x(),c.forward(),c.depth()).getCenter();
        Vec3 across=rig.local(c.x()+1,c.forward(),c.depth()).getCenter().subtract(first);
        Vec3 along=rig.local(c.x(),c.forward()+1,c.depth()).getCenter().subtract(first);
        Vec3 normal=Vec3.atLowerCornerOf(rig.dig().getOpposite().getNormal());
        Vec3 origin=first.add(normal.subtract(across).subtract(along).scale(.5));
        return new DigArea(origin,across,along,normal,side);
    }
    public Vec3 point(double u,double v,double lift) {
        return origin.add(across.scale(u)).add(along.scale(v)).add(normal.scale(lift));
    }
}
