package dev.titan.client;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import dev.titan.Rig;
import dev.titan.RigTier;
import dev.titan.TabletLink.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import org.junit.Test;
import static dev.titan.client.TabletSession.Mode.*;
import static org.junit.Assert.*;

public class TabletSessionTest {
    @Test public void layerTooltipOnlyOnPercentageAndNeverAtScreenCenter() {
        assertFalse(TabletScreen.overPercentage(314/2,228/2));
        assertFalse(TabletScreen.overPercentage(141,103));
        assertTrue(TabletScreen.overPercentage(290,103));
        assertFalse(TabletScreen.overPercentage(290,119));
    }

    private static Entry rig(int n,Status status,boolean running,int remaining) {
        return new Entry(new UUID(0,n),"Rig "+n,"minecraft:overworld",new BlockPos(n,64,0),
            RigTier.TITAN,status,Rig.State.READY,Direction.DOWN,9,99,32L,12,remaining,true,running,running,false);
    }
    private static View view(Entry... entries) {
        return new View(new UUID(1,2),InteractionHand.MAIN_HAND,List.of(entries));
    }
    private static View fleet(int count) {
        return view(IntStream.range(0,count).mapToObj(n->rig(n,Status.ONLINE,false,120)).toArray(Entry[]::new));
    }

    @Test public void fourthPageAndRemovalSelectAnExistingMachine() {
        var session=new TabletSession(fleet(16));
        assertEquals(4,session.pages());
        for(int i=0;i<3;i++) session.turn(1);
        session.select(3);
        assertEquals("Rig 15",session.selected().name());
        session.begin(UNLINK);
        session.update(fleet(12));
        assertEquals(WATCH,session.mode());
        assertEquals("Rig 11",session.selected().name());
        assertEquals(2,session.page());
        session.update(view());
        assertNull(session.selected());
        assertNull(session.row(0));
        assertNull(session.power());
        assertNull(session.fold());
        session.update(fleet(2));
        assertEquals("Rig 0",session.selected().name());
    }

    @Test public void refreshPreservesTheEditedIdAndDraftAcrossReordering() {
        var session=new TabletSession(fleet(9));
        session.select(2);
        session.begin(RENAME);
        session.draft("Mine 2");
        session.update(view(rig(2,Status.UNLOADED,false,0),rig(1,Status.ONLINE,true,8)));
        assertEquals("Mine 2",session.draft());
        assertEquals(RENAME,session.mode());
        assertEquals(Status.UNLOADED,session.selected().status());
        session.draft("");
        session.update(fleet(9));
        assertEquals("",session.draft());
        session.cancel();
        session.begin(UNLINK);
        session.update(fleet(9));
        assertEquals(UNLINK,session.mode());
        session.update(fleet(2));
        assertEquals(WATCH,session.mode());
    }

    @Test public void explicitCommandsFollowCurrentServerValuesAndAvailability() {
        var session=new TabletSession(fleet(1));
        assertEquals(Action.START,session.power());
        assertEquals(Action.OPEN,session.fold());
        session.update(view(rig(0,Status.ONLINE,true,80)));
        assertEquals(Action.PAUSE,session.power());
        assertEquals(Action.FOLD,session.fold());
        session.update(view(rig(0,Status.ONLINE,false,0)));
        assertNull(session.power());
        assertEquals(Action.OPEN,session.fold());
        for(var status:List.of(Status.UNLOADED,Status.REMOVED)) {
            session.update(view(rig(0,status,false,20)));
            assertNull(session.power());
            assertNull(session.fold());
            session.begin(RENAME);
            assertEquals("Rig 0",session.draft());
            session.cancel();
        }
    }
}
