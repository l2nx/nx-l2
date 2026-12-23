/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.items;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.MercTicketManager;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MercTicketTest {
    private static final int GLUDIO = 1;
    private static final int TICKET = 3_960;

    private final HeldItems items = new HeldItems();
    private final Player lord = items.player(80, 20, 1_000);
    private final MercTicketManager mercenaries = mock(MercTicketManager.class);

    @AfterEach
    void close() {
        items.close();
    }

    @Nested
    class OnItemUse {
        @Test
        void onItemUse_shouldHireInTheMoveThatTakesTheTicket() {
            final EtcItem template = items.template(TICKET, "is_stackable", true);
            final Item ticket = WorldLoopExtension.callInPass(() -> items.hold(lord.getInventory(), template, 2));
            final Castle castle = mock(Castle.class);
            when(castle.getResidenceId()).thenReturn(GLUDIO);
            when(castle.getSiege()).thenReturn(mock(Siege.class));
            final CastleManager castles = mock(CastleManager.class);
            when(castles.getCastle(lord)).thenReturn(castle);
            when(mercenaries.getTicketCastleId(TICKET)).thenReturn(GLUDIO);
            when(lord.isPlayer()).thenReturn(true);
            when(lord.asPlayer()).thenReturn(lord);
            when(lord.isCastleLord(GLUDIO)).thenReturn(true);
            final SevenSigns signs = mock(SevenSigns.class);
            when(signs.getCurrentPeriod()).thenReturn(SevenSigns.PERIOD_SEAL_VALIDATION);
            when(signs.getSealOwner(SevenSigns.SEAL_STRIFE)).thenReturn(SevenSigns.CABAL_DAWN);
            final List<String> hired = new ArrayList<>();
            doAnswer(_ -> {
                        hired.add("in a move: %s, tickets left: %d"
                                .formatted(WorldPartition.writeBehind().isMoving(), ticket.getCount()));
                        return 0;
                    })
                    .when(mercenaries)
                    .addTicket(anyInt(), any());

            final boolean used;
            try (MockedStatic<CastleManager> castleBridge = mockStatic(CastleManager.class);
                    MockedStatic<MercTicketManager> ticketBridge = mockStatic(MercTicketManager.class);
                    MockedStatic<SevenSigns> signsBridge = mockStatic(SevenSigns.class)) {
                castleBridge.when(CastleManager::getInstance).thenReturn(castles);
                ticketBridge.when(MercTicketManager::getInstance).thenReturn(mercenaries);
                signsBridge.when(SevenSigns::getInstance).thenReturn(signs);
                used = WorldLoopExtension.callInPass(() -> new MercTicket().onItemUse(lord, ticket, false));
            }

            assertThat(used).isTrue();
            assertThat(hired).containsExactly("in a move: true, tickets left: 1");
        }
    }
}
