package dev.titan;

import dev.titan.client.TitanSettingsScreen;
import java.io.File;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import org.lwjgl.glfw.GLFW;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.network.NetworkHooks;

/** Exercise the real settings widgets and packet flow in a disposable integrated-server world. */
final class CapacityDemo {
    static final BlockPos SITE=new BlockPos(0,-53,0);
    static void build(ServerPlayer p) {
        var l=p.serverLevel();
        l.setDayTime(9500);
        l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,l.getServer());
        l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());
        for(int x=-25;x<=25;x++) for(int z=-27;z<=19;z++)
            l.setBlock(SITE.offset(x,-1,z),(z<0 && Math.abs(x)<5 ? Blocks.STONE:Blocks.GRASS_BLOCK).defaultBlockState(),2);
        l.setBlockAndUpdate(SITE,Titan.GIANT.get().defaultBlockState());
        var r=(Rig)l.getBlockEntity(SITE);
        r.width=9;
        r.extension=Rig.DEPLOY;
        int i=0;
        for(var part:new Upgrade[]{Upgrade.PUMP,Upgrade.CHEST_5,Upgrade.ECONOMIZER,Upgrade.TURBINE,Upgrade.ARMOR,Upgrade.FORTUNE})
            r.upgrades.insertItem(i++,part.stack(),false);
        for(int j=0;j<5;j++) l.setBlock(SITE.offset(j-4,-1,-1),Blocks.LAVA.defaultBlockState(),2);
        r.command(0);
        p.getAbilities().flying=true;
        p.onUpdateAbilities();
        p.teleportTo(l,1.65,-52.5,5,166,13);
    }
    private static void shot(Minecraft mc,String key) throws Exception {
        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            img.writeToFile(new File("capacity-"+key+".png"));
        }
        System.out.println("Capacity frame "+key+" screen="+mc.screen+" size="+StackRules.limit());
    }
    private static void click(Minecraft mc,int w,int h,int x,int y) {
        var s=mc.screen;
        int a=(s.width-w)/2+x,b=(s.height-h)/2+y;
        s.mouseClicked(a,b,0);
        s.mouseReleased(a,b,0);
    }
    private static boolean oversizeAccepted;
    private static void checkStackEditor(Minecraft mc) {
        var s=mc.screen;
        var field=(EditBox)s.getFocused();
        var buttons=s.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();
        var back=buttons.stream().filter(b->b.getMessage().equals(CommonComponents.GUI_BACK)).findFirst().orElseThrow();
        var apply=buttons.get(buttons.size()-1);
        field.insertText("1000000000");
        oversizeAccepted=apply.active;
        System.out.println("Oversize input: "+field.getValue()+" apply="+apply.active);
        field.setValue("128");
        if(!apply.active) throw new AssertionError("valid draft rejected");
        s.setFocused(back);
        s.keyPressed(GLFW.GLFW_KEY_ENTER,0,0);
        if(!(mc.screen instanceof TitanSettingsScreen)) throw new AssertionError("Back failed");
    }
    static void tick(Minecraft mc,int t) throws Exception {
        mc.getToasts().clear();
        if(t<24 && mc.screen instanceof TitanSettingsScreen) mc.setScreen(null);
        if(t==18) mc.options.fov().set(39);
        if(t==32) {
            shot(mc,"modules");
            TitanSettings.request(TitanSettings.Action.OPEN);
        }
        if(t==45) click(mc,306,214,243,20);
        if(t==48) { shot(mc,"settings"); click(mc,306,214,156,197); }
        if(t==49) checkStackEditor(mc);
        if(t==56) {
            if(StackRules.limit()!=64) throw new AssertionError("Enter on Back changed world limit to "+StackRules.limit());
            if(oversizeAccepted) throw new AssertionError("oversize input became a valid world limit");
            click(mc,306,214,156,197);
        }
        if(t==57) {
            for(char c:"317".toCharArray()) mc.screen.charTyped(c,0);
        }
        if(t==62) { shot(mc,"stacks"); mc.screen.keyPressed(257,0,0); }
        if(t==78) {
            if(StackRules.limit()!=317 || !(mc.screen instanceof TitanSettingsScreen))
                throw new AssertionError("edit not applied "+StackRules.limit());
            shot(mc,"applied");
            click(mc,306,214,65,193);
        }
        if(t==84 || t==89) click(mc,312,220,182,20);
        if(t==94) click(mc,312,220,161,111);
        if(t==99) { shot(mc,"pump"); click(mc,312,220,44,121); }
        if(t==105) click(mc,312,220,161,111);
        if(t==110) {
            shot(mc,"chest");
            mc.setScreen(null);
            SlopeDemo.server(mc,p->{
                var r=(Rig)p.serverLevel().getBlockEntity(SITE);
                if(r.running) r.command(0);
                r.items.setStackInSlot(1,new ItemStack(Items.COBBLESTONE,1585));
                r.items.setStackInSlot(2,new ItemStack(Items.COAL,743));
                r.items.setStackInSlot(3,new ItemStack(Items.RAW_IRON,208));
                r.items.setStackInSlot(4,new ItemStack(Items.RAW_COPPER,126));
                r.items.setStackInSlot(5,new ItemStack(Items.DIAMOND,9));
                r.items.setStackInSlot(0,new ItemStack(Items.COAL,24));
                p.getInventory().setItem(9,new ItemStack(Items.REDSTONE,317));
                p.getInventory().setItem(10,Upgrade.CHEST_2.stack());
                p.getInventory().setItem(11,Upgrade.CHEST_3.stack());
                p.getInventory().setItem(12,new ItemStack(Items.LAVA_BUCKET));
                NetworkHooks.openScreen(p,r,SITE);
            });
        }
        if(t==132) {
            shot(mc,"panel");
            if(!(mc.player.containerMenu instanceof Panel m) || m.getSlot(1).getItem().getCount()!=1585 ||
                m.rig.upgrades.getSlots()!=6 || m.rig.lavaBuckets()<=0 || m.rig.storageLimit(m.getSlot(1).getItem())!=1585 ||
                mc.player.getInventory().getItem(9).getCount()!=317) throw new AssertionError("slot synchronization lost");
            mc.gameMode.handleInventoryMouseClick(m.containerId,1,0,net.minecraft.world.inventory.ClickType.PICKUP,mc.player);
        }
        if(t==146) {
            var panel=mc.player.containerMenu;
            if(panel.getCarried().getCount()!=317 || panel.getSlot(1).getItem().getCount()!=1268)
                throw new AssertionError("invalid pickup "+panel.getCarried()+" left "+panel.getSlot(1).getItem());
            mc.player.closeContainer();
        }
        if(t==155) TitanSettings.requestStack(64);
        if(t==170) SlopeDemo.server(mc,p->NetworkHooks.openScreen(p,(Rig)p.serverLevel().getBlockEntity(SITE),SITE));
        if(t==185) {
            if(StackRules.limit()!=64 || mc.player.containerMenu.getSlot(1).getItem().getCount()!=1268 ||
                mc.player.getInventory().getItem(9).getCount()!=317)
                throw new AssertionError("lower limit truncated inventory");
            mc.player.closeContainer();
            System.out.println("Capacity checks passed");
            mc.stop();
        }
    }
}
