package dev.titan;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public class PaymentPanelTests {
    @GameTest(template="empty")
    public static void mechanicPaymentByShiftClick(GameTestHelper h) {
        var player=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"QuarryOwner"));
        var inv=player.getInventory();
        var rig=TierTests.place(h,"super_quarry");
        player.setPos(rig.getBlockPos().getCenter());
        var menu=new Panel(1,inv,rig);
        h.assertTrue(menu.clickMenuButton(player,Panel.NEXT),"could not open second page");
        inv.setItem(9,new ItemStack(Items.EMERALD,61));
        menu.quickMoveStack(player,menu.bagStart());
        h.assertTrue(inv.countItem(Items.EMERALD)==0,"emeralds never left the player inventory");
        var fee=menu.getSlot(55);
        h.assertTrue(fee.getItem().is(Items.EMERALD) && fee.getItem().getCount()==61,"emeralds missed the payment slot");
        h.assertTrue(fee.isActive() && !fee.mayPlace(new ItemStack(Items.COAL)),"payment must only accept emeralds");
        inv.setItem(9,new ItemStack(Items.EMERALD,8));
        menu.quickMoveStack(player,menu.bagStart());
        h.assertTrue(fee.getItem().getCount()==64 && inv.countItem(Items.EMERALD)==5,"payment overflow lost emeralds");
        rig.items.setStackInSlot(28,new ItemStack(Items.EMERALD,3));
        menu.quickMoveStack(player,28);
        h.assertTrue(fee.getItem().getCount()==64 && inv.countItem(Items.EMERALD)==8,"mined emeralds went into payment");
        menu.quickMoveStack(player,55);
        h.assertTrue(fee.getItem().isEmpty() && inv.countItem(Items.EMERALD)==72,"could not take payment back");
        inv.setItem(10,new ItemStack(Items.COAL,2));
        menu.quickMoveStack(player,menu.bagStart()+1);
        h.assertTrue(rig.items.getStackInSlot(0).is(Items.COAL),"fuel slot shifted");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void creativeKeepsEmeralds(GameTestHelper h) {
        var player=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"CreativeOwner"));
        var inv=player.getInventory();
        var rig=TierTests.place(h,"creative_quarry");
        var menu=new Panel(1,inv,rig);
        inv.setItem(9,new ItemStack(Items.EMERALD,7));
        menu.quickMoveStack(player,menu.bagStart());
        h.assertTrue(inv.getItem(9).isEmpty() && inv.countItem(Items.EMERALD)==7,
            "creative UI misdirected emeralds instead of moving them to hotbar");
        h.succeed();
    }
}
