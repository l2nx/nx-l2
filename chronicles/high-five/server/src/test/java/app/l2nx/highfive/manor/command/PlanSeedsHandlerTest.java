/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class PlanSeedsHandlerTest {
    private static final int MANOR_ID = 3;
    private static final int SEED_ID = 5016;

    private final Player player = mock(Player.class);
    private final CastleManorManager manor = mock(CastleManorManager.class);
    private MockedStatic<CastleManorManager> manors;
    private MockedStatic<Talks> talks;

    @BeforeEach
    void lordFacesTheChamberlain() {
        final Clan clan = mock(Clan.class);
        when(clan.getCastleId()).thenReturn(MANOR_ID);
        when(player.getClan()).thenReturn(clan);
        when(player.hasAccess(ClanAccess.CASTLE_MANOR)).thenReturn(true);
        final Npc chamberlain = mock(Npc.class);
        when(chamberlain.canInteract(player)).thenReturn(true);
        talks = mockStatic(Talks.class);
        talks.when(() -> Talks.npcOf(player)).thenReturn(chamberlain);

        when(manor.isModifiablePeriod()).thenReturn(true);
        manors = mockStatic(CastleManorManager.class);
        manors.when(CastleManorManager::getInstance).thenReturn(manor);
    }

    @AfterEach
    void tearDown() {
        manors.close();
        talks.close();
    }

    @Nested
    class Run {
        @Test
        void handle_shouldCancelTheAction_whenTheManorRefusesThePlan() {
            when(manor.setNextSeedProduction(any(), eq(MANOR_ID))).thenReturn(false);

            WorldLoopExtension.runInPass(() -> send(5));

            verify(manor).setNextSeedProduction(any(), eq(MANOR_ID));
            verify(player).tell(ActionCancelled.INSTANCE);
        }

        @Test
        void handle_shouldCancelTheAction_whenTheChamberlainIsGone() {
            talks.when(() -> Talks.npcOf(player)).thenReturn(null);

            WorldLoopExtension.runInPass(() -> send(5));

            verify(manor, never()).setNextSeedProduction(any(), eq(MANOR_ID));
            verify(player).tell(ActionCancelled.INSTANCE);
        }

        @Test
        void handle_shouldStoreAnEmptyPlan_whenEveryAmountIsZero() {
            when(manor.setNextSeedProduction(List.of(), MANOR_ID)).thenReturn(true);

            WorldLoopExtension.runInPass(() -> send(0));

            verify(manor).setNextSeedProduction(List.of(), MANOR_ID);
            verify(player, never()).tell(ActionCancelled.INSTANCE);
        }
    }

    private void send(long amount) {
        new PlanSeedsHandler()
                .handle(player, new PlanSeeds(MANOR_ID, List.of(new PlanSeeds.Line(SEED_ID, amount, 50))));
    }
}
