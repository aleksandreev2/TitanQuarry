package dev.titan.client;

import dev.titan.*;
import dev.titan.TabletLink.*;
import dev.titan.client.TabletSession.Mode;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import static dev.titan.client.WorkshopUi.*;

/** The tablet renders only server snapshots. A remote core may be in another dimension. */
public final class TabletScreen extends Screen {
    private static final int W=314,H=228,LIST=9,DETAIL=128;
    private final TabletSession session;
    private final Button[] rows=new Button[TabletSession.ROWS];
    private final EnumMap<RigTier,ItemStack> icons=new EnumMap<>(RigTier.class);
    private final ItemStack tablet=new ItemStack(Titan.TABLET.get());
    private int left,top,clock;
    private Button prev,next,power,fold,first,second;
    private EditBox name;

    public TabletScreen(View view) {
        super(tr("title"));
        session=new TabletSession(view);
    }

    private static Component tr(String key,Object... args) {
        return Component.translatable("titan.tablet.ui."+key,args);
    }
    private static Component label(String key,Object... args) {
        return Component.translatable("titan."+key,args);
    }
    public View view() { return session.view(); }
    public void update(View view) {
        session.update(view);
        if(name!=null) refresh();
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        if(name.visible) name.tick();
        if(++clock>=20) {
            clock=0;
            TabletLink.send(view(),Action.REFRESH,null,"");
        }
    }

    @Override protected void init() {
        left=(width-W)/2;
        top=(height-H)/2;
        key(284,9,21,20,tr("close"),"×",this::onClose);
        for(int i=0;i<rows.length;i++) {
            int row=i;
            rows[i]=addRenderableWidget(new Button(left+LIST,top+35+i*39,113,37,Component.empty(),
                b->{session.select(row); refresh();},s->s.get()) {
                @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta) {
                    drawRow(g,session.row(row),getX(),getY(),active && isHoveredOrFocused());
                }
            });
        }
        prev=key(LIST,195,23,22,tr("previous"),"<",()->turn(-1));
        next=key(99,195,23,22,tr("next"),">",()->turn(1));
        power=key(DETAIL,171,87,22,Component.empty(),()->send(session.power(),""));
        fold=key(218,171,87,22,Component.empty(),()->send(session.fold(),""));
        first=key(DETAIL,195,87,22,Component.empty(),this::editOrConfirm);
        second=key(218,195,87,22,Component.empty(),()->{
            if(session.mode()==Mode.WATCH) session.begin(Mode.UNLINK);
            else session.cancel();
            setFocused(null);
            refresh();
        });
        name=addRenderableWidget(new EditBox(font,left+130,top+172,173,19,tr("name")));
        name.setMaxLength(TabletLink.NAME_LIMIT);
        name.setValue(session.draft());
        name.setResponder(session::draft);
        refresh();
        if(name.visible) setFocused(name);
    }

    private void turn(int delta) { session.turn(delta); refresh(); }
    private void send(Action action,String text) {
        if(action==null || session.selected()==null) return;
        var target=session.selected().id();
        session.cancel();
        setFocused(null);
        refresh();
        clock=0;
        TabletLink.send(view(),action,target,text);
    }

    private void editOrConfirm() {
        switch(session.mode()) {
            case WATCH -> {
                session.begin(Mode.RENAME);
                refresh();
                name.setValue(session.draft());
                setFocused(name);
                name.moveCursorToEnd();
                name.setHighlightPos(0);
            }
            case RENAME -> send(Action.RENAME,session.draft().strip());
            case UNLINK -> send(Action.UNLINK,"");
        }
    }

    private void refresh() {
        Entry e=session.selected();
        boolean watch=session.mode()==Mode.WATCH;
        for(int i=0;i<rows.length;i++) {
            var row=session.row(i);
            rows[i].visible=row!=null;
            rows[i].active=watch && row!=null;
            if(row!=null) rows[i].setMessage(row.title().copy().append(" ").append(state(row)));
        }
        prev.visible=next.visible=session.pages()>1;
        first.visible=second.visible=e!=null;
        prev.active=watch && session.page()>0;
        next.active=watch && session.page()+1<session.pages();
        power.visible=fold.visible=e!=null && watch;
        power.active=watch && session.power()!=null;
        fold.active=watch && session.fold()!=null;
        name.visible=session.mode()==Mode.RENAME;
        if(!name.visible && getFocused()==name) setFocused(null);
        if(e==null) return;
        if(name.visible) name.setHint(icon(e.tier()).getHoverName());
        power.setMessage(label(session.online() && e.running() ? "pause" : "start"));
        fold.setMessage(label(session.online() && e.open() ? "close" : "open"));
        first.setMessage(tr(watch ? "name" : name.visible ? "save" : "unlink"));
        second.setMessage(watch ? tr("unlink") : CommonComponents.GUI_CANCEL);
    }

    private Button key(int x,int y,int w,int h,Component text,Runnable onClick) {
        return key(x,y,w,h,text,null,onClick);
    }
    private Button key(int x,int y,int w,int h,Component text,String symbol,Runnable onClick) {
        Component icon=symbol==null ? null : Component.literal(symbol);
        return addRenderableWidget(new Button(left+x,top+y,w,h,text,b->onClick.run(),s->s.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta) {
                int a=getX(),b=getY();
                boolean primary=active && (this==power || this==first && session.mode()==Mode.RENAME);
                boolean danger=this==first && session.mode()==Mode.UNLINK;
                button(g,a,b,w,h,active,isHoveredOrFocused(),primary);
                var f=TabletScreen.this.font;
                int ink=!active ? MUTED : danger ? RED : primary ? INK : IVORY;
                centeredFit(g,f,icon==null ? getMessage() : icon,a+w/2,b+(h-8)/2,w-6,ink);
            }
        });
    }

    @Override public boolean mouseScrolled(double x,double y,double delta) {
        if(x>=left+LIST && x<left+122 && y>=top+35 && y<top+217 && session.mode()==Mode.WATCH) {
            turn(delta>0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(x,y,delta);
    }

    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(key==GLFW.GLFW_KEY_ESCAPE && session.mode()!=Mode.WATCH) {
            session.cancel();
            setFocused(null);
            refresh();
            return true;
        }
        if(name.visible && name.isFocused() && (key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER)) {
            editOrConfirm();
            return true;
        }
        if(!name.visible && minecraft.options.keyInventory.matches(key,scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key,scan,modifiers);
    }

    @Override public boolean mouseClicked(double x,double y,int button) {
        boolean wasEditing=name.visible;
        boolean consumed=super.mouseClicked(x,y,button);
        if(!wasEditing && name.visible) setFocused(name);
        return consumed;
    }

    private ItemStack icon(RigTier tier) {
        return icons.computeIfAbsent(tier,t->new ItemStack(switch(t) {
            case MINI -> Titan.MINI.get();
            case TITAN -> Titan.ITEM.get();
            case SUPER -> Titan.ADVANCED.get();
            case COLOSSUS -> Titan.COLOSSUS.get();
            case CREATIVE -> Titan.CREATIVE.get();
        }));
    }

    private static Component dimension(Entry e) {
        return switch(e.dimension()) {
            case "minecraft:overworld" -> tr("world");
            case "minecraft:the_nether" -> tr("nether");
            case "minecraft:the_end" -> tr("end");
            default -> Component.literal(e.dimension());
        };
    }
    private static Component coordinates(Entry e) {
        var p=e.pos();
        return Component.literal("X "+p.getX()+"   Y "+p.getY()+"   Z "+p.getZ());
    }
    private static Component state(Entry e) {
        if(e.status()!=Status.ONLINE) return tr(e.status()==Status.REMOVED ? "removed" : "unloaded");
        if(e.servicing()) return label("payment.working");
        if(TabletSession.broken(e)) return label("state.broken");
        if(e.state()==Rig.State.READY && !e.running() && e.index()>0) return label("state.paused");
        return label("state."+e.state().name().toLowerCase(Locale.ROOT));
    }
    private static int tone(Entry e) {
        if(e.status()!=Status.ONLINE) return e.status()==Status.REMOVED ? RED : MUTED;
        if(e.servicing()) return AQUA;
        if(TabletSession.broken(e)) return RED;
        return switch(e.state()) {
            case EMPTY,FULL,CHUNK -> GOLD;
            case BLOCKED,BROKEN,OBSTRUCTED -> RED;
            case OPENING,CLOSING,SEEKING,CLEARING -> AQUA;
            case CLOSED,END,BEDROCK -> MUTED;
            default -> e.running() ? MINT : IVORY;
        };
    }
    private static void recess(GuiGraphics g,int x,int y,int w,int h) {
        g.fill(x,y,x+w,y+h,INK);
        g.fill(x+1,y+1,x+w-1,y+h-1,RECESS);
    }
    private static void lamp(GuiGraphics g,int x,int y,int color) {
        g.fill(x-1,y-1,x+6,y+6,INK);
        g.fill(x,y,x+5,y+5,color);
        g.fill(x,y,x+4,y+1,0x80ffffff);
        g.fill(x,y+4,x+5,y+5,0x40000000);
    }
    private void drawRow(GuiGraphics g,Entry e,int x,int y,boolean hot) {
        boolean chosen=session.selected()==e;
        g.fill(x,y,x+113,y+37,chosen ? GOLD : hot ? IVORY : INK);
        g.fill(x+1,y+1,x+112,y+36,chosen ? 0xff414557 : hot ? 0xff363a48 : RECESS);
        g.fill(x+1,y+1,x+112,y+2,chosen ? 0xff927342 : 0xff4c4d5b);
        g.fill(x+3,y+4,x+6,y+33,e.tier().color);
        if(chosen) {
            for(int i=-4;i<=4;i++) g.fill(x+113,y+18+i,x+118-Math.abs(i),y+19+i,GOLD);
        }
        var title=e.title();
        if(font.width(title)<=120) fit(g,font,title,x+11,y+6,97,IVORY);
        else {
            // Keep wide custom names readable without ellipses.
            String value=title.getString();
            int mid=value.offsetByCodePoints(0,value.codePointCount(0,value.length())/2);
            int before=value.lastIndexOf(' ',mid), after=value.indexOf(' ',mid);
            if(before>0 || after>0) mid=before>0 && (after<0 || mid-before<=after-mid) ? before : after;
            fit(g,font,Component.literal(value.substring(0,mid).strip()),x+11,y+3,97,IVORY);
            fit(g,font,Component.literal(value.substring(mid).strip()),x+11,y+13,97,IVORY);
        }
        lamp(g,x+12,y+25,tone(e));
        fit(g,font,state(e),x+22,y+23,86,tone(e));
    }

    private void header(GuiGraphics g) {
        recess(g,9,9,272,20);
        for(int i=0;i<4;i++) {
            int x=14+i*4;
            g.fill(x,21-3*i,x+3,25,view().entries().isEmpty() ? RIM : GOLD);
        }
        fit(g,font,title.copy().withStyle(ChatFormatting.BOLD),35,15,126,IVORY);
        int working=0;
        for(var e:view().entries()) if(e.status()==Status.ONLINE && e.running()) working++;
        int count=view().entries().size();
        var info=count==0 ? tr("capacity",0,TabletLink.LIMIT) : tr("running",working,count);
        fit(g,font,info,Math.max(165,274-font.width(info)),15,109,working>0 ? MINT : MUTED);
    }

    private void empty(GuiGraphics g) {
        recess(g,9,35,296,182);
        var p=g.pose();
        p.pushPose();
        p.translate(0,58,0);
        p.scale(2,2,1);
        g.renderItem(tablet,48,0);
        g.renderItem(icon(RigTier.TITAN),93,0);
        p.popPose();
        for(int x=134;x<177;x+=7) g.fill(x,73,x+4,75,GOLD);
        for(int i=-4;i<=4;i++) g.fill(179-Math.abs(i),74+i,181-Math.abs(i),75+i,GOLD);
        centeredFit(g,font,tr("empty").copy().withStyle(ChatFormatting.BOLD),157,104,268,IVORY);
        paper(g,29,126,256,68);
        lines(g,font,tr("emptyHint").copy().withStyle(ChatFormatting.BOLD),39,132,236,24,0xff84431b);
        lines(g,font,tr("open"),39,159,236,25,BROWN);
    }

    private void identity(GuiGraphics g,Entry e) {
        paper(g,DETAIL,35,177,43);
        g.renderItem(icon(e.tier()),134,42);
        fit(g,font,e.title().copy().withStyle(ChatFormatting.BOLD),154,41,144,BROWN);
        fit(g,font,dimension(e),154,52,144,0xff80471b);
        fit(g,font,coordinates(e),135,64,163,BROWN);
        recess(g,DETAIL,80,177,85);
        lamp(g,135,86,tone(e));
        fit(g,font,state(e),145,84,106,tone(e));
        if(session.online()) {
            var side=label("size",e.width(),e.width());
            fit(g,font,side,Math.max(253,298-font.width(side)),84,45,AQUA);
        }
        g.fill(134,95,299,96,STEEL);
    }

    private void metric(GuiGraphics g,int y,Component key,Component value,int color) {
        int x=Math.max(212,298-font.width(value));
        fit(g,font,key,135,y,x-139,MUTED);
        fit(g,font,value,x,y,298-x,color);
    }
    private void bar(GuiGraphics g,int y,int value,int max,int color) {
        g.fill(135,y,298,y+3,0xff454858);
        int used=value<=0 ? 0 : Math.max(1,Math.min(163,value*163/Math.max(1,max)));
        if(used>0) g.fill(135,y,135+used,y+3,color);
    }
    private void details(GuiGraphics g,Entry e) {
        identity(g,e);
        if(!session.online()) {
            lines(g,font,tr(e.status()==Status.REMOVED ? "removedReason" : "unloadedReason"),137,100,159,58,IVORY);
            return;
        }
        int area=Math.max(1,e.width()*e.width()),layer=e.index()%area;
        String dir=switch(e.dig()) { case DOWN -> "depth"; case UP -> "height"; default -> "length"; };
        metric(g,100,tr(dir,e.index()/area),Component.literal((layer*100/area)+"%"),AQUA);
        bar(g,110,layer,area,AQUA);
        boolean free=e.tier().creative();
        metric(g,117,label("fuel"),free ? tr("noFuel") : tr("fuel",e.fuel()),free ? MUTED : e.fuel()==0 ? RED : GOLD);
        int slots=e.tier().slots,stock=e.used()>=slots ? RED : MINT;
        metric(g,130,tr("storage"),Component.literal(e.used()+"/"+slots),stock);
        bar(g,140,e.used(),slots,stock);
        int percent=!e.wearOn() || e.remaining()<=0 ? 0 : Math.max(1,e.remaining()*100/Math.max(1,e.tier().life));
        int wear=!e.wearOn() ? MUTED : percent<20 ? RED : GOLD;
        metric(g,147,label("settings.wear"),e.wearOn() ? Component.literal(percent+"%") : label("unlimited"),wear);
        if(e.wearOn()) bar(g,157,e.remaining(),e.tier().life,wear);
    }

    static boolean overPercentage(int x,int y) {
        return x>=272 && x<300 && y>=98 && y<110;
    }

    private void tooltip(GuiGraphics g,int mx,int my) {
        int x=mx-left,y=my-top;
        if(y>=9 && y<29 && x>=9 && x<281) {
            g.renderComponentTooltip(font,List.of(tr("capacity",view().entries().size(),TabletLink.LIMIT),
                tr("bind")),mx,my);
            return;
        }
        Component hint=null;
        var e=session.selected();
        if(x>=284 && x<305 && y>=9 && y<29) hint=tr("close");
        else if(e!=null && x>=LIST && x<122) {
            if(y>=35 && y<189 && (y-35)%39<37) {
                var row=session.row((y-35)/39);
                if(row!=null) g.renderComponentTooltip(font,List.of(row.title(),dimension(row),coordinates(row)),mx,my);
                return;
            }
            if(y>=195 && y<217) {
                if(!prev.visible) hint=tr("bind");
                else if(x<32) hint=tr("previous");
                else if(x>=99) hint=tr("next");
            }
        } else if(e!=null && x>=DETAIL && x<305) {
            if(y>=35 && y<78) hint=icon(e.tier()).getHoverName();
            else if(y>=195 && y<217 && session.mode()==Mode.WATCH) hint=tr(x<216 ? "nameHint" : "unlinkHint");
            else if(y>=171 && y<193 && session.mode()==Mode.WATCH && session.online() && x<215 && TabletSession.broken(e))
                hint=tr("repair");
            else if(y>=96 && y<165 && session.online()) {
                int area=Math.max(1,e.width()*e.width());
                if(overPercentage(x,y)) hint=label("panel.layer",e.index()%area,area);
                else if(y>=128 && y<145) hint=tr("stored",e.used(),e.tier().slots);
                else if(y>=145 && e.wearOn()) hint=label("life",e.remaining(),e.tier().life);
            }
        }
        if(hint!=null) g.renderTooltip(font,hint,mx,my);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        renderBackground(g);
        var p=g.pose();
        p.pushPose();
        p.translate(left,top,0);
        frame(g,0,0,W,H);
        header(g);
        Entry e=session.selected();
        if(e==null) empty(g);
        else {
            recess(g,9,35,113,154);
            if(prev.visible) centered(g,font,Component.literal((session.page()+1)+" / "+session.pages()),65,202,IVORY);
            else centeredFit(g,font,tr("capacity",view().entries().size(),TabletLink.LIMIT),65,202,107,MUTED);
            details(g,e);
            if(session.mode()==Mode.UNLINK) {
                recess(g,DETAIL,171,177,22);
                fit(g,font,tr("sure").copy().withStyle(ChatFormatting.BOLD),135,178,163,RED);
            }
        }
        p.popPose();
        super.render(g,mx,my,delta);
        tooltip(g,mx,my);
    }
}
