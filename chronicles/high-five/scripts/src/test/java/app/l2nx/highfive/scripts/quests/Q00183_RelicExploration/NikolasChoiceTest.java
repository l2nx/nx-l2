/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00183_RelicExploration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.MetallographErrand;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.Q00184_ArtOfPersuasion;
import app.l2nx.highfive.scripts.quests.Q00185_NikolasCooperation.Q00185_NikolasCooperation;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Nikola offers two quests after Relic Exploration, and a player does one of them. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NikolasChoiceTest {
    private static final int NIKOLA = 30621;
    private static final String EXPLORATION = "Q00183_RelicExploration";

    private final Quests quests = new Quests();
    private final Bag bag = new Bag();
    private ScriptPlay play;
    private Player player;

    @AfterEach
    void close() {
        play.close();
    }

    static Stream<Arguments> bothQuests() {
        return Stream.of(
                Arguments.of(Q00184_ArtOfPersuasion.class, Q00185_NikolasCooperation.class),
                Arguments.of(Q00185_NikolasCooperation.class, Q00184_ArtOfPersuasion.class));
    }

    @ParameterizedTest
    @MethodSource("bothQuests")
    void nikola_shouldOfferAndBeginTheQuest(Class<? extends Script> chosen, Class<? extends Script> other) {
        begin(chosen, other, true);

        play.talk(player, NIKOLA);
        play.click(player, NIKOLA, "30621-03.htm");
        play.click(player, NIKOLA, "30621-06.htm");

        assertThat(play.pagesOf(player)).containsExactly("30621-01.htm", "30621-03.htm", "30621-06.htm");
        assertThat(isStarted(chosen)).isTrue();
    }

    @ParameterizedTest
    @MethodSource("bothQuests")
    void nikola_shouldNotBeginTheSecondQuest_whenItsPageIsStillOpen(
            Class<? extends Script> chosen, Class<? extends Script> other) {
        begin(chosen, other, true);
        play.startQuest(player, other.getSimpleName(), 1);

        play.click(player, NIKOLA, "30621-06.htm");
        play.talk(player, NIKOLA);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(isStarted(chosen)).isFalse();
    }

    @ParameterizedTest
    @MethodSource("bothQuests")
    void nikola_shouldNotBeginTheQuest_whenRelicExplorationIsNotDone(
            Class<? extends Script> chosen, Class<? extends Script> other) {
        begin(chosen, other, false);

        play.click(player, NIKOLA, "30621-06.htm");

        assertThat(isStarted(chosen)).isFalse();
    }

    @ParameterizedTest
    @MethodSource("bothQuests")
    void nikola_shouldNotBeginTheQuest_whenTheLevelIsTooLow(
            Class<? extends Script> chosen, Class<? extends Script> other) {
        begin(chosen, other, true);
        when(player.getLevel()).thenReturn(39);

        play.click(player, NIKOLA, "30621-06.htm");

        assertThat(play.pagesOf(player)).containsExactly("30621-02.htm");
        assertThat(isStarted(chosen)).isFalse();
    }

    private void begin(Class<? extends Script> chosen, Class<? extends Script> other, boolean explored) {
        play = new ScriptPlay(script(chosen));
        player = play.player();
        when(player.getLevel()).thenReturn(40);
        WorldLoopExtension.runInPass(() -> {
            ScriptPlay.register(script(other));
            ScriptPlay.register(new Q00183_RelicExploration(quests, bag, null));
        });
        play.startQuest(player, EXPLORATION, 2);
        if (explored) {
            WorldLoopExtension.runInPass(
                    () -> quests.of(player, Q00183_RelicExploration.class).finish());
        }
    }

    private Script script(Class<? extends Script> type) {
        final MetallographErrand errand = new MetallographErrand(quests, bag, mock(Spawns.class));
        return type == Q00184_ArtOfPersuasion.class
                ? new Q00184_ArtOfPersuasion(errand)
                : new Q00185_NikolasCooperation(errand);
    }

    private boolean isStarted(Class<? extends Script> quest) {
        return WorldLoopExtension.callInPass(() -> quests.of(player, quest).isStarted());
    }
}
