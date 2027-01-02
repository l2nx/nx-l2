/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00636_TruthBeyond;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00636_TruthBeyondTest {
    private static final String NAME = "Q00636_TruthBeyond";
    private static final int ELIYAH = 31329;
    private static final int FLAURON = 32010;
    private static final int VISITOR_MARK = 8064;
    private static final int FADED_MARK = 8065;
    private static final int PAGAN_MARK = 8067;

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private final ZoneType zone = mock(ZoneType.class);
    private MockedStatic<ZoneManager> zoneManager;
    private ScriptPlay play;

    @BeforeEach
    void begin() {
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(30100)).thenReturn(zone);
        zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        play = new ScriptPlay(new Q00636_TruthBeyond(quests, bag));
    }

    @AfterEach
    void close() {
        play.close();
        zoneManager.close();
    }

    @Test
    void flauron_shouldGiveTheMarkOnce_andTheTempleFadesIt() {
        final Player player = player(73);

        play.talk(player, ELIYAH);
        play.click(player, ELIYAH, "31329-03.htm");
        play.click(player, ELIYAH, "31329-04.htm");
        play.talk(player, ELIYAH);
        play.talk(player, FLAURON);
        play.click(player, FLAURON, "32010-02.htm");
        play.click(player, FLAURON, "32010-02.htm");

        assertThat(bag.count(player, VISITOR_MARK)).isEqualTo(1);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31329-02.htm", "31329-03.htm", "31329-04.htm", "31329-05.htm", "32010-01.htm", "32010-02.htm");

        enterTheTemple(player);
        enterTheTemple(player);

        assertThat(bag.count(player, VISITOR_MARK)).isZero();
        assertThat(bag.count(player, FADED_MARK)).isEqualTo(1);
    }

    @ParameterizedTest(name = "with the mark {0}")
    @ValueSource(ints = {VISITOR_MARK, FADED_MARK, PAGAN_MARK})
    void eliyah_shouldHaveNothingToTell_whoHasAMark(int mark) {
        final Player player = player(73);
        final Player onTheWay = player(73);
        play.startQuest(onTheWay, NAME, 1);
        bag.with(mark, 1);

        play.talk(player, ELIYAH);
        play.talk(onTheWay, ELIYAH);
        play.click(player, ELIYAH, "31329-04.htm");

        assertThat(play.pagesOf(player)).containsExactly("31329-mark.htm", "31329-mark.htm");
        assertThat(play.pagesOf(onTheWay)).containsExactly("31329-mark.htm");
        assertThat(WorldLoopExtension.<Boolean>callInPass(
                        () -> quests.byName(onTheWay, NAME).isInTheLog()))
                .isFalse();
    }

    @Test
    void eliyah_shouldRefuse_belowTheLevel() {
        final Player player = player(72);

        play.talk(player, ELIYAH);

        assertThat(play.pagesOf(player)).containsExactly("31329-01.htm");
    }

    private void enterTheTemple(Player player) {
        final ArgumentCaptor<AbstractEventListener> listener = ArgumentCaptor.forClass(AbstractEventListener.class);
        verify(zone).addListener(listener.capture());
        WorldLoopExtension.runInPass(
                () -> listener.getValue().executeEvent(new OnCreatureZoneEnter(player, zone), null));
    }

    private Player player(int level) {
        final Player player = play.player();
        when(player.getLevel()).thenReturn(level);
        return player;
    }
}
