package dev.titan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import net.minecraft.client.gui.screens.TitleScreen;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Isolated, opt-in client smoke test. Never included in the distributable. */
@Mod.EventBusSubscriber(modid=Titan.ID, value=Dist.CLIENT)
public final class Preview {
    private static final BlockPos POS = new BlockPos(0,-53,0);
    private static final BlockPos WALL = new BlockPos(0,-53,-20);
    private static final String WORLD = "TitanQA-"+System.currentTimeMillis();
    private static boolean launched;
    private static volatile boolean ready;
    private static volatile int time;
    private static final boolean RECORD=Boolean.getBoolean("titan.record");
    private static final boolean WORKSHOP=Boolean.getBoolean("titan.workshop");
    private static final boolean DEPLOY=Boolean.getBoolean("titan.deploy");
    private static final boolean FLOOD=Boolean.getBoolean("titan.flood");
    private static final boolean TIERS=Boolean.getBoolean("titan.tiers");
    private static final boolean BOUNDS=Boolean.getBoolean("titan.bounds");
    private static final boolean SERVICE=Boolean.getBoolean("titan.service");
    private static final boolean BEER=Boolean.getBoolean("titan.beer");
    private static final boolean INTRO=System.getProperty("titan.intro")!=null;
    private static final boolean GUIDE=INTRO || Boolean.getBoolean("titan.guide");
    private static final boolean LOCALES=System.getProperty("titan.locales")!=null;
    private static final boolean CAPACITY=Boolean.getBoolean("titan.capacity");
    private static final boolean SLOPE=Boolean.getBoolean("titan.slope");
    private static final boolean TABLET=Boolean.getBoolean("titan.tablet");
    private static final boolean INDUSTRY=Boolean.getBoolean("titan.industry");
    private static FileChannel video;
    private static ByteBuffer pixels;
    private static int frames, samples;
    private static final java.util.concurrent.ExecutorService FRAMES =
        java.util.concurrent.Executors.newFixedThreadPool(4);

    @SubscribeEvent public static void view(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles e) {
        if (!ready || time>=575) return;
        if(LOCALES || CAPACITY || TABLET || SLOPE || FLOOD || DEPLOY) return;
        if(INDUSTRY) { IndustryDemo.view(e,time); return; }
        if(GUIDE) { e.setYaw(145); e.setPitch(12); return; }
        if(BEER) { if(time<264) BeerDemo.view(e); return; }
        if(BOUNDS) { BoundaryDemo.view(e,time); return; }
        if(SERVICE) { RepairDemo.view(e,time); return; }
        if (TIERS) { e.setYaw(180); e.setPitch(RECORD || time<212 ? 6 : 12); return; }
        e.setYaw(time<330 ? 161 : time<431 ? -172 : 175);
        e.setPitch(time<330 ? 53 : time<431 ? -2 : -6);
    }

    // Read only this development client's framebuffer, never the desktop. Save sub-tick poses
    // while the client is rendering. A raw capture is optional and consumes about 5.5 GiB.
    @SubscribeEvent public static void record(TickEvent.RenderTickEvent e) throws Exception {
        int start=INTRO ? 63 : BEER ? 270 : 41;
        if (!RECORD || !ready || e.phase!=TickEvent.Phase.END || time<start || time>(INTRO ? 384 : BEER ? 671 : 571)) return;
        int wanted=Math.min(DEPLOY ? 720 : INTRO ? 960 : INDUSTRY || SERVICE || TIERS || BOUNDS || BEER ? 1200 : 1590,Math.round(3*(time-start+e.renderTickTime))+1);
        if (frames>=wanted) return;
        var target=Minecraft.getInstance().getMainRenderTarget();
        if (target.width!=1280 || target.height!=720) return;
        if (video==null) {
            video=FileChannel.open(Path.of(DEPLOY ? "titan-deploy.rgba" : INTRO ? "titan-welcome.rgba" : INDUSTRY ? "titan-industry.rgba" : BEER ? "titan-beer.rgba" : BOUNDS ? "titan-bounds.rgba" : SERVICE ? "titan-repair.rgba" : TIERS ? "titan-ui.rgba" : "titan-preview.rgba"),StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,StandardOpenOption.TRUNCATE_EXISTING);
            pixels=ByteBuffer.allocateDirect(1280*720*4);
        }
        int old=GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        try {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,target.frameBufferId);
            pixels.clear();
            GL11.glReadPixels(0,0,1280,720,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,pixels);
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,old);
        }
        samples++;
        while(frames<wanted) {
            pixels.rewind();
            while(pixels.hasRemaining()) video.write(pixels);
            frames++;
        }
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var level=player.serverLevel();
        if (!WORLD.equals(level.getServer().getWorldData().getLevelName())) return;
        if(DEPLOY) { DeployDemo.build(player); ready=true; return; }
        if(FLOOD) { FloodDemo.build(player); ready=true; return; }
        if(LOCALES) { LocaleDemo.build(player); ready=true; return; }
        if(CAPACITY) { CapacityDemo.build(player); ready=true; return; }
        if(SLOPE) { SlopeDemo.build(player); ready=true; return; }
        if(TABLET) { TabletDemo.build(player); ready=true; return; }
        if(INDUSTRY) {
            IndustryDemo.build(player);
            ready=true;
            return;
        }
        if(BOUNDS) {
            BoundaryDemo.build(player);
            ready=true;
            return;
        }
        if(TIERS) {
            Showcase.build(player);
            ready=true;
            return;
        }
        level.setDayTime(18000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,level.getServer());
        var rng=new java.util.Random(124);
        for(int x=-18;x<=18;x++) for(int z=-34;z<=12;z++) {
            for(int y=-61;y<=-54;y++) {
                var b=y==-54 ? Blocks.GRASS_BLOCK : y>=-55 ? Blocks.DIRT
                    : (x*8+y*13+z*5)%17==0 ? Blocks.COPPER_ORE : Blocks.STONE;
                level.setBlock(new BlockPos(x,y,z),b.defaultBlockState(),2);
            }
            if (z < WALL.getZ()) {
                int height = -41 + rng.nextInt(3);
                for (int y=-53; y<=height;y++) {
                    if (Math.abs(x)<=4 && y>=-52 && y<=-44 && z>=WALL.getZ()-10) continue;
                    level.setBlock(new BlockPos(x,y,z), (y==height ? Blocks.GRASS_BLOCK :
                        y==height-1 ? Blocks.DIRT : rng.nextInt(8)==0 ? Blocks.ANDESITE : Blocks.STONE).defaultBlockState(),2);
                }
            } else if (Math.abs(x)>6 || z<=-12 || z>1) {
                if (rng.nextInt(4)==0 && !(z<=-13 && Math.abs(x)<3)) level.setBlock(new BlockPos(x,-53,z),
                    (rng.nextInt(6)==0 ? Blocks.POPPY : rng.nextInt(6)==1 ? Blocks.DANDELION : Blocks.GRASS).defaultBlockState(),2);
            }
        }
        for (int x:new int[]{-14,-10,-7,8,11,15}) for (int z:new int[]{-13,-6,0}) {
            if (Math.abs(x)<10 && z!=-13) continue;
            int h=6+rng.nextInt(4);
            for(int i=0;i<h;i++) level.setBlock(new BlockPos(x,-53+i,z),Blocks.SPRUCE_LOG.defaultBlockState(),2);
            for(int i=3;i<=h;i++) {
                int radius=i==h ? 0 : i%2==0 ? 2 : 1;
                for(int u=-radius;u<=radius;u++) for(int v=-radius;v<=radius;v++)
                    if (u!=0 || v!=0 || i==h) level.setBlock(new BlockPos(x+u,-53+i,z+v),Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true),2);
            }
        }
        level.setBlockAndUpdate(POS,Titan.CORE.get().defaultBlockState());
        var rig=(Rig)level.getBlockEntity(POS);
        rig.open=false;
        rig.items.setStackInSlot(0,new ItemStack(Items.COAL,16));
        player.getAbilities().flying=true;
        player.onUpdateAbilities();
        player.teleportTo(level,3.7,-44.2,4.6,161f,50f);
        if(SERVICE || BEER) RepairDemo.build(player,rig);
        if(BEER) BeerDemo.build(player,rig);
        if(GUIDE) {
            level.setDayTime(10200);
            player.setGameMode(GameType.SURVIVAL);
            player.teleportTo(level,3.7,-53,4.6,157,42);
        }
        ready=true;
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) throws Exception {
        Minecraft mc=Minecraft.getInstance();
        if (e.phase!=TickEvent.Phase.END) return;
        if (!launched && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            launched=true;
            mc.getWindow().setWindowed(1280,WORKSHOP ? 960 : 720);
            mc.options.fov().set(49);
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(144);
            mc.options.guiScale().set(WORKSHOP ? 4 : 3);
            mc.resizeDisplay();
            mc.options.pauseOnLostFocus=false;
            mc.options.hideGui=true;
            var settings=new LevelSettings(WORLD,GameType.CREATIVE,false,Difficulty.PEACEFUL,!TIERS,
                new GameRules(),WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(WORLD,settings,new WorldOptions(351,false,false),
                access->access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                     .value().createWorldDimensions());
        }
        if (!ready || mc.player==null || mc.level==null || mc.getOverlay()!=null) return;
        time++;
        if(time==1) RenderRangeCheck.verify(mc);
        if(WORKSHOP) { dev.titan.client.WorkshopCaptures.tick(mc,time); return; }
        if(DEPLOY) {
            if(time==283 && RECORD) {
                if(video==null || frames!=720) throw new AssertionError("Incomplete deployment capture: "+frames);
                video.close();
                System.out.println("Deploy capture "+frames+" frames, "+samples+" render samples");
            }
            DeployDemo.tick(mc,time);
            return;
        }
        if(FLOOD) { FloodDemo.tick(mc,time); return; }
        if(LOCALES) { LocaleDemo.tick(mc,time); return; }
        if(CAPACITY) { CapacityDemo.tick(mc,time); return; }
        if(SLOPE) { SlopeDemo.tick(mc,time); return; }
        if(TABLET) { TabletDemo.tick(mc,time); return; }
        if(INDUSTRY) {
            IndustryDemo.tick(mc,time);
            if(time==444 && video!=null) {
                video.close();
                System.out.println("Industry capture "+frames+" frames, "+samples+" render samples");
            }
            if(time==528) mc.stop();
            return;
        }
        if(INTRO) {
            if(time==385 && RECORD) {
                if(video==null || frames!=960) throw new AssertionError("Incomplete lesson capture: "+frames);
                video.close();
                System.out.println("Welcome movie frames="+frames+" samples="+samples);
            }
            WelcomeDemo.tick(mc,time);
            return;
        }
        if(GUIDE) { GuideDemo.tick(mc,time); return; }
        if(BEER) {
            BeerDemo.tick(mc,time);
            if(time==675 && video!=null) {
                video.close();
                System.out.println("Beer capture "+frames+" frames, "+samples+" samples");
            }
            if(time==681) mc.stop();
            return;
        }
        if(BOUNDS) {
            BoundaryDemo.tick(mc,time);
            if(time==445 && video!=null) {
                video.close();
                System.out.println("Bounds capture: "+frames+" frames, "+samples+" render samples");
            }
            if(time==565) mc.stop();
            return;
        }
        if(TIERS) {
            if(!RECORD) Showcase.tick(mc,time);
            else {
                Showcase.tour(mc,time);
                if(time==445 && video!=null) {
                    video.close();
                    System.out.println("UI capture: "+frames+" frames, "+samples+" render samples");
                }
                if(time==600) mc.stop();
            }
            return;
        }
        if(mc.screen instanceof dev.titan.client.TitanSettingsScreen) mc.setScreen(null);
        if(SERVICE) {
            RepairDemo.tick(mc,time);
            if(time==445 && video!=null) {
                video.close();
                System.out.println("Repair QA capture: "+frames+" frames, "+samples+" render samples");
            }
            if(time==519) mc.stop();
            return;
        }
        if (time==25) {
            mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.empty()) {
                @Override public boolean isPauseScreen() { return false; }
            });
        }
        if (time==62 || time==281 || time==302 || time==316 || time==431 || time==468 || time==484) {
            int now=time;
            var server=mc.getSingleplayerServer();
            server.execute(()->{
                var level=server.overworld();
                var rig=(Rig)level.getBlockEntity(POS);
                if (now==62) rig.command(0);
                if (now==281) {
                    // Cut to the same machine in a prepared deeper pit for the close-up.
                    rig.command(0);
                    for (int i=0;i<4*81+4*9+1;i++) {
                        var cell=PathPlan.cell(9,i);
                        level.setBlockAndUpdate(POS.offset(cell.x(),-cell.depth(),-cell.forward()),Blocks.AIR.defaultBlockState());
                    }
                    rig.index=4*81+4*9+1;
                    rig.phase=0;
                    level.sendBlockUpdated(POS,rig.getBlockState(),rig.getBlockState(),2);
                }
                if (now==302 || now==468) {
                    Rig machine=now==302 ? rig : (Rig)level.getBlockEntity(WALL);
                    LightGrid.get(level).update(level,machine,3,machine.index-1,true);
                }
                if (now==316) rig.command(0);
                if (now==484) ((Rig)level.getBlockEntity(WALL)).command(0);
                if (now==431) {
                    var player=server.getPlayerList().getPlayers().get(0);
                    level.setBlockAndUpdate(WALL,Titan.CORE.get().defaultBlockState().setValue(CoreBlock.DIG,Direction.NORTH));
                    var tunnel=(Rig)level.getBlockEntity(WALL);
                    tunnel.extension=Rig.DEPLOY;
                    tunnel.index=10*81+4*9+3;
                    tunnel.items.setStackInSlot(0,new ItemStack(Items.COAL,8));
                    level.sendBlockUpdated(WALL,tunnel.getBlockState(),tunnel.getBlockState(),2);
                    player.teleportTo(level,1.55,-50.26,-8.55,175f,-6f);
                }
            });
        }
        if (time==330) {
            mc.options.fov().set(73);
            var server=mc.getSingleplayerServer();
            server.execute(()->server.getPlayerList().getPlayers().get(0)
                .teleportTo(server.overworld(),-.05,-56.72,-.65,-172f,12f));
        }
        if (time==427) mc.options.fov().set(60);
        if (time==97 || time==161 || time==190 || time==260 || time==298 || time==316 ||
            time==349 || time==370 || time==459 || time==484 || time==495 || time==532 || time==550 || time==640) {
            var shot=Screenshot.takeScreenshot(mc.getMainRenderTarget());
            int frame=time;
            FRAMES.submit(()->{
                try (shot) { shot.writeToFile(new File("titan-"+frame+".png")); }
                catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
            });
        }
        if (time==575) {
            if (video!=null) {
                video.close();
                System.out.println("Titan QA capture: "+frames+" frames, "+samples+" render samples");
            }
            mc.options.hideGui=false;
            var server=mc.getSingleplayerServer();
            server.execute(()->{
                var player=server.getPlayerList().getPlayers().get(0);
                var level=server.overworld();
                player.teleportTo(level,0.5,-53,2.5,180f,28f);
                NetworkHooks.openScreen(player,(Rig)level.getBlockEntity(POS),POS);
            });
        }
        if (time==650) {
            FRAMES.shutdown();
            FRAMES.awaitTermination(20,java.util.concurrent.TimeUnit.SECONDS);
            mc.stop();
        }
    }

    // Reference frames retain the glowing mesh and disable only the real block light.
    @SubscribeEvent public static void reference(TickEvent.LevelTickEvent event) {
        if (LOCALES || CAPACITY || SLOPE || TABLET || SERVICE || TIERS || BOUNDS || GUIDE || DEPLOY || !ready || event.phase!=TickEvent.Phase.END ||
            !(event.level instanceof net.minecraft.server.level.ServerLevel level) ||
            !WORLD.equals(level.getServer().getWorldData().getLevelName())) return;
        if (time>=281 && time<302) LightGrid.get(level).release(level,POS);
        if (time>=431 && time<468) LightGrid.get(level).release(level,WALL);
    }
}
