package dev.titan.client;

import dev.titan.IndustrySounds;
import dev.titan.Rig;
import dev.titan.Titan;
import dev.titan.Upgrade;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Each loaded machine reports once per client tick. Only nearby machines receive sound channels. */
@Mod.EventBusSubscriber(modid=Titan.ID,value=Dist.CLIENT)
public final class IndustryAudio {
    private static final int RANGE_SQ=32*32, MAX_MACHINES=3;
    private static final Map<Rig,Voice> VOICES=new IdentityHashMap<>();
    private static final List<Voice> NEAR=new ArrayList<>();
    private static final Map<SoundEvent,Long> LAST=new IdentityHashMap<>();
    private static long clock;
    private IndustryAudio() {}

    /** A first observation is a snapshot, not a start command. */
    static final class Cycle {
        private static final int[] STOPS={40,88,122};
        private int previous=-1;
        private boolean cutting,broken;
        boolean moving,started,vented,locked,failed;

        void update(int extension,boolean open,boolean active,boolean damaged) {
            moving=open ? extension<Rig.DEPLOY : extension>0;
            started=previous>=0 && active && !cutting;
            vented=cutting && !active;
            failed=previous>=0 && damaged && !broken;
            locked=false;
            if(previous>=0 && previous!=extension) {
                locked=open ? extension==Rig.DEPLOY : extension==0;
                for(int stop:STOPS) {
                    if(open ? previous<stop && extension>=stop : previous>stop && extension<=stop) locked=true;
                }
            }
            previous=extension;
            cutting=active;
            broken=damaged;
        }
    }

    public static void tick(Rig rig) {
        var mc=Minecraft.getInstance();
        if(mc.player==null || rig.getLevel()!=mc.level || rig.isRemoved() || mc.isPaused()) return;
        if(ModVolume.gain()==0 || mc.options.getSoundSourceVolume(SoundSource.MASTER)<=0 ||
           mc.options.getSoundSourceVolume(SoundSource.BLOCKS)<=0) return;
        var camera=mc.gameRenderer.getMainCamera();
        Vec3 ear=camera.isInitialized() ? camera.getPosition() : mc.player.position();
        var pos=rig.getBlockPos();
        boolean cutting=rig.state==Rig.State.CUTTING;
        double motor=pos.distToCenterSqr(ear);
        if(!cutting && motor>=RANGE_SQ) return;
        Vec3 head=cutting ? rig.target().getCenter() : null;
        double drill=cutting ? head.distanceToSqr(ear) : RANGE_SQ;
        if(Math.min(motor,drill)>=RANGE_SQ) return;
        Voice v=VOICES.computeIfAbsent(rig,Voice::new);
        v.seen=true;
        v.head=head;
        v.atMotor=motor<RANGE_SQ;
        v.atDrill=drill<RANGE_SQ;
        v.distance=Math.min(motor,drill);
        v.phase.update(rig.extension,rig.open,cutting,rig.broken());
        if(rig.waitingForRoom()) v.phase.moving=false;
    }

    @SubscribeEvent public static void mix(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        if(mc.isPaused()) return; // Minecraft freezes all sound channels while paused.
        clock++;
        var manager=mc.getSoundManager();
        for(var it=VOICES.values().iterator();it.hasNext();) {
            Voice v=it.next();
            if(!v.seen || v.rig.isRemoved() || v.rig.getLevel()!=mc.level) {
                v.clear(manager);
                it.remove();
                continue;
            }
            v.seen=false;
            Cycle c=v.phase;
            if(c.moving || c.cutting || c.failed || c.vented || c.locked) NEAR.add(v);
            else v.fade();
        }
        // Prefer a playing machine in a close tie, avoiding restarts at the distance boundary.
        if(NEAR.size()>1) NEAR.sort(Comparator.comparingDouble(v->v.distance*(v.selected ? .85 : 1)));
        int count=Math.min(NEAR.size(),MAX_MACHINES);
        float gain=count>1 ? (float)(1/Math.sqrt(count)) : 1;
        for(int i=0;i<NEAR.size();i++) {
            if(i<count) NEAR.get(i).play(manager,gain);
            else NEAR.get(i).fade();
        }
        NEAR.clear();
    }

    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e) {
        silence(Minecraft.getInstance().getSoundManager());
    }

    static void silence(SoundManager manager) {
        for(Voice v:VOICES.values()) v.clear(manager);
        for(SoundEvent cue:LAST.keySet()) manager.stop(cue.getLocation(),SoundSource.BLOCKS);
        VOICES.clear();
        NEAR.clear();
        LAST.clear();
    }

    private static final class Voice {
        final Rig rig;
        final Cycle phase=new Cycle();
        final Vec3 core;
        final float tune;
        Vec3 head;
        boolean atMotor,atDrill,seen,selected;
        double distance;
        Loop motor,bit,winch,turbo;

        Voice(Rig rig) {
            this.rig=rig;
            core=rig.getBlockPos().getCenter();
            tune=.974f+.003f*Math.floorMod(rig.getBlockPos().hashCode(),18);
        }

        private void cue(SoundManager manager,SoundEvent event,float gain,float pitch,int cooldown) {
            if(!atMotor || clock-LAST.getOrDefault(event,-100L)<cooldown) return;
            LAST.put(event,clock);
            manager.play(new SimpleSoundInstance(event,SoundSource.BLOCKS,gain*ModVolume.gain(),pitch*tune,
                SoundInstance.createUnseededRandom(),core.x,core.y,core.z));
        }

        void play(SoundManager manager,float gain) {
            selected=true;
            if(phase.locked) cue(manager,IndustrySounds.LOCK.get(),.58f*gain,rig.open ? 1 : .88f,5);
            if(phase.started) cue(manager,IndustrySounds.START.get(),.63f*gain,1,8);
            if(phase.vented) cue(manager,IndustrySounds.VENT.get(),.62f*gain,1,10);
            if(phase.failed) cue(manager,IndustrySounds.BREAKDOWN.get(),.73f*gain,1,12);
            float rpm=tune*(.88f+2.1f/(6+rig.cutTicks()));
            boolean turn=phase.cutting && atMotor;
            float load=Mth.sin(rig.extension*Mth.PI/Rig.DEPLOY);
            winch=blend(manager,winch,IndustrySounds.WINCH.get(),core,
                phase.moving && atMotor ? .55f*gain : 0,tune*((rig.open ? .94f : .78f)+load*.11f));
            motor=blend(manager,motor,IndustrySounds.DRIVE.get(),core,turn ? .54f*gain : 0,rpm);
            bit=blend(manager,bit,IndustrySounds.DRILL.get(),head,atDrill ? .58f*gain : 0,rpm);
            turbo=blend(manager,turbo,IndustrySounds.TURBINE.get(),core,
                turn && rig.has(Upgrade.TURBINE) ? .26f*gain : 0,rpm);
        }

        void fade() {
            selected=false;
            if(motor!=null) motor.gain=0;
            if(bit!=null) bit.gain=0;
            if(winch!=null) winch.gain=0;
            if(turbo!=null) turbo.gain=0;
        }

        void clear(SoundManager manager) {
            if(motor!=null) manager.stop(motor);
            if(bit!=null) manager.stop(bit);
            if(winch!=null) manager.stop(winch);
            if(turbo!=null) manager.stop(turbo);
        }
    }

    private static Loop blend(SoundManager manager,Loop loop,SoundEvent sound,Vec3 pos,float gain,float pitch) {
        if(gain<=0) {
            if(loop!=null) loop.gain=0;
            return loop!=null && !loop.isStopped() ? loop : null;
        }
        if(loop==null || loop.isStopped() || (clock>=loop.retry && !manager.isActive(loop))) {
            loop=new Loop(sound,pos,gain,pitch);
            manager.play(loop);
        }
        loop.gain=gain;
        loop.destination=pos;
        loop.speed=pitch;
        return loop;
    }

    /** Absolute world coordinates give OpenAL the azimuth and distance. No level reference survives a logout. */
    private static final class Loop extends AbstractTickableSoundInstance {
        private final long retry=clock+20;
        private Vec3 destination;
        private float gain,speed;

        Loop(SoundEvent sound,Vec3 pos,float gain,float pitch) {
            super(sound,SoundSource.BLOCKS,SoundInstance.createUnseededRandom());
            looping=true;
            this.gain=gain;
            speed=pitch;
            volume=.025f;
            this.pitch=pitch*.90f;
            destination=pos;
            x=pos.x; y=pos.y; z=pos.z;
        }

        // The sound engine queries this every tick, including during a fade-out.
        @Override public float getVolume() { return super.getVolume()*ModVolume.gain(); }

        @Override public void tick() {
            volume=Mth.approach(volume,gain,.08f);
            if(volume<=0) { stop(); return; }
            pitch=Mth.approach(pitch,speed,.022f);
            x=Mth.lerp(.45,x,destination.x);
            y=Mth.lerp(.45,y,destination.y);
            z=Mth.lerp(.45,z,destination.z);
        }
    }
}
