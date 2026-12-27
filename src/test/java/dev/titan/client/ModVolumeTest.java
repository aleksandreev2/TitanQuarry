package dev.titan.client;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public final class ModVolumeTest {
    @Rule public final TemporaryFolder folder=new TemporaryFolder();

    private Path file() { return folder.getRoot().toPath().resolve("config/titan-volume.properties"); }

    @Test public void defaultsToFullAndScalesByPercentage() {
        var volume=new ModVolume(file());
        assertEquals(1f,volume.factor(),0);
        volume.set(37);
        assertEquals(.37f,volume.factor(),.0001f);
        volume.set(110);
        assertEquals(100,volume.level());
        volume.set(-4);
        assertEquals(0,volume.level());
    }

    @Test public void muteSurvivesReloadAndRestoresExactLevel() {
        var first=new ModVolume(file());
        first.set(43);
        first.toggle();
        first.save();
        var second=new ModVolume(file());
        assertEquals(0f,second.factor(),0);
        assertEquals(43,second.restoreLevel());
        second.toggle();
        second.save();
        assertEquals(43,new ModVolume(file()).level());
    }

    @Test public void draggingToZeroRemembersLevelFromBeforeTheGesture() {
        var volume=new ModVolume(file());
        volume.set(70);
        volume.save();
        volume.set(23);
        volume.set(1);
        volume.set(0);
        volume.save();
        volume.toggle();
        assertEquals(70,volume.level());
        volume.toggle();
        volume.set(18);
        volume.save();
        volume.toggle();
        volume.toggle();
        assertEquals(18,volume.level());
    }

    @Test public void invalidSettingsAreSafe() throws Exception {
        Files.createDirectories(file().getParent());
        Files.writeString(file(),"volume=broken\nrestore=-420\n");
        var volume=new ModVolume(file());
        assertEquals(100,volume.level());
        volume.toggle();
        volume.toggle();
        assertEquals(100,volume.level());
    }
}
