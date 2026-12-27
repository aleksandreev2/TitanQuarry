package dev.titan;

import java.io.File;
import com.mojang.blaze3d.platform.InputConstants;
import dev.titan.client.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraftforge.network.NetworkHooks;
import org.lwjgl.glfw.GLFW;

/** Only runs in the opt-in development world with -Ppreview -Ptiers. */
final class Showcase {
    private static Villager npc;
    private static final BlockPos CREATIVE=new BlockPos(4,-52,-2), TITAN=new BlockPos(-2,-52,-2);
    private static final Block[] BLOCKS={Titan.SHORT.get(),Titan.CORE.get(),Titan.SUPER.get(),Titan.GIANT.get(),Titan.FREE.get()};
    static void build(ServerPlayer player) {
        var l=player.serverLevel();
        l.setDayTime(3500);
        l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());
        for(int x=-16;x<=16;x++) for(int z=-8;z<14;z++) {
            l.setBlock(new BlockPos(x,-54,z),(Math.abs(x)<7 ?
                ((Math.abs(x)==5 || z==-1) ? Blocks.POLISHED_DEEPSLATE : Blocks.STONE_BRICKS) : Blocks.GRASS_BLOCK).defaultBlockState(),2);
        }
        for(int x=-10;x<=10;x++) for(int y=0;y<=5;y++) {
            Block b=Math.abs(x)%6==0 || y==5 ? Blocks.STRIPPED_SPRUCE_LOG :
                y<2 ? Blocks.DEEPSLATE_BRICKS : y==4 ? Blocks.CUT_COPPER : Blocks.SPRUCE_PLANKS;
            l.setBlock(new BlockPos(x,y-53,-4),b.defaultBlockState(),2);
        }
        for(int x:new int[]{-5,-1,1,5}) {
            l.setBlockAndUpdate(new BlockPos(x,-50,-3),Blocks.SPRUCE_PLANKS.defaultBlockState());
            l.setBlockAndUpdate(new BlockPos(x,-49,-3),Blocks.LANTERN.defaultBlockState());
        }
        for(int i=0;i<5;i++) {
            var p=new BlockPos(-4+2*i,-52,-2);
            l.setBlockAndUpdate(p.below(),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            l.setBlockAndUpdate(p,BLOCKS[i].defaultBlockState());
            Rig r=(Rig)l.getBlockEntity(p);
            r.open=false;
            r.state=Rig.State.CLOSED;
            if(i==1) {
                r.items.setStackInSlot(0,new ItemStack(Items.COAL,17));
                r.fuel=940;
                r.capacity=1600;
                r.restoreWear(3300);
                int j=1;
                for(var item:new Item[]{Items.COBBLESTONE,Items.RAW_IRON,Items.RAW_COPPER,Items.COAL,Items.FLINT,Items.DIAMOND})
                    r.items.setStackInSlot(j++,new ItemStack(item,40/j));
            }
            if(i==4) r.items.setStackInSlot(28,new ItemStack(Items.GOLD_INGOT,26));
            l.sendBlockUpdated(p,r.getBlockState(),r.getBlockState(),2);
        }
        l.setBlockAndUpdate(new BlockPos(-1,-53,0),Blocks.ANVIL.defaultBlockState());
        l.setBlockAndUpdate(new BlockPos(1,-53,0),Blocks.CRAFTING_TABLE.defaultBlockState());
        player.getInventory().add(new ItemStack(Titan.HAMMER.get()));
        for(var b:BLOCKS) if(b!=Titan.FREE.get()) player.getInventory().add(new ItemStack(b));
        player.teleportTo(l,.5,-53,4.1,180,6);
    }

    private static void server(Minecraft mc,java.util.function.Consumer<ServerPlayer> op) {
        var server=mc.getSingleplayerServer();
        server.execute(()->op.accept(server.getPlayerList().getPlayers().get(0)));
    }
    private static void shot(Minecraft mc,String name) throws Exception {
        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            img.writeToFile(new File("titan-"+name+".png"));
        }
        System.out.println("Workshop "+name+" "+mc.screen);
    }
    private static void click(Minecraft mc,int w,int h,int x,int y) {
        var s=mc.screen;
        if(s==null || !s.mouseClicked((s.width-w)/2+x,(s.height-h)/2+y,0))
            throw new AssertionError("Missing button at "+x+","+y+" in "+s);
    }
    private static void open(Minecraft mc,BlockPos p) {
        server(mc,player->NetworkHooks.openScreen(player,(Rig)player.serverLevel().getBlockEntity(p),p));
    }
    static void tick(Minecraft mc,int t) throws Exception {
        if(t==24) mc.screen.onClose();
        if(t==28) TitanSettings.request(TitanSettings.Action.OPEN);
        if(t==39) shot(mc,"settings");
        if(t==41) click(mc,306,214,245,20);
        if(t==44 || t==75) click(mc,306,214,264,93);
        if(t==55) shot(mc,"disabled");
        if(t==58) {
            var grant=mc.screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.Button b
                && b.getMessage().equals(net.minecraft.network.chat.Component.translatable("titan.settings.give")))
                .map(net.minecraft.client.gui.components.Button.class::cast).findFirst().orElseThrow();
            if(grant.active) throw new AssertionError("Creative Titan button enabled without cheats");
            // A direct request must also be rejected by the integrated server.
            TitanSettings.request(TitanSettings.Action.GIVE);
        }
        if(t==70) {
            if(mc.player.getInventory().countItem(Titan.CREATIVE.get())!=0)
                throw new AssertionError("Creative Titan granted without cheats");
            shot(mc,"no-cheats");
        }
        if(t==84 || t==120) mc.setScreen(null);
        if(t==90) KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_L));
        if(t==94) shot(mc,"hotkey");
        if(t==95) click(mc,306,214,57,170);
        if(t==98) shot(mc,"tutorial");
        if(t==99) click(mc,312,224,264,204);
        if(t==101) shot(mc,"step2");
        if(t==102) click(mc,312,224,57,175);
        if(t==105) shot(mc,"recipes");
        if(t==106) click(mc,312,220,69,147);
        if(t==109) click(mc,312,220,161,115);
        if(t==111) shot(mc,"ingredients");
        if(t==112) click(mc,312,220,272,20);
        if(t==114) mc.screen.onClose();
        if(t==116 && !(mc.screen instanceof TitanSettingsScreen)) throw new AssertionError("Lost settings");
        if(t==113) {
            mc.options.fov().set(61);
            server(mc,p->System.out.println("Workshop granted "+p.getInventory().countItem(Titan.CREATIVE.get())+
                " wear "+TitanSettings.wear(p.serverLevel())));
        }
        if(t==123) shot(mc,"grades");
        if(t==126) open(mc,CREATIVE);
        if(t==135) {
            creativeInput(mc,"1280");
            mc.screen.keyPressed(GLFW.GLFW_KEY_ENTER,0,0);
        }
        if(t==137) {
            if(!(mc.screen instanceof PanelScreen panel) || panel.getMenu().rig.width==128)
                throw new AssertionError("long input applied as 128");
            var field=(EditBox)panel.getFocused();
            field.moveCursorToEnd();
            field.setHighlightPos(0);
            field.insertText("128");
        }
        if(t==139) click(mc,310,234,69,133);
        if(t==149) click(mc,310,234,290,62);
        if(t==162) {
            shot(mc,"creative");
            server(mc,p->{
                var r=(Rig)p.serverLevel().getBlockEntity(CREATIVE);
                System.out.println("Workshop width "+r.width+" page "+((Panel)p.containerMenu).page());
                if(r.width!=128 || ((Panel)p.containerMenu).page()!=1) throw new AssertionError("Creative size/page mismatch");
                if(r.open) r.command(1);
            });
        }
        if(t==166 || t==203) mc.player.closeContainer();
        if(t==176) server(mc,p->{
            var r=(Rig)p.serverLevel().getBlockEntity(TITAN);
            r.open=true;
            r.index=81*5+46;
            r.extension=Rig.DEPLOY;
            r.payment.setStackInSlot(0,new ItemStack(Items.EMERALD,5));
            r.command(0);
            NetworkHooks.openScreen(p,r,TITAN);
        });
        if(t==192) {
            if(!(mc.screen instanceof PanelScreen s) || !s.getMenu().rig.running) throw new AssertionError("Not running");
            shot(mc,"panel");
        }
        if(t==194) click(mc,310,234,76,194);
        if(t==201) shot(mc,"paused");
        if(t==212) {
            mc.options.fov().set(50);
            server(mc,p->{
                var l=p.serverLevel();
                npc=EntityType.VILLAGER.create(l);
                npc.setNoAi(true);
                npc.moveTo(.5,-53,.5,0,0);
                npc.setYHeadRot(0);
                npc.setYBodyRot(0);
                l.addFreshEntity(npc);
                p.teleportTo(l,.5,-53,3.6,180,12);
            });
        }
        if(t==228) {
            // The first-login guide may already occupy the first hotbar slot.
            var bag=mc.player.getInventory();
            int hammer=bag.findSlotMatchingItem(new ItemStack(Titan.HAMMER.get()));
            if(hammer<0 || hammer>=9) throw new AssertionError("Missing hammer in the hotbar");
            bag.selected=hammer;
            server(mc,p->{
                p.getInventory().selected=hammer;
                p.interactOn(npc,InteractionHand.MAIN_HAND);
                System.out.println("Workshop mechanic "+Mechanic.trained(npc));
            });
        }
        if((t==240 || t==262) && !(mc.screen instanceof MechanicScreen))
            throw new AssertionError("Mechanic dialogue missing at tick "+t);
        if((t==242 || t==266) && mc.screen instanceof MechanicScreen s) s.onClose();
        if(t==246) shot(mc,"mechanic");
        if(t==248) {
            mc.options.fov().set(60);
            mc.player.getInventory().selected=8;
            mc.options.hideGui=false;
            server(mc,p->{ p.getInventory().selected=8; p.interactOn(npc,InteractionHand.MAIN_HAND); });
        }
        if(t==262) shot(mc,"talk");
        if(t==270) server(mc,p->{
            var level=p.serverLevel();
            Rig r=(Rig)level.getBlockEntity(CREATIVE);
            if(r.width!=128) return;
            level.setBlockAndUpdate(r.target(),Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(r.target().east(),Blocks.BEDROCK.defaultBlockState());
            r.extension=Rig.DEPLOY;
            r.command(0);
        });
        if(t==292) server(mc,p->{
            Rig r=(Rig)p.serverLevel().getBlockEntity(CREATIVE);
            System.out.println("Workshop max trial "+r.width+" "+r.index+" "+r.state+" "+r.items.getStackInSlot(1));
        });
        if(t==300) mc.stop();
    }

    private static void expect(Minecraft mc,Panel.Hint hint,String shot) throws Exception {
        if(!(mc.screen instanceof PanelScreen s) || s.getMenu().hint()!=hint)
            throw new AssertionError("Expected panel hint "+hint);
        shot(mc,shot);
    }

    /** Recorded tour, followed by extra checks in the same disposable world. */
    static void tour(Minecraft mc,int t) throws Exception {
        if(t==24) mc.screen.onClose();
        if(t==28) TitanSettings.request(TitanSettings.Action.OPEN);
        if(t==60) shot(mc,"settings");
        if(t==90) click(mc,306,214,57,170);
        if(t==115) shot(mc,"tutorial");
        if(t==148) click(mc,312,224,264,204);
        if(t==175) shot(mc,"step2");
        if(t==205) click(mc,312,224,57,175);
        if(t==208) click(mc,312,220,69,147);
        if(t==225) click(mc,312,220,161,115);
        if(t==245) shot(mc,"ingredients");
        if(t==267) server(mc,p->{
            var level=p.serverLevel();
            var r=(Rig)level.getBlockEntity(TITAN);
            r.open=true;
            r.extension=Rig.DEPLOY;
            for(int i=0;i<9;i++) {
                r.index=81*5+46+i;
                level.setBlockAndUpdate(r.target(),Blocks.STONE.defaultBlockState());
            }
            r.index=81*5+46;
            r.payment.setStackInSlot(0,new ItemStack(Items.EMERALD,5));
            r.state=Rig.State.READY;
            r.restoreWear(3300);
            NetworkHooks.openScreen(p,r,TITAN);
        });
        if(t==290) expect(mc,Panel.Hint.RESUME,"ready");
        if(t==312 || t==402) click(mc,310,234,69,194);
        if(t==360) expect(mc,Panel.Hint.CUTTING,"panel");
        if(t==426) expect(mc,Panel.Hint.RESUME,"paused");
        if(t==450) server(mc,p->{
            var r=(Rig)p.serverLevel().getBlockEntity(TITAN);
            r.payment.setStackInSlot(0,ItemStack.EMPTY);
            r.restoreWear(r.tier.life);
        });
        if(t==465) expect(mc,Panel.Hint.REPAIR,"broken");
        if(t==471) server(mc,p->{
            var r=(Rig)p.serverLevel().getBlockEntity(TITAN);
            r.items.setStackInSlot(0,ItemStack.EMPTY);
            r.fuel=0;
            r.restoreWear(0);
        });
        if(t==485) expect(mc,Panel.Hint.FUEL,"fuel");
        if(t==495 || t==560) mc.player.closeContainer();
        if(t==501) open(mc,CREATIVE);
        if(t==510) creativeInput(mc,"129");
        if(t==519) {
            shot(mc,"invalid");
            var s=(PanelScreen)mc.screen;
            if(s.mouseClicked((s.width-310)/2+69,(s.height-234)/2+194,0) && s.getMenu().rig.running)
                throw new AssertionError("Invalid start");
        }
        if(t==525) {
            var s=(PanelScreen)mc.screen;
            if(s.getMenu().rig.running) throw new AssertionError("Started with invalid size");
            var field=s.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
            s.setFocused(field);
            field.setValue("128");
            s.keyPressed(GLFW.GLFW_KEY_ENTER,0,0);
        }
        if(t==535) click(mc,310,234,290,62);
        if(t==549) {
            if(!(mc.screen instanceof PanelScreen s) || s.getMenu().rig.width!=128 || s.getMenu().page()!=1)
                throw new AssertionError("Size or page mismatch");
            shot(mc,"creative");
        }
        if(t==565) server(mc,p->{
            var pos=new BlockPos(-4,-52,-2);
            var r=(Rig)p.serverLevel().getBlockEntity(pos);
            r.open=true;
            r.extension=Rig.DEPLOY;
            r.state=Rig.State.READY;
            r.items.setStackInSlot(0,new ItemStack(Items.COAL,2));
            r.restoreWear(0);
            NetworkHooks.openScreen(p,r,pos);
        });
        if(t==580) expect(mc,Panel.Hint.START,"mini");
    }

    private static void creativeInput(Minecraft mc,String number) {
        if(!(mc.screen instanceof PanelScreen s)) throw new AssertionError("Missing controls");
        click(mc,310,234,62,133);
        if(!(s.getFocused() instanceof EditBox input)) throw new AssertionError("Resize didn't focus field");
        for(char c:number.toCharArray()) {
            s.keyPressed(GLFW.GLFW_KEY_0+c-'0',0,0);
            s.charTyped(c,0);
        }
        if(!input.getValue().equals(number)) throw new AssertionError("Incorrect size "+input.getValue());
    }
}
