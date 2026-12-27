package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public final class MechanicTests {
    private static final InteractionHand MAIN=InteractionHand.MAIN_HAND;
    private static Villager villager(GameTestHelper h) {
        return h.spawnWithNoFreeWill(EntityType.VILLAGER,new BlockPos(5,2,5));
    }

    @GameTest(template="empty")
    public static void hammerTrainsVillagerOnlyOnceEvenAfterReload(GameTestHelper h) {
        var p=h.makeMockSurvivalPlayer();
        var v=villager(h);
        p.setItemInHand(MAIN,new ItemStack(Titan.HAMMER.get()));
        p.interactOn(v,MAIN);
        h.assertTrue(p.getMainHandItem().isEmpty(),"hammer not accepted");
        var restored=EntityType.VILLAGER.create(h.getLevel());
        restored.load(v.saveWithoutId(new CompoundTag()));
        var spare=new ItemStack(Titan.HAMMER.get());
        p.setItemInHand(MAIN,spare);
        p.interactOn(restored,MAIN);
        h.assertTrue(spare.getCount()==1,"second hammer taken after reload");
        p.setItemInHand(MAIN,ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        h.assertTrue(p.interactOn(restored,MAIN).consumesAction(),"conversation unavailable after reload");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void mechanicKeepsExistingTradesAndName(GameTestHelper h) {
        var p=h.makeMockSurvivalPlayer();
        var v=villager(h);
        v.setCustomName(Component.literal("Nik"));
        v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.TOOLSMITH));
        var deal=new MerchantOffer(new ItemStack(Items.DIAMOND),new ItemStack(Items.EMERALD,5),5,3,0);
        v.getOffers().add(deal);
        p.setItemInHand(MAIN,new ItemStack(Titan.HAMMER.get()));
        p.interactOn(v,MAIN);
        h.assertTrue(p.getMainHandItem().isEmpty(),"trades prevented mechanic training");
        h.assertTrue(v.getName().getString().equals("Nik"),"custom name overwritten");
        h.assertTrue(v.getVillagerData().getProfession()==VillagerProfession.TOOLSMITH && v.getOffers().contains(deal),"trade or profession lost");
        p.setItemInHand(MAIN,ItemStack.EMPTY);
        p.interactOn(v,MAIN);
        h.assertTrue(!v.isTrading(),"empty hand skipped the mechanic's dialogue and opened trading");
        p.setItemInHand(MAIN,new ItemStack(Items.EMERALD));
        p.interactOn(v,MAIN);
        h.assertTrue(v.getTradingPlayer()==p,"trade unavailable");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void oldChatCommandRetired(GameTestHelper h) {
        h.assertTrue(h.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild("titan_mechanic")==null,
            "legacy conversation is still accessible from the chat command menu");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void dialogueRequiresTrainedAndNearbyVillager(GameTestHelper h) {
        var p=h.makeMockSurvivalPlayer();
        var v=villager(h);
        p.moveTo(v.position().add(0,0,1.5));
        var ask=MechanicTalk.Topic.DIAGNOSIS;
        h.assertTrue(MechanicTalk.answer(p,v.getId(),ask)==null,"ordinary villager answered");
        p.setItemInHand(MAIN,new ItemStack(Titan.HAMMER.get()));
        p.interactOn(v,MAIN);
        h.assertTrue(MechanicTalk.answer(p,v.getId(),ask)!=null,"topic unavailable");
        var story=MechanicTalk.answer(p,v.getId(),MechanicTalk.Topic.STORY);
        var next=MechanicTalk.answer(p,v.getId(),MechanicTalk.Topic.STORY);
        h.assertTrue(story!=null && next!=null && !story.text().equals(next.text()),"repeated the same story");
        p.moveTo(v.position().add(0,0,10));
        h.assertTrue(MechanicTalk.answer(p,v.getId(),ask)==null,"can speak from too far away");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void conversationStopsWanderingWhileReading(GameTestHelper h) {
        var p=h.makeMockSurvivalPlayer();
        for(int x=1;x<12;x++) for(int z=1;z<12;z++)
            h.setBlock(new BlockPos(x,1,z),net.minecraft.world.level.block.Blocks.STONE);
        var v=h.spawn(EntityType.VILLAGER,new BlockPos(2,2,2));
        v.setAge(0);
        Mechanic.mark(v);
        p.moveTo(v.position().add(0,0,2));
        var origin=v.position();
        h.runAfterDelay(2,()->{
            h.assertTrue(MechanicTalk.answer(p,v.getId(),MechanicTalk.Topic.STORY)!=null,"missing story");
            var far=h.absolutePos(new BlockPos(10,2,2));
            v.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET,
                new net.minecraft.world.entity.ai.memory.WalkTarget(far,.68f,0));
            h.assertTrue(v.getNavigation().moveTo(far.getX()+.5,far.getY(),far.getZ()+.5,.68),"missing test path");
        });
        h.runAfterDelay(32,()->{
            h.assertTrue(v.distanceToSqr(origin)<1.0,"mechanic walks away before the player reads the answer");
            MechanicTalk.answer(p,v.getId(),MechanicTalk.Topic.LEAVE);
            var far=h.absolutePos(new BlockPos(10,2,2));
            v.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET,
                new net.minecraft.world.entity.ai.memory.WalkTarget(far,.68f,0));
            v.getNavigation().moveTo(far.getX()+.5,far.getY(),far.getZ()+.5,.68);
        });
        h.runAfterDelay(58,()->{
            h.assertTrue(v.distanceToSqr(origin)>1.0,"mechanic cannot walk after the dialogue closes");
            h.succeed();
        });
    }

    @GameTest(template="empty")
    public static void workshopTradeNeedsNearbyCustomer(GameTestHelper h) {
        var p=h.makeMockSurvivalPlayer();
        var v=villager(h);
        v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.TOOLSMITH));
        v.getOffers().add(new MerchantOffer(new ItemStack(Items.COAL),new ItemStack(Items.EMERALD),8,1,0));
        Mechanic.mark(v);
        p.moveTo(v.position().add(0,0,9));
        MechanicTalk.answer(p,v.getId(),MechanicTalk.Topic.TRADE);
        h.assertTrue(!v.isTrading(),"remote trade allowed");
        p.moveTo(v.position().add(0,0,2));
        h.assertTrue(MechanicTalk.answer(p,v.getId(),MechanicTalk.Topic.GUIDE).trade(),"missing trade button");
        MechanicTalk.answer(p,v.getId(),MechanicTalk.Topic.TRADE);
        h.assertTrue(v.getTradingPlayer()==p,"trade did not open");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void adviceTracksTheNearestMachine(GameTestHelper h) {
        var p=h.makeMockSurvivalPlayer();
        var v=villager(h);
        p.moveTo(v.position().add(0,0,1.5));
        Mechanic.mark(v);
        h.setBlock(new BlockPos(1,2,5),Titan.CORE.get());
        var near=new BlockPos(6,2,5);
        h.setBlock(near,Titan.CORE.get());
        var r=(Rig)h.getBlockEntity(near);
        r.extension=Rig.DEPLOY;
        r.restoreWear(r.tier.life);
        var topic=MechanicTalk.Topic.DIAGNOSIS;
        var empty=MechanicTalk.answer(p,v.getId(),topic);
        h.assertTrue(empty.text().getContents() instanceof TranslatableContents t && t.getKey().endsWith(".payment"),
            "no tip about missing emerald");
        r.payment.setStackInSlot(0,new ItemStack(Items.EMERALD));
        var funded=MechanicTalk.answer(p,v.getId(),topic);
        h.assertTrue(!funded.text().equals(empty.text()) && r.payment.getStackInSlot(0).getCount()==1,
            "stale report or charged just for asking");
        r.restoreWear(0);
        r.state=Rig.State.FULL;
        h.assertTrue(MechanicTalk.answer(p,v.getId(),topic).text().getContents() instanceof TranslatableContents t
            && t.getKey().endsWith(".full"),"no storage hint");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void trainingGuardsAndCreativeMode(GameTestHelper h) {
        var p=h.makeMockSurvivalPlayer();
        var v=villager(h);
        v.setAge(-200);
        p.setItemInHand(MAIN,new ItemStack(Titan.HAMMER.get()));
        p.interactOn(v,MAIN);
        h.assertTrue(!p.getMainHandItem().isEmpty(),"child accepted tool");
        v.setAge(0);
        p.getAbilities().instabuild=true;
        p.interactOn(v,MAIN);
        h.assertTrue(!p.getMainHandItem().isEmpty(),"creative hammer consumed");
        p.getAbilities().instabuild=false;
        p.interactOn(v,MAIN);
        h.assertTrue(!p.getMainHandItem().isEmpty(),"second hammer consumed");
        p.setShiftKeyDown(true);
        p.setItemInHand(MAIN,ItemStack.EMPTY);
        h.assertTrue(p.interactOn(v,MAIN).consumesAction(),"adult failed to learn in creative");
        h.succeed();
    }
}
