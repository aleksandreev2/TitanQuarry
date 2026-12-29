package dev.titan;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;

/** Dimension-local ownership survives chunk unloads. A beam may be shared by several rigs. */
final class LightGrid extends SavedData {
    private static final int FLAGS=Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private final Map<BlockPos,Set<BlockPos>> rigs=new HashMap<>();
    // One packed position per lit voxel, independent of the number of owners.
    // Rebuilt from the existing save format, never persisted as a second source of truth.
    private final Long2IntOpenHashMap owners=new Long2IntOpenHashMap();

    static LightGrid get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(LightGrid::load,LightGrid::new,"titan_lighting");
    }

    boolean claimed(BlockPos p) { return owners.containsKey(p.asLong()); }

    private void claim(BlockPos p) { owners.addTo(p.asLong(),1); }

    private void unclaim(ServerLevel level,BlockPos p) {
        long key=p.asLong();
        if(owners.addTo(key,-1)==1) {
            owners.remove(key);
            clear(level,p);
        }
    }

    static void clear(ServerLevel level,BlockPos p) {
        if (level.hasChunkAt(p) && level.getBlockState(p).is(Titan.LIGHT.get()))
            level.setBlock(p,Blocks.AIR.defaultBlockState(),FLAGS);
    }

    void release(ServerLevel level,BlockPos owner) {
        var old=rigs.remove(owner);
        if (old==null) return;
        setDirty();
        for (var p:old) unclaim(level,p);
    }

    private static BlockPos carriage(Rig rig,int index) {
        var head=PathPlan.cell(rig.width,index);
        int x=Math.max(1-rig.width/2,Math.min((rig.width-1)/2-1,head.x()));
        int row=Math.max(1,Math.min(rig.width,head.forward()+(rig.dig().getAxis().isHorizontal() ? 1 : -1)));
        return rig.local(x,row,head.depth()-3);
    }

    private static boolean install(ServerLevel level,BlockPos p) {
        if(level.isOutsideBuildHeight(p) || !level.getWorldBorder().isWithinBounds(p) || !level.hasChunkAt(p))
            return false;
        var state=level.getBlockState(p);
        return state.is(Titan.LIGHT.get()) || ((state.is(Blocks.AIR) || state.is(Blocks.CAVE_AIR))
            && level.setBlock(p,Titan.LIGHT.get().defaultBlockState(),FLAGS));
    }

    // Each carriage stays clear of stationary lamps and the other carriage.
    void follow(ServerLevel level,Rig rig,int index) {
        rig.mobileLight=move(level,rig.getBlockPos(),rig.mobileLight,carriage(rig,index));
        rig.sideLight=move(level,rig.getBlockPos(),rig.sideLight,rig.side.lamp(rig));
    }

    private BlockPos move(ServerLevel level,BlockPos owner,BlockPos old,BlockPos next) {
        if(Objects.equals(next,old)) return old;
        var owned=rigs.get(owner);
        boolean moved=old!=null && owned!=null && owned.remove(old);
        if(moved) unclaim(level,old);
        if(next!=null && install(level,next)) {
            if(owned==null) {
                owned=new HashSet<>();
                rigs.put(owner,owned);
            }
            if(owned.add(next)) {
                claim(next);
                moved=true;
            }
        } else {
            next=null;
            if(moved && owned.isEmpty()) rigs.remove(owner);
        }
        if(moved) setDirty();
        return next;
    }

    void update(ServerLevel level,Rig rig,int stage,int index,boolean refresh) {
        var owner=rig.getBlockPos();
        rig.mobileLight=null;
        rig.sideLight=null;
        if (stage==0) { release(level,owner); return; }
        var wanted=new HashSet<BlockPos>();
        boolean wall=rig.dig().getAxis().isHorizontal();
        int width=rig.width;
        int depth=Math.min(rig.litLayers(index),wall ? Rig.LIMIT : level.getHeight());
        for (int side:new int[]{-1,1}) {
            int x=side<0 ? -width/2-1 : (width-1)/2+1;
            wanted.add(rig.local(x,wall ? 1 : 0,wall ? 0 : -1));
            if (stage>=2) wanted.add(rig.local(x,width+1+(wall ? 1 : 0),wall ? 0 : -1));
            if (stage<3) continue;
            for (int row:LampLayout.rows(width,wall)) {
                for (int d=1;d<=depth;d+=LampLayout.STEP)
                    wanted.add(rig.local(x-side,row,d));
            }
        }
        var mobile=stage==3 ? carriage(rig,index) : null;
        if (mobile!=null) wanted.add(mobile);
        var sideLamp=stage==3 ? rig.side.lamp(rig) : null;
        if(sideLamp!=null) wanted.add(sideLamp);
        var old=rigs.getOrDefault(owner,Set.of());
        for (var it=wanted.iterator();it.hasNext();) {
            var p=it.next();
            if (old.contains(p) && (!refresh || !level.hasChunkAt(p))) continue;
            if (!install(level,p)) it.remove();
        }
        if(mobile!=null && wanted.contains(mobile)) rig.mobileLight=mobile;
        if(sideLamp!=null && wanted.contains(sideLamp)) rig.sideLight=sideLamp;
        if (old.equals(wanted)) return;
        if(wanted.isEmpty()) rigs.remove(owner);
        else rigs.put(owner,wanted);
        setDirty();
        for (var p:wanted) if (!old.contains(p)) claim(p);
        for (var p:old) if (!wanted.contains(p)) unclaim(level,p);
    }

    @Override public CompoundTag save(CompoundTag tag) {
        var all=new ListTag();
        rigs.forEach((owner,sources)->{
            var entry=new CompoundTag();
            entry.putLong("Core",owner.asLong());
            entry.putLongArray("Lamps",sources.stream().mapToLong(BlockPos::asLong).toArray());
            all.add(entry);
        });
        tag.put("Rigs",all);
        return tag;
    }

    static LightGrid load(CompoundTag tag) {
        var grid=new LightGrid();
        var entries=tag.getList("Rigs",Tag.TAG_COMPOUND);
        for (int i=0;i<entries.size();i++) {
            var entry=entries.getCompound(i);
            var sources=new HashSet<BlockPos>();
            for (long p:entry.getLongArray("Lamps")) sources.add(BlockPos.of(p));
            if(!sources.isEmpty()) grid.rigs.put(BlockPos.of(entry.getLong("Core")),sources);
        }
        for(var sources:grid.rigs.values()) sources.forEach(grid::claim);
        return grid;
    }
}
