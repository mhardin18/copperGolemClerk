package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import java.util.List;
import org.bukkit.entity.CopperGolem;
import org.junit.jupiter.api.Test;

/** LoadedGolems: the shared list of golems follows them in and out of worlds. */
class LoadedGolemsPaperTest extends PaperTest {

    private List<CopperGolem> listed() {
        return List.copyOf(LoadedGolems.in(world));
    }

    @Test
    void golemsAlreadyLoadedAreListed() {
        CopperGolem golem = golem(1, 1);
        LoadedGolems.resync(server);
        assertEquals(List.of(golem), listed());
    }

    @Test
    void anAddedGolemIsListedAndAGoneOneIsNot() {
        LoadedGolems.resync(server);
        CopperGolem golem = golem(1, 1);
        new LoadedGolems().onAdd(new EntityAddToWorldEvent(golem, world));
        assertEquals(List.of(golem), listed());
        golem.remove();
        assertTrue(listed().isEmpty(), "not listed once it's gone, even before its event");
        new LoadedGolems().onRemove(new EntityRemoveFromWorldEvent(golem, world));
        assertTrue(listed().isEmpty());
    }

    @Test
    void onlyThisWorldsGolemsAreListed() {
        var other = server.addSimpleWorld("other");
        CopperGolem golem = golem(1, 1);
        LoadedGolems.resync(server);
        assertTrue(LoadedGolems.in(other).isEmpty());
        assertEquals(List.of(golem), listed());
    }

    @Test
    void aGolemThatChangedWorldsStaysListed() {
        CopperGolem golem = golem(1, 1);
        LoadedGolems.resync(server);
        // The old world's remove event, for a golem that is already alive in the new one.
        new LoadedGolems().onRemove(new EntityRemoveFromWorldEvent(golem, server.addSimpleWorld("other")));
        assertEquals(List.of(golem), listed());
    }

    @Test
    void aMissedGolemIsPickedUpByTheRefresh() {
        LoadedGolems.resync(server);
        CopperGolem golem = golem(1, 1); // no add event
        LoadedGolems.refresh(server);
        assertEquals(List.of(golem), listed());
    }

    @Test
    void golemsMayGoWhileTheListIsUsed() {
        golem(1, 1);
        golem(3, 3);
        LoadedGolems.resync(server);
        for (CopperGolem golem : LoadedGolems.in(world)) {
            golem.remove();
            new LoadedGolems().onRemove(new EntityRemoveFromWorldEvent(golem, world));
        }
        assertTrue(listed().isEmpty());
    }
}
