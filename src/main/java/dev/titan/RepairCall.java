package dev.titan;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;

/** A short server-side reservation, with no persistent AI or payment state on the villager. */
final class RepairCall {
    static final int DURATION=64;
    static final int RANGE=24;
    private record Booking(BlockPos owner,long lastTick) {
        boolean expired(long now) { return lastTick<now-1; }
    }
    private static final Map<Villager,Booking> BUSY=new WeakHashMap<>();
    private Villager worker;
    private BlockPos stop,owner;
    private long deadline, retry, started=-1;
    private long treated=-1;
    private boolean free;
    private int strikes;

    enum Offer { IDLE, BUSY, WIN, LOSE }

    Offer offerBeer(ServerLevel level,Villager v) {
        if(worker!=v || started<0 || !reserved(v) || !available(level,v) || !safe(level,stop)
                || !atBench(level,owner)) return Offer.IDLE;
        if(treated>=0) return Offer.BUSY;
        treated=level.getGameTime();
        free=v.getRandom().nextBoolean();
        return free ? Offer.WIN : Offer.LOSE;
    }

    static boolean reserved(Villager v) {
        var booking=BUSY.get(v);
        return booking!=null && !booking.expired(v.level().getGameTime());
    }

    private static boolean available(ServerLevel level,Villager v) {
        return v.level()==level && v.isAlive() && !v.isRemoved() && !v.isBaby() && !v.isNoAi()
            && !v.isTrading() && !v.isSleeping() && !v.isPassenger() && !v.isOnFire()
            && !v.getBrain().isActive(Activity.PANIC) && !v.getBrain().isActive(Activity.HIDE)
            && Mechanic.trained(v);
    }

    private static boolean safe(ServerLevel level,BlockPos p) {
        return level.hasChunkAt(p) && level.getWorldBorder().isWithinBounds(p)
            && FrameContacts.add(level,new AABB(p).deflate(.19,0,.19).expandTowards(0,.95,0),List.of())==null
            && level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP)
            && level.getBlockState(p).getCollisionShape(level,p).isEmpty()
            && level.getBlockState(p.above()).getCollisionShape(level,p.above()).isEmpty()
            && level.getFluidState(p).isEmpty() && level.getFluidState(p.above()).isEmpty();
    }

    private void dispatch(ServerLevel level,BlockPos pos,long now) {
        retry=now+20;
        var candidates=level.getEntitiesOfClass(Villager.class,new AABB(pos).inflate(RANGE),v->{
            if(!available(level,v) || v.distanceToSqr(pos.getCenter())>RANGE*RANGE) return false;
            var booking=BUSY.get(v);
            return booking==null || booking.expired(now);
        });
        if(candidates.isEmpty()) return;
        candidates.sort(Comparator.comparingDouble(v->v.distanceToSqr(pos.getCenter())));
        Set<BlockPos> places=new HashSet<>();
        for(Direction side:Direction.Plane.HORIZONTAL) {
            var next=pos.relative(side);
            if(safe(level,next)) places.add(next);
        }
        if(places.isEmpty()) return;
        for(var v:candidates) {
            // A mechanic already at the console should stay there, even if his navigator
            // still has a valid path to a different side of a newly extended frame.
            boolean here=places.contains(v.blockPosition());
            Path path=here ? null : v.getNavigation().createPath(places,0);
            if(!here && (path==null || !path.canReach() || !places.contains(path.getTarget()))) continue;
            worker=v;
            owner=pos;
            stop=here ? v.blockPosition().immutable() : path.getTarget();
            deadline=now+260;
            BUSY.put(v,new Booking(pos,now));
            if(here) face(pos);
            else approach(path);
            return;
        }
    }

    private void approach(Path path) {
        worker.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(stop,.68f,0));
        worker.getNavigation().moveTo(path,.68);
    }

    private boolean atBench(ServerLevel level,BlockPos pos) {
        if(!worker.onGround() || Math.abs(worker.getY()-pos.getY())>.22) return false;
        var target=pos.getCenter();
        double d=Math.hypot(worker.getX()-target.x,worker.getZ()-target.z);
        if(d>1.36 || d<.78 || !worker.blockPosition().equals(stop)) return false;
        var hit=level.clip(new ClipContext(worker.getEyePosition(),target,ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,worker));
        return hit.getBlockPos().equals(pos);
    }

    private void face(BlockPos pos) {
        var center=pos.getCenter();
        float yaw=(float)Math.toDegrees(Math.atan2(worker.getZ()-center.z,worker.getX()-center.x))+90;
        worker.getNavigation().stop();
        worker.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        worker.getBrain().setMemory(MemoryModuleType.LOOK_TARGET,new BlockPosTracker(pos));
        worker.getLookControl().setLookAt(center.x,center.y+.34,center.z,50,35);
        worker.setYRot(yaw);
        worker.setYBodyRot(yaw);
        worker.setYHeadRot(yaw);
        worker.setXRot(24);
    }

    private void strike(ServerLevel level,BlockPos pos,int strike) {
        var base=pos.getCenter();
        var direction=worker.position().subtract(base).multiply(1,0,1).normalize();
        var point=base.add(direction.scale(.25)).add(0,.53,0);
        ModEffects.play(level,pos,SoundEvents.ANVIL_LAND,SoundSource.BLOCKS,.25f,1.24f+.075f*strike);
        ModEffects.play(level,pos,SoundEvents.IRON_TRAPDOOR_CLOSE,SoundSource.BLOCKS,.44f,1.17f);
        level.sendParticles(ParticleTypes.CRIT,point.x,point.y,point.z,7,.08,.045,.08,.1);
        level.sendParticles(ParticleTypes.WAX_OFF,point.x,point.y,point.z,4,.1,.07,.1,.03);
    }

    void tick(ServerLevel level,Rig rig) {
        if(!rig.wantsService()) {
            if(worker!=null) cancel(level);
            rig.setService(false);
            return;
        }
        long now=level.getGameTime();
        var pos=rig.getBlockPos();
        if(worker==null && now>=retry) dispatch(level,pos,now);
        if(worker==null) return;
        var booking=BUSY.get(worker);
        // Never skip strokes and settle a stale job when ticking resumes in this chunk.
        if(booking==null || booking.expired(now) || !booking.owner().equals(pos) || !available(level,worker) ||
            now>deadline || !safe(level,stop) || worker.distanceToSqr(pos.getCenter())>RANGE*RANGE) {
            cancel(level);
            rig.setService(false);
            return;
        }
        BUSY.put(worker,new Booking(pos,now));
        if(!atBench(level,pos)) {
            if(started>=0) {
                cancel(level);
                rig.setService(false);
            } else if(worker.blockPosition().equals(stop)) {
                worker.getMoveControl().setWantedPosition(stop.getX()+.5,stop.getY(),stop.getZ()+.5,.45);
            } else if((deadline-now)%12==0) {
                var path=worker.getNavigation().createPath(stop,0);
                if(path==null || !path.canReach()) { cancel(level); return; }
                approach(path);
            }
            return;
        }
        face(pos);
        if(started<0) {
            started=now;
            deadline=now+DURATION+1;
            rig.setService(true);
            Mechanic.hammer(worker,pos);
            ModEffects.play(worker,SoundEvents.VILLAGER_WORK_TOOLSMITH,.65f,1.16f);
        }
        int progress=(int)(now-started+(free ? now-treated : 0));
        // A double-speed tick can cross the impact frame without landing on it.
        if(strikes<4 && progress>=11+16*strikes) strike(level,pos,strikes++);
        if(progress>=DURATION) {
            if(rig.settleRepair(free)) {
                ModEffects.play(level,pos,SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.49f,1.43f);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER,pos.getX()+.5,pos.getY()+1.3,pos.getZ()+.5,9,.34,.22,.34,.05);
                ModEffects.play(worker,SoundEvents.VILLAGER_YES,.8f,.88f);
            }
            cancel(level);
            rig.setService(false);
        }
    }

    void cancel(ServerLevel level) {
        if(worker!=null) {
            var booking=BUSY.get(worker);
            if(booking!=null && booking.owner().equals(owner)) {
                BUSY.remove(worker);
                Mechanic.finish(worker);
                if(worker.isAlive() && worker.level()==level) {
                    var brain=worker.getBrain();
                    if(brain.getMemory(MemoryModuleType.WALK_TARGET)
                        .filter(t->stop.equals(t.getTarget().currentBlockPosition())).isPresent()) {
                        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
                        worker.getNavigation().stop();
                    }
                    if(started>=0) brain.eraseMemory(MemoryModuleType.LOOK_TARGET);
                }
            }
        }
        worker=null;
        stop=null;
        started=-1;
        treated=-1;
        free=false;
        strikes=0;
        retry=level.getGameTime()+12;
    }
}
