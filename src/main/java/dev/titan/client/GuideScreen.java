package dev.titan.client;

import dev.titan.TabletLink;
import dev.titan.Titan;
import dev.titan.TitanSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import static dev.titan.client.WorkshopUi.*;

/** The item and the settings menu share a reading position for the current connection. */
public final class GuideScreen extends Screen {
    private static final int W=312,H=224;
    private static final GuidePage[] PAGES=GuidePage.values();
    private static int bookmark;
    final TitanSettingsScreen parent;
    private final ItemStack book=new ItemStack(Titan.GUIDE.get());
    private final ItemStack bench=new ItemStack(Items.CRAFTING_TABLE);
    private final ItemStack[] cells=new ItemStack[10];
    private int left,top;
    private boolean contents;

    GuideScreen(TitanSettingsScreen parent) {
        super(Component.translatable("item.titan.field_guide"));
        this.parent=parent;
    }

    public static void openBook() {
        var mc=Minecraft.getInstance();
        if(mc.player!=null && mc.screen==null) mc.setScreen(new GuideScreen(null));
    }

    static void resetBookmark() { bookmark=0; }
    private static Component label(String id,Object... args) { return Component.translatable("titan.guide."+id,args); }
    private static Component text(String suffix) {
        var page=PAGES[bookmark];
        String key=page.id+"."+suffix;
        if(page==GuidePage.TABLET) {
            if(suffix.equals("caption")) return label(key,TabletLink.LIMIT);
            if(suffix.equals("tip")) return label(key,SettingsClient.binding());
        }
        return label(key);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public Component getNarrationMessage() {
        if(contents) return label("index");
        return text("title").copy().append(". ").append(text("body")).append(" ").append(text("tip"));
    }

    @Override public void onClose() {
        if(contents) read(bookmark);
        else minecraft.setScreen(parent);
    }

    private void settings() {
        minecraft.setScreen(parent);
        if(parent==null) TitanSettings.request(TitanSettings.Action.OPEN);
    }

    private void read(int index) {
        if(index<0 || index>=PAGES.length) return;
        bookmark=index;
        contents=false;
        redraw();
    }

    private void redraw() {
        java.util.Arrays.fill(cells,ItemStack.EMPTY);
        rebuildWidgets();
        float gain=ModVolume.gain();
        if(gain>0) minecraft.player.playSound(SoundEvents.BOOK_PAGE_TURN,.55f*gain,1.04f);
        minecraft.getNarrator().sayNow(getNarrationMessage());
    }

    @Override protected void init() {
        left=(width-W)/2;
        top=(height-H)/2;
        key(159,9,79,22,label(contents ? "read" : "index"),-1,false,()->{
            contents=!contents;
            redraw();
        });
        key(241,9,62,22,CommonComponents.GUI_DONE,-1,false,()->minecraft.setScreen(null));
        var recipes=Component.translatable("titan.settings.recipes");
        Runnable workshop=()->minecraft.setScreen(new RecipesScreen(this,PAGES[bookmark].recipe));
        if(contents) {
            int rows=(PAGES.length+1)/2;
            for(int i=0;i<PAGES.length;i++) {
                int page=i;
                key(i<rows ? 9 : 158,36+16*(i%rows),145,16,label(PAGES[i].id+".title"),
                    page,i==bookmark,()->read(page));
            }
            key(9,198,294,17,recipes,-2,false,workshop);
            return;
        }
        key(9,165,106,23,recipes,-2,false,workshop);
        key(9,193,93,22,CommonComponents.GUI_BACK,-1,false,()->read(bookmark-1)).active=bookmark>0;
        key(106,193,99,22,Component.translatable("titan.settings.menu"),-1,false,this::settings);
        boolean last=bookmark==PAGES.length-1;
        key(209,193,94,22,last ? label("again") : Component.translatable("titan.settings.next"),
            -1,true,()->read(last ? 0 : bookmark+1));
    }

    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(!contents) {
            switch(key) {
                case GLFW.GLFW_KEY_LEFT,GLFW.GLFW_KEY_PAGE_UP -> { read(bookmark-1); return true; }
                case GLFW.GLFW_KEY_RIGHT,GLFW.GLFW_KEY_PAGE_DOWN -> { read(bookmark+1); return true; }
                case GLFW.GLFW_KEY_HOME -> { read(0); return true; }
                case GLFW.GLFW_KEY_END -> { read(PAGES.length-1); return true; }
            }
        }
        return super.keyPressed(key,scan,mods);
    }

    private Button key(int x,int y,int w,int h,Component label,int index,boolean gold,Runnable action) {
        return addRenderableWidget(new Button(left+x,top+y,w,h,label,b->action.run(),s->s.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float frame) {
                int l=getX(),t=getY(),ink=!active ? MUTED : gold ? INK : IVORY;
                button(g,l,t,w,h,active,isHoveredOrFocused(),gold);
                int ay=t+(h-9)/2;
                if(index>=0) {
                    g.fill(l+2,t+2,l+22,t+h-3,gold ? 0x22ffffff : 0x44000000);
                    centered(g,font,Component.literal(Integer.toString(index+1)),l+12,ay,gold ? BROWN : GOLD);
                    fit(g,font,getMessage(),l+26,ay,w-31,ink);
                } else {
                    int pad=index==-2 ? 20 : 0;
                    if(pad>0) g.renderItem(bench,l+6,t+(h-16)/2);
                    int space=w-pad-8;
                    int dx=Math.max(0,(space-font.width(getMessage()))/2);
                    fit(g,font,getMessage(),l+4+pad+dx,ay,space,ink);
                }
            }
        });
    }

    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        renderBackground(g);
        var pose=g.pose();
        pose.pushPose();
        pose.translate(left,top,0);
        frame(g,0,0,W,H);
        g.fill(9,9,156,31,INK);
        g.renderItem(book,13,12);
        fit(g,font,contents ? label("index") : title,33,16,119,GOLD);
        if(!contents) page(g);
        pose.popPose();
        super.render(g,mx,my,delta);
        int slot=slotAt(mx,my);
        if(slot>=0) g.renderTooltip(font,cells[slot],mx,my);
    }

    private int slotAt(double mx,double my) {
        if(contents) return -1;
        double x=mx-left-11,y=my-top-38;
        int slot;
        if(x>=4 && x<58 && y>=26 && y<80)
            slot=(int)((y-26)/18)*3+(int)((x-4)/18);
        else if(x>=72 && x<101 && y>=37 && y<68) slot=9;
        else return -1;
        return cells[slot]!=null && !cells[slot].isEmpty() ? slot : -1;
    }

    @Override public boolean mouseClicked(double mx,double my,int button) {
        int slot=slotAt(mx,my);
        if(button==0 && slot>=0) {
            minecraft.setScreen(new RecipesScreen(this,PAGES[bookmark].recipe,slot==9 ? -1 : slot));
            return true;
        }
        return super.mouseClicked(mx,my,button);
    }

    private void page(GuiGraphics g) {
        g.fill(9,36,115,162,INK);
        g.fill(10,37,114,161,0xffb77b38);
        var pose=g.pose();
        pose.pushPose();
        pose.translate(11,38,0);
        GuideIllustration.draw(g,PAGES[bookmark],cells);
        pose.popPose();
        g.fill(11,142,113,160,RECESS);
        var caption=text("caption");
        fit(g,font,caption,14+Math.max(0,(96-font.width(caption))/2),147,96,MINT);

        paper(g,119,36,184,153);
        fit(g,font,label("chapter."+PAGES[bookmark].chapter),128,45,119,0xff87501b);
        var count=Component.literal((bookmark+1)+" / "+PAGES.length);
        g.drawString(font,count,294-font.width(count),45,0xff87501b,false);
        g.fill(128,57,294,59,0xffdcc191);
        g.fill(128,57,128+166*(bookmark+1)/PAGES.length,59,0xffbc6417);
        fit(g,font,text("title").copy().withStyle(ChatFormatting.BOLD),128,65,166,BROWN);
        lines(g,font,text("body"),128,78,166,61,BROWN);
        g.fill(125,143,297,181,0xffffdf9e);
        g.fill(125,143,127,181,0xffbb671c);
        lines(g,font,text("tip"),132,145,161,34,0xff663818);
    }
}
