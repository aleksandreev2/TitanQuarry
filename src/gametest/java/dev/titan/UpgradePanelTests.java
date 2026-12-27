package dev.titan;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public final class UpgradePanelTests {
    private static Panel open(GameTestHelper h,Player player,String name) {
        var rig=TierTests.place(h,name);
        player.setPos(rig.getBlockPos().getCenter());
        var menu=new Panel(1,player.getInventory(),rig);
        int first=rig.items.getSlots()+(rig.tier.creative() ? 0 : 1);
        int available=switch(name) {
            case "mini_quarry" -> 3;
            case "quarry" -> 4;
            case "super_quarry" -> 5;
            case "colossus" -> 6;
            case "creative_quarry" -> 7;
            default -> throw new IllegalArgumentException(name);
        };
        h.assertTrue(menu.bagStart()==first+available && menu.slots.size()==first+available+36,
            "wrong number of sockets on "+name);
        return menu;
    }

    @GameTest(template="empty",batch="titan_upgrade_panel")
    public static void tierSocketsStayAboveEveryStoragePage(GameTestHelper h) {
        var player=h.makeMockSurvivalPlayer();
        for(String name:new String[]{"mini_quarry","quarry","super_quarry","colossus","creative_quarry"}) {
            var menu=open(h,player,name);
            do {
                for(int i=menu.upgradeStart();i<menu.bagStart();i++) {
                    var socket=menu.getSlot(i);
                    h.assertTrue(socket.isActive() && socket.x>=214 && socket.x+16<=301 && socket.y>=9 && socket.y+16<=53,
                        "socket overlaps storage or disappears on page "+menu.page());
                    h.assertTrue(socket.getMaxStackSize()==1 && !socket.mayPlace(new ItemStack(Items.COAL)),
                        "ordinary items fit the upgrade rack");
                }
            } while(menu.clickMenuButton(player,Panel.NEXT));
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_upgrade_panel")
    public static void shiftFitsModulesAndRespectsConflicts(GameTestHelper h) {
        var player=h.makeMockSurvivalPlayer();
        var menu=open(h,player,"super_quarry");
        var bag=player.getInventory();
        var rig=menu.rig;
        menu.clickMenuButton(player,Panel.NEXT);
        rig.items.setStackInSlot(0,new ItemStack(Items.COAL,2));
        long base=menu.reserve();
        int first=menu.upgradeStart();
        for(var upgrade:new Upgrade[]{Upgrade.ECONOMIZER,Upgrade.FORTUNE,Upgrade.TURBINE,Upgrade.ARMOR,Upgrade.SEPARATOR}) {
            bag.setItem(9,upgrade.stack());
            menu.clicked(menu.bagStart(),0,ClickType.QUICK_MOVE,player);
            h.assertTrue(rig.has(upgrade) && bag.getItem(9).isEmpty(),"shift missed "+upgrade);
            if(upgrade==Upgrade.ECONOMIZER)
                h.assertTrue(menu.reserve()==rig.blocksForFuel(1600)*2L && menu.reserve()>base,
                    "fuel gauge did not reflect the installed economizer");
            if(upgrade==Upgrade.FORTUNE) {
                for(var blocked:new Upgrade[]{Upgrade.SILK,Upgrade.FORTUNE}) {
                    bag.setItem(9,blocked.stack());
                    menu.clicked(menu.bagStart(),0,ClickType.QUICK_MOVE,player);
                    h.assertTrue(Upgrade.of(bag.getItem(9))==blocked && !menu.getSlot(first+2).hasItem(),
                        "shift accepted a duplicate or incompatible module");
                    bag.setItem(9,ItemStack.EMPTY);
                }
            }
        }
        bag.setItem(9,Upgrade.PUMP.stack());
        menu.clicked(menu.bagStart(),0,ClickType.QUICK_MOVE,player);
        h.assertTrue(Upgrade.of(bag.getItem(9))==Upgrade.PUMP && !rig.has(Upgrade.PUMP),
            "full rack displaced a module");
        menu.clicked(first,0,ClickType.QUICK_MOVE,player);
        h.assertTrue(!rig.has(Upgrade.ECONOMIZER) && bag.countItem(Upgrade.ECONOMIZER.stack().getItem())==1,
            "shift removal did not return the module");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_upgrade_panel")
    public static void outputLimitsCursorHotbarOffhandAndHiddenPages(GameTestHelper h) {
        var player=h.makeMockSurvivalPlayer();
        var menu=open(h,player,"quarry");
        var rig=menu.rig;
        var bag=player.getInventory();
        rig.items.setStackInSlot(1,new ItemStack(Items.COBBLESTONE,320));
        menu.clicked(1,0,ClickType.PICKUP,player);
        h.assertTrue(menu.getCarried().getCount()==64 && menu.getSlot(1).getItem().getCount()==256,
            "cursor picked up more than one stack");
        menu.clicked(menu.bagStart(),0,ClickType.PICKUP,player);
        menu.clicked(1,0,ClickType.SWAP,player);
        h.assertTrue(bag.getItem(0).getCount()==64 && menu.getSlot(1).getItem().getCount()==192,
            "number key bypassed player limit");
        menu.clicked(1,40,ClickType.SWAP,player);
        h.assertTrue(bag.getItem(40).getCount()==64 && menu.getSlot(1).getItem().getCount()==128,
            "offhand bypassed player limit");
        menu.clicked(1,0,ClickType.SWAP,player);
        h.assertTrue(bag.getItem(0).getCount()==64 && menu.getSlot(1).getItem().getCount()==128,
            "swap replaced an occupied hotbar slot");
        menu.clicked(1,1,ClickType.PICKUP,player);
        h.assertTrue(menu.getCarried().getCount()==64 && menu.getSlot(1).getItem().getCount()==64,
            "half a stack was lost");
        var paged=open(h,player,"super_quarry");
        paged.rig.items.setStackInSlot(28,new ItemStack(Items.COBBLESTONE,180));
        paged.clicked(28,1,ClickType.SWAP,player);
        h.assertTrue(bag.getItem(1).isEmpty() && paged.getSlot(28).getItem().getCount()==180,
            "hidden page exposed through a number key");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_upgrade_panel")
    public static void shiftSpreadsLootAndPreservesRemainder(GameTestHelper h) {
        var player=h.makeMockSurvivalPlayer();
        var menu=open(h,player,"quarry");
        var bag=player.getInventory();
        menu.rig.items.setStackInSlot(1,new ItemStack(Items.ENDER_PEARL,80));
        for(int i=0;i<33;i++) bag.setItem(i,new ItemStack(Items.DIRT,64));
        bag.setItem(33,new ItemStack(Items.ENDER_PEARL,12));
        menu.clicked(1,0,ClickType.QUICK_MOVE,player);
        for(int i=33;i<36;i++) h.assertTrue(bag.getItem(i).getCount()==16,
            "shift overfilled a pearl stack in slot "+i);
        h.assertTrue(menu.getSlot(1).getItem().getCount()==44,"lost or copied pearls when inventory filled");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_upgrade_panel")
    public static void chestCannotBeSwappedOrRemovedWithOversizedLoot(GameTestHelper h) {
        var player=h.makeMockSurvivalPlayer();
        var menu=open(h,player,"quarry");
        var bag=player.getInventory();
        var chest=Upgrade.CHEST_5;
        int socket=menu.upgradeStart();
        bag.setItem(9,chest.stack());
        menu.clicked(menu.bagStart(),0,ClickType.QUICK_MOVE,player);
        h.assertTrue(menu.rig.has(chest),"missing storage upgrade");
        menu.rig.items.setStackInSlot(1,new ItemStack(Items.COBBLESTONE,320));
        bag.setItem(0,Upgrade.ARMOR.stack());
        menu.clicked(socket,0,ClickType.PICKUP,player);
        menu.clicked(socket,0,ClickType.SWAP,player);
        menu.clicked(socket,0,ClickType.QUICK_MOVE,player);
        menu.clicked(socket,1,ClickType.THROW,player);
        h.assertTrue(menu.rig.has(chest) && menu.getCarried().isEmpty()
            && Upgrade.of(bag.getItem(0))==Upgrade.ARMOR,"removed storage upgrade before unloading");
        menu.clicked(1,0,ClickType.QUICK_MOVE,player);
        h.assertTrue(menu.getSlot(1).getItem().isEmpty() && bag.countItem(Items.COBBLESTONE)==320,
            "shift did not distribute entire chest");
        menu.clicked(socket,0,ClickType.QUICK_MOVE,player);
        h.assertTrue(!menu.rig.has(chest) && bag.countItem(chest.stack().getItem())==1,
            "still locked after unloading");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_upgrade_panel")
    public static void pumpCanStartWithoutCoalButAsksForFuelAtRock(GameTestHelper h) {
        var player=h.makeMockSurvivalPlayer();
        var menu=open(h,player,"quarry");
        menu.rig.extension=Rig.DEPLOY;
        menu.rig.state=Rig.State.READY;
        menu.rig.upgrades.setStackInSlot(0,Upgrade.PUMP.stack());
        h.assertTrue(menu.hint()==Panel.Hint.START,"pump required coal before checking for lava");
        menu.rig.state=Rig.State.EMPTY;
        h.assertTrue(menu.hint()==Panel.Hint.FUEL,"pump ignored empty fuel on a dry face");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_upgrade_panel")
    public static void oldMiniReleasesFourthModuleOnlyOnce(GameTestHelper h) {
        var player=h.makeMockSurvivalPlayer();
        var rig=TierTests.place(h,"mini_quarry");
        player.setPos(rig.getBlockPos().getCenter());
        var old=new net.minecraftforge.items.ItemStackHandler(4);
        old.setStackInSlot(3,Upgrade.ARMOR.stack());
        var data=rig.saveWithoutMetadata();
        data.put("Upgrades",old.serializeNBT());
        rig.load(data);
        var menu=new Panel(1,player.getInventory(),rig);
        int extra=menu.upgradeStart()+3;
        var legacy=menu.getSlot(extra);
        h.assertTrue(menu.isUpgradeSlot(extra) && legacy.isActive() && !legacy.mayPlace(Upgrade.TURBINE.stack()),
            "missing read-only socket on a migrated mini");
        menu.clicked(extra,0,ClickType.QUICK_MOVE,player);
        h.assertTrue(!legacy.isActive() && menu.bagStart()==extra+1
            && player.getInventory().countItem(Upgrade.ARMOR.stack().getItem())==1,
            "item or inventory indices changed when empty legacy slot was hidden");
        h.succeed();
    }

    @GameTest(template="empty",batch="titan_upgrade_panel")
    public static void rackLocksEvenDuringDragOrHotbarSwap(GameTestHelper h) {
        var player=h.makeMockSurvivalPlayer();
        var menu=open(h,player,"creative_quarry");
        var bag=player.getInventory();
        int first=menu.upgradeStart();
        bag.setItem(0,Upgrade.TURBINE.stack());
        menu.clicked(first,0,ClickType.SWAP,player);
        h.assertTrue(menu.rig.has(Upgrade.TURBINE) && bag.getItem(0).isEmpty(),"hotbar install failed");

        menu.setCarried(Upgrade.ARMOR.stack());
        menu.clicked(-999,AbstractContainerMenu.getQuickcraftMask(0,0),ClickType.QUICK_CRAFT,player);
        menu.clicked(first+1,AbstractContainerMenu.getQuickcraftMask(1,0),ClickType.QUICK_CRAFT,player);
        menu.rig.running=true;
        menu.clicked(-999,AbstractContainerMenu.getQuickcraftMask(2,0),ClickType.QUICK_CRAFT,player);
        menu.clicked(first,0,ClickType.PICKUP,player);
        h.assertTrue(Upgrade.of(menu.getCarried())==Upgrade.ARMOR && !menu.rig.has(Upgrade.ARMOR),
            "could finish an install after a second operator started the rig");

        bag.setItem(0,menu.getCarried());
        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(first,0,ClickType.SWAP,player);
        menu.clicked(first+1,0,ClickType.SWAP,player);
        menu.clicked(first,1,ClickType.THROW,player);
        menu.clicked(first,0,ClickType.PICKUP,player);
        menu.clicked(first,0,ClickType.QUICK_MOVE,player);
        h.assertTrue(menu.quickMoveStack(player,first).isEmpty()
            && menu.quickMoveStack(player,menu.bagStart()+27).isEmpty(),"direct shift bypassed lock");
        h.assertTrue(Upgrade.of(bag.getItem(0))==Upgrade.ARMOR && menu.getCarried().isEmpty()
            && menu.rig.has(Upgrade.TURBINE) && !menu.rig.has(Upgrade.ARMOR),"running rack was modified");
        menu.rig.running=false;
        menu.clicked(first,0,ClickType.SWAP,player);
        h.assertTrue(menu.rig.has(Upgrade.ARMOR) && Upgrade.of(bag.getItem(0))==Upgrade.TURBINE,
            "could not exchange modules after pausing");
        h.succeed();
    }
}
