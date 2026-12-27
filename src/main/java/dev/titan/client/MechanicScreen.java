package dev.titan.client;

import static dev.titan.client.WorkshopUi.*;
import dev.titan.Mechanic;
import dev.titan.MechanicTalk;
import dev.titan.MechanicTalk.Topic;
import dev.titan.Titan;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** One conversation, anchored to the villager the player actually clicked. */
public final class MechanicScreen extends Screen {
    private static final int W=306,H=214;
    private static final String PREFIX="titan.mechanic.";
    private final Villager speaker,portrait;
    private final ItemStack emerald=new ItemStack(Items.EMERALD);
    private MechanicTalk reply;
    private int left,top;
    private Topic selected;
    private Button trade,done;
    private boolean declined;
    private int pending;

    private MechanicScreen(MechanicTalk reply,Villager speaker) {
        super(tr("name"));
        this.reply=reply;
        this.speaker=speaker;
        // A separate, unspawned model keeps the portrait steady while the actual NPC works.
        portrait=WorkshopUi.portrait(speaker.level());
        portrait.setVillagerData(speaker.getVillagerData());
    }

    private static Component tr(String key) { return Component.translatable(PREFIX+key); }

    public static void receive(MechanicTalk msg) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || !(mc.level.getEntity(msg.id()) instanceof Villager v)) return;
        if(msg.open()) {
            if(!mc.player.isAlive() || mc.player.distanceToSqr(v)>36 || mc.player.containerMenu!=mc.player.inventoryMenu) return;
            Mechanic.mark(v);
            mc.setScreen(new MechanicScreen(msg,v));
        } else if(mc.screen instanceof MechanicScreen screen && screen.speaker==v) {
            screen.reply=msg;
            screen.pending=0;
            screen.refresh();
            mc.getNarrator().sayNow(msg.text());
            float gain=ModVolume.gain();
            if(gain>0) mc.player.playSound(SoundEvents.VILLAGER_AMBIENT,.48f*gain,1.04f);
        }
    }

    @Override public Component getNarrationMessage() {
        return title.copy().append(". ").append(reply.text());
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() {
        if(minecraft.getConnection()!=null && minecraft.level==speaker.level()) reply.ask(Topic.LEAVE);
    }
    @Override public void tick() {
        var p=minecraft.player;
        if(!speaker.isAlive() || p==null || !p.isAlive() || speaker.level()!=p.level() ||
                p.distanceToSqr(speaker)>36 || p.isSpectator()) {
            onClose();
            return;
        }
        if(pending>0) pending--;
    }

    @Override protected void init() {
        left=(width-W)/2;
        top=(height-H)/2;
        question(80,Topic.GUIDE,"guide",new ItemStack(Titan.HAMMER.get()));
        question(105,Topic.DIAGNOSIS,"diagnosis",new ItemStack(Titan.ITEM.get()));
        question(130,Topic.PRICE,"price",emerald);
        question(155,Topic.STORY,"story",new ItemStack(Items.BOOK));
        trade=key(118,184,88,22,tr("trade"),ItemStack.EMPTY,Topic.TRADE);
        done=key(210,184,87,22,tr("bye"),ItemStack.EMPTY,null);
        refresh();
    }

    private void refresh() {
        trade.visible=reply.trade();
        declined=reply.text().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line
            && line.getKey().equals("titan.beer.refusal");
        done.setMessage(declined ? Component.translatable("titan.beer.tomorrow") : tr("bye"));
        done.setX(left+(reply.trade() ? 210 : 118));
        done.setWidth(reply.trade() ? 87 : 179);
    }

    private void question(int y,Topic topic,String key,ItemStack icon) {
        key(118,y,179,23,tr("choice."+key),icon,topic);
    }

    private Button key(int x,int y,int w,int h,Component label,ItemStack icon,Topic topic) {
        return addRenderableWidget(new Button(left+x,top+y,w,h,label,b->{
            if(topic==null) { onClose(); return; }
            if(pending>0) return;
            selected=topic;
            pending=40;
            reply.ask(topic);
        },s->s.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta) {
                boolean hot=isHoveredOrFocused(), chosen=topic!=null && selected==topic;
                boolean primary=chosen || (selected==null && (declined ? topic==null : topic==Topic.GUIDE));
                int l=getX(),t=getY(),r=l+getWidth(),bottom=t+getHeight();
                int ink=primary ? INK : IVORY;
                WorkshopUi.button(g,l,t,getWidth(),getHeight(),active,hot,primary);
                var f=MechanicScreen.this.font;
                if(!icon.isEmpty()) {
                    g.fill(l+2,t+2,l+24,bottom-3,primary ? 0x25ffffff : 0x35000000);
                    g.renderItem(icon,l+5,t+3);
                    fit(g,f,getMessage(),l+30,t+7,getWidth()-45,ink);
                    int c=primary ? 0xff875212 : hot ? IVORY : 0xffbcc1ce;
                    for(int i=-3;i<=3;i++) {
                        int a=r-9-Math.abs(i);
                        g.fill(a,t+11+i,a+2,t+12+i,c);
                    }
                } else centeredFit(g,f,getMessage(),l+getWidth()/2,t+7,getWidth()-8,ink);
            }
        });
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        renderBackground(g);
        var p=g.pose();
        p.pushPose();
        p.translate(left,top,0);
        frame(g,0,0,W,H);
        bubble(g);
        lines(g,font,reply.text(),128,14,159,56,BROWN);
        g.fill(9,160,109,206,INK);
        g.fill(10,161,108,205,0xff242731);
        if(declined) {
            g.renderItem(Titan.BEER.get().getDefaultInstance(),13,165);
            fit(g,font,Component.translatable("titan.beer.saved"),32,170,73,MINT);
            centeredFit(g,font,Component.translatable("titan.beer.dawn"),59,189,92,IVORY);
        } else if(reply.wear()) {
            g.renderItem(emerald,19,166);
            fit(g,font,tr("rate"),39,170,66,MINT);
            centeredFit(g,font,tr("gain"),59,189,92,IVORY);
        } else {
            centeredFit(g,font,tr("wear_off"),59,170,92,MINT);
            centeredFit(g,font,tr("no_fee"),59,188,92,IVORY);
        }
        p.popPose();
        drawPortrait(g,font,portrait,left,top,mx,my);
        super.render(g,mx,my,partial);
    }

}
