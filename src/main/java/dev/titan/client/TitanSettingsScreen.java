package dev.titan.client;

import dev.titan.Titan;
import dev.titan.TitanSettings;
import dev.titan.TitanSettings.*;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import static dev.titan.client.FirstShift.tr;
import static dev.titan.client.WorkshopUi.*;

public final class TitanSettingsScreen extends Screen {
    private static final int W=306,H=214;
    private final ItemStack hammer=new ItemStack(Titan.HAMMER.get()), creative=new ItemStack(Titan.CREATIVE.get());
    private Villager actor;
    private Reply state;
    private boolean waiting,admin;
    private FirstShift lesson;
    private int left,top,noticeTime;
    private final ModVolume volume=ModVolume.current();
    private Button wear,give,mute,stack;
    private VolumeSlider slider;

    public TitanSettingsScreen(Reply initial) {
        super(label("title"));
        state=initial;
        if(initial.welcome()) lesson=new FirstShift(true);
    }
    private static Component label(String id,Object... args) {
        return Component.translatable("titan.settings."+id,args);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override protected void init() {
        left=(width-W)/2;
        top=(height-H)/2;
        if(actor==null) actor=portrait(minecraft.level);
        wear=give=mute=stack=null;
        slider=null;
        if(lesson!=null) {
            var next=lesson.page==0 ? tr("start") : lesson.page==FirstShift.COUNT-1 ? tr("finish") : label("next");
            key(193,184,104,22,next,ItemStack.EMPTY,true,()->turn(1));
            key(118,184,71,22,CommonComponents.GUI_BACK,ItemStack.EMPTY,false,()->turn(-1)).active=lesson.page>0;
            key(9,184,100,22,tr("skip"),ItemStack.EMPTY,false,this::onClose);
            lesson.ingredients(left,top,b->addRenderableWidget(b));
            return;
        }
        admin &= state.editable();
        if(state.editable()) {
            tab(118,71,false);
            tab(191,106,true);
        }
        key(9,159,100,22,label("guide"),new ItemStack(Titan.GUIDE.get()),false,
            ()->minecraft.setScreen(new GuideScreen(this)));
        key(9,184,100,22,label("recipes"),new ItemStack(Items.CRAFTING_TABLE),false,
            ()->minecraft.setScreen(new RecipesScreen(this)));
        if(admin) {
            wear=key(233,84,59,19,Component.empty(),ItemStack.EMPTY,false,
                ()->send(state.wear() ? Action.DISABLE : Action.ENABLE));
            give=key(233,135,59,19,label("give"),ItemStack.EMPTY,false,()->send(Action.GIVE));
            stack=key(118,184,96,22,Component.empty(),ItemStack.EMPTY,false,
                ()->minecraft.setScreen(new StackScreen(this)));
            stack.setTooltip(Tooltip.create(label("stacks_body")));
            wear.setTooltip(Tooltip.create(label("scope")));
            refresh();
        } else {
            key(118,110,179,27,tr("replay"),new ItemStack(Titan.MINI.get()),true,()->{
                lesson=new FirstShift(false);
                redraw();
            });
            mute=key(118,146,25,24,Component.empty(),ItemStack.EMPTY,false,()->{
                volume.toggle();
                volume.save();
                slider.updateMessage();
            });
            slider=addRenderableWidget(new VolumeSlider(left+146,top+146));
            slider.updateMessage();
        }
        var hint=label("shortcut",SettingsClient.binding()).copy();
        if(SettingsClient.sharedKey(minecraft)) hint.append("\n").append(label("advancements",SettingsClient.KEY.getTranslatedKeyMessage()));
        key(admin?219:118,184,admin?78:179,22,CommonComponents.GUI_DONE,ItemStack.EMPTY,admin,this::onClose)
            .setTooltip(Tooltip.create(hint));
    }

    private void tab(int x,int w,boolean world) {
        var caption=tr(world ? "tab_admin" : "tab_main");
        var tab=addRenderableWidget(new Button(left+x,top+9,w,23,caption,b->{
            admin=world;
            redraw();
        },s->s.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta) {
                int a=getX(),b=getY();
                boolean current=world==admin;
                button(g,a,b,w,23,true,isHoveredOrFocused(),false);
                if(current) {
                    g.fill(a+1,b+1,a+w-1,b+21,RECESS);
                    g.fill(a+1,b+20,a+w-1,b+22,GOLD);
                }
                centeredFit(g,font,getMessage(),a+w/2,b+7,w-9,current?GOLD:IVORY);
            }
        });
        tab.active=world!=admin;
    }

    private void redraw() {
        rebuildWidgets();
        minecraft.getNarrator().sayNow(getNarrationMessage());
    }
    @Override public Component getNarrationMessage() {
        if(lesson!=null) return lesson.narration();
        return title.copy().append(". ").append(admin ? tr("tab_admin") : tr("tab_main"));
    }
    private void turn(int delta) {
        if(lesson.page+delta<0) return;
        if(lesson.page+delta>=FirstShift.COUNT) { onClose(); return; }
        lesson.turn(delta);
        redraw();
        if(ModVolume.gain()>0) minecraft.player.playSound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,.4f*ModVolume.gain(),1.07f);
    }
    @Override public void onClose() {
        if(lesson!=null) {
            boolean acknowledge=lesson.automatic;
            lesson=null;
            if(!acknowledge) { redraw(); return; }
            TitanSettings.request(Action.SEEN);
        }
        super.onClose();
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(lesson!=null) {
            switch(key) {
                case GLFW.GLFW_KEY_LEFT,GLFW.GLFW_KEY_PAGE_UP -> { turn(-1); return true; }
                case GLFW.GLFW_KEY_RIGHT,GLFW.GLFW_KEY_PAGE_DOWN -> { turn(1); return true; }
                case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER,GLFW.GLFW_KEY_SPACE -> {
                    if(getFocused()==null) { turn(1); return true; }
                }
            }
        }
        return super.keyPressed(key,scan,modifiers);
    }

    private Button key(int x,int y,int w,int h,Component text,ItemStack icon,boolean gold,Runnable action) {
        return addRenderableWidget(new Button(left+x,top+y,w,h,text,b->action.run(),s->s.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta) {
                int a=getX(),b=getY();
                boolean bright=gold && active;
                button(g,a,b,w,h,active,isHoveredOrFocused(),bright);
                int ink=!active ? MUTED : bright ? INK : IVORY;
                var f=TitanSettingsScreen.this.font;
                if(this==mute) speaker(g,a+5,b+5,volume.level()==0);
                else if(!icon.isEmpty()) {
                    g.fill(a+2,b+2,a+24,b+h-3,bright ? 0x25ffffff : 0x35000000);
                    g.renderItem(icon,a+5,b+(h-16)/2);
                    fit(g,f,getMessage(),a+28,b+(h-8)/2,w-32,ink);
                } else if(this==wear) {
                    int shaft=state.wear() ? 0xff27725b : 0xff30313c;
                    g.fill(a+5,b+4,a+24,b+14,INK);
                    g.fill(a+6,b+5,a+23,b+13,shaft);
                    int l=a+(state.wear() ? 15 : 7);
                    g.fill(l,b+6,l+7,b+12,state.wear() ? MINT : MUTED);
                    centeredFit(g,f,getMessage(),a+40,b+5,29,ink);
                } else {
                    int textWidth=Math.min(w-8,f.width(getMessage()));
                    fit(g,f,getMessage(),a+(w-textWidth)/2,b+(h-9)/2,w-8,ink);
                }
            }
        });
    }

    private static void speaker(GuiGraphics g,int x,int y,boolean muted) {
        int color=muted ? MUTED : GOLD;
        g.fill(x,y+5,x+3,y+10,color);
        for(int i=0;i<5;i++) g.fill(x+3+i,y+5-i,x+4+i,y+10+i,color);
        if(muted) {
            for(int i=0;i<5;i++) {
                g.fill(x+10+i,y+5+i,x+12+i,y+7+i,RED);
                g.fill(x+10+i,y+9-i,x+12+i,y+11-i,RED);
            }
        } else {
            g.fill(x+10,y+5,x+12,y+10,IVORY);
            g.fill(x+13,y+3,x+15,y+5,IVORY);
            g.fill(x+14,y+5,x+16,y+10,IVORY);
            g.fill(x+13,y+10,x+15,y+12,IVORY);
        }
    }

    private final class VolumeSlider extends AbstractSliderButton {
        private final Component caption=label("volume");

        VolumeSlider(int x,int y) { super(x,y,150,24,Component.empty(),0); }

        @Override protected void applyValue() {
            volume.set((int)Math.round(value*100));
        }
        @Override protected void updateMessage() {
            value=volume.level()/100d;
            setMessage(caption.copy().append(" "+volume.level()+"%"));
            boolean silent=volume.level()==0;
            if(silent) IndustryAudio.silence(minecraft.getSoundManager());
            Component action=silent ? label("restore",volume.restoreLevel()+"%") : label("mute");
            mute.setMessage(action);
            mute.setTooltip(Tooltip.create(action));
        }
        @Override public void renderWidget(GuiGraphics g,int mx,int my,float delta) {
            int x=getX(),y=getY(),end=x+width,knob=x+(int)Math.round(value*(width-8));
            int accent=volume.level()==0 ? RED : GOLD;
            boolean hot=isHoveredOrFocused();
            g.fill(x,y,end,y+height,hot ? IVORY : INK);
            g.fill(x+1,y+1,end-1,y+height-1,RECESS);
            fit(g,font,caption,x+5,y+3,width-40,IVORY);
            var percent=Component.literal(volume.level()+"%");
            g.drawString(font,percent,end-5-font.width(percent),y+3,accent,false);
            g.fill(x+4,y+14,end-4,y+20,INK);
            g.fill(x+4,y+15,knob+4,y+19,GOLD);
            for(int i=1;i<10;i++) {
                int tick=x+4+Math.round(i*(width-8)/10f);
                g.fill(tick,y+15,tick+1,y+19,tick<knob+4 ? 0xff9e5c20 : RIM);
            }
            button(g,knob,y+12,8,10,true,hot,true);
            g.fill(knob+3,y+14,knob+5,y+19,BROWN);
        }
    }

    @Override public boolean mouseClicked(double x,double y,int button) {
        boolean consumed=super.mouseClicked(x,y,button);
        // A tab or lesson button can replace itself during the click.
        if(getFocused()!=null && !children().contains(getFocused())) setFocused(null);
        return consumed;
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        volume.save();
        return super.mouseReleased(x,y,button);
    }
    @Override public boolean keyReleased(int key,int scan,int modifiers) {
        volume.save();
        return super.keyReleased(key,scan,modifiers);
    }
    @Override public void removed() {
        volume.save();
        super.removed();
    }

    private void send(Action action) {
        if(!mayEdit() || action==Action.GIVE && !state.canGive()) return;
        waiting=true;
        refresh();
        TitanSettings.request(action);
    }

    int stackSize() { return state.stackSize(); }
    boolean mayEdit() { return state.editable() && !waiting; }
    void saveStack(int count) {
        if(!mayEdit()) return;
        waiting=true;
        refresh();
        TitanSettings.requestStack(count);
    }
    private void refresh() {
        if(stack==null) return;
        stack.setMessage(label("stacks",state.stackSize()));
        stack.active=!waiting;
        wear.setMessage(label(state.wear() ? "on" : "off"));
        wear.active=mayEdit();
        give.active=mayEdit() && state.canGive();
        give.setTooltip(state.canGive() ? null : Tooltip.create(label("cheats_required")));
    }
    void update(Reply reply) {
        boolean permissions=state.editable()!=reply.editable();
        state=reply;
        if(reply.notice()!=Notice.NONE) {
            waiting=false;
            noticeTime=90;
        }
        if(permissions && lesson==null && minecraft!=null && minecraft.screen==this) rebuildWidgets();
        else refresh();
    }
    @Override public void tick() {
        if(lesson!=null) lesson.tick();
        if(noticeTime>0) noticeTime--;
    }

    private Component note() {
        if(!state.editable()) return label("locked");
        if(waiting) return label("pending");
        if(noticeTime>0 && state.notice()!=Notice.NONE && state.notice()!=Notice.CHEATS_REQUIRED)
            return label(state.notice().name().toLowerCase(Locale.ROOT));
        return label("scope");
    }
    private void option(GuiGraphics g,int y,ItemStack icon,String name,String detail) {
        g.fill(118,y,297,y+48,INK);
        g.fill(119,y+1,296,y+47,RECESS);
        g.renderItem(icon,123,y+4);
        fit(g,font,label(name),143,y+8,87,IVORY);
        lines(g,font,label(detail),125,y+23,165,21,MUTED);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        renderBackground(g);
        var p=g.pose();
        p.pushPose();
        p.translate(left,top,0);
        frame(g,0,0,W,H);
        float time=lesson==null ? 60 : lesson.time(delta,minecraft.options.screenEffectScale().get()>0);
        if(lesson!=null) lesson.draw(g,font,mx-left,my-top,time);
        else {
            if(!state.editable()) centeredFit(g,font,title.copy().withStyle(ChatFormatting.BOLD),207,16,170,GOLD);
            int height=admin?41:68;
            paper(g,118,36,179,height);
            for(int row=-7;row<=7;row++) {
                int x=110+Math.abs(row);
                g.fill(x,56+row,121,57+row,INK);
                if(Math.abs(row)<7) g.fill(x+2,56+row,122,57+row,PAPER);
            }
            if(admin) {
                lines(g,font,note(),126,42,163,28,BROWN);
                option(g,80,hammer,"wear",state.wear() ? "repair" : "unlimited");
                option(g,131,creative,"creative",state.canGive() ? "size" : "cheats_required");
            } else {
                fit(g,font,tr("home").copy().withStyle(ChatFormatting.BOLD),126,45,163,0xff87481c);
                lines(g,font,tr("help"),126,58,163,37,BROWN);
            }
        }
        p.popPose();
        int nod=time<.55f ? (int)(42*Math.sin(time*Math.PI/.55f)) : 0;
        drawPortrait(g,font,actor,left,top,mx,my+nod);
        super.render(g,mx,my,delta);
    }
}
