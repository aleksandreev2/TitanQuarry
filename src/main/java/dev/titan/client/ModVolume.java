package dev.titan.client;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraftforge.fml.loading.FMLPaths;

/** A local setting shared across worlds, independent of server permissions. */
public final class ModVolume {
    private static final class Client {
        static final ModVolume INSTANCE=new ModVolume(FMLPaths.CONFIGDIR.get().resolve("titan-volume.properties"));
    }
    static ModVolume current() { return Client.INSTANCE; }
    public static float gain() { return current().factor(); }

    private final Path file;
    private int level=100,restore=100;
    private boolean dirty;

    ModVolume(Path file) {
        this.file=file;
        if(Files.notExists(file)) return;
        try(var in=Files.newInputStream(file)) {
            var data=new Properties();
            data.load(in);
            level=percent(data,"volume",0);
            restore=level>0 ? level : percent(data,"restore",1);
        } catch(IOException | IllegalArgumentException e) {
            LogUtils.getLogger().warn("Cannot load Titan volume from {}",file,e);
        }
    }

    private static int percent(Properties data,String key,int minimum) {
        try {
            int value=Integer.parseInt(data.getProperty(key,"100").trim());
            if(value>=minimum && value<=100) return value;
        } catch(NumberFormatException ignored) {}
        return 100;
    }

    int level() { return level; }
    int restoreLevel() { return restore; }
    float factor() { return level/100f; }

    void set(int value) {
        int next=Math.max(0,Math.min(100,value));
        dirty|=level!=next;
        level=next;
    }

    void toggle() {
        if(level>0) restore=level;
        set(level==0 ? restore : 0);
    }

    // Commit once per gesture, keeping the previous setting through a drag all the way to zero.
    void save() {
        if(!dirty) return;
        if(level>0) restore=level;
        var data=new Properties();
        data.setProperty("volume",Integer.toString(level));
        data.setProperty("restore",Integer.toString(restore));
        try {
            Files.createDirectories(file.getParent());
            try(var out=Files.newOutputStream(file)) {
                data.store(out,"Titan client sound volume (0-100)");
            }
            dirty=false;
        } catch(IOException e) {
            LogUtils.getLogger().warn("Cannot save Titan volume to {}",file,e);
        }
    }
}
