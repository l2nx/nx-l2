/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00023_LidiasHeart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00024_InhabitantsOfTheForestOfTheDead.Q00024_InhabitantsOfTheForestOfTheDead;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00023_LidiasHeartTest {
    private static final String NAME = "Q00023_LidiasHeart";
    private static final int INNOCENTIN = 31328;
    private static final int VIOLET = 31386;
    private static final int TOMBSTONE = 31523;
    private static final int GHOST = 31524;
    private static final int BOOKSHELF = 31526;
    private static final int BOX = 31530;
    private static final int DIARY = 7064;
    private static final int HAIRPIN = 7148;
    private static final int KEY = 7149;
    private static final int SPEAR = 7150;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> spawned = new ArrayList<>();
    private ScriptPlay play;
    private int nextPlayerId = 268_400_000;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00023_LidiasHeart(quests, bag, spawns, mock(Speech.class), ScriptPlay.timers()));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            spawned.add(play.npc(call.getArgument(0)));
            return spawned.getLast();
        });
        doAnswer(call -> when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true))
                .when(spawns)
                .despawn(any());
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest
    @CsvSource({"31526-06.html, 31526-07.html, 31526-11.html", "31526-11.html, 31526-12.html, 31526-06.html"})
    void chest_shouldBeEmpty_onlyWhenBothThingsAreTaken(String first, String offerOfTheOther, String second) {
        final Player player = player(2);
        bag.with(KEY, 1);
        play.talk(player, BOOKSHELF);
        play.click(player, BOOKSHELF, "31526-02.html");
        assertThat(bag.content()).isEmpty();

        play.click(player, BOOKSHELF, first);
        play.click(player, BOOKSHELF, first);
        play.talk(player, BOOKSHELF);
        assertThat(play.stepOf(player, NAME)).isEqualTo(3);
        play.click(player, BOOKSHELF, second);
        play.click(player, BOOKSHELF, second);

        assertThat(bag.content()).isEqualTo(Map.of(HAIRPIN, 1L, DIARY, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
        assertThat(play.pagesOf(player))
                .containsExactly("31526-01.html", "31526-02.html", first, first, offerOfTheOther, second);
    }

    @Test
    void innocentin_shouldGiveTheKeyAgain_untilTheChestIsOpen() {
        final Player player = player(3);

        play.talk(player, INNOCENTIN);
        play.talk(player, INNOCENTIN);
        assertThat(bag.content()).isEqualTo(Map.of(KEY, 1L));
        play.click(player, BOOKSHELF, "31526-02.html");
        play.talk(player, INNOCENTIN);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void innocentin_shouldAskAgain_whereThePlayerStopped() {
        final Player player = player(4);

        play.talk(player, INNOCENTIN);
        play.click(player, INNOCENTIN, "31328-12.html");
        play.talk(player, INNOCENTIN);
        play.click(player, INNOCENTIN, "31328-20.html");
        play.click(player, INNOCENTIN, "31328-13.html");
        play.click(player, INNOCENTIN, "31328-21.html");
        play.talk(player, INNOCENTIN);
        assertThat(play.stepOf(player, NAME)).isEqualTo(5);
        play.click(player, INNOCENTIN, "31328-20.html");

        assertThat(play.stepOf(player, NAME)).isEqualTo(6);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31328-09.html",
                        "31328-12.html",
                        "31328-14.html",
                        "31328-13.html",
                        "31328-21.html",
                        "31328-15.html",
                        "31328-20.html");
    }

    @Test
    void ghost_shouldBeOneForAll_andComeAgainAfterFiveMinutes() {
        final Npc tombstone = play.npc(TOMBSTONE);
        final Player first = player(6);
        final Player second = player(6);

        play.click(first, tombstone, "31523-02.html");
        play.click(second, tombstone, "31523-02.html");
        play.talk(second, spawned.getFirst());
        play.pass(Duration.ofMinutes(5));
        play.click(second, tombstone, "31523-02.html");

        verify(spawns).despawn(spawned.getFirst());
        assertThat(spawned).hasSize(2);
        assertThat(play.pagesOf(second)).containsExactly("31523-03.html", "31524-01.html", "31523-02.html");
    }

    @Test
    void diary_shouldBuyOneKey_andTheKeyOneSpear() {
        final Player player = player(6);
        bag.with(DIARY, 1);

        play.click(player, GHOST, "31524-04.html");
        play.click(player, GHOST, "31524-04.html");
        assertThat(bag.content()).isEmpty();
        play.click(player, TOMBSTONE, "31523-06.html");
        play.click(player, TOMBSTONE, "31523-06.html");
        assertThat(bag.content()).isEqualTo(Map.of(KEY, 1L));
        play.talk(player, VIOLET);
        play.click(player, BOX, "31530-02.html");
        play.click(player, BOX, "31530-02.html");

        assertThat(bag.content()).isEqualTo(Map.of(SPEAR, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(10);
    }

    @Test
    void violet_shouldPayOnce_andOnlyForTheSpear() {
        WorldLoopExtension.runInPass(
                () -> ScriptPlay.register(new Q00024_InhabitantsOfTheForestOfTheDead(quests, bag, mock(Speech.class))));
        final Player player = player(10);

        play.talk(player, VIOLET);
        assertThat(bag.content()).isEmpty();
        play.talk(player, BOX);
        play.talk(player, VIOLET);
        play.talk(player, VIOLET);

        verify(quests).rewardExperience(player, 456_893, 42_112);
        assertThat(bag.content()).containsEntry(Inventory.ADENA_ID, 350_000L);
        assertThat(play.pagesOf(player))
                .containsExactly("31386-02.html", "31530-03.html", "31386-03.html", "31386-04.html");
    }

    private Player player(int step) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(nextPlayerId++);
        play.startQuest(player, NAME, step);
        return player;
    }
}
