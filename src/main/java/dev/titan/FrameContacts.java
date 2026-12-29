package dev.titan;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.*;
import net.minecraft.util.Mth;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Invisible physics for the rendered machine. No surrogate entities, blocks or chunk tickets.
 * Client and server query their own level. Cache the current pose only when something is nearby. */
@Mod.EventBusSubscriber(modid=Titan.ID)
public final class FrameContacts {
    /** Retain the default entity collision lookup and add only touched frame parts. */
    public interface Host extends LevelAccessor {
        @Override default List<VoxelShape> getEntityCollisions(net.minecraft.world.entity.Entity actor,AABB box) {
            var vanilla=LevelAccessor.super.getEntityCollisions(actor,box);
            if(actor!=null && (actor.noPhysics || actor.isSpectator())) return vanilla;
            var combined=FrameContacts.add((Level)this,box,vanilla);
            return combined==null ? vanilla : combined;
        }
    }
    private static final Map<Level,Long2ObjectOpenHashMap<List<FrameContacts>>> BY_LEVEL=new ConcurrentHashMap<>();
    private final Rig rig;
    private final ArrayList<VoxelShape> parts=new ArrayList<>(36);
    private int minX,minZ,maxX,maxZ,width;
    private int indexedDirection,indexedReach;
    private int lastExtension=-1,lastFeet=-1,lastUpgrades;
    private PathPlan.Head lastHead;
    private SidePose lastSide;
    private boolean dirty=true;
    private Direction right,along,out;
    private double x0,y0,z0;

    FrameContacts(Rig rig) { this.rig=rig; }
    @SubscribeEvent public static void unload(LevelEvent.Unload e) {
        if(e.getLevel() instanceof Level level) BY_LEVEL.remove(level);
    }
    // Reuse the frame's spatial index for bucket pours. No world-wide scan of rigs,
    // and no block changes inside the vanilla placement callback.
    @SubscribeEvent public static void fluidPlaced(net.minecraftforge.event.VanillaGameEvent event) {
        if(event.getVanillaEvent()!=net.minecraft.world.level.gameevent.GameEvent.FLUID_PLACE) return;
        var cells=BY_LEVEL.get(event.getLevel());
        if(cells==null) return;
        var p=BlockPos.containing(event.getEventPosition());
        var nearby=cells.get(ChunkPos.asLong(p.getX()>>5,p.getZ()>>5));
        if(nearby!=null) for(var frame:nearby) frame.rig.noteSpill(p);
    }
    void release() {
        if(width==0) return;
        width=0;
        parts.clear();
        var cells=BY_LEVEL.get(rig.getLevel());
        if(cells==null) return;
        for(int x=minX;x<=maxX;x++) for(int z=minZ;z<=maxZ;z++) {
            long key=ChunkPos.asLong(x,z);
            var group=cells.get(key);
            if(group!=null && group.remove(this) && group.isEmpty()) cells.remove(key);
        }
    }
    void update() {
        if(rig.extension==0 || rig.isRemoved()) { release(); return; }
        dirty=true;
        // Grow only the selected arm in 32-block increments, without probing chunks.
        int dir=rig.side.top()>0 ? rig.side.direction() : -1;
        int reach=dir<0 ? 0 : (rig.side.index()/(rig.width*rig.width)+31)&~31;
        if(width==rig.width && dir==indexedDirection && reach==indexedReach) return;
        release();
        width=rig.width;
        indexedDirection=dir;
        indexedReach=reach;
        var world=rig.getLevel();
        var cells=BY_LEVEL.computeIfAbsent(world,k->new Long2ObjectOpenHashMap<>());
        right=rig.front().getClockWise();
        if(rig.dig()==Direction.UP) right=right.getOpposite();
        along=rig.dig().getAxis().isHorizontal() ? Direction.UP : rig.front();
        out=rig.dig().getOpposite();
        var p=rig.getBlockPos().getCenter().relative(right,(width&1)==0 ? -.5 : 0);
        x0=p.x; y0=p.y; z0=p.z;
        boolean wall=rig.dig().getAxis().isHorizontal();
        BlockPos a=rig.local(-width/2-3-(dir==0 ? reach : 0),-2-(dir==3 ? reach : 0),-6);
        BlockPos b=rig.local((width-1)/2+3+(dir==2 ? reach : 0),width+3+(dir==1 ? reach : 0),wall ? Rig.LIMIT+1 : 1);
        minX=Math.min(a.getX(),b.getX())>>5; maxX=Math.max(a.getX(),b.getX())>>5;
        minZ=Math.min(a.getZ(),b.getZ())>>5; maxZ=Math.max(a.getZ(),b.getZ())>>5;
        for(int x=minX;x<=maxX;x++) for(int z=minZ;z<=maxZ;z++)
            cells.computeIfAbsent(ChunkPos.asLong(x,z),key->new ArrayList<>()).add(this);
    }

    /** Return null on a miss, retaining vanilla's immutable list and avoiding allocations. */
    public static List<VoxelShape> add(Level world,AABB query,List<VoxelShape> vanilla) {
        var cells=BY_LEVEL.get(world);
        if(cells==null || cells.isEmpty()) return null;
        int x1=Mth.floor(query.minX)>>5, z1=Mth.floor(query.minZ)>>5;
        int x2=Mth.floor(query.maxX)>>5, z2=Mth.floor(query.maxZ)>>5;
        List<VoxelShape> hits=null;
        for(int x=x1;x<=x2;x++) for(int z=z1;z<=z2;z++) {
            var group=cells.get(ChunkPos.asLong(x,z));
            if(group==null) continue;
            for(int i=0;i<group.size();i++) {
                var f=group.get(i);
                if(x!=Math.max(x1,f.minX) || z!=Math.max(z1,f.minZ) || f.rig.isRemoved()) continue;
                if(f.dirty) f.rebuild();
                for(int j=0;j<f.parts.size();j++) {
                    var shape=f.parts.get(j);
                    if(!query.intersects(shape.min(Direction.Axis.X),shape.min(Direction.Axis.Y),shape.min(Direction.Axis.Z),
                        shape.max(Direction.Axis.X),shape.max(Direction.Axis.Y),shape.max(Direction.Axis.Z))) continue;
                    if(hits==null) hits=new ArrayList<>(vanilla);
                    hits.add(shape);
                }
            }
        }
        return hits;
    }

    // Coordinates match the renderer. +X is right, +Y is out of the rock and -Z follows the rails.
    private void box(double x,double y,double z,double w,double h,double d) {
        if(w<.005 || h<.005 || d<.005) return;
        double a=x0+x*right.getStepX()+y*out.getStepX()-z*along.getStepX();
        double b=y0+y*out.getStepY()-z*along.getStepY();
        double c=z0+x*right.getStepZ()+y*out.getStepZ()-z*along.getStepZ();
        double hx=(right.getStepX()!=0?w:out.getStepX()!=0?h:d)*.5;
        double hy=(out.getStepY()!=0?h:d)*.5;
        double hz=(right.getStepZ()!=0?w:out.getStepZ()!=0?h:d)*.5;
        parts.add(Shapes.box(a-hx,b-hy,c-hz,a+hx,b+hy,c+hz));
    }
    private void winch(double x,double z,int corner,double leg,double extent) {
        if(extent<.01) return;
        boolean wall=rig.dig().getAxis().isHorizontal();
        if(wall) {
            box(x,0,z-.25,1.65*extent,1.36*extent,1.50*extent);
            box(x,-.115,z-1.28,.46*extent,.46*extent,.6*extent);
        } else {
            box(x,.25,z,1.65*extent,1.50*extent,1.36*extent);
            box(x,1.28,z-.115,.46*extent,.6*extent,.46*extent);
        }
        double length=rig.foundation.span(corner)*leg;
        if(length>.01) {
            box(x,-.5-length*.5,z,.55,length,.55);
            box(x,-.5-length+Math.min(.105,length*.5),z,.9,Math.min(.21,length),.9);
        }
    }
    private static double ease(double t,double start,double end) {
        double a=Math.max(0,Math.min(1,(t-start)/(end-start)));
        return a*a*a*(10+a*(6*a-15));
    }
    /** Rotate portal coordinates around the centre of the shaft before applying the mounting transform. */
    private void sideBox(double x,double y,double z,double w,double h,double d) {
        double centre=-(width+1)*.5;
        z-=width*.5;
        switch(lastSide.direction()) {
            case 0 -> box(z,y,centre-x,d,h,w);
            case 1 -> box(x,y,centre+z,w,h,d);
            case 2 -> box(-z,y,centre+x,d,h,w);
            case 3 -> box(-x,y,centre-z,w,h,d);
        }
    }

    private void sideContacts(SidePose p) {
        double latch=p.latch();
        sideBox(0,0,.04+.1*latch,1.48*latch,.55*latch,.42*latch);
        if(p.size()<.001f) return;
        double size=p.size(),drop=p.drop(),height=p.height(),depth=p.depth(),span=2*p.post();
        for(int s=-1;s<=1;s+=2) {
            double anchor=s*p.anchor(),post=s*p.post();
            sideBox(anchor,-drop*.5,.12,.12*size,drop+.12*size,.17*size);
            sideBox(anchor,-drop,(.11+depth)*.5,.15*size,.17*size,Math.abs(depth-.11)+.08*size);
            sideBox(post,-drop-height*.5,depth,.19*size,height+.28*size,.25*size);
            sideBox(post,p.y(),depth+.05*size,.35*size,.51*size,.52*size);
        }
        sideBox(0,-drop,depth,span+.25*size,.175*size,.19*size);
        if(height>.01) sideBox(0,-drop-height,depth,span+.25*size,.15*size,.17*size);
        sideBox(0,p.y(),depth,span,.3*size,.27*size);
        sideBox(p.x(),p.y(),depth,.88*size,.78*size,.83*size);
        double length=depth-p.tip();
        sideBox(p.x(),p.y(),p.tip()+length*.5,.41*size,.41*size,length);
    }

    private void rebuild() {
        dirty=false;
        int feet=0;
        for(int i=0;i<4;i++) feet=(feet<<5) | rig.foundation.span(i);
        var head=rig.head(0);
        var side=rig.side;
        var portal=rig.has(Upgrade.SIDE_DRILL) && rig.dig()==Direction.DOWN
            ? SidePose.at(width,side.direction(),side.top(),side.index(),
                Math.min(Rig.CUT,side.phase()*(float)Rig.CUT/rig.cutTicks()),
                side.deployment()/(float)SideDrill.DEPLOY,rig.extension/(float)Rig.DEPLOY) : null;
        // Paused, scanning and cutting machines often keep the same pose for many ticks.
        if(!parts.isEmpty() && lastExtension==rig.extension && feet==lastFeet && head.equals(lastHead)
            && lastUpgrades==rig.upgradeMask() && Objects.equals(lastSide,portal)) return;
        lastUpgrades=rig.upgradeMask();
        lastHead=head;
        lastSide=portal;
        lastExtension=rig.extension;
        lastFeet=feet;
        parts.clear();
        if(portal!=null) sideContacts(portal);
        double t=rig.extension/(double)Rig.DEPLOY, span=(width+1)*.5;
        float reach=DeploymentMotion.reach((float)t,(float)span),run=DeploymentMotion.run((float)t,(float)span);
        boolean wall=rig.dig().getAxis().isHorizontal();
        double h=wall?.54:.70, d=wall?.70:.54;
        // These units mount to the core before the even-width offset and the mining rotation.
        double deploy=ease(t,.12,.37);
        if(deploy>.01) for(int s=-1;s<=1;s+=2) {
            if(s<0 ? !rig.has(Upgrade.PUMP) : Upgrade.multiplier(lastUpgrades)==1) continue;
            double shift=(width&1)==0 ? .5 : 0;
            if(wall) box(shift+s*1.79*deploy,1.06*deploy,.01*deploy,.59*deploy,.4*deploy,.55*deploy);
            else {
                boolean up=rig.dig()==Direction.UP;
                box(shift+(up?-s:s)*1.036*deploy,(up?.89:.95)*deploy,.19*deploy,.89*deploy,.84*deploy,.58*deploy);
            }
        }
        box(0,-.09,0,2*reach,h,d);
        float out=DeploymentMotion.drumOut((float)t);
        if(out>0) {
            double end=reach-.72, length=end*out;
            double diameter=.786*DeploymentMotion.drumScale(out,run);
            for(int s=-1;s<=1;s+=2) box(s*(end-length*.5),0,-run,length,diameter,diameter);
        }
        for(int s=-1;s<=1;s+=2) {
            double x=reach*s;
            winch(x,0,s<0?0:1,ease(t,.30,.49),ease(reach,0,1.25));
            box(x,-.09,-run*.5,.54,.70,run);
            winch(x,-run,s<0?2:3,ease(t,.545,.735),ease(run,0,1.25));
        }
        // The far rails swing in from opposite sides. Use short sections during the swing.
        if(t>=.69) box(0,-.09,-run,2*span,h,d);
        else if(t>.39) {
            double a=1-ease(t,.527,.69), dx=Math.cos(Math.PI*.5*a), dz=Math.sin(Math.PI*.5*a);
            double wing=span*ease(t,.39,.56);
            int n=(int)Math.ceil(wing/.65);
            for(int i=0;i<n;i++) for(int s=-1;s<=1;s+=2) {
                double mid=wing*(i+.5)/n;
                box(s*(reach-.49*a-mid*dx),-.09,-run+mid*dz,wing/n*dx+.54*dz,h,wing/n*dz+d*dx);
            }
        }
        if(t<=.48) return;
        double track=span-.707, guides=ease(t,.48,.69), rise=ease(t,.585,.8), lower=ease(t,.825,1);
        double floor=(head.y()+.5)*lower, axle=2.58*rise+floor;
        double top=Math.max(axle+.19,0),bottom=Math.min(0,floor-.36*guides);
        for(int s=-1;s<=1;s+=2) {
            double x=track*s;
            box(x,(top+bottom)/2,-.707,.38,top-bottom,.38);
            box(x,(top+bottom)/2,-width-.293,.38,top-bottom,.38);
            double len=track*guides;
            for(int end=-1;end<=1;end+=2) box(x,axle+.045,-span+end*(track-len*.5),.31,.40,len);
        }
        double route=ease(t,.795,.972), across=ease(t,.615,.835);
        double row=Math.max(-(width-.30),Math.min(-1.61,head.z()-(wall?1.23:0)));
        double bridge=-1.61+(row+1.61)*route;
        for(int s=-1;s<=1;s+=2)
            box(s*track*(1-across*.5),axle,bridge,track*across,wall?.58:1,wall?1:.58);
        if(t<.565) return;
        double limit=span-1.85, cx=Mth.clamp(head.x(),-limit,limit)*route;
        double z=-1.61*rise+(row+1.61)*route, size=ease(t,.565,.774);
        box(cx,axle,z,1.55*size,1.55*size,1.48*size);
        if(t>.735) {
            double tool=ease(t,.735,.996);
            box(head.x()*route,axle+head.lift()*lower-.77-1.14*tool,z+(head.z()-row)*route,.65,2.28*tool,.65);
        }
    }
}
