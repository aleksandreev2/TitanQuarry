package dev.titan;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public class ConsoleTests {
    private static Panel panel(GameTestHelper h,String id) {
        var p=h.makeMockSurvivalPlayer();
        var r=TierTests.place(h,id);
        p.setPos(r.getBlockPos().getCenter());
        return new Panel(3,p.getInventory(),r);
    }

    @GameTest(template="empty")
    public static void adviceFollowsInputsAndBreakdowns(GameTestHelper h) {
        var p=panel(h,"quarry");
        var r=p.rig;
        r.extension=Rig.DEPLOY;
        r.state=Rig.State.READY;
        h.assertTrue(p.hint()==Panel.Hint.FUEL && p.reserve()==0,"new user should add fuel first");
        r.items.setStackInSlot(0,new ItemStack(Items.COAL,2));
        r.fuel=1;
        h.assertTrue(p.hint()==Panel.Hint.START && p.reserve()==65,"include loaded fuel and stack");
        r.restoreWear(r.tier.life);
        h.assertTrue(p.hint()==Panel.Hint.REPAIR,"broken quarry suggested starting");
        r.payment.setStackInSlot(0,new ItemStack(Items.EMERALD));
        h.assertTrue(p.hint()==Panel.Hint.ACCESS,"paid repair asks for another emerald");
        r.setService(true);
        h.assertTrue(p.hint()==Panel.Hint.WORKING,"missing mechanic status");
        r.setService(false);
        r.restoreWear(0);
        r.state=Rig.State.FULL;
        h.assertTrue(p.hint()==Panel.Hint.FULL,"missing output hint");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void creativeSkipsFuelAndMiniSkipsResize(GameTestHelper h) {
        var p=panel(h,"creative_quarry");
        p.rig.extension=Rig.DEPLOY;
        p.rig.state=Rig.State.READY;
        h.assertTrue(p.reserve()==0 && p.hint()==Panel.Hint.START,"creative requires fuel");
        var mini=panel(h,"mini_quarry");
        mini.rig.extension=Rig.DEPLOY;
        mini.rig.state=Rig.State.READY;
        mini.rig.items.setStackInSlot(0,new ItemStack(Items.COAL));
        h.assertTrue(!mini.sizeEditable() && mini.reserve()==20,"fixed mini size or fuel estimate broken");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void storageAndInventoryHaveMatchingColumns(GameTestHelper h) {
        for(String id:new String[]{"mini_quarry","quarry","super_quarry","colossus","creative_quarry"}) {
            var menu=panel(h,id);
            for(int i=0;i<9;i++) {
                var first=menu.getSlot(i+1);
                for(int row=0;row<4;row++)
                    h.assertTrue(first.x==menu.getSlot(menu.bagStart()+row*9+i).x,
                        "player and output columns split on "+id);
            }
            for(int i=0;i<menu.slots.size();i++) {
                var a=menu.getSlot(i);
                if(!a.isActive()) continue;
                h.assertTrue(a.x>=0 && a.y>=0 && a.x+16<=310 && a.y+16<=234,"slot outside panel");
                for(int j=0;j<i;j++) {
                    var b=menu.getSlot(j);
                    if(b.isActive()) h.assertTrue(Math.abs(a.x-b.x)>=18 || Math.abs(a.y-b.y)>=18,"overlapping slots");
                }
            }
        }
        h.succeed();
    }
}
