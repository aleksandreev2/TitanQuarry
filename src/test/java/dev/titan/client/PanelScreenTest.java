package dev.titan.client;

import org.junit.Test;

public class PanelScreenTest {
    @Test public void secondConsoleTracksServerWidthUnlessTyping() {
        assert PanelScreen.syncWidth(true,15,40,15) : "old width became an unintended local edit";
        assert !PanelScreen.syncWidth(true,15,40,12) : "another player erased a local edit";
        assert !PanelScreen.syncWidth(true,15,40,0) : "empty input is also an edit";
        assert !PanelScreen.syncWidth(true,15,40,40) : "server accepted the draft";
        assert PanelScreen.syncWidth(false,40,40,12) : "locked console kept a stale preview";
    }
}
