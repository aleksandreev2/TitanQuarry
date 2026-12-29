package dev.titan;

import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.*;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.*;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.items.*;
import java.util.List;
import java.util.UUID;

public final class Rig extends BlockEntity implements MenuProvider {
    public static final int DEPLOY = 160, CUT = 14, LIMIT = 128;
    public static final int LAVA_LIMIT=64;
    private DrainPump pump;
    private boolean tankChanged;
    public enum State { OPENING, READY, CUTTING, EMPTY, FULL, CHUNK, BEDROCK, BLOCKED, END, CLOSING, CLOSED, BROKEN,
        OBSTRUCTED, CLEARING, SEEKING }

    public final RigTier tier;
    public final ItemStackHandler items;
    private static final Direction[] SIDES=Direction.values();
    private DropPlan output;
    private boolean checkExport, sortPending;
    public final UpgradeRack upgrades;
    public final SideDrill side=new SideDrill();
    private int upgradeMask, speedCredit, fuelCredit, wearDebt;
    // Separate from both the output and the automation capability. A mined emerald is never a tip.
    public final ItemStackHandler payment=new ItemStackHandler(1) {
        @Override public boolean isItemValid(int slot,ItemStack stack) {
            return !tier.creative() && stack.is(Items.EMERALD);
        }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    private final RepairCall service=new RepairCall();
    private boolean inService, resumeAfterRepair;
    public int width, index, extension, phase, fuel, capacity, wear;
    private int lava;
    public boolean wearOn;
    public boolean running, open = true;
    public State state = State.OPENING;
    public float angle, oldAngle;
    public final Travel motion=new Travel();
    public final Foundation foundation=new Foundation();
    private final FrameClearance clearance=new FrameClearance();
    public BlockPos obstruction;
    private Block watchedBlock;
    private int watchTicks;
    private final FrameContacts contacts=new FrameContacts(this);
    // index scans cells in path order. While crossing a void, the carriage moves
    // straight from the last occupied cell instead of following the scan cursor.
    private static final int SEARCH_BUDGET=128;
    private int seekFrom=-1, travelTime, travelTick;
    private float previousInset, contactInset;
    private BlockState measuredState;
    public PathPlan.Head head(float partial) {
        PathPlan.Head base;
        float stroke;
        if(seekFrom>=0) {
            float time=travelTick+(state==State.SEEKING ? partial : 0);
            float t=travelTime==0 ? 0 : time/travelTime;
            base=PathPlan.approach(width,seekFrom,index,t);
            stroke=previousInset*(1-PathPlan.smooth(t*5))+contactInset*PathPlan.smooth(t*5-4);
        } else {
            float time=(phase+(state==State.CUTTING ? partial : 0))*CUT/cutTicks();
            base=PathPlan.head(width,index,time,1);
            stroke=previousInset*(1-PathPlan.smooth(time/3))+contactInset*PathPlan.smooth((time-6)/4);
        }
        // Only the piston follows partial blocks. Racks and lights remain on the layer plane.
        return stroke==0 ? base : new PathPlan.Head(base.x(),base.y(),base.z(),base.lift()-stroke);
    }
    private float measureFace(BlockState state,BlockPos pos) {
        var shape=state.getShape(level,pos);
        if(shape.isEmpty() || shape==net.minecraft.world.phys.shapes.Shapes.block()) return 0;
        var dir=dig();
        var center=pos.getCenter();
        var hit=shape.clip(center.relative(dir.getOpposite(),.51),center.relative(dir,.51),pos);
        var axis=dir.getAxis();
        boolean positive=dir.getAxisDirection()==Direction.AxisDirection.POSITIVE;
        // If the axis passes between two parts, the outer cutting teeth reach the nearer rim.
        double point=hit!=null ? hit.getLocation().get(axis)-pos.get(axis)
            : positive ? shape.min(axis) : shape.max(axis);
        return (float)Math.max(0,Math.min(1,positive ? point : 1-point));
    }
    private int pressure;
    private UUID pairing;
    private boolean faultReported;
    UUID pair() {
        if(pairing==null) { pairing=UUID.randomUUID(); setChanged(); }
        return pairing;
    }
    boolean paired(UUID id) { return pairing!=null && pairing.equals(id); }

    public long reserve() {
        if(tier.creative()) return 0;
        var stack=items.getStackInSlot(0);
        long perItem=stack.isEmpty() ? 0 : blocksForFuel(Math.max(0,burn(stack)));
        long tank=lava==0 ? 0 : (long)lava*blocksForFuel(burn(new ItemStack(Items.LAVA_BUCKET)));
        return blocksForFuel(fuel)+tank+perItem*stack.getCount();
    }

    /** The tank holds whole buckets. The current burn is tracked separately, even with the pump removed. */
    public long lavaBuckets() { return lava; }
    public boolean pourLava(Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if(level==null || isRemoved() || tier.creative() || lava>=LAVA_LIMIT || player.isSpectator() || !stack.is(Items.LAVA_BUCKET)
            || stack.getCount()!=1 || burn(stack)<=0) return false;
        if(!level.isClientSide) {
            lava++;
            if(!player.getAbilities().instabuild) player.setItemInHand(hand,new ItemStack(Items.BUCKET));
            ModEffects.play(level,worldPosition,SoundEvents.BUCKET_EMPTY_LAVA,SoundSource.BLOCKS,.7f,1);
            sync();
        }
        return true;
    }
    private int lightStage=-1, lightIndex=-1, lightLayer=-1, sideLightIndex=-1;
    BlockPos mobileLight, sideLight;

    public Rig(BlockPos pos, BlockState state) {
        super(Titan.RIG.get(),pos,state);
        tier=((CoreBlock)state.getBlock()).tier;
        upgrades=new UpgradeRack(this,this::rackChanged);
        items=new RigStorage(this) {
            @Override protected void onContentsChanged(int i) {
                if(i>0) {
                    checkExport=true;
                    if(has(Upgrade.SEPARATOR)) sortPending=true;
                }
                setChanged();
            }
            @Override protected void onLoad() { checkExport=true; }
        };
        width=tier.width;
        wearOn=!tier.creative();
    }
    public int upgradeMask() { return upgradeMask; }
    public int storageLimit(ItemStack stack) {
        int base=stack.getMaxStackSize();
        return base<=1 ? base : (int)Math.min(Integer.MAX_VALUE,(long)base*Upgrade.multiplier(upgradeMask));
    }
    public boolean canRemoveModule(int slot) {
        var part=Upgrade.of(upgrades.getStackInSlot(slot));
        if(part!=null && part.storage()) {
            for(int i=1;i<items.getSlots();i++) {
                var s=items.getStackInSlot(i);
                if(s.getCount()>s.getMaxStackSize()) return false;
            }
        }
        return true;
    }
    public boolean has(Upgrade kind) { return (upgradeMask & kind.bit())!=0; }

    // Accumulate tenths of a tick to keep +30% throughput even on two-tick machines.
    public int cutTicks() {
        return has(Upgrade.TURBINE) ? (tier.ticks*10-speedCredit+12)/13 : tier.ticks;
    }

    // One unit of credit is half a fuel tick. A Titan alternates 38 and 37.
    public int cutCost() {
        return has(Upgrade.ECONOMIZER) ? (tier.cost*3+3-2*fuelCredit)/4 : tier.cost;
    }
    public int blocksForFuel(int amount) {
        if(tier.creative() || amount<=0) return 0;
        if(!has(Upgrade.ECONOMIZER)) return (int)((amount+(long)tier.cost-1)/tier.cost);
        // Last cut may use a partial charge, as with the unmodified engine.
        return (int)(1+((amount-1L)*4+2*fuelCredit)/(tier.cost*3));
    }
    private void rackChanged() {
        if(level!=null && level.isClientSide) return; // Observers get the same authoritative mask.
        int oldTicks=cutTicks();
        upgradeMask=upgrades.mask();
        if(!has(Upgrade.SIDE_DRILL)) side.reset(-1);
        if(!has(Upgrade.PUMP)) pump=null;
        phase=phase*cutTicks()/oldTicks;
        sortPending=has(Upgrade.SEPARATOR);
        sync();
    }

    public int remaining() { return tier.life-wear; }
    public boolean broken() { return wearOn && remaining()<=0; }
    public boolean inService() { return inService; }
    void setService(boolean active) {
        if(active==inService) return;
        inService=active;
        sync();
    }
    boolean wantsService() {
        return open && extension==DEPLOY && broken() && payment.getStackInSlot(0).is(Items.EMERALD);
    }
    RepairCall.Offer offerBeer(Villager v) {
        if(!inService || !wantsService() || !(level instanceof ServerLevel server)) return RepairCall.Offer.IDLE;
        return service.offerBeer(server,v);
    }
    boolean settleRepair(boolean free) {
        if(!wantsService() || (!free && !payment.extractItem(0,1,false).is(Items.EMERALD))) return false;
        boolean resume=resumeAfterRepair;
        restoreWear(wear-tier.life/4);
        if(resume) command(0);
        return true;
    }
    public boolean canResize() { return !running && index==0 && phase==0; }
    boolean cycleSide() {
        if(running || dig()!=Direction.DOWN || !has(Upgrade.SIDE_DRILL)) return false;
        side.reset(side.direction()==3 ? -1 : side.direction()+1);
        sync();
        return true;
    }
    public boolean resize(int side) {
        if(!canResize() || !tier.allows(side) || side==width) return false;
        width=side;
        this.side.reset(this.side.direction());
        pump=null;
        measuredState=null;
        previousInset=contactInset=0;
        clearance.reset(this);
        obstruction=null;
        contacts.release();
        extension=0;
        open=true;
        state=State.OPENING;
        sync();
        return true;
    }
    private void restoreLava(int amount) {
        lava=tier.creative() ? 0 : Math.max(0,Math.min(LAVA_LIMIT,amount));
    }
    void restorePlacement(CompoundTag tag) {
        restoreLava(tag.getInt("TitanLavaBuckets"));
        restoreWear(tag.getInt("TitanWear"));
    }
    void restoreWear(int value) {
        resumeAfterRepair=false;
        wear=Math.min(tier.life,Math.max(0,value));
        if(state==State.BROKEN && !broken()) state=open ? State.READY : State.CLOSED;
        sync();
    }

    public Direction dig() { return getBlockState().getValue(CoreBlock.DIG); }
    public Direction front() { return getBlockState().getValue(CoreBlock.FRONT); }

    // Local X is to the right of the player. Forward is up a wall or away across the ground.
    public BlockPos target() {
        PathPlan.Cell c = PathPlan.cell(width,index);
        return local(c.x(),c.forward(),c.depth());
    }

    BlockPos local(int x,int forward,int depth) {
        Direction along=dig().getAxis().isVertical() ? front() : Direction.UP;
        return worldPosition.relative(front().getClockWise(),dig()==Direction.UP ? -x : x)
            .relative(along,forward).relative(dig(),depth);
    }

    public boolean command(int id) {
        if (id==0) {
            if(!running && broken()) { change(State.BROKEN); return false; }
            if(state==State.BLOCKED) forgetObstacle();
            running = !running;
            if (running) open = true;
        } else if (id==1) {
            running = false;
            resumeAfterRepair=false;
            if(state==State.BLOCKED) forgetObstacle();
            open = !open;
            clearance.reset(this);
            obstruction=null;
        } else if (id==2 && !tier.creative()) return resize(tier.next(width));
        else return false;
        side.pause();
        if(!waitingForRoom()) state = !open ? State.CLOSING : extension<DEPLOY ? State.OPENING : State.READY;
        sync();
        return true;
    }

    public static void tick(Level level, BlockPos pos, BlockState block, Rig rig) {
        if (level.isClientSide) {
            rig.oldAngle = rig.angle;
            rig.side.clientTick(rig);
            if (rig.state == State.CUTTING) {
                rig.angle += 17+80f/rig.cutTicks();
                if (rig.phase<rig.cutTicks()) rig.phase++;
            }
            if(rig.state==State.SEEKING && rig.travelTick<rig.travelTime) rig.travelTick++;
            if (rig.open && rig.extension<DEPLOY && !rig.waitingForRoom()) rig.extension++;
            if (!rig.open && rig.extension>0) rig.extension--;
            if(rig.waitingForRoom()) rig.motion.hold(rig.width,rig.extension);
            else rig.motion.advance(rig.width,rig.extension,rig.open,DEPLOY);
            rig.contacts.update();
            dev.titan.client.IndustryEffects.tick(rig,rig.pressure);
            rig.pressure=rig.state==State.CUTTING ? 6 : Math.max(0,rig.pressure-1);
            return;
        }
        rig.work((ServerLevel)level);
        if(rig.isRemoved()) return;
        if(rig.running && rig.open && rig.extension==DEPLOY && rig.has(Upgrade.SIDE_DRILL)
            && rig.state!=State.FULL && rig.state!=State.EMPTY && rig.state!=State.CHUNK && rig.state!=State.BLOCKED) {
            rig.side.tick((ServerLevel)level,rig);
            if(rig.isRemoved()) return;
            if(rig.broken()) rig.stop(State.BROKEN);
        }
        // Background drainage may fill the tank mid-cut without changing the drill state.
        if(rig.tankChanged) rig.sync();
        if(rig.open && !rig.waitingForRoom() && (rig.extension==2 || rig.extension==48 || rig.extension==88 ||
            (rig.extension==DEPLOY && (level.getGameTime()+pos.hashCode())%60==0))) {
            if(rig.foundation.scan((ServerLevel)level,rig)) rig.sync();
        }
        rig.contacts.update();
        if(rig.faultReported!=rig.broken()) {
            rig.faultReported=rig.broken();
            if(rig.faultReported && rig.pairing!=null) TabletLink.notifyFailure((ServerLevel)level,rig);
            rig.setChanged();
        }
        rig.service.tick((ServerLevel)level,rig);
        rig.light((ServerLevel)level);
    }

    int litLayers(int carriage) {
        int layers=index/(width*width);
        if(seekFrom<0) return layers;
        if(travelTime==0) return seekFrom/(width*width);
        return Math.min(layers,carriage/(width*width)+1);
    }

    private void light(ServerLevel level) {
        // Switch at the end stops of the winches and the travel of the tool.
        int stage=!open || extension<48 ? 0 : extension<88 ? 1 : extension<DEPLOY ? 2 : 3;
        int cell=phase*CUT>=4*cutTicks() ? index : Math.max(0,index-1);
        if(seekFrom>=0) cell=travelTime==0 ? seekFrom : PathPlan.nearest(width,head(0));
        int layer=litLayers(cell);
        boolean refresh=lightStage<0 || (stage>0 && (level.getGameTime()+worldPosition.hashCode())%80==0);
        int tunnel=stage==3 ? side.lightIndex(this) : -1;
        if (stage==lightStage && cell==lightIndex && layer==lightLayer && tunnel==sideLightIndex && !refresh) return;
        var grid=LightGrid.get(level);
        if(stage==3 && lightStage==3 && layer==lightLayer && !refresh)
            grid.follow(level,this,cell);
        else grid.update(level,this,stage,cell,refresh);
        lightStage=stage;
        lightIndex=cell;
        lightLayer=layer;
        sideLightIndex=tunnel;
    }

    private void work(ServerLevel level) {
        boolean useWear=!tier.creative() && TitanSettings.wear(level);
        if(wearOn!=useWear) {
            wearOn=useWear;
            if(!wearOn) resumeAfterRepair=false;
            if(!wearOn && state==State.BROKEN) state=open ? State.READY : State.CLOSED;
            sync();
        }
        if(sortPending) {
            if(has(Upgrade.SEPARATOR)) Separator.sort(items);
            sortPending=false;
        }
        // Spread adjacent machines over eight ticks. A known empty store needs no polling.
        if (checkExport && ((level.getGameTime()+worldPosition.hashCode())&7)==0) export(level);
        if(open && extension<DEPLOY && !clearance.check(level,this)) return;
        if (extension != (open ? DEPLOY : 0)) {
            extension += open ? 1 : -1;
            setChanged();
            if (extension==1 || extension==40 || extension==88 || extension==122 || extension==DEPLOY) {
                sync();
            }
            if (extension==0) change(State.CLOSED);
            return;
        }
        if (!open) { change(State.CLOSED); return; }
        if (broken()) {
            if (running || state!=State.BROKEN) stop(State.BROKEN);
            return;
        }
        if (!running) {
            if (state==State.OPENING || state==State.CUTTING || state==State.SEEKING) change(State.READY);
            return;
        }
        if(state==State.BLOCKED && !pathCleared(level)) return;
        int drained=0;
        if(has(Upgrade.PUMP)) {
            if(pump==null) pump=new DrainPump(this);
            drained=pump.sweep(level,this);
            if(isRemoved() || !running || state==State.BLOCKED || !has(Upgrade.PUMP)) return;
        }
        if ((state==State.FULL || state==State.CHUNK || state==State.EMPTY && lava==0) && level.getGameTime()%10!=0) return;
        BlockPos p;
        BlockState s;
        for(int checked=1;;checked++) {
            p=target();
            if (level.isOutsideBuildHeight(p) || !level.getWorldBorder().isWithinBounds(p)
                || (!dig().getAxis().isVertical() && index>=width*width*LIMIT)) {
                finishPrimary(State.END);
                return;
            }
            if (!level.hasChunkAt(p)) { change(State.CHUNK); return; }
            s=level.getBlockState(p);
            if(!passable(s)) break;
            if(has(Upgrade.PUMP) && DrainPump.liquid(s)) {
                if(!drain(level,p,s)) return;
                pump.atDrill(index);
                drained++;
            }
            if(checked==1 && !tier.creative() && !has(Upgrade.PUMP) && fuel<=0 && lava==0
                && burn(items.getStackInSlot(0))<=0) {
                change(State.EMPTY);
                return;
            }
            if(checked==1) retarget();
            index++;
            if(checked==SEARCH_BUDGET || drained==DrainPump.BUDGET) {
                state=State.SEEKING;
                sync();
                return;
            }
        }
        if(s.is(Blocks.BEDROCK)) { finishPrimary(State.BEDROCK); return; }
        if(s.hasBlockEntity() || s.getDestroySpeed(level,p)<0 || s.is(Blocks.NETHER_PORTAL)
            || s.is(Blocks.END_PORTAL_FRAME)) { waitForObstacle(p,s); return; }
        if(phase>0 && measuredState!=null && !s.is(measuredState.getBlock())) retarget();
        if(s!=measuredState || s.getBlock().hasDynamicShape()) {
            measuredState=s;
            float inset=measureFace(s,p);
            if(inset!=contactInset) {
                contactInset=inset;
                sync();
            }
        }
        if(seekFrom>=0 && travelTime==0) {
            travelTime=tier.travelTicks(PathPlan.approachTicks(width,seekFrom,index));
            state=State.SEEKING;
            sync();
            return;
        }
        // Recheck the destination before every step of a long approach.
        if(travelTick<travelTime) {
            travelTick++;
            change(State.SEEKING);
            setChanged();
            return;
        }
        if (!ensureFuel()) { change(State.EMPTY); return; }
        int duration=cutTicks();
        if (phase<duration) {
            change(State.CUTTING);
            phase++;
            setChanged();
            if (phase<duration) return;
        }
        var failure=cut(level,p,s);
        if(failure!=null) {
            if(!isRemoved() && running) {
                if(failure==State.FULL) change(failure);
                else waitForObstacle(p,s);
            }
            return;
        }
        if(has(Upgrade.TURBINE)) speedCredit+=duration*13-tier.ticks*10;
        previousInset=contactInset;
        contactInset=0;
        measuredState=null;
        seekFrom=-1;
        phase=travelTime=travelTick=0;
        index++;
        if(broken()) { stop(State.BROKEN); return; }
        BlockPos next=target();
        state=level.hasChunkAt(next) && !passable(level.getBlockState(next)) ? State.CUTTING : State.SEEKING;
        sync();
    }

    private void finishPrimary(State reason) {
        if(has(Upgrade.SIDE_DRILL) && side.room(this) && !side.halted()) change(reason);
        else stop(reason);
    }

    boolean ensureFuel() { return tier.creative() || fuel>0 || refuel(); }

    private ItemStack drillTool() {
        var tool=new ItemStack(Items.DIAMOND_PICKAXE);
        if(has(Upgrade.FORTUNE)) tool.enchant(Enchantments.BLOCK_FORTUNE,3);
        else if(has(Upgrade.SILK)) tool.enchant(Enchantments.SILK_TOUCH,1);
        return tool;
    }

    State cut(ServerLevel level,BlockPos p,BlockState s) {
        var actor=FakePlayerFactory.getMinecraft(level);
        var drops=Block.getDrops(s,level,p,null,actor,drillTool());
        var failure=removeMaterial(level,p,s,actor,drops,false);
        if(failure!=null) return failure;
        fuel=Math.max(0,fuel-cutCost());
        if(has(Upgrade.ECONOMIZER) && (tier.cost*3)%4!=0) fuelCredit^=1;
        if(wearOn) {
            if(has(Upgrade.ARMOR)) {
                wearDebt+=3;
                if(wearDebt>=5) { wear++; wearDebt-=5; }
            } else wear++;
        }
        ModEffects.destroy(level,p,s);
        var debris=s.is(Tags.Blocks.ORES) || s.getSoundType()==SoundType.METAL
            ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CRIT;
        level.sendParticles(debris,p.getX()+.5,p.getY()+.5,p.getZ()+.5,7,.24,.24,.24,.13);
        return null;
    }

    void noteSpill(BlockPos pos) {
        if(open && extension==DEPLOY && has(Upgrade.PUMP)) {
            if(pump==null) pump=new DrainPump(this);
            pump.prioritize(pos);
        }
    }

    boolean drain(ServerLevel level,BlockPos pos,BlockState state) {
        var failure=removeMaterial(level,pos,state,FakePlayerFactory.getMinecraft(level),List.of(),false);
        if(failure!=null) {
            if(!isRemoved() && running) waitForObstacle(pos,state);
            return false;
        }
        if(!tier.creative() && lava<LAVA_LIMIT && state.is(Blocks.LAVA) && state.getFluidState().isSource()) {
            lava++;
            tankChanged=true;
        }
        return running && has(Upgrade.PUMP);
    }

    private static boolean passable(BlockState s) {
        return s.isAir() || s.is(Titan.LIGHT.get()) || s.getBlock() instanceof LiquidBlock;
    }

    private void retarget() {
        if(travelTime>0 || phase*CUT>=4*cutTicks()) {
            // A player may remove the destination while the head is still crossing a gap.
            // Continue from the nearest cell to the moving head, not the missing block.
            var pose=head(0);
            previousInset=Math.max(0,-pose.lift());
            seekFrom=Math.max(0,Math.min(index,PathPlan.nearest(width,pose)));
        } else if(seekFrom<0) seekFrom=Math.max(0,index-1);
        measuredState=null;
        contactInset=0;
        phase=travelTick=travelTime=0;
    }

    private void waitForObstacle(BlockPos pos,BlockState block) {
        // Keep the operator's run request and the exact position (which can be a
        // blocked pump inlet behind the drill). Neither the head nor the pump moves.
        obstruction=pos.immutable();
        watchedBlock=block.getBlock();
        watchTicks=0;
        state=State.BLOCKED;
        sync();
    }

    private void forgetObstacle() {
        obstruction=null;
        watchedBlock=null;
        watchTicks=0;
    }

    private boolean pathCleared(ServerLevel level) {
        if(++watchTicks<10) return false;
        watchTicks=0;
        if(obstruction==null) return false;
        var chunk=level.getChunkSource().getChunkNow(obstruction.getX()>>4,obstruction.getZ()>>4);
        // State changes within a protected block (e.g. flowing water) must not
        // trigger another BreakEvent. A new material goes through normal checks.
        boolean pumpRemoved=watchedBlock instanceof LiquidBlock && !has(Upgrade.PUMP);
        if(!pumpRemoved && (chunk==null || chunk.getBlockState(obstruction).is(watchedBlock))) return false;
        if(phase>0 && obstruction.equals(target())) retarget();
        forgetObstacle();
        state=State.READY;
        return true;
    }

    private void stop(State reason) {
        if(state==State.BLOCKED) forgetObstacle();
        if(side.cutting()) side.pause();
        resumeAfterRepair=reason==State.BROKEN && running;
        running=false;
        phase=0;
        state=reason;
        sync();
    }

    public static int burn(ItemStack stack) {
        return ForgeHooks.getBurnTime(stack,RecipeType.SMELTING);
    }

    private boolean refuel() {
        if(lava>0) {
            int ticks=burn(new ItemStack(Items.LAVA_BUCKET));
            if(ticks>0) {
                lava--;
                fuel=capacity=ticks;
                sync();
                return true;
            }
        }
        ItemStack stack=items.getStackInSlot(0);
        int ticks=burn(stack);
        if (ticks<=0) return false;
        ItemStack remainder=stack.getCraftingRemainingItem();
        if (!remainder.isEmpty() && stack.getCount()>1) return false;
        items.extractItem(0,1,false);
        if (!remainder.isEmpty()) items.setStackInSlot(0,remainder);
        fuel=capacity=ticks;
        sync();
        return true;
    }

    public boolean waitingForRoom() {
        return open && extension<DEPLOY && (state==State.CLEARING || state==State.OBSTRUCTED ||
            state==State.CHUNK || state==State.FULL);
    }
    void deploymentState(State next,BlockPos pos) {
        if(state==next && java.util.Objects.equals(obstruction,pos)) return;
        obstruction=pos;
        state=next;
        sync();
    }
    State clearForFrame(ServerLevel level,BlockPos p,BlockState s) {
        var actor=FakePlayerFactory.getMinecraft(level);
        var drops=Block.getDrops(s,level,p,null,actor,s.is(Tags.Blocks.ORES) ? drillTool() : new ItemStack(Items.IRON_PICKAXE));
        return removeMaterial(level,p,s,actor,drops,true);
    }
    /** Both the drill and the outriggers respect the same protection and inventory transaction. */
    private State removeMaterial(ServerLevel level,BlockPos p,BlockState s,Player actor,List<ItemStack> drops,boolean deploying) {
        State blocked=deploying ? State.OBSTRUCTED : State.BLOCKED;
        if(output==null) output=new DropPlan(items);
        if(!output.prepare(drops)) return State.FULL;
        try {
            boolean denied=MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level,p,s,actor));
            if(isRemoved() || !open || !deploying && !running || denied || level.getBlockState(p)!=s) return blocked;
            if(!output.recheck(drops)) return State.FULL;
            var fluid=s.getFluidState();
            boolean drain=!deploying && has(Upgrade.PUMP) && (fluid.getType().isSame(Fluids.WATER)
                || fluid.getType().isSame(Fluids.LAVA));
            // A waterlogged solid still takes the normal cut, storage and fuel transaction.
            if(!drain && s.getBlock() instanceof LiquidBlock) return blocked;
            var replacement=drain ? Blocks.AIR.defaultBlockState() : fluid.createLegacyBlock();
            if(!level.setBlock(p,replacement,Block.UPDATE_ALL)) return blocked;
            // Neighbor updates may have filled or removed the rig after the block was mined.
            if(isRemoved() || !output.recheck(drops)) {
                for(var drop:drops) Block.popResource(level,worldPosition,drop);
            } else output.commit();
            return isRemoved() ? blocked : null;
        } finally {
            output.clear();
        }
    }

    private void export(ServerLevel world) {
        int slot=1;
        while (slot<items.getSlots() && items.getStackInSlot(slot).isEmpty()) slot++;
        if (slot==items.getSlots()) { checkExport=false; return; }
        for (Direction side:SIDES) {
            BlockPos dest=worldPosition.relative(side);
            if (!world.hasChunkAt(dest)) continue;
            BlockEntity other=world.getBlockEntity(dest);
            if (other==null || other instanceof Rig) continue;
            IItemHandler receiver=other.getCapability(ForgeCapabilities.ITEM_HANDLER,side.getOpposite()).orElse(null);
            if (receiver==null) continue;
            // Only reuse a rejection for this receiver and this pass. Counts and tags matter.
            ItemStack rejected=ItemStack.EMPTY;
            for (int i=slot;i<items.getSlots();i++) {
                ItemStack stack=items.getStackInSlot(i);
                if (stack.isEmpty()) continue;
                if (stack.getCount()==rejected.getCount() && ItemHandlerHelper.canItemStacksStack(stack,rejected)) continue;
                ItemStack rest=ItemHandlerHelper.insertItemStacked(receiver,stack.copy(),false);
                if (rest.getCount()<stack.getCount()) {
                    items.setStackInSlot(i,rest);
                    return;
                }
                rejected=stack;
            }
        }
    }

    private LazyOptional<IItemHandler> automation = LazyOptional.of(Ports::new);
    private final class Ports implements IItemHandler {
        public int getSlots() { return items.getSlots(); }
        public ItemStack getStackInSlot(int i) { return items.getStackInSlot(i); }
        public int getSlotLimit(int i) { return items.getSlotLimit(i); }
        public boolean isItemValid(int i, ItemStack stack) { return !tier.creative() && i==0 && burn(stack)>0; }
        public ItemStack insertItem(int i, ItemStack stack, boolean simulate) {
            return isItemValid(i,stack) ? items.insertItem(i,stack,simulate) : stack;
        }
        public ItemStack extractItem(int i, int amount, boolean simulate) {
            if (i==0 && burn(items.getStackInSlot(i))>0) return ItemStack.EMPTY;
            return items.extractItem(i,amount,simulate);
        }
    }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction face) {
        return cap==ForgeCapabilities.ITEM_HANDLER ? automation.cast() : super.getCapability(cap,face);
    }
    @Override public void invalidateCaps() { super.invalidateCaps(); automation.invalidate(); }
    @Override public void setRemoved() {
        clearance.reset(this);
        contacts.release();
        if(level instanceof ServerLevel server) service.cancel(server);
        super.setRemoved();
    }
    @Override public void onChunkUnloaded() {
        clearance.reset(this);
        contacts.release();
        if(level instanceof ServerLevel server) service.cancel(server);
        super.onChunkUnloaded();
    }
    @Override public void reviveCaps() { super.reviveCaps(); automation=LazyOptional.of(Ports::new); }

    private void change(State next) {
        if (next!=state) { state=next; sync(); }
    }

    void sync() {
        tankChanged=false;
        setChanged();
        if (level!=null && !level.isClientSide)
            level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
    }

    @Override public CompoundTag getUpdateTag() {
        var n = new CompoundTag();
        n.putInt("UpgradeMask",upgradeMask);
        side.save(n);
        if(upgrades.getSlots()>tier.modules) n.putBoolean("LegacySocket",true);
        n.putInt("SpeedCredit",speedCredit);
        n.putInt("FuelCredit",fuelCredit);
        n.putInt("Width",width);
        n.putInt("Wear",wear);
        n.putBoolean("WearOn",wearOn);
        n.putBoolean("Servicing",inService);
        n.putInt("Index",index);
        n.putInt("Extension",extension);
        foundation.save(n);
        if(obstruction!=null) n.putLong("Obstruction",obstruction.asLong());
        n.putInt("Phase",phase);
        if(previousInset>0) n.putFloat("PreviousInset",previousInset);
        if(contactInset>0) n.putFloat("ContactInset",contactInset);
        if(seekFrom>=0) {
            n.putInt("SeekFrom",seekFrom);
            n.putInt("TravelTime",travelTime);
            n.putInt("TravelTick",travelTick);
        }
        n.putInt("Fuel",fuel);
        if(lava>0) n.putInt("LavaBuckets",lava);
        n.putInt("Capacity",capacity);
        n.putBoolean("Open",open);
        n.putBoolean("Running",running);
        n.putInt("State",state.ordinal());
        return n;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
    @Override protected void saveAdditional(CompoundTag n) {
        super.saveAdditional(n);
        n.merge(getUpdateTag());
        n.remove("Servicing");
        n.putBoolean("ResumeAfterRepair",resumeAfterRepair);
        if(watchedBlock!=null) n.putString("WatchedBlock",BuiltInRegistries.BLOCK.getKey(watchedBlock).toString());
        if(phase>0 && measuredState!=null) n.put("CutState",NbtUtils.writeBlockState(measuredState));
        if(pairing!=null) n.putUUID("TabletPairing",pairing);
        n.putBoolean("FaultReported",faultReported);
        if(!payment.getStackInSlot(0).isEmpty())
            n.put("Payment",payment.getStackInSlot(0).save(new CompoundTag()));
        n.put("Items",items.serializeNBT());
        n.put("Upgrades",upgrades.serializeNBT());
        n.putInt("WearDebt",wearDebt);
    }
    @Override public void load(CompoundTag n) {
        super.load(n);
        if (!n.contains("Width")) return;
        if(n.contains("Items")) clearance.reset(this);
        pump=null;
        width=n.getInt("Width");
        if (!tier.allows(width)) width=tier.width;
        wear=Math.min(tier.life,Math.max(0,n.getInt("Wear")));
        wearOn=!tier.creative() && (!n.contains("WearOn") || n.getBoolean("WearOn"));
        inService=n.getBoolean("Servicing");
        resumeAfterRepair=n.getBoolean("ResumeAfterRepair");
        index=Math.max(0,n.getInt("Index"));
        extension=Math.min(DEPLOY,Math.max(0,n.getInt("Extension")));
        foundation.load(n);
        obstruction=n.contains("Obstruction") ? BlockPos.of(n.getLong("Obstruction")) : null;
        if(n.contains("Items")) {
            pairing=n.hasUUID("TabletPairing") ? n.getUUID("TabletPairing") : null;
            faultReported=n.getBoolean("FaultReported");
            upgrades.deserializeNBT(n.getCompound("Upgrades"));
            upgradeMask=upgrades.mask();
            sortPending=has(Upgrade.SEPARATOR);
            wearDebt=Math.floorMod(n.getInt("WearDebt"),5);
        } else {
            upgrades.clientSize(n.getBoolean("LegacySocket"));
            upgradeMask=n.getInt("UpgradeMask");
        }
        speedCredit=Math.floorMod(n.getInt("SpeedCredit"),13);
        side.load(n,this);
        fuelCredit=n.getInt("FuelCredit")&1;
        phase=Math.min(cutTicks(),Math.max(0,n.getInt("Phase")));
        measuredState=n.contains("CutState")
            ? NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),n.getCompound("CutState")) : null;
        previousInset=Math.min(1,Math.max(0,n.getFloat("PreviousInset")));
        contactInset=Math.min(1,Math.max(0,n.getFloat("ContactInset")));
        seekFrom=n.contains("SeekFrom") ? Math.max(0,Math.min(index,n.getInt("SeekFrom"))) : -1;
        travelTime=seekFrom<0 ? 0 : Math.max(0,n.getInt("TravelTime"));
        travelTick=Math.min(travelTime,Math.max(0,n.getInt("TravelTick")));
        fuel=n.getInt("Fuel");
        restoreLava(n.getInt("LavaBuckets"));
        capacity=n.getInt("Capacity");
        open=n.getBoolean("Open");
        running=n.getBoolean("Running");
        state=State.values()[Math.floorMod(n.getInt("State"),State.values().length)];
        if (n.contains("Items")) {
            watchTicks=0;
            var id=ResourceLocation.tryParse(n.getString("WatchedBlock"));
            watchedBlock=id==null ? null : BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
            // Older saves used BLOCKED as a permanent stop. Never grant a new run request on load.
            if(state==State.BLOCKED && (watchedBlock==null || obstruction==null)) running=false;
            var saved=ItemStack.of(n.getCompound("Payment"));
            payment.setStackInSlot(0,payment.isItemValid(0,saved) ? saved : ItemStack.EMPTY);
            var inventory=n.getCompound("Items").copy();
            inventory.putInt("Size",tier.slots+1);
            items.deserializeNBT(inventory);
        }
    }
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new Panel(id,inv,this);
    }
    @Override public AABB getRenderBoundingBox() {
        int depth=index/(width*width)+1;
        for(int corner=0;corner<4;corner++) depth=Math.max(depth,foundation.span(corner));
        var bounds=new AABB(worldPosition,local(0,width+1,depth)).inflate(width/2+5);
        if(side.top()>0) bounds=bounds.minmax(new AABB(side.target(this)).inflate(width+2));
        return bounds;
    }
}
