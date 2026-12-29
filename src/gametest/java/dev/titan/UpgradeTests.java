package dev.titan;

import java.util.List;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public final class UpgradeTests {
    @GameTest(template="empty",batch="titan_modules")
    public static void dismantlingReturnsEachFittedPartOnce(GameTestHelper h) {
        var r=TierTests.place(h,"quarry");
        var parts=List.of(Upgrade.SEPARATOR,Upgrade.TURBINE,Upgrade.ECONOMIZER,Upgrade.FORTUNE);
        for(int i=0;i<parts.size();i++) r.upgrades.insertItem(i,parts.get(i).stack(),false);
        var pos=r.getBlockPos();
        h.getLevel().removeBlock(pos,false);
        var drops=h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(1));
        for(var part:parts) {
            int count=drops.stream().map(ItemEntity::getItem).filter(s->Upgrade.of(s)==part)
                .mapToInt(ItemStack::getCount).sum();
            h.assertTrue(count==1,part+" returned "+count+" times");
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_modules")
    public static void turbineCarriesFractionsOnAllFiveTiers(GameTestHelper h) {
        int[] ticks={200,140,80,40,20};
        int i=0;
        for(String id:List.of("mini_quarry","quarry","super_quarry","colossus","creative_quarry")) {
            var r=TierTests.place(h,id);
            r.width=5;
            r.extension=Rig.DEPLOY;
            r.fuel=1600;
            r.upgrades.insertItem(0,Upgrade.TURBINE.stack(),false);
            r.running=true;
            // Throughput is measured against solid rock. Empty cells now have no cut cycle.
            for(int t=0;t<ticks[i];t++) {
                if(r.phase==0) h.getLevel().setBlockAndUpdate(r.target(),Blocks.STONE.defaultBlockState());
                tick(h,r);
            }
            h.assertTrue(r.index==13 && r.phase==0 && r.wear==(r.tier.creative() ? 0 : 13)
                && r.fuel==1600-13*r.tier.cost && r.items.getStackInSlot(1).getCount()==13,
                "incorrect turbine speed, drops or cost on "+id);
            r.running=false;
            r.upgrades.extractItem(0,1,false);
            h.assertTrue(!r.has(Upgrade.TURBINE) && r.cutTicks()==r.tier.ticks,"lingering turbine on "+id);
            i++;
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_modules")
    public static void allModulesCraftAndFitFromBag(GameTestHelper h) {
        var r=TierTests.place(h,"mini_quarry");
        var p=h.makeMockSurvivalPlayer();
        p.setPos(r.getBlockPos().getCenter());
        var panel=new Panel(1,p.getInventory(),r);
        for(String id:List.of("turbine","economizer","armor","separator","fortune","silk","side_drill")) {
            var key=ResourceLocation.fromNamespaceAndPath("titan",id);
            var recipe=h.getLevel().getRecipeManager().byKey(key).orElse(null);
            h.assertTrue(recipe!=null,"missing upgrade recipe: "+id);
            var item=recipe.getResultItem(h.getLevel().registryAccess());
            h.assertTrue(item.is(ForgeRegistries.ITEMS.getValue(key)) && item.getMaxStackSize()==1,"wrong module "+id);
            p.getInventory().setItem(9,item.copy());
            panel.quickMoveStack(p,panel.bagStart());
            int slot=-1;
            for(int i=0;i<panel.bagStart();i++) if(panel.getSlot(i).getItem().is(item.getItem())) slot=i;
            h.assertTrue(slot>r.items.getSlots() && p.getInventory().getItem(9).isEmpty(),"module was not equipped "+id);
            panel.quickMoveStack(p,slot);
            h.assertTrue(panel.getSlot(slot).getItem().isEmpty() && p.getInventory().countItem(item.getItem())==1,
                "module was not returned "+id);
            p.getInventory().clearContent();
        }
        h.succeed();
    }

    private static void tick(GameTestHelper h,Rig r) {
        Rig.tick(h.getLevel(),r.getBlockPos(),r.getBlockState(),r);
    }

    @GameTest(template="empty",batch="titan_modules")
    public static void savesModulesAndRejectsDuplicates(GameTestHelper h) {
        var rig=TierTests.place(h,"quarry");
        rig.upgrades.insertItem(0,Upgrade.SILK.stack(),false);
        h.assertTrue(!rig.upgrades.insertItem(1,Upgrade.FORTUNE.stack(),false).isEmpty(),"conflicting drill bits");
        h.assertTrue(!rig.upgrades.insertItem(2,Upgrade.SILK.stack(),false).isEmpty(),"duplicate drill bit");
        h.assertTrue(!rig.upgrades.insertItem(3,new ItemStack(Items.DIRT),false).isEmpty(),"non module in slot");
        rig.upgrades.insertItem(3,Upgrade.ARMOR.stack(),false);
        var copy=new Rig(rig.getBlockPos(),rig.getBlockState());
        var old=rig.saveWithoutMetadata();
        copy.load(old);
        h.assertTrue(copy.has(Upgrade.SILK) && copy.has(Upgrade.ARMOR)
            && !copy.has(Upgrade.FORTUNE) && Upgrade.of(copy.upgrades.getStackInSlot(3))==Upgrade.ARMOR,
            "reload lost modules or slot order");
        var view=new Rig(rig.getBlockPos(),rig.getBlockState());
        view.load(rig.getUpdateTag());
        h.assertTrue(view.has(Upgrade.ARMOR) && view.has(Upgrade.SILK),"observers missing installed hardware");
        old.remove("Upgrades");
        old.remove("UpgradeMask");
        copy.load(old);
        h.assertTrue(copy.upgradeMask()==0 && copy.upgrades.getStackInSlot(3).isEmpty(),"legacy save retained upgrades");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_modules")
    public static void efficiencyAndWearAccumulateAcrossReloads(GameTestHelper h) {
        var r=TierTests.place(h,"quarry");
        r.upgrades.insertItem(0,Upgrade.TURBINE.stack(),false);
        r.upgrades.insertItem(1,Upgrade.ECONOMIZER.stack(),false);
        r.upgrades.insertItem(2,Upgrade.ARMOR.stack(),false);
        r.extension=Rig.DEPLOY;
        r.running=true;
        r.fuel=1600;
        h.assertTrue(r.blocksForFuel(1600)==43,"incorrect reserve");
        // 26 solid cuts at +30% take exactly 280 ticks. 26 x 37.5 fuel, 26 x .6 wear.
        for(int i=0;i<280;i++) {
            if(r.phase==0) h.getLevel().setBlockAndUpdate(r.target(),Blocks.STONE.defaultBlockState());
            tick(h,r);
            if(i==13 || i==157) r.load(r.saveWithoutMetadata());
        }
        h.assertTrue(r.index==26 && r.phase==0 && r.fuel==625 && r.wear==15
            && r.items.getStackInSlot(1).getCount()==26,"speed, fuel, wear or drops drifted after reload");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_modules")
    public static void silkAndFortuneAffectLoot(GameTestHelper h) {
        var r=TierTests.place(h,"quarry");
        r.extension=Rig.DEPLOY;
        r.fuel=9000;
        r.upgrades.insertItem(0,Upgrade.SILK.stack(),false);
        r.running=true;
        h.getLevel().setBlockAndUpdate(r.target(),Blocks.DIAMOND_ORE.defaultBlockState());
        r.phase=r.cutTicks()-1;
        tick(h,r);
        h.assertTrue(r.items.getStackInSlot(1).is(Items.DIAMOND_ORE),"silk touch dropped loose diamonds");
        r.running=false;
        r.upgrades.extractItem(0,1,false);
        r.upgrades.insertItem(1,Upgrade.FORTUNE.stack(),false);
        r.running=true;
        // Fortune III on gravel is deterministic.
        h.getLevel().setBlockAndUpdate(r.target(),Blocks.GRAVEL.defaultBlockState());
        r.phase=r.cutTicks()-1;
        tick(h,r);
        h.assertTrue(r.items.getStackInSlot(2).is(Items.FLINT),"fortune III failed to recover flint");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_modules")
    public static void separatorCompactsWithoutEatingPaymentOrTags(GameTestHelper h) {
        var r=TierTests.place(h,"quarry");
        r.items.setStackInSlot(0,new ItemStack(Items.COAL,4));
        r.payment.setStackInSlot(0,new ItemStack(Items.EMERALD,3));
        r.items.setStackInSlot(1,new ItemStack(Items.COBBLESTONE,42));
        r.items.setStackInSlot(8,new ItemStack(Items.COBBLESTONE,16));
        r.items.setStackInSlot(10,new ItemStack(Items.DIAMOND,2));
        var special=new ItemStack(Items.COBBLESTONE);
        special.getOrCreateTag().putInt("grade",3);
        r.items.setStackInSlot(27,special);
        r.upgrades.insertItem(0,Upgrade.SEPARATOR.stack(),false);
        tick(h,r);
        h.assertTrue(r.items.getStackInSlot(1).is(Items.DIAMOND) && r.items.getStackInSlot(2).getCount()==58
            && ItemStack.matches(r.items.getStackInSlot(3),special) && r.items.getStackInSlot(27).isEmpty()
            && r.payment.getStackInSlot(0).getCount()==3 && r.items.getStackInSlot(0).getCount()==4,
            "separator lost tags or touched other slots");
        h.succeed();
    }
}
