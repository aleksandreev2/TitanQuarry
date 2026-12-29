package dev.titan.client;

import dev.titan.CoreBlock;
import dev.titan.Titan;
import dev.titan.Upgrade;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** Browse the server's recipes, including data pack replacements. */
final class RecipesScreen extends Screen {
    private static final int W=312,H=220,GRID_X=146,GRID_Y=100,CELL=30,OUTPUT=9;
    private static final int INK=0xff161720,GOLD=0xffffbe40,IVORY=0xfffff7e7,MINT=0xff80ecb5;
    private static final int MODULES=7,SUPPLIES=14;
    private static final String[] IDS={"mini_quarry","quarry","super_quarry","colossus","hammer","beer","creative_quarry",
        "turbine","economizer","armor","separator","fortune","silk","tablet","pump","chest_2","chest_3","chest_5","side_drill"};

    final Screen parent;
    private final ItemStack[] results={new ItemStack(Titan.MINI.get()),new ItemStack(Titan.ITEM.get()),
        new ItemStack(Titan.ADVANCED.get()),new ItemStack(Titan.COLOSSUS.get()),new ItemStack(Titan.HAMMER.get()),
        new ItemStack(Titan.BEER.get()),new ItemStack(Titan.CREATIVE.get()),Upgrade.TURBINE.stack(),
        Upgrade.ECONOMIZER.stack(),Upgrade.ARMOR.stack(),Upgrade.SEPARATOR.stack(),Upgrade.FORTUNE.stack(),Upgrade.SILK.stack(),
        new ItemStack(Titan.TABLET.get()),Upgrade.PUMP.stack(),Upgrade.CHEST_2.stack(),Upgrade.CHEST_3.stack(),Upgrade.CHEST_5.stack(),
        Upgrade.SIDE_DRILL.stack()};
    private final ItemStack table=new ItemStack(Items.CRAFTING_TABLE);
    private final ItemStack[] cells=new ItemStack[OUTPUT+1];
    private int left,top,selected,marked=-1;
    private boolean hasGrid;

    RecipesScreen(TitanSettingsScreen parent) {
        this(parent,IDS[0]);
    }

    RecipesScreen(Screen parent,String recipe) {
        this(parent,recipe,-1);
    }

    RecipesScreen(Screen parent,String recipe,int ingredient) {
        super(Component.translatable("titan.settings.crafts"));
        marked=ingredient;
        this.parent=parent;
        selected=Math.max(0,Arrays.asList(IDS).indexOf(recipe));
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){minecraft.setScreen(parent);}

    private static Component tr(String key,Object... args) {
        return Component.translatable("titan.craft."+key,args);
    }

    @Override protected void init() {
        left=(width-W)/2;
        top=(height-H)/2;
        int first=selected>=SUPPLIES ? SUPPLIES : selected>=MODULES ? MODULES : 0;
        for(int i=first;i<Math.min(first+7,results.length);i++)
            choice(i,9,36+25*(i-first),126,23,results[i].getHoverName());
        choice(-2,140,9,97,22,tr(first==0 ? "modules" : first==MODULES ? "supplies" : "machines"));
        choice(-1,241,9,62,22,CommonComponents.GUI_BACK);
        readRecipe();
    }

    private void choice(int index,int x,int y,int w,int h,Component label) {
        addRenderableWidget(new Button(left+x,top+y,w,h,label,b->{
            if(index==-2) {
                selected=selected>=SUPPLIES ? 0 : selected>=MODULES ? SUPPLIES : MODULES;
                marked=-1;
                rebuildWidgets();
                return;
            }
            if(index<0) { onClose(); return; }
            selected=index;
            marked=-1;
            readRecipe();
        },s->s.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
                int l=getX(),t=getY();
                boolean chosen=index==selected;
                WorkshopUi.button(g,l,t,w,h,active,isHoveredOrFocused(),chosen);
                if(index<0) {
                    text(g,label,l+4,t+7,w-8,IVORY,true);
                    return;
                }
                g.fill(l+2,t+2,l+24,t+h-3,chosen ? 0x25ffffff : 0x35000000);
                g.renderItem(results[index],l+5,t+3);
                text(g,label,l+28,t+7,w-41,chosen ? INK : IVORY,false);
                for(int i=-3;i<=3;i++) {
                    int a=l+w-7-Math.abs(i);
                    g.fill(a,t+11+i,a+2,t+12+i,chosen ? 0xff875212 : 0xffbcc1ce);
                }
            }
        });
    }

    private void readRecipe() {
        hasGrid=fillGrid(IDS[selected],results[selected],cells);
    }

    // The book illustration and the full workshop share the same server recipe and slot numbers.
    static boolean fillGrid(String name,ItemStack result,ItemStack[] cells) {
        Arrays.fill(cells,ItemStack.EMPTY);
        cells[OUTPUT]=result;
        var minecraft=Minecraft.getInstance();
        if(minecraft.level==null || minecraft.player==null) return false;
        var id=ResourceLocation.fromNamespaceAndPath(Titan.ID,name);
        var recipe=minecraft.level.getRecipeManager().byKey(id).orElse(null);
        if(recipe==null) return false;
        var ingredients=recipe.getIngredients();
        int cols=recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        if(cols<1 || cols>3 || ingredients.isEmpty() || ingredients.size()>3*cols) return false;
        for(int i=0;i<ingredients.size();i++) {
            var items=ingredients.get(i).getItems();
            if(items.length>0) cells[i/cols*3+i%cols]=items[(minecraft.player.tickCount/30)%items.length];
        }
        cells[OUTPUT]=recipe.getResultItem(minecraft.level.registryAccess());
        return true;
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        renderBackground(g);
        readRecipe();
        int hover=cellAt(mx,my);
        var pose=g.pose();
        pose.pushPose();
        pose.translate(left,top,0);
        WorkshopUi.frame(g,0,0,W,H);
        g.fill(9,9,135,31,INK);
        g.fill(9,9,13,31,GOLD);
        text(g,title,20,16,111,GOLD,false);
        notes(g);
        g.fill(140,94,303,208,INK);
        g.fill(141,95,302,207,0xff242731);
        if(hasGrid) grid(g,hover);
        else help(g);
        slot(g,OUTPUT,hover,false);
        pose.popPose();
        super.render(g,mx,my,partial);
        if(hover>=0 && (marked<0 || !ItemStack.isSameItemSameTags(cells[hover],cells[marked])))
            g.renderTooltip(font,cells[hover],mx,my);
    }

    private void notes(GuiGraphics g) {
        WorkshopUi.paper(g,140,36,163,54);
        boolean creative=results[selected].is(Titan.CREATIVE.get());
        Component heading=hasGrid ? tr("table") : creative ? tr("creative") : results[selected].getHoverName();
        g.renderItem(hasGrid ? table : results[selected],147,41);
        text(g,heading,168,45,128,0xff774017,false);
        Component line1,line2;
        var module=Upgrade.of(results[selected]);
        if(module!=null) {
            line1=module.effect();
            line2=tr(switch(module) {
                case PUMP, SIDE_DRILL -> module.id;
                default -> module.bitHead() ? "bit" : module.storage() ? "storage" : "slot";
            });
        } else if(results[selected].getItem() instanceof BlockItem item && item.getBlock() instanceof CoreBlock core) {
            int side=core.tier.maxWidth();
            line1=tr(creative ? "creative_size" : "area",side,side);
            line2=creative ? tr("creative_fuel") : tr("slots",core.tier.slots);
        } else if(results[selected].is(Titan.BEER.get())) {
            line1=tr("beer");
            line2=tr("beer_after");
        } else if(results[selected].is(Titan.TABLET.get())) {
            line1=tr("tablet");
            line2=tr("tablet_open");
        } else {
            line1=tr("hammer");
            line2=tr("train");
        }
        text(g,line1,147,61,149,0xff382618,false);
        text(g,line2,147,73,149,0xff382618,false);
    }

    private void grid(GuiGraphics g,int hover) {
        int needed=0;
        for(int i=0;i<OUTPUT;i++) {
            boolean match=marked>=0 && !cells[i].isEmpty() && ItemStack.isSameItemSameTags(cells[marked],cells[i]);
            if(match) needed++;
            slot(g,i,hover,match);
        }
        g.fill(239,143,250,147,GOLD);
        for(int i=-7;i<=7;i++) g.fill(248,145+i,256-Math.abs(i),146+i,GOLD);
        Component caption=needed>0 ? Component.literal(needed+" × ").append(cells[marked].getHoverName()) : tr("count");
        text(g,caption,146,195,151,needed>0 ? MINT : IVORY,true);
    }

    private void help(GuiGraphics g) {
        if(results[selected].is(Titan.CREATIVE.get())) {
            text(g,Component.translatable("titan.settings.shortcut",SettingsClient.binding()),146,153,151,GOLD,true);
            text(g,tr("grant",Component.translatable("titan.settings.give")),146,170,151,IVORY,true);
            text(g,tr("operator"),146,188,151,0xffc4c8d6,true);
        } else text(g,tr("missing"),146,165,151,IVORY,true);
    }

    private int cellX(int i) { return i==OUTPUT ? (hasGrid ? 258 : 201) : GRID_X+i%3*CELL; }
    private int cellY(int i) { return i==OUTPUT ? (hasGrid ? 125 : 104) : GRID_Y+i/3*CELL; }
    private int cellSize(int i) { return i==OUTPUT ? 40 : CELL; }

    private int cellAt(double mx,double my) {
        double x=mx-left,y=my-top;
        for(int i=0;i<cells.length;i++) {
            if(!cells[i].isEmpty() && x>=cellX(i) && x<cellX(i)+cellSize(i)
                    && y>=cellY(i) && y<cellY(i)+cellSize(i)) return i;
        }
        return -1;
    }

    @Override public boolean mouseClicked(double mx,double my,int button) {
        int cell=cellAt(mx,my);
        if(button==0 && cell>=0 && cell<OUTPUT) {
            marked=marked==cell ? -1 : cell;
            return true;
        }
        return super.mouseClicked(mx,my,button);
    }

    private void slot(GuiGraphics g,int i,int hover,boolean marked) {
        int x=cellX(i),y=cellY(i),size=cellSize(i);
        boolean output=i==OUTPUT;
        g.fill(x,y,x+size,y+size,i==hover ? IVORY : marked ? MINT : output ? GOLD : INK);
        g.fill(x+2,y+2,x+size-2,y+size-2,marked ? 0xff3d7965 : i==hover ? 0xff858899 : 0xff626574);
        g.fill(x+2,y+2,x+size-2,y+3,0x54000000);
        g.fill(x+2,y+size-3,x+size-2,y+size-2,0x40ffffff);
        if(cells[i].isEmpty()) return;
        int border=output ? 4 : 3;
        float scale=output ? 2f : 1.5f;
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x+border,y+border,0);
        pose.scale(scale,scale,1);
        g.renderItem(cells[i],0,0);
        if(cells[i].getCount()>1) g.renderItemDecorations(font,cells[i],0,0);
        pose.popPose();
    }

    private void text(GuiGraphics g,Component label,int x,int y,int max,int color,boolean center) {
        int pixels=font.width(label);
        float scale=Math.min(1,max/(float)Math.max(pixels,1));
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x+(center ? (int)((max-pixels*scale)/2) : 0),y+Math.round(4*(1-scale)),0);
        pose.scale(scale,scale,1);
        g.drawString(font,label,0,0,color,false);
        pose.popPose();
    }
}
