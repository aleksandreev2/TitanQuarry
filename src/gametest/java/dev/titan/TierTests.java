package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public class TierTests {
    private static final BlockPos CORE=new BlockPos(6,3,10);
    static Rig place(GameTestHelper h,String name) {
        Block block=ForgeRegistries.BLOCKS.getValue(ResourceLocation.fromNamespaceAndPath("titan",name));
        h.assertTrue(block instanceof CoreBlock,"missing rig "+name);
        h.setBlock(CORE,block.defaultBlockState());
        return (Rig)h.getBlockEntity(CORE);
    }

    @GameTest(template="empty")
    public static void differentRigs(GameTestHelper h) {
        String[] names={"mini_quarry","quarry","super_quarry","colossus","creative_quarry"};
        int[] widths={5,9,21,33,15}, storage={9,27,54,108,216};
        for(int i=0;i<names.length;i++) {
            Rig r=place(h,names[i]);
            h.assertTrue(r.width==widths[i] && r.items.getSlots()==storage[i]+1,"wrong specs for "+names[i]);
            r.items.setStackInSlot(storage[i],new ItemStack(Items.GOLD_INGOT,13));
            Rig copy=new Rig(r.getBlockPos(),r.getBlockState());
            copy.load(r.saveWithoutMetadata());
            h.assertTrue(copy.items.getStackInSlot(storage[i]).getCount()==13,"last page lost on reload");
            r.items.setStackInSlot(storage[i],ItemStack.EMPTY);
        }
        h.succeed();
    }
    @GameTest(template="empty")
    public static void creativePanelAndEvenFrame(GameTestHelper h) {
        var r=place(h,"creative_quarry");
        var player=FakePlayerFactory.getMinecraft(h.getLevel());
        player.setPos(r.getBlockPos().getCenter());
        var panel=new Panel(1,player.getInventory(),r);
        h.assertTrue(panel.clickMenuButton(player,127) && r.width==128,"max size failed");
        h.assertTrue(!panel.clickMenuButton(player,128) && r.width==128,"oversize accepted");
        var copy=new Rig(r.getBlockPos(),r.getBlockState());
        copy.load(r.saveWithoutMetadata());
        h.assertTrue(copy.width==128 && r.target().equals(r.getBlockPos().offset(-64,-1,-1)),"128 alignment or reload");
        h.assertTrue(panel.pages()==8 && panel.clickMenuButton(player,Panel.NEXT) &&
            !panel.getSlot(1).isActive() && panel.getSlot(28).isActive(),"page mismatch");
        r.items.setStackInSlot(28,new ItemStack(Items.COPPER_INGOT,22));
        var moved=panel.quickMoveStack(player,28);
        h.assertTrue(moved.getCount()==22 && r.items.getStackInSlot(28).isEmpty(),"page extraction failed");
        player.getInventory().clearContent();
        h.assertTrue(panel.clickMenuButton(player,5) && r.width==6,"6-wide test failed");
        r.extension=Rig.DEPLOY;
        r.index=36;
        h.assertTrue(!panel.clickMenuButton(player,127),"changed active path");
        h.runAfterDelay(7,()->{
            h.assertBlockPresent(Titan.LIGHT.get(),CORE.offset(-4,1,-7));
            h.assertBlockPresent(Titan.LIGHT.get(),CORE.offset(3,1,-7));
            h.assertBlockPresent(Titan.LIGHT.get(),CORE.offset(-3,-1,-2));
            h.assertBlockPresent(Titan.LIGHT.get(),CORE.offset(2,-1,-5));
            h.succeed();
        });
    }

    @GameTest(template="empty")
    public static void tierCraftsAndPerCutCosts(GameTestHelper h) {
        int i=0;
        int[] costs={80,50,32,20};
        int[] ticks={20,14,8,4};
        var recipes=h.getLevel().getRecipeManager();
        for(String name:new String[]{"mini_quarry","quarry","super_quarry","colossus","hammer"}) {
            var key=ResourceLocation.fromNamespaceAndPath("titan",name);
            var recipe=recipes.byKey(key).orElseThrow();
            h.assertTrue(recipe.getResultItem(h.getLevel().registryAccess()).is(ForgeRegistries.ITEMS.getValue(key)),"bad recipe "+name);
            if(name.equals("hammer")) continue;
            Rig r=place(h,name);
            r.resize(5);
            r.extension=Rig.DEPLOY;
            r.fuel=1600;
            h.setBlock(CORE.offset(-2,-1,-1),Blocks.STONE);
            r.command(0);
            for(int t=0;t<ticks[i];t++) {
                h.assertTrue(r.index==0,"unexpected early cut "+name);
                Rig.tick(h.getLevel(),r.getBlockPos(),r.getBlockState(),r);
            }
            h.assertTrue(r.index==1 && r.fuel==1600-costs[i] && r.wear==1,"rate mismatch "+name);
            i++;
        }
        h.assertTrue(recipes.byKey(ResourceLocation.fromNamespaceAndPath("titan","creative_quarry")).isEmpty(),"creative craftable");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void lastCutAndRepair(GameTestHelper h) {
        Rig r=place(h,"quarry");
        r.extension=Rig.DEPLOY;
        r.fuel=100;
        var tag=r.saveWithoutMetadata();
        tag.putInt("Wear",8191);
        r.load(tag);
        var first=CORE.offset(-4,-1,-1);
        h.setBlock(first,Blocks.STONE);
        h.setBlock(first.east(),Blocks.STONE);
        r.command(0);
        h.runAfterDelay(34,()->{
            h.assertBlockPresent(Blocks.AIR,first);
            h.assertBlockPresent(Blocks.STONE,first.east());
            h.assertTrue(r.index==1 && !r.running && r.fuel==50,"zero durability did not stop before second cut");
            var drops=Block.getDrops(r.getBlockState(),h.getLevel(),r.getBlockPos(),r);
            h.assertTrue(drops.get(0).getOrCreateTag().getInt("TitanWear")==8192,"lifting reset wear");
            var p=CORE.south();
            h.setBlock(p,Titan.CORE.get());
            Titan.CORE.get().setPlacedBy(h.getLevel(),h.absolutePos(p),r.getBlockState(),null,drops.get(0));
            h.assertTrue(((Rig)h.getBlockEntity(p)).broken(),"replacing worn machine reset wear");
            var player=FakePlayerFactory.getMinecraft(h.getLevel());
            var hammer=new ItemStack(ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath("titan","hammer")));
            player.setItemInHand(InteractionHand.MAIN_HAND,hammer);
            r.getBlockState().use(h.getLevel(),player,InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(r.getBlockPos().getCenter(),net.minecraft.core.Direction.UP,r.getBlockPos(),false));
            h.assertTrue(hammer.getDamageValue()==1 && r.saveWithoutMetadata().getInt("Wear")==6144,"hammer repair failed");
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            r.command(0);
        });
        h.runAfterDelay(55,()->{
            h.assertBlockPresent(Blocks.AIR,first.east());
            h.assertTrue(r.index==2 && r.fuel==0,"repair did not resume correctly");
            h.succeed();
        });
    }
    @GameTest(template="empty")
    public static void creativeMinesWithoutFuel(GameTestHelper h) {
        Rig r=place(h,"creative_quarry");
        r.extension=Rig.DEPLOY;
        r.index=2*15+7;
        var target=CORE.offset(0,-1,-3);
        h.setBlock(target,Blocks.STONE);
        h.setBlock(target.east(),Blocks.BEDROCK);
        r.command(0);
        h.runAfterDelay(8,()->{
            h.assertBlockPresent(Blocks.AIR,target);
            h.assertBlockPresent(Blocks.BEDROCK,target.east());
            h.assertTrue(r.index==38 && !r.running && r.fuel==0,"creative bypassed bedrock");
            h.succeed();
        });
    }
}
