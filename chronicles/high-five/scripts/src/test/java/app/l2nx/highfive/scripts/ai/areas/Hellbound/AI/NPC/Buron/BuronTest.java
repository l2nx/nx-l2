/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Buron;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ai.areas.Hellbound.HellboundEngine;
import app.l2nx.highfive.scripts.quests.QuestProgress;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BuronTest {
    private static final int BADGE = 9_674;
    private static final int TUNIC = 9_670;

    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000_000);
    private final HellboundEngine island = mock(HellboundEngine.class);
    private final MockedStatic<HellboundEngine> engine = mockStatic(HellboundEngine.class);
    private final Buron buron = mock(Buron.class, CALLS_REAL_METHODS);

    @BeforeEach
    void setUp() {
        engine.when(HellboundEngine::getInstance).thenReturn(island);
        QuestProgress.of(player);
        items.template(TUNIC);
    }

    @AfterEach
    void close() {
        engine.close();
        items.close();
    }

    /** The last two are the links "Back" of the pages that refuse. */
    @ParameterizedTest(name = "island of level {0}, {1} badges, {2}: {3}")
    @CsvSource({
        "5, 12, Tunic, , 2, 1",
        "5, 9, Tunic, 32345-noitems.htm, 9, 0",
        "1, 12, Tunic, 32345-lowlvl.htm, 12, 0",
        "3, 12, Rumor, 32345-3r.htm, 12, 0",
        "3, 12, 32345-02.htm, 32345-02.htm, 12, 0",
        "1, 12, 32345-01.htm, 32345-01.htm, 12, 0"
    })
    void buron_shouldTakeBadges_onlyForWhatHeMakes(
            int level, int badges, String asked, String page, long badgesLeft, long tunics) {
        when(island.getLevel()).thenReturn(level);
        WorldLoopExtension.runInPass(
                () -> items.hold(player.getInventory(), items.template(BADGE, "is_stackable", true), badges));

        final String answer = WorldLoopExtension.callInPass(() -> buron.onEvent(asked, null, player));

        assertThat(answer).isEqualTo(page);
        assertThat(WorldLoopExtension.<List<Long>>callInPass(() -> List.of(
                        player.getInventory().getInventoryItemCount(BADGE, -1),
                        player.getInventory().getInventoryItemCount(TUNIC, -1))))
                .containsExactly(badgesLeft, tunics);
    }
}
