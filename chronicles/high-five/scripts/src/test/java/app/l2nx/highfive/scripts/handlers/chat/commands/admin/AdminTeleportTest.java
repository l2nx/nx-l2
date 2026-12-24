/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminTeleportTest {
    @ParameterizedTest(name = "instance {0}")
    @ValueSource(ints = {0, 300_001})
    void teleportToCharacter_shouldLeadIntoTheInstanceOfThePlayer(int instance) {
        final Location place = new Location(1_000, 2_000, -300, 0, instance);
        final Player player = mock(Player.class);
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        when(player.getObjectId()).thenReturn(1);
        when(player.getLocation()).thenReturn(place);
        final Player master = mock(Player.class);
        when(master.getObjectId()).thenReturn(2);
        when(master.getAI()).thenReturn(mock(CreatureAI.class));
        when(master.getTarget()).thenReturn(player);

        WorldLoopExtension.runInPass(() -> new AdminTeleport().onCommand("admin_teleport_to_character", master));

        verify(master).teleToLocation(place, true);
    }
}
