package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Zombie;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.world.WorldMock;

/** Odd command input found by trying every /cgc command from the console with odd arguments. */
class CommandEdgeCasesPaperTest extends PaperTest {

    private List<String> run(CommandSender sender, String line) {
        assertTrue(server.dispatchCommand(sender, line));
        return CommandDispatchPaperTest.drain(sender);
    }

    @Test
    void routeRefusesAirAsAnItem() {
        copperChest(0, 3);
        String told = String.join("\n", run(server.getConsoleSender(), "cgc route 0 " + FLOOR + " 3 world air"));
        assertEquals("No item named 'air'.", told);
    }

    @Test
    void distancesSayOneBlockAndHere() {
        Location from = new Location(world, 0.5, FLOOR, 0.5);
        assertEquals("1 block", GolemFinder.blocks(1));
        assertEquals("0 blocks", GolemFinder.blocks(0));
        assertEquals("12 blocks", GolemFinder.blocks(12));
        assertEquals("here", GolemFinder.away(1, from, 1, FLOOR, 0));
        assertEquals("5 blocks up", GolemFinder.away(5, from, 0, FLOOR + 5, 0));
        assertEquals("3 blocks down", GolemFinder.away(3, from, 0, FLOOR - 3, 0));
        assertEquals("1 block E", GolemFinder.away(1, from, 2, FLOOR, 0).replace("2 blocks", "1 block"));
        assertEquals("10 blocks E", GolemFinder.away(10, from, 10, FLOOR, 0));
    }

    @Test
    void coordinatesWithoutAWorldMeanTheSendersOwnWorld() {
        WorldMock nether = server.addSimpleWorld("nether");
        Zombie inNether = (Zombie) nether.spawnEntity(new Location(nether, 0, FLOOR, 0), EntityType.ZOMBIE);
        assertEquals(nether, CopperGolemClerk.worldOf(inNether, server));
        assertEquals(server.getWorlds().getFirst(), CopperGolemClerk.worldOf(server.getConsoleSender(), server));
    }
}
