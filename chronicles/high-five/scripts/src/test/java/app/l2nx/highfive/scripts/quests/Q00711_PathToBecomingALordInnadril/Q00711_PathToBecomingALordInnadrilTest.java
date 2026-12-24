/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00711_PathToBecomingALordInnadril;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00711_PathToBecomingALordInnadrilTest {
    private static final String PAGE = "35316-07.html";

    private final Q00711_PathToBecomingALordInnadril quest =
            mock(Q00711_PathToBecomingALordInnadril.class, CALLS_REAL_METHODS);
    private final Castle castle = mock(Castle.class);
    private final CastleManager castles = mock(CastleManager.class);
    private MockedStatic<CastleManager> castleManager;

    @BeforeEach
    void bindCastle() {
        when(castles.getCastleById(anyInt())).thenReturn(castle);
        castleManager = mockStatic(CastleManager.class);
        castleManager.when(CastleManager::getInstance).thenReturn(castles);
    }

    @AfterEach
    void releaseCastle() {
        castleManager.close();
    }

    private String answer() {
        return WorldLoopExtension.callInPass(() -> quest.onEvent(PAGE, mock(Npc.class), mock(Player.class)));
    }

    /** The page may be open since before the castle was lost. */
    @Test
    void onEvent_shouldSayThatThereIsNoLord_whenNobodyOwnsTheCastle() {
        assertThat(answer()).isEqualTo("Castle has no lord.");
    }

    @Test
    void onEvent_shouldOpenThePage_whenTheOwnerWasRestoredWithoutItsLeader() {
        when(castle.getOwner()).thenReturn(mock(Clan.class));

        assertThat(answer()).isEqualTo(PAGE);
    }
}
