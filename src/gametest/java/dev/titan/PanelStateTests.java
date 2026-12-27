package dev.titan;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public final class PanelStateTests {
    @GameTest(template="empty",batch="titan_panel_state")
    public static void shiftMergeSavesSupply(GameTestHelper h) {
        var rig=TierTests.place(h,"quarry");
        var player=h.makeMockSurvivalPlayer();
        player.setPos(rig.getBlockPos().getCenter());
        var panel=new Panel(1,player.getInventory(),rig);
        var chunk=h.getLevel().getChunkAt(rig.getBlockPos());
        try {
            for(int slot : new int[]{0,panel.paymentSlot()}) {
                var item=slot==0 ? Items.COAL : Items.EMERALD;
                panel.getSlot(slot).set(new ItemStack(item,12));
                player.getInventory().setItem(9,new ItemStack(item,3));
                chunk.setUnsaved(false);
                panel.quickMoveStack(player,panel.bagStart());
                h.assertTrue(panel.getSlot(slot).getItem().getCount()==15
                    && player.getInventory().getItem(9).isEmpty(),"supply merge failed");
                h.assertTrue(chunk.isUnsaved(),"shift merge did not mark "+item+" for saving");
            }
        } finally {
            chunk.setUnsaved(true);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_panel_state")
    public static void partialLootTransferSavesRemainder(GameTestHelper h) {
        var rig=TierTests.place(h,"quarry");
        var player=h.makeMockSurvivalPlayer();
        player.setPos(rig.getBlockPos().getCenter());
        var panel=new Panel(1,player.getInventory(),rig);
        rig.items.setStackInSlot(1,new ItemStack(Items.DIAMOND,9));
        for(int i=0;i<36;i++) player.getInventory().setItem(i,new ItemStack(Items.STONE,64));
        player.getInventory().setItem(8,new ItemStack(Items.DIAMOND,62));
        var chunk=h.getLevel().getChunkAt(rig.getBlockPos());
        try {
            chunk.setUnsaved(false);
            panel.quickMoveStack(player,1);
            h.assertTrue(rig.items.getStackInSlot(1).getCount()==7
                && player.getInventory().getItem(8).getCount()==64,"unexpected loot count");
            h.assertTrue(chunk.isUnsaved(),"partial loot transfer could roll back after unloading");
        } finally {
            chunk.setUnsaved(true);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_panel_state")
    public static void checkingStackLimitsIsReadOnly(GameTestHelper h) {
        var rig=TierTests.place(h,"quarry");
        var panel=new Panel(1,h.makeMockSurvivalPlayer().getInventory(),rig);
        var chunk=h.getLevel().getChunkAt(rig.getBlockPos());
        try {
            chunk.setUnsaved(false);
            h.assertTrue(panel.getSlot(0).getMaxStackSize(new ItemStack(Items.LAVA_BUCKET))==1,"bucket limit");
            h.assertTrue(panel.getSlot(panel.paymentSlot()).getMaxStackSize(new ItemStack(Items.EMERALD))==64,"payment limit");
            h.assertTrue(!chunk.isUnsaved(),"reading stack limits caused unnecessary chunk writes");
        } finally {
            chunk.setUnsaved(true);
        }
        h.succeed();
    }
}
