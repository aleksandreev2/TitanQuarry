package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public final class RepairTests {
    static final BlockPos CORE=new BlockPos(6,2,5);
    static Rig shop(GameTestHelper h,int count) {
        // At the edge of the spawn area, villagers saved by an earlier run can
        // load after the structure reset. Allow chunks to tick before setup and
        // clear only old mechanics inside this fixture, before spawning its crew.
        var room=new AABB(h.absolutePos(new BlockPos(1,0,1)),h.absolutePos(new BlockPos(12,6,12)));
        h.getLevel().getEntitiesOfClass(Villager.class,room,Mechanic::trained).forEach(Villager::discard);
        for(int x=1;x<=11;x++) for(int z=1;z<=11;z++) {
            h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            if(x==1 || z==1 || x==11 || z==11) {
                h.setBlock(new BlockPos(x,2,z),Blocks.STONE);
                h.setBlock(new BlockPos(x,3,z),Blocks.STONE);
            }
        }
        h.setBlock(CORE,Titan.CORE.get());
        Rig r=(Rig)h.getBlockEntity(CORE);
        r.extension=Rig.DEPLOY;
        r.restoreWear(r.tier.life);
        var tag=r.saveWithoutMetadata();
        tag.put("Payment",new ItemStack(Items.EMERALD,count).save(new CompoundTag()));
        r.load(tag);
        return r;
    }
    static Villager crew(GameTestHelper h,int x,int z) {
        Villager v=h.spawn(EntityType.VILLAGER,new BlockPos(x,2,z));
        v.setAge(0);
        Mechanic.mark(v);
        return v;
    }
    static int money(Rig r) {
        return ItemStack.of(r.saveWithoutMetadata().getCompound("Payment")).getCount();
    }
    // Villagers in a neighbouring shop must never take this shop's job.
    // The empty fixture is 27 x 9 x 27, plus the GameTest runner's spacing.
    private static GameTestSequence duringRepair(GameTestHelper h,Rig r,Villager v) {
        return h.startSequence().thenWaitUntil(()->h.assertTrue(
            r.inService() && r.broken() && r.getBlockPos().equals(Mechanic.destination(v))
                && Mechanic.swing(v,0)>=20,"expected this worker to be hammering at this quarry"));
    }

    @GameTest(template="empty",setupTicks=10,timeoutTicks=300)
    public static void walkThenChargeOnce(GameTestHelper h) {
        Rig r=shop(h,3);
        Villager v=crew(h,2,10);
        h.runAfterDelay(45,()->{
            h.assertTrue(r.broken() && money(r)==3,"charged before four strikes or lost payment in save");
        });
        duringRepair(h,r,v).thenExecute(()->{
            h.assertTrue(v.distanceToSqr(r.getBlockPos().getCenter())<4,"worker hammering at range");
            h.assertTrue(money(r)==3,"charged while hammering");
        }).thenWaitUntil(()->h.assertTrue(!r.broken(),"mechanic failed to finish repair")).thenExecute(()->{
            h.assertTrue(v.distanceToSqr(r.getBlockPos().getCenter())<4,"repair performed at range");
            h.assertTrue(r.remaining()==r.tier.life/4 && money(r)==2,"incorrect price or repair");
            h.assertTrue(!r.running,"idle machine started without authorization");
        }).thenSucceed();
    }
    @GameTest(template="empty",setupTicks=10,timeoutTicks=260)
    public static void brokenDuringWorkRestartsAfterService(GameTestHelper h) {
        Rig r=shop(h,2);
        r.restoreWear(r.tier.life-1);
        r.fuel=150;
        h.setBlock(CORE.offset(-4,-1,-1),Blocks.STONE);
        h.setBlock(CORE.offset(-3,-1,-1),Blocks.STONE);
        h.setBlock(CORE.offset(-2,-1,-1),Blocks.BEDROCK);
        r.command(0);
        crew(h,6,7);
        h.succeedWhen(()->{
            h.assertTrue(r.index==2 && r.state==Rig.State.BEDROCK,"repair did not resume work and stop on bedrock");
            h.assertTrue(money(r)==1 && r.fuel==50 && r.remaining()==2047,"wrong payment, fuel or wear after resume");
        });
    }
    @GameTest(template="empty",setupTicks=10,timeoutTicks=185)
    public static void withdrawingEscrowCancelsWhileHammering(GameTestHelper h) {
        Rig r=shop(h,3);
        var v=crew(h,6,6);
        duringRepair(h,r,v).thenExecute(()->{
            var cash=r.payment.extractItem(0,64,false);
            h.assertTrue(cash.is(Items.EMERALD) && cash.getCount()==3,"charged early");
        }).thenIdle(91).thenExecute(()->{
            h.assertTrue(r.broken() && !r.inService() && Mechanic.destination(v)==null,"repair continued without payment");
        }).thenSucceed();
    }
    @GameTest(template="empty",setupTicks=10,timeoutTicks=180)
    public static void manualRepairPreventsCharge(GameTestHelper h) {
        Rig r=shop(h,2);
        var v=crew(h,6,6);
        duringRepair(h,r,v).thenExecute(()->{
            r.restoreWear(r.tier.life/2);
        }).thenIdle(63).thenExecute(()->{
            h.assertTrue(!r.inService() && money(r)==2 && r.remaining()==r.tier.life/2,
                "double charged or overwrote manual repair");
        }).thenSucceed();
    }
    @GameTest(template="empty")
    public static void motionIsLocalToEntityInstance(GameTestHelper h) {
        var actual=crew(h,6,6);
        var mirror=EntityType.VILLAGER.create(h.getLevel());
        mirror.setId(actual.getId());
        Mechanic.motion(actual,CORE,12,2);
        Mechanic.motion(mirror,CORE,10,2);
        Mechanic.motion(mirror,CORE,-1,2);
        h.assertTrue(Mechanic.swing(actual,0)==12,"one side cancelled the other side's hammer stroke");
        Mechanic.motion(actual,CORE,-1,2);
        h.succeed();
    }
    @GameTest(template="empty",setupTicks=10,timeoutTicks=180)
    public static void interruptedWorkerCannotCharge(GameTestHelper h) {
        Rig r=shop(h,2);
        var v=crew(h,6,6);
        duringRepair(h,r,v).thenExecute(()->{
            v.setNoAi(true);
        }).thenIdle(62).thenExecute(()->{
            h.assertTrue(!r.inService() && money(r)==2 && r.broken() && Mechanic.destination(v)==null,
                "interrupted worker finished a repair");
        }).thenSucceed();
    }
    @GameTest(template="empty",setupTicks=10,timeoutTicks=300)
    public static void twoMechanicsOnePayment(GameTestHelper h) {
        Rig r=shop(h,4);
        var a=crew(h,6,6);
        var b=crew(h,6,4);
        h.onEachTick(()->{
            boolean first=RepairCall.reserved(a),second=RepairCall.reserved(b);
            h.assertTrue(!(first && second),"both mechanics reserved at once");
            if(r.inService()) h.assertTrue(first || second,"repair without a reserved mechanic");
            if(r.broken()) h.assertTrue(money(r)==4,"charged before completing a repair");
        });
        // A bump can interrupt the first attempt. Start the duplicate-charge watch at settlement.
        h.startSequence().thenWaitUntil(()->h.assertTrue(r.inService(),"no repair started")).thenExecute(()->{
            h.assertTrue(r.getBlockPos().equals(Mechanic.destination(a)) != r.getBlockPos().equals(Mechanic.destination(b)),
                "expected exactly one mechanic hammering at this quarry");
        }).thenWaitUntil(()->h.assertTrue(!r.broken(),"repair started but never finished")).thenExecute(()->{
            h.assertTrue(money(r)==3,"expected exactly one emerald charged at completion");
            h.assertTrue(r.remaining()==r.tier.life/4,"expected one quarter of durability restored");
        }).thenIdle(90).thenExecute(()->{
            h.assertTrue(money(r)==3,"second payment after the repair");
            h.assertTrue(r.remaining()==r.tier.life/4,"second repair after the first completed");
        }).thenSucceed();
    }
    @GameTest(template="empty",setupTicks=10,timeoutTicks=185)
    public static void noFreeOrRemoteRepair(GameTestHelper h) {
        Rig r=shop(h,0);
        r.items.setStackInSlot(1,new ItemStack(Items.EMERALD,4));
        crew(h,6,6);
        h.runAfterDelay(130,()->{
            h.assertTrue(r.broken() && r.items.getStackInSlot(1).getCount()==4,"spent emeralds from output or worked for free");
            h.succeed();
        });
    }
    @GameTest(template="empty",setupTicks=10,timeoutTicks=190)
    public static void noServiceAcrossWalls(GameTestHelper h) {
        Rig r=shop(h,2);
        for (int x=5;x<=7;x++) for(int z=4;z<=6;z++)
            if(x!=6 || z!=5) for(int y=2;y<5;y++) h.setBlock(new BlockPos(x,y,z),Blocks.STONE);
        crew(h,6,7);
        h.runAfterDelay(155,()->{
            h.assertTrue(r.broken() && money(r)==2,"charged through a wall");
            h.succeed();
        });
    }
}
