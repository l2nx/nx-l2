/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.CastleMercenaryManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.shop.Shops;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CastleMercenaryManagerTest {
    /** The names are those of Castles.xml. */
    @ParameterizedTest(name = "{2}: {3}")
    @CsvSource({
        "35102, 1, Gludio, mercmanager-limit.html",
        "35144, 2, Dion, mercmanager-limit.html",
        "35186, 3, Giran, mercmanager-limit.html",
        "35228, 4, Oren, mercmanager-limit.html",
        "35276, 5, Aden, mercmanager-aden-limit.html",
        "35318, 6, Innadril, mercmanager-limit.html",
        "35365, 7, Goddard, mercmanager-limit.html",
        "35511, 8, Rune, mercmanager-rune-limit.html",
        "35557, 9, Schuttgart, mercmanager-limit.html"
    })
    void limit_shouldOpenThePageOfTheCastle(int manager, int castleId, String name, String page) {
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(castleId);
        when(castle.getName()).thenReturn(name);

        try (ScriptPlay play = new ScriptPlay(new CastleMercenaryManager(mock(Shops.class), mock(SevenSigns.class)))) {
            final Player lord = play.player();
            final Npc npc = play.npc(manager);
            when(npc.getCastle()).thenReturn(castle);

            play.click(lord, npc, "limit");

            assertThat(play.pagesOf(lord)).containsExactly(page);
        }
    }
}
