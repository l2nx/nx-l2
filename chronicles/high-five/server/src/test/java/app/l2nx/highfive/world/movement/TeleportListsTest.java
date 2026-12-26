/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.TeleporterData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportType;
import app.l2nx.highfive.entity.teleporter.TeleportHolder;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class TeleportListsTest {
    private static final int CHAMBERLAIN = 35100;
    private static final String OTHER = "OTHER";

    private final HeldItems held = new HeldItems();
    private final Player player = held.player(80, 20, 1_000);
    private final Npc chamberlain = mock(Npc.class);
    private final TeleportHolder list = new TeleportHolder(OTHER, TeleportType.OTHER);
    private final TeleportLists lists = new TeleportLists();
    private MockedStatic<TeleporterData> data;

    @BeforeEach
    void aFreePlaceAndAPaidOne() {
        list.registerLocation(new StatSet(Map.of("name", "Town Square", "x", 1, "y", 2, "z", 3)));
        list.registerLocation(new StatSet(Map.of("name", "Ant Nest", "x", 4, "y", 5, "z", 6, "feeCount", 500)));
        when(chamberlain.getId()).thenReturn(CHAMBERLAIN);
        final TeleporterData teleporters = mock(TeleporterData.class);
        when(teleporters.getHolder(CHAMBERLAIN, OTHER)).thenReturn(list);
        data = mockStatic(TeleporterData.class);
        data.when(TeleporterData::getInstance).thenReturn(teleporters);
    }

    @AfterEach
    void restore() {
        data.close();
        held.close();
    }

    @Nested
    class Send {
        private void send(String name, int place) {
            WorldLoopExtension.runInPass(() -> lists.send(chamberlain, player, name, place));
        }

        @Test
        void send_shouldTakeThePriceOfThePlaceAndTeleport() {
            WorldLoopExtension.runInPass(() -> held.hold(player.getInventory(), held.adena(), 700));

            send(OTHER, 1);

            verify(player).teleToLocation(list.getLocation(1));
            assertThat(WorldLoopExtension.<Long>callInPass(
                            () -> player.getInventory().getAdena()))
                    .isEqualTo(200);
        }

        @Test
        void send_shouldLeaveWhoCannotPay() {
            send(OTHER, 1);

            verify(player, never()).teleToLocation(any(ILocational.class));
            verify(player).tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
        }

        @Test
        void send_shouldNameTheListTheGatekeeperDoesNotHave() {
            assertThatThrownBy(() -> lists.send(chamberlain, player, "NORMAL", 0))
                    .hasMessage("The gatekeeper 35100 has no list NORMAL");
        }
    }
}
