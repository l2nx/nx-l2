/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.TribeSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.areas.KetraOrcOutpust.KetraOrcSupport.KetraOrcSupport;
import app.l2nx.highfive.scripts.ai.areas.VarkaSilenosBarracks.VarkaSilenosSupport.VarkaSilenosSupport;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.TeleportLists;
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
class TribeSupportTest {
    private static final int KURFA = 31_376;

    private final Bag bag = new Bag();
    private final Casting casting = mock(Casting.class);
    private final TeleportLists lists = mock(TeleportLists.class);
    private final TribeSupport support = new TribeSupport(bag, casting, lists);

    private Script campOf(int npc) {
        return npc <= KURFA ? new KetraOrcSupport(support) : new VarkaSilenosSupport(support);
    }

    @ParameterizedTest(name = "{0} with the mark {1}: {2}")
    @CsvSource({"31376, 7213, ", "31376, 7214, list1", "31376, 7215, list2", "31383, 7224, list1", "31383, 7225, list2"
    })
    void gatekeeper_shouldOpenTheListOfTheAlliance_fromTheFourthLevelOn(int gatekeeper, int mark, String list) {
        bag.with(mark, 1);

        try (ScriptPlay play = new ScriptPlay(campOf(gatekeeper))) {
            play.click(play.player(), gatekeeper, "TELEPORT");
            if (list == null) {
                verify(lists, never()).open(any(), any(), any());
            } else {
                verify(lists).open(argThat(npc -> npc.getId() == gatekeeper), any(), eq(list));
            }
        }
    }

    @ParameterizedTest(name = "{0}, {2} of {1}")
    @CsvSource({"31372, 7186, 5, , 5", "31372, 7186, 6, 4357, 0", "31379, 7187, 5, , 5", "31379, 7187, 7, 4357, 1"})
    void soulGuide_shouldCastOnlyWhatIsPaid(int guide, int payment, int paid, Integer skill, long left) {
        bag.with(payment, paid);

        try (MockedStatic<Health> _ = mockStatic(Health.class);
                ScriptPlay play = new ScriptPlay(campOf(guide))) {
            final Player player = play.player();
            play.click(player, guide, "8");

            assertThat(play.pagesOf(player))
                    .hasSize(skill == null ? 1 : 0)
                    .allMatch(page -> page.endsWith(guide + "-02.html"));
            if (skill == null) {
                verify(casting, never()).cast(any(Npc.class), any(), any());
            } else {
                verify(casting).cast(any(), eq(player), argThat(cast -> cast.getSkillId() == skill));
            }
        }
        assertThat(bag.count(null, payment)).isEqualTo(left);
    }
}
