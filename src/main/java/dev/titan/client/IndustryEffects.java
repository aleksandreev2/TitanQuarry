package dev.titan.client;

import dev.titan.Rig;
import dev.titan.Upgrade;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;

/** Drive the ports of Equipment.powerPack in its local frame, before rail offsets. */
public final class IndustryEffects {
    private IndustryEffects() {}

    public static void tick(Rig rig,int pressure) {
        IndustryAudio.tick(rig);
        boolean active=rig.state==Rig.State.CUTTING;
        if(!active && pressure==0 || rig.extension<60) return;
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if(level==null || level!=rig.getLevel()) return;
        var pos=rig.getBlockPos();
        double distance=pos.distToCenterSqr(mc.gameRenderer.getMainCamera().getPosition());
        if(distance>40*40) return;
        long tick=level.getGameTime()+pos.hashCode();
        int period=distance>22*22 ? 10 : rig.has(Upgrade.TURBINE) ? 3 : 5;
        if(active && tick%period!=0) return;
        var front=rig.front();
        var right=front.getClockWise();
        int up=rig.dig()==Direction.UP ? -1 : 1;
        double side=active ? -.295 : .302;
        double out=(active ? .105 : .165)+(rig.dig().getAxis().isHorizontal() ? .72 : 0);
        double x=pos.getX()+.5+right.getStepX()*side-front.getStepX()*out;
        double y=pos.getY()+.5+up*(active ? 1.37 : 1.01);
        double z=pos.getZ()+.5+right.getStepZ()*side-front.getStepZ()*out;
        var rng=level.random;
        if(active) {
            level.addParticle((tick/period)%3==0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                x,y,z,(rng.nextDouble()-.45)*.028,up*(.065+rng.nextDouble()*.055),(rng.nextDouble()-.5)*.028);
        } else {
            for(int i=0;i<(pressure>3 ? 3 : 1);i++) {
                double v=.025*pressure;
                level.addParticle(ParticleTypes.CLOUD,x,y,z,
                    (rng.nextDouble()-.5)*.095-front.getStepX()*v*.46,up*(v+rng.nextDouble()*.045),
                    (rng.nextDouble()-.5)*.095-front.getStepZ()*v*.46);
            }
        }
    }
}
