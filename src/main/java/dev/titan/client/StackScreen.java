package dev.titan.client;

import dev.titan.StackRules;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import static dev.titan.client.WorkshopUi.*;

final class StackScreen extends Screen {
    private static final int W=272,H=192;
    final TitanSettingsScreen parent;
    private final ItemStack chest=new ItemStack(Items.CHEST);
    private int x,y,previousLimit;
    private EditBox field;
    private Button apply;
    private static Component tr(String key,Object... args) {
        return Component.translatable("titan.settings."+key,args);
    }
    StackScreen(TitanSettingsScreen parent) {
        super(tr("stacks_title"));
        this.parent=parent;
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override protected void init() {
        x=(width-W)/2;
        y=(height-H)/2;
        String value=field==null ? Integer.toString(parent.stackSize()) : field.getValue();
        field=addRenderableWidget(new EditBox(font,x+128,y+67,129,20,title));
        numeric(field);
        previousLimit=parent.stackSize();
        field.setValue(value);
        field.setEditable(parent.mayEdit());
        int i=0;
        for(int n:new int[]{64,128,256,512,1024})
            key(12+50*i++,94,48,Component.literal(Integer.toString(n)),false,()->{
                field.setValue(Integer.toString(n));
                select();
            }).active=parent.mayEdit();
        key(12,157,95,CommonComponents.GUI_BACK,false,this::onClose);
        apply=key(112,157,148,tr("stacks_apply"),true,this::submit);
        field.setResponder(s->refresh());
        refresh();
        if(parent.mayEdit()) select();
    }
    private void select() {
        setInitialFocus(field);
        field.moveCursorToEnd();
        field.setHighlightPos(0);
    }
    private int count() { return number(field,9); }
    private void refresh() {
        int n=count();
        field.setTextColor(StackRules.valid(n)?MINT:RED);
        apply.active=parent.mayEdit() && StackRules.valid(n) && n!=parent.stackSize();
    }
    private void submit() {
        if(apply.active) { parent.saveStack(count()); onClose(); }
    }
    @Override public void tick() {
        int limit=parent.stackSize();
        if(previousLimit!=limit && count()==previousLimit) field.setValue(Integer.toString(limit));
        previousLimit=limit;
        field.setEditable(parent.mayEdit());
        field.tick();
        refresh();
    }
    @Override public boolean keyPressed(int key,int scan,int mod) {
        if(field.isFocused() && (key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER)) { submit(); return true; }
        return super.keyPressed(key,scan,mod);
    }
    private Button key(int dx,int dy,int w,Component text,boolean gold,Runnable action) {
        return addRenderableWidget(new Button(x+dx,y+dy,w,22,text,b->action.run(),s->s.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta) {
                button(g,getX(),getY(),w,22,active,isHoveredOrFocused(),gold);
                centeredFit(g,font,text,getX()+w/2,getY()+7,w-8,!active?MUTED:gold?INK:IVORY);
            }
        });
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        renderBackground(g);
        frame(g,x,y,W,H);
        paper(g,x+10,y+9,W-20,50);
        g.renderItem(chest,x+16,y+12);
        fit(g,font,title,x+37,y+16,W-54,0xff87481c);
        lines(g,font,tr("stacks_body"),x+17,y+29,W-34,24,BROWN);
        fit(g,font,tr("stacks_now",parent.stackSize()),x+14,y+73,109,IVORY);
        int n=count();
        boolean valid=StackRules.valid(n);
        Component info=!parent.mayEdit() ? tr("locked") : !valid ? tr("stacks_range",StackRules.MAX)
            : n<parent.stackSize() ? tr("stacks_lower") : tr("stacks_example",n*5);
        g.fill(x+12,y+122,x+260,y+151,RECESS);
        lines(g,font,info,x+19,y+126,234,21,valid ? n<parent.stackSize()?GOLD:AQUA : RED);
        super.render(g,mx,my,delta);
    }
}
