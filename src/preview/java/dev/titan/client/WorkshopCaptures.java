package dev.titan.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** Capture the live recipe grid from the mod's Workshop, without tooltips or translated captions. */
public final class WorkshopCaptures {
    private static final String[] IDS={
        "mini_quarry","quarry","super_quarry","colossus","hammer","beer","tablet",
        "turbine","economizer","armor","separator","fortune","silk","pump","chest_2","chest_3","chest_5","side_drill"
    };
    private static int next;
    private static Screen current;
    private static boolean rendered;
    private WorkshopCaptures() {}

    public static void tick(Minecraft mc,int t) throws Exception {
        mc.getToasts().clear();
        if(t<42) {
            if(mc.screen instanceof TitanSettingsScreen) mc.setScreen(null);
            return;
        }
        if(next==IDS.length) {
            System.out.println("Workshop checks passed "+next);
            mc.stop();
            return;
        }
        var id=IDS[next];
        if(current==null) {
            var grid=new ItemStack[10];
            if(!RecipesScreen.fillGrid(id,ItemStack.EMPTY,grid)
                || !BuiltInRegistries.ITEM.getKey(grid[9].getItem()).toString().equals("titan:"+id))
                throw new AssertionError("Missing recipe "+id);
            var workshop=new RecipesScreen(null,id);
            rendered=false;
            current=new Screen(workshop.getTitle()) {
                @Override protected void init() { workshop.init(minecraft,width,height); }
                @Override public boolean isPauseScreen() { return false; }
                @Override public void render(GuiGraphics g,int mx,int my,float partial) {
                    workshop.render(g,-100,-100,partial);
                    rendered=true;
                }
            };
            mc.setScreen(current);
            return;
        }
        if(mc.screen!=current) throw new AssertionError("Workshop closed unexpectedly");
        if(!rendered || t%7!=0) return;
        int scale=(int)mc.getWindow().getGuiScale();
        int left=((current.width-312)/2+140)*scale, top=((current.height-220)/2+94)*scale;
        try(var frame=Screenshot.takeScreenshot(mc.getMainRenderTarget());
            var view=new NativeImage(163*scale,101*scale,false)) {
            for(int y=0;y<view.getHeight();y++)
                for(int x=0;x<view.getWidth();x++)
                    view.setPixelRGBA(x,y,frame.getPixelRGBA(left+x,top+y));
            view.writeToFile(new File("workshop-"+id+".png"));
            System.out.println("Workshop snapshot "+id+" "+view.getWidth()+"x"+view.getHeight());
        }
        current=null;
        next++;
    }
}
