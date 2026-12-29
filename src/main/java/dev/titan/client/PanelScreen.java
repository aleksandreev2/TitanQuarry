package dev.titan.client;

import dev.titan.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import static dev.titan.Panel.*;
import static dev.titan.client.WorkshopUi.*;

public final class PanelScreen extends AbstractContainerScreen<Panel> {
    private final Rig rig;
    private final ItemStack emerald=new ItemStack(Items.EMERALD);
    private final ItemStack coal=new ItemStack(Items.COAL);
    private static final int SURVEY=-1;
    private Button power,fold,size,prev,next,survey,heading;
    private final ItemStack sideIcon=Upgrade.SIDE_DRILL.stack();
    private EditBox input;
    private int previousWidth;
    private Component status,tip;
    private int used;
    private long reserve;
    private boolean alert;

    public PanelScreen(Panel menu,Inventory inv,Component title) {
        super(menu,inv,title);
        rig=menu.rig;
        previousWidth=rig.width;
        imageWidth=310;
        imageHeight=234;
    }

    private static Component tr(String key,Object... args) {
        return Component.translatable("titan."+key,args);
    }

    @Override protected void init() {
        super.init();
        power=key(0,9,183,116,21);
        fold=key(1,9,206,116,20);
        survey=key(SURVEY,68,206,57,20);
        survey.setMessage(tr("bounds.inspect"));
        size=key(RESIZE,9,124,116,20);
        heading=key(SIDE_DRILL,12,32,110,20);
        if(menu.pages()>1) {
            prev=key(PREV,231,55,18,16);
            next=key(NEXT,279,55,18,16);
            prev.setMessage(tr("panel.previous"));
            next.setMessage(tr("panel.next"));
        }
        if(rig.tier.creative()) {
            var draft=input==null ? Integer.toString(rig.width) : input.getValue();
            input=new EditBox(font,leftPos+14,topPos+96,37,19,tr("side"));
            numeric(input);
            input.setValue(draft);
            input.setResponder(s->refresh());
            addRenderableWidget(input);
        }
        update();
        AreaPreview.select(rig);
    }

    int previewSide() { return editing() ? side() : rig.width; }

    private int side() {
        return input==null ? 0 : number(input,3);
    }
    private boolean editing() { return input!=null && menu.sizeEditable() && side()!=rig.width; }
    private void beginEntry() {
        setFocused(input);
        input.moveCursorToEnd();
        input.setHighlightPos(0);
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        boolean select=button==0 && input!=null && menu.sizeEditable() &&
            (size.isMouseOver(x,y) && !editing() || input.isMouseOver(x,y) && !input.isFocused());
        boolean consumed=super.mouseClicked(x,y,button);
        if(select) beginEntry();
        return consumed;
    }
    private void click(int id) {
        if(id==SURVEY) {
            if(!editing() && menu.getCarried().isEmpty()) onClose();
            return;
        }
        if(id==RESIZE && input!=null) {
            if(!menu.sizeEditable() || !rig.tier.allows(side())) return;
            if(!editing()) { beginEntry(); return; }
            id=side()-1;
            setFocused(null);
        }
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);
    }

    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(input!=null && input.isFocused() && menu.sizeEditable()) {
            if(key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER) {
                if(size.active) click(RESIZE);
                return true;
            }
            if(key!=GLFW.GLFW_KEY_ESCAPE && key!=GLFW.GLFW_KEY_TAB) {
                input.keyPressed(key,scan,modifiers);
                return true;
            }
        }
        return super.keyPressed(key,scan,modifiers);
    }

    private Button key(int id,int x,int y,int w,int h) {
        return addRenderableWidget(new Button(leftPos+x,topPos+y,w,h,Component.empty(),b->click(id),s->s.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta) {
                int l=getX(),t=getY();
                boolean primary=active && (id==0 || id==RESIZE && editing());
                int width=getWidth();
                button(g,l,t,width,h,active,isHoveredOrFocused(),primary);
                int ink=!active ? MUTED : primary ? INK : IVORY;
                var f=PanelScreen.this.font;
                if(id==SIDE_DRILL) {
                    centeredFit(g,f,getMessage(),l+width/2,t+6,width-24,active ? AQUA : MUTED);
                    if(active) for(int i=-3;i<=3;i++) {
                        int a=l+width-7-Math.abs(i);
                        g.fill(a,t+9+i,a+2,t+10+i,GOLD);
                    }
                } else if(id==SURVEY) {
                    fit(g,f,getMessage(),l+(width-Math.min(width-6,f.width(getMessage())))/2,t+6,width-6,active ? AQUA : MUTED);
                } else if(id==NEXT || id==PREV) {
                    int sign=id==NEXT ? 1 : -1;
                    for(int i=-3;i<=3;i++) {
                        int a=l+8+sign*(1-Math.abs(i));
                        g.fill(a,t+7+i,a+2,t+8+i,active ? IVORY : RIM);
                    }
                } else if(id==RESIZE && !editing()) {
                    Component dim=tr("size",rig.width,rig.width);
                    fit(g,f,tr("panel.size"),l+7,t+6,90-f.width(dim),ink);
                    g.drawString(f,dim,l+101-f.width(dim),t+6,ink,false);
                    if(active) {
                        for(int i=-3;i<=3;i++) {
                            int a=l+108-Math.abs(i);
                            g.fill(a,t+9+i,a+2,t+10+i,GOLD);
                        }
                    } else {
                        int a=l+105;
                        g.fill(a,t+8,a+7,t+14,RIM);
                        g.fill(a+1,t+5,a+6,t+9,RIM);
                        g.fill(a+2,t+6,a+5,t+8,STEEL);
                    }
                } else if(id==0) {
                    int a=l+(width-Math.min(width-22,f.width(getMessage()))-13)/2;
                    if(rig.running) {
                        g.fill(a,t+6,a+3,t+14,ink);
                        g.fill(a+5,t+6,a+8,t+14,ink);
                    } else for(int i=-4;i<=4;i++) g.fill(a,t+10+i,a+8-Math.abs(i)*2+1,t+11+i,ink);
                    fit(g,f,getMessage(),a+14,t+6,width-22,ink);
                } else centeredFit(g,f,getMessage(),l+width/2,t+6,width-6,ink);
            }
        });
    }

    static boolean syncWidth(boolean editable,int previous,int width,int draft) {
        // A second operator may have resized the quarry while this screen was open.
        return draft!=width && (!editable || draft==previous);
    }

    private void update() {
        boolean sync=input!=null && syncWidth(menu.sizeEditable(),previousWidth,rig.width,side());
        previousWidth=rig.width;
        if(sync) input.setValue(Integer.toString(rig.width)); // Responder refreshes the controls.
        else refresh();
    }

    private void refresh() {
        boolean edit=editing();
        boolean valid=input==null || rig.tier.allows(side());
        heading.visible=rig.has(Upgrade.SIDE_DRILL);
        heading.active=heading.visible && rig.dig()==net.minecraft.core.Direction.DOWN && !rig.running && !edit;
        if(heading.visible) {
            String dir=switch(rig.side.direction()) {
                case 0 -> "left";
                case 1 -> "front";
                case 2 -> "right";
                case 3 -> "back";
                default -> "off";
            };
            heading.setMessage(tr("branch."+dir));
        }
        power.setMessage(tr(rig.running ? "pause" : "start"));
        power.active=!rig.broken() && !edit;
        fold.setMessage(tr(rig.open ? "close" : "open"));
        survey.visible=rig.open && rig.canResize();
        survey.active=survey.visible && !edit && menu.getCarried().isEmpty();
        fold.setWidth(survey.visible ? 57 : 116);
        size.setMessage(edit ? tr("apply") : tr("panel.dimensions",rig.width,rig.width));
        size.active=menu.sizeEditable() && valid;
        if(input!=null) {
            input.setTextColor(valid ? IVORY : RED);
            input.setEditable(menu.sizeEditable());
            input.active=menu.sizeEditable();
        }
        if(prev!=null) {
            prev.active=menu.page()>0;
            next.active=menu.page()+1<menu.pages();
        }
        used=0;
        for(int i=1;i<=rig.tier.slots;i++) if(menu.getSlot(i).hasItem()) used++;
        reserve=menu.reserve();
        var hint=menu.hint(reserve);
        String code=hint.name().toLowerCase(Locale.ROOT);
        String heading=switch(hint) {
            case FUEL -> "state.empty";
            case REPAIR,ACCESS -> "state.broken";
            case WORKING -> "payment.working";
            case START -> "state.ready";
            case RESUME -> "state.paused";
            case CUTTING -> "panel.digging";
            default -> "state."+code;
        };
        alert=rig.broken() && !rig.inService() || hint==Hint.FUEL || hint==Hint.BLOCKED || hint==Hint.FULL || hint==Hint.OBSTRUCTED;
        status=tr(heading);
        tip=tr("panel.tip."+code);
        if(rig.waitingForRoom() && rig.obstruction!=null && hint!=Hint.FULL)
            tip=tr("panel.tip.site_"+code,rig.obstruction.toShortString());
        if(hint==Hint.BLOCKED && rig.running && rig.obstruction!=null)
            tip=tr("panel.tip.site_blocked",rig.obstruction.toShortString());
        if(hint==Hint.FUEL && rig.running) tip=tr("panel.tip.refuel");
        if(hint==Hint.START && rig.tier==RigTier.MINI) tip=tr("panel.tip.mini");
        if(hint==Hint.OPENING && input==null && reserve==0 && !rig.has(Upgrade.PUMP)) tip=tr("panel.tip.prepare");
        if((hint==Hint.START || hint==Hint.OPENING) && input!=null && menu.sizeEditable()) tip=tr("panel.tip.creative");
        if(edit) {
            alert=!valid;
            status=tr(valid ? "panel.new_size" : "panel.invalid");
            tip=valid ? tr("panel.confirm",side(),side()) : tr("panel.range");
        }
    }

    @Override protected void containerTick() {
        super.containerTick();
        if(input!=null) input.tick();
        update();
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        renderBackground(g);
        super.render(g,mx,my,partial);
        int x=mx-leftPos,y=my-topPos;
        if(moduleTooltip(g,mx,my)) return;
        if(!menu.getCarried().isEmpty()) return;
        if(heading.visible && x>=9 && x<125 && y>=9 && y<54) {
            var lines=new ArrayList<Component>();
            lines.add(sideIcon.getHoverName().copy().withStyle(ChatFormatting.GOLD));
            if(rig.dig()!=net.minecraft.core.Direction.DOWN) lines.add(tr("branch.shaft"));
            else {
                lines.add(tr(rig.running ? "branch.lock" : "branch.aim").copy().withStyle(ChatFormatting.AQUA));
                lines.add(tr("branch.tunnel",rig.width,rig.width,Rig.LIMIT));
                if(rig.side.top()>0) {
                    lines.add(tr("branch.entry",rig.getBlockPos().getY()-rig.side.top()+1));
                    if(!rig.running) lines.add(tr("branch.reset").copy().withStyle(ChatFormatting.GOLD));
                } else lines.add(tr("branch.clearance",rig.side.requiredDepth(rig)));
                lines.add(tr("branch.roof").copy().withStyle(ChatFormatting.GRAY));
            }
            g.renderComponentTooltip(font,lines,mx,my);
            return;
        }
        if(x>=132 && x<menu.rackLeft()-2 && y>=9 && y<53) {
            g.renderTooltip(font,tip,mx,my);
            return;
        }
        if(survey.visible && x>=68 && x<125 && y>=206 && y<226) {
            g.renderComponentTooltip(font,List.of(tr(editing() ? "bounds.apply" : "bounds.help",AreaPreview.SECONDS),
                tr("bounds.first").copy().withStyle(ChatFormatting.GOLD)),mx,my);
            return;
        }
        if(x>=9 && x<125) {
            if(y>=72 && y<96 && input==null) {
                g.renderComponentTooltip(font,List.of(tr("hint.fuel"),tr("reserve",reserve).copy().withStyle(ChatFormatting.AQUA),
                    tr("panel.tank",rig.lavaBuckets(),Rig.LAVA_LIMIT).copy().withStyle(ChatFormatting.GOLD),
                    tr("panel.fill_tank").copy().withStyle(ChatFormatting.GRAY)),mx,my);
                return;
            }
            if(y>=97 && y<121 && input==null) {
                g.renderComponentTooltip(font,List.of(
                    tr("payment.title").copy().withStyle(ChatFormatting.GREEN),
                    tr("payment.price",25),tr("payment.rule"),
                    tr(rig.wearOn ? "payment.need" : "hammer.off").copy().withStyle(ChatFormatting.GRAY)),mx,my);
                return;
            }
            if(y>=72 && y<144) {
                g.renderTooltip(font,tr(rig.tier==RigTier.MINI ? "fixed" : !menu.sizeEditable() ? "size_hint" :
                    input!=null ? "size_input" : "panel.cycle"),mx,my);
                return;
            }
            if(y>=146 && y<164) {
                if(rig.wearOn) g.renderComponentTooltip(font,List.of(tr("life",rig.remaining(),rig.tier.life),tr("hammer.use")),mx,my);
                else g.renderTooltip(font,tr("hammer.off"),mx,my);
                return;
            }
            if(y>=164 && y<181) {
                int area=rig.width*rig.width;
                g.renderTooltip(font,moving() ? motionLabel() : tr("panel.layer",rig.index%area,area),mx,my);
                return;
            }
            if(y>=9 && y<69) {
                g.renderComponentTooltip(font,List.of(title,tr("speed",rig.cutTicks()),tr(rig.tier.creative() ?
                    "free" : "economy",rig.blocksForFuel(1600)),rackCount()),mx,my);
                return;
            }
        }
        if(hoveredSlot!=null && menu.isOutputSlot(hoveredSlot.index) && hoveredSlot.hasItem()) {
            var stack=hoveredSlot.getItem();
            var lines=new ArrayList<>(getTooltipFromContainerItem(stack));
            var color=stack.getCount()>rig.storageLimit(stack) ? ChatFormatting.GOLD : ChatFormatting.AQUA;
            lines.add(tr("panel.stored",stack.getCount(),rig.storageLimit(stack)).copy().withStyle(color));
            if(stack.getCount()>stack.getMaxStackSize())
                lines.add(tr("panel.take_stack").copy().withStyle(ChatFormatting.GRAY));
            g.renderTooltip(font,lines,stack.getTooltipImage(),stack,mx,my);
            return;
        }
        renderTooltip(g,mx,my);
    }

    private Component rackCount() {
        int count=0;
        for(int i=0;i<rig.tier.modules;i++) if(menu.getSlot(menu.upgradeStart()+i).hasItem()) count++;
        return tr("panel.upgrades",count,rig.tier.modules).copy().withStyle(ChatFormatting.AQUA);
    }

    private String socketWarning(int target) {
        if(rig.running) return "panel.locked";
        int slot=target-menu.upgradeStart();
        if(!rig.canRemoveModule(slot)) return "panel.storage_full";
        return slot>=rig.tier.modules ? "panel.legacy" : null;
    }

    private String moduleWarning(Upgrade part,int target) {
        if(rig.running) return "panel.locked";
        if(target>=0) {
            var warning=socketWarning(target);
            if(warning!=null) return warning;
        }
        if(part==null) return "panel.module_only";
        boolean full=true;
        for(int i=menu.upgradeStart();i<menu.bagStart();i++) {
            var installed=Upgrade.of(menu.getSlot(i).getItem());
            if(installed==null) {
                if(i-menu.upgradeStart()<rig.tier.modules) full=false;
            }
            else if(installed==part) return "panel.duplicate";
            else if(i!=target && installed.bitHead() && part.bitHead()) return "panel.conflict";
            else if(i!=target && installed.storage() && part.storage()) return "panel.storage_conflict";
        }
        return full && target<0 ? "panel.full_rack" : null;
    }

    private boolean moduleTooltip(GuiGraphics g,int mx,int my) {
        if(hoveredSlot==null) return false;
        boolean socket=menu.isUpgradeSlot(hoveredSlot.index);
        var held=menu.getCarried();
        if(!held.isEmpty()) {
            if(!socket) return false;
            String warning=moduleWarning(Upgrade.of(held),hoveredSlot.index);
            if(warning!=null) g.renderTooltip(font,tr(warning).copy().withStyle(ChatFormatting.GOLD),mx,my);
            return true;
        }
        var stack=hoveredSlot.getItem();
        if(socket && stack.isEmpty()) {
            g.renderComponentTooltip(font,List.of(rackCount(),
                tr(rig.running ? "panel.locked" : "panel.install")),mx,my);
            return true;
        }
        var part=Upgrade.of(stack);
        if(part==null || !socket && hoveredSlot.index<menu.bagStart()) return false;
        String warning=socket ? socketWarning(hoveredSlot.index) : moduleWarning(part,-1);
        var lines=new ArrayList<>(getTooltipFromContainerItem(stack));
        // Keep item details and other mods' tooltips, replacing the generic
        // installation note with the action available in this console.
        lines.removeIf(line->line.getContents() instanceof TranslatableContents t &&
            (t.getKey().equals("titan.upgrade.install") || t.getKey().equals("titan."+warning)));
        if(socket) lines.add(rackCount());
        lines.add(tr(warning!=null ? warning : socket ? "panel.remove" : "panel.install").copy()
            .withStyle(warning!=null ? ChatFormatting.GOLD : ChatFormatting.GREEN));
        g.renderTooltip(font,lines,stack.getTooltipImage(),stack,mx,my);
        return true;
    }

    private void socket(GuiGraphics g,int x,int y,boolean filled) {
        int lamp=rig.running ? RED : filled ? MINT : GOLD;
        g.fill(x-1,y-1,x+17,y+17,INK);
        g.fill(x,y,x+16,y+16,filled ? 0xff626776 : 0xff343640);
        g.fill(x,y,x+16,y+1,0x60000000);
        g.fill(x+4,y+16,x+12,y+17,lamp);
        if(filled) return;
        if(rig.running) {
            g.fill(x+5,y+3,x+11,y+8,MUTED);
            g.fill(x+6,y+4,x+10,y+8,STEEL);
            g.fill(x+4,y+7,x+12,y+13,RIM);
            g.fill(x+7,y+9,x+9,y+12,INK);
        } else {
            for(int i=5;i<=11;i+=3) {
                g.fill(x+2,y+i,x+14,y+i+1,0xffb48b55);
                g.fill(x+i,y+2,x+i+1,y+14,0xffb48b55);
            }
            g.fill(x+4,y+4,x+13,y+13,INK);
            g.fill(x+5,y+5,x+12,y+12,STEEL);
            g.fill(x+6,y+8,x+11,y+9,GOLD);
            g.fill(x+8,y+6,x+9,y+11,GOLD);
        }
    }

    private void inset(GuiGraphics g,int x,int y,int w,int h) {
        g.fill(x,y,x+w,y+h,INK);
        g.fill(x+1,y+1,x+w-1,y+h-1,RECESS);
    }

    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my) {
        var p=g.pose();
        p.pushPose();
        p.translate(leftPos,topPos,0);
        frame(g,0,0,imageWidth,imageHeight);
        g.fill(9,9,125,69,INK);
        if(heading.visible) {
            g.fill(10,10,124,54,RECESS);
            g.renderFakeItem(sideIcon,13,13);
        } else {
            g.fill(10,10,124,54,0xff9b5928);
            QuarryScene.draw(g,11,11,rig,partial);
        }
        g.fill(10,54,124,68,rig.tier.color);
        g.fill(10,54,124,55,0x65ffffff);
        g.fill(10,67,124,68,0x45000000);
        paper(g,132,9,menu.rackLeft()-134,44);
        inset(g,menu.rackLeft(),MODULE_Y-4,301-menu.rackLeft(),44);
        for(int row=-5;row<=5;row++) {
            int a=126+Math.abs(row);
            g.fill(a,30+row,135,31+row,INK);
            if(Math.abs(row)<5) g.fill(a+2,30+row,136,31+row,PAPER);
        }
        if(input!=null) inset(g,9,72,116,49);
        else {
            inset(g,9,72,116,24);
            inset(g,9,97,116,24);
        }
        inset(g,9,147,116,33);
        inset(g,132,70,169,60);
        inset(g,132,144,169,82);
        for(var slot:menu.slots) {
            if(!slot.isActive()) continue;
            int x=slot.x,y=slot.y;
            if(menu.isUpgradeSlot(slot.index)) {
                socket(g,x,y,slot.hasItem());
                continue;
            }
            boolean fee=slot.index==menu.paymentSlot(),fuel=slot.index==0;
            int edge=fuel ? GOLD : fee ? MINT : INK;
            if(fuel || fee) g.fill(x-2,y-2,x+18,y+18,edge);
            g.fill(x-1,y-1,x+17,y+17,INK);
            g.fill(x,y,x+16,y+16,fuel || fee ? 0xff646471 : slot.index<menu.bagStart() ?
                0xff737583 : y==BAG_Y+58 ? 0xff9998a2 : 0xff898b98);
            g.fill(x,y,x+16,y+1,0x45000000);
            g.fill(x,y+15,x+16,y+16,0x38ffffff);
            if((fee || fuel) && !slot.hasItem()) {
                g.renderFakeItem(fee ? emerald : coal,x,y);
                g.fill(RenderType.guiGhostRecipeOverlay(),x,y,x+16,y+16,0xaf282938);
            }
        }
        p.popPose();
    }

    private void right(GuiGraphics g,Component text,int x,int y,int color) {
        g.drawString(font,text,x-font.width(text),y,color,false);
    }
    private boolean moving() { return rig.open ? rig.extension<Rig.DEPLOY : rig.extension>0; }
    private Component motionLabel() { return tr(rig.open ? "state.opening" : "state.closing"); }

    private void meter(GuiGraphics g,int y,int n,int total,int color) {
        g.fill(14,y,120,y+3,0xff494b5b);
        int len=n<=0 ? 0 : Math.min(106,Math.max(1,106*n/total));
        if(len>0) g.fill(14,y,14+len,y+3,color);
    }

    private Component sideStatus() {
        if(rig.dig()!=net.minecraft.core.Direction.DOWN) return tr("branch.shaft");
        if(rig.side.direction()<0) return tr("branch.choose");
        return switch(rig.side.state()) {
            case LOWERING -> tr("branch.lower");
            case UNSAFE -> tr("branch.unsafe");
            case WAITING,CUTTING -> rig.side.top()==0 ? tr("branch.wait") : tr("range",rig.side.index()/(rig.width*rig.width));
            case DONE -> tr("state.end");
            default -> tr("state."+rig.side.state().name().toLowerCase(Locale.ROOT));
        };
    }

    @Override protected void renderLabels(GuiGraphics g,int mx,int my) {
        if(heading.visible) {
            fit(g,font,sideIcon.getHoverName(),32,12,88,GOLD);
            fit(g,font,sideStatus(),32,22,88,rig.side.halted() ? RED : IVORY);
        }
        var name=title.copy().withStyle(ChatFormatting.BOLD);
        centeredFit(g,font,name,67,57,106,INK);
        int room=menu.rackLeft()-147;
        fit(g,font,status.copy().withStyle(ChatFormatting.BOLD),139,14,room,alert ? 0xff9e3419 : 0xff76411c);
        float scale=font.width(tip)<=room*1.85f ? 1 : room<90 ? .72f : .83f;
        g.pose().pushPose();
        g.pose().translate(139,24,0);
        g.pose().scale(scale,scale,1);
        lines(g,font,tip,0,0,(int)(room/scale),Math.round(23/scale),BROWN);
        g.pose().popPose();
        if(input==null) {
            boolean tank=rig.has(Upgrade.PUMP) || rig.lavaBuckets()>0;
            fit(g,font,tr("fuel"),37,75,tank ? 45 : 84,GOLD);
            if(tank) {
                var amount=Component.literal(rig.lavaBuckets()+"/"+Rig.LAVA_LIMIT);
                int drop=111-font.width(amount);
                g.fill(drop+2,75,drop+3,77,0xffffc43e);
                g.fill(drop+1,77,drop+4,79,0xffff9831);
                g.fill(drop,79,drop+5,82,0xffff7128);
                g.fill(drop+1,82,drop+4,83,0xffda4918);
                right(g,amount,120,75,0xffffb160);
            }
            var prompt=rig.has(Upgrade.PUMP) && rig.state!=Rig.State.EMPTY ? "panel.prime" : "panel.coal";
            fit(g,font,reserve>0 ? tr("panel.blocks",reserve) : tr(prompt),37,86,84,IVORY);
            fit(g,font,tr("payment.label"),37,100,84,rig.wearOn ? MINT : MUTED);
            fit(g,font,tr(rig.wearOn ? "panel.fee" : "unlimited"),37,111,84,rig.wearOn ? IVORY : MUTED);
        } else {
            fit(g,font,tr("panel.side"),15,79,104,AQUA);
            g.drawString(font,"5 – 128",61,97,IVORY,false);
            fit(g,font,tr("panel.unit"),61,107,57,MUTED);
        }
        if(rig.wearOn) {
            int life=rig.remaining(), percent=life==0 ? 0 : Math.max(1,life*100/rig.tier.life);
            int tone=percent<20 ? RED : GOLD;
            fit(g,font,tr("settings.wear"),14,149,78,IVORY);
            right(g,Component.literal(percent+"%"),120,149,tone);
            meter(g,159,life,rig.tier.life,tone);
        } else {
            centeredFit(g,font,tr("unlimited"),67,150,105,MINT);
            meter(g,159,1,1,MINT);
        }
        int area=rig.width*rig.width;
        String mode=rig.dig().getAxis().isHorizontal() ? "wall" : rig.dig().getName();
        boolean deploying=moving();
        int progress=rig.open ? rig.extension : Rig.DEPLOY-rig.extension;
        var distance=deploying ? Component.literal((100*progress/Rig.DEPLOY)+"%") : tr("panel.metres",rig.index/area);
        fit(g,font,deploying ? motionLabel() : tr("dir."+mode),14,165,Math.max(1,102-font.width(distance)),IVORY);
        right(g,distance,120,165,AQUA);
        if(deploying) meter(g,175,progress,Rig.DEPLOY,AQUA);
        else meter(g,175,rig.index%area,area,AQUA);
        int factor=Upgrade.multiplier(rig.upgradeMask());
        var output=tr("output").copy();
        if(factor>1) output.append(Component.literal(" ×"+factor).withStyle(ChatFormatting.GOLD));
        if(prev!=null) {
            centered(g,font,Component.literal((menu.page()+1)+"/"+menu.pages()),264,59,IVORY);
            var counter=Component.literal(used+"/"+rig.tier.slots);
            int left=Math.max(193,228-font.width(counter));
            fit(g,font,output,134,59,left-137,IVORY);
            fit(g,font,counter,left,59,228-left,MUTED);
        } else {
            fit(g,font,output,134,59,56,IVORY);
            var filled=tr("panel.filled",used,rig.tier.slots);
            fit(g,font,filled,Math.max(194,298-font.width(filled)),59,104,MUTED);
        }
        if(rig.tier==RigTier.MINI) {
            fit(g,font,tr("speed",rig.cutTicks()),139,98,156,AQUA);
            fit(g,font,tr("economy",rig.blocksForFuel(1600)),139,112,156,IVORY);
        }
        var exit=tr(survey.active ? "bounds.exit" : "panel.exit");
        int divider=Math.max(202,299-font.width(exit));
        fit(g,font,playerInventoryTitle,134,133,divider-139,IVORY);
        fit(g,font,exit,divider,133,299-divider,survey.active ? AQUA : MUTED);
    }
}
