package dev.titan;

import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static dev.titan.RepairTests.*;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public final class TreatTests {
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;

    private static Player offer(GameTestHelper h,Villager v,boolean creative) {
        var p=h.makeMockSurvivalPlayer();
        p.moveTo(v.position().add(0,0,1.5));
        p.getAbilities().instabuild=creative;
        p.setItemInHand(HAND,new ItemStack(Titan.BEER.get()));
        h.assertTrue(p.interactOn(v,HAND).consumesAction(),"beer click passed through to drinking");
        return p;
    }

    private static GameTestSequence working(GameTestHelper h,Rig r,Villager v) {
        return h.startSequence().thenWaitUntil(()->h.assertTrue(r.inService() &&
            r.getBlockPos().equals(Mechanic.destination(v)) && Mechanic.swing(v,0)>=20,"no active repair"));
    }

    private static void atDawn(GameTestHelper h,Runnable check) {
        // Do not let another test tick with a modified daylight clock.
        var level=h.getLevel();
        long now=level.getDayTime();
        try {
            level.setDayTime((Math.floorDiv(now,24000L)+1)*24000L);
            check.run();
        } finally { level.setDayTime(now); }
    }

    @GameTest(template="empty",batch="titan_treats",setupTicks=10,timeoutTicks=230)
    public static void luckyTreatDoublesRemainingWorkOnly(GameTestHelper h) {
        var r=shop(h,2);
        var v=crew(h,6,6);
        working(h,r,v).thenExecute(()->{
            v.getRandom().setSeed(0L); // first nextBoolean is true
            h.assertTrue(!offer(h,v,false).getMainHandItem().is(Titan.BEER.get()),"beer not accepted");
            h.assertTrue(offer(h,v,false).getMainHandItem().is(Titan.BEER.get()),"second player paid too");
            atDawn(h,()->h.assertTrue(offer(h,v,false).getMainHandItem().is(Titan.BEER.get()),
                "second beer accepted on the same repair across dawn"));
        }).thenIdle(18).thenExecute(()->{
            h.assertTrue(r.broken() && money(r)==2,"instant repair or premature charge");
            h.assertTrue(Mechanic.swing(v,0)>=55,"hammer did not accelerate");
        }).thenIdle(7).thenExecute(()->{
            h.assertTrue(r.remaining()==r.tier.life/4 && money(r)==2,"lucky repair was late or charged");
            r.restoreWear(r.tier.life);
        }).thenWaitUntil(()->h.assertTrue(r.inService(),"no second repair")).thenExecute(()->{
            h.assertTrue(offer(h,v,false).getMainHandItem().is(Titan.BEER.get()),"accepted a second beer today");
        }).thenWaitUntil(()->h.assertTrue(!r.broken(),"second repair stalled")).thenExecute(()->{
            h.assertTrue(money(r)==1,"free repair carried over");
        }).thenSucceed();
    }

    @GameTest(template="empty",batch="titan_treats",setupTicks=10,timeoutTicks=260)
    public static void unluckyTreatPersistsUntilDawn(GameTestHelper h) {
        var r=shop(h,2);
        var v=crew(h,6,6);
        working(h,r,v).thenExecute(()->{
            v.getRandom().setSeed(4096L); // first nextBoolean is false
            h.assertTrue(!offer(h,v,false).getMainHandItem().is(Titan.BEER.get()),"normal-price beer not taken");
            var reloaded=EntityType.VILLAGER.create(h.getLevel());
            reloaded.load(v.saveWithoutId(new CompoundTag()));
            h.assertTrue(Mechanic.treatedToday(reloaded),"daily limit lost on reload");
            h.assertTrue(offer(h,reloaded,false).getMainHandItem().is(Titan.BEER.get()),"repeat beer taken on reload");
        }).thenIdle(35).thenExecute(()->{
            h.assertTrue(r.broken() && money(r)==2,"unlucky offer accelerated or charged early");
        }).thenWaitUntil(()->h.assertTrue(!r.broken(),"full-price repair stalled")).thenExecute(()->{
            h.assertTrue(money(r)==1,"normal price not charged");
            r.restoreWear(r.tier.life);
        }).thenWaitUntil(()->h.assertTrue(r.inService(),"no second repair")).thenExecute(()->{
            h.assertTrue(offer(h,v,false).getMainHandItem().is(Titan.BEER.get()),"unlucky drink allowed a retry");
            atDawn(h,()->{
                h.assertTrue(!Mechanic.treatedToday(v),"did not reset at dawn");
                h.assertTrue(!offer(h,v,false).getMainHandItem().is(Titan.BEER.get()),"next-day beer refused");
                h.assertTrue(Mechanic.treatedToday(v),"next-day beer did not set a new limit");
            });
        }).thenSucceed();
    }

    @GameTest(template="empty",batch="titan_treats",setupTicks=10,timeoutTicks=200)
    public static void winningTreatStillNeedsEscrow(GameTestHelper h) {
        var r=shop(h,1);
        var v=crew(h,6,6);
        h.assertTrue(offer(h,v,false).getMainHandItem().is(Titan.BEER.get()),"idle mechanic accepted beer");
        working(h,r,v).thenExecute(()->{
            v.getRandom().setSeed(0L);
            h.assertTrue(offer(h,v,true).getMainHandItem().is(Titan.BEER.get()),"creative beer consumed");
            h.assertTrue(Mechanic.treatedToday(v),"creative beer bypassed daily limit");
            h.assertTrue(r.payment.extractItem(0,1,false).getCount()==1,"escrow charged early");
        }).thenIdle(70).thenExecute(()->{
            h.assertTrue(r.broken() && !r.inService(),"finished after emerald withdrawal");
        }).thenSucceed();
    }
}
