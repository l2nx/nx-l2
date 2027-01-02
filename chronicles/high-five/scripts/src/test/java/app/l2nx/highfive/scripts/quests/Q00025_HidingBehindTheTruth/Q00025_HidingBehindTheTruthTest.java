/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00025_HidingBehindTheTruth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00025_HidingBehindTheTruthTest {
    private static final String NAME = "Q00025_HidingBehindTheTruth";
    private static final int AGRIPEL = 31348;
    private static final int WIZARD = 31522;
    private static final int TOMBSTONE = 31531;
    private static final int MAID = 31532;
    private static final int[] BOOKSHELVES = {31533, 31534, 31535};
    private static final int MAP = 7063;
    private static final int CONTRACT = 7066;
    private static final int DRESS = 7155;
    private static final int KEY = 7157;
    private static final int RELIC = 7158;
    private static final int EARRING = 874;
    private static final int RING = 905;
    private static final int NECKLACE = 936;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> spawned = new ArrayList<>();
    private final RandomGenerator random = mock(RandomGenerator.class);
    private ScriptPlay play;
    private int nextPlayerId = 268_400_000;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        doAnswer(reward -> bag.with(reward.getArgument(1), reward.<Long>getArgument(2)))
                .when(bag)
                .reward(any(), anyInt(), anyLong());
        play = new ScriptPlay(new Q00025_HidingBehindTheTruth(
                quests, bag, spawns, mock(NpcAi.class), mock(Speech.class), ScriptPlay.timers()));
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = play.npc(call.getArgument(0));
            when(npc.getMaxHp()).thenReturn(100);
            when(npc.getCurrentHp()).thenReturn(100.0);
            spawned.add(npc);
            return npc;
        });
        doAnswer(call -> when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true))
                .when(spawns)
                .despawn(any());
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void box_shouldBeInOneOfTheThreeBookshelves_andNotWhereItWasMissed() {
        for (int i = 0; i < 50; i++) {
            final Player player = player(6);
            for (int bookshelf : BOOKSHELVES) {
                play.click(player, bookshelf, "31533-04.html");
                play.click(player, bookshelf, "31533-04.html");
                play.click(player, bookshelf, "31533-04.html");
            }

            final List<String> pages = play.pagesOf(player);
            assertThat(pages.subList(0, 3)).containsOnly(pages.getFirst());
            assertThat(pages.subList(3, 6)).containsOnly(pages.get(3));
            assertThat(pages.subList(6, 9)).containsOnly("31533-04.html");
        }
    }

    @ParameterizedTest(name = "a draw of {0} finds it at the bookshelf {1}")
    @CsvSource({"0, 1", "19, 1", "20, 2", "39, 2", "40, 3", "59, 3"})
    void box_shouldBeFound_atTheLatestAtTheThirdBookshelf(int draw, int searched) {
        final Player player = player(6);
        when(random.nextInt(60)).thenReturn(draw);

        drawFromTheTest(() -> {
            for (int i = 0; i < searched; i++) {
                play.click(player, BOOKSHELVES[i], "31533-04.html");
            }
        });

        final List<String> pages = new ArrayList<>(Collections.nCopies(searched - 1, "31533-03.html"));
        pages.add("31533-04.html");
        assertThat(play.pagesOf(player)).isEqualTo(pages);
        verify(player).tell(new SoundPlayed("AmbSound.dd_horror_02"));
    }

    @Test
    void bookshelfSearchedInVain_shouldStayEmpty_whateverIsDrawnNext() {
        final Player player = player(6);
        when(random.nextInt(60)).thenReturn(59, 0);

        drawFromTheTest(() -> {
            play.click(player, BOOKSHELVES[0], "31533-04.html");
            play.talk(player, BOOKSHELVES[0]);
            play.click(player, BOOKSHELVES[0], "31533-04.html");
            play.click(player, BOOKSHELVES[1], "31533-04.html");
        });

        assertThat(play.pagesOf(player))
                .containsExactly("31533-03.html", "31533-01.html", "31533-03.html", "31533-04.html");
    }

    @Test
    void bookshelf_shouldNotSendThePawn_beforeTheBoxIsFound() {
        final Player player = player(6);

        play.click(player, BOOKSHELVES[0], "31533-05.html");

        assertThat(spawned).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(6);
    }

    @Test
    void pawn_shouldGiveTheRelic_onlyToWhomItCameFor_andOnce() {
        final Player caller = player(7);
        final Player stranger = player(7);
        play.click(caller, BOOKSHELVES[0], "31533-05.html");
        final Attackable pawn = spawned.getFirst();

        when(pawn.getCurrentHp()).thenReturn(31.0);
        play.attack(caller, pawn, false);
        when(pawn.getCurrentHp()).thenReturn(30.0);
        play.attack(stranger, pawn, false);
        assertThat(bag.content()).isEmpty();
        verify(spawns, never()).despawn(any());
        play.attack(caller, pawn, false);
        play.attack(caller, pawn, false);

        assertThat(bag.content()).isEqualTo(Map.of(RELIC, 1L));
        assertThat(play.stepOf(caller, NAME)).isEqualTo(8);
        assertThat(play.stepOf(stranger, NAME)).isEqualTo(7);
        verify(spawns).despawn(pawn);
    }

    @Test
    void bookshelf_shouldSendAnotherPawn_whenTheFirstWasKilledOrItsTimeIsOver() {
        final Npc bookshelf = play.npc(BOOKSHELVES[0]);
        final Player first = player(7);
        final Player second = player(7);

        play.click(first, bookshelf, "31533-05.html");
        play.click(first, bookshelf, "31533-05.html");
        play.click(second, bookshelf, "31533-05.html");
        play.click(second, play.npc(BOOKSHELVES[1]), "31533-05.html");
        assertThat(spawned).hasSize(2);
        when(spawned.getFirst().isDead()).thenReturn(true);
        play.click(second, bookshelf, "31533-05.html");
        play.pass(Duration.ofSeconds(119));
        play.click(first, bookshelf, "31533-05.html");
        play.pass(Duration.ofSeconds(1));
        play.click(first, bookshelf, "31533-05.html");

        assertThat(spawned).hasSize(4);
        assertThat(play.pagesOf(first))
                .containsExactly("31533-05.html", "31533-06.html", "31533-07.html", "31533-05.html");
        assertThat(play.pagesOf(second)).containsExactly("31533-07.html", "31533-05.html", "31533-05.html");
    }

    @Test
    void box_shouldOpenWithTheKeyAndTheRelic_andAgripelReplacesTheKey() {
        final Player player = player(8);
        bag.with(RELIC, 1);

        play.click(player, BOOKSHELVES[0], "31533-09.html");
        assertThat(bag.content()).isEqualTo(Map.of(RELIC, 1L));
        play.talk(player, AGRIPEL);
        play.talk(player, AGRIPEL);
        assertThat(bag.content()).isEqualTo(Map.of(RELIC, 1L, KEY, 1L));
        play.click(player, BOOKSHELVES[0], "31533-09.html");
        play.click(player, BOOKSHELVES[0], "31533-09.html");
        play.talk(player, AGRIPEL);

        assertThat(bag.content()).isEqualTo(Map.of(RELIC, 1L, CONTRACT, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(9);
    }

    @Test
    void lostRelic_shouldBringThePawnBack() {
        final Player player = player(8);
        bag.with(KEY, 1);

        play.click(player, BOOKSHELVES[0], "31533-05.html");
        when(spawned.getFirst().getCurrentHp()).thenReturn(1.0);
        play.attack(player, spawned.getFirst(), false);

        assertThat(bag.content()).isEqualTo(Map.of(KEY, 1L, RELIC, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(8);
    }

    @Test
    void coffin_shouldOpenOnlyForWhoDugItOut_andLeaveSoonAfter() {
        final Player digger = player(11);
        final Player stranger = player(12);
        play.click(digger, TOMBSTONE, "31531-02.html");
        play.click(digger, TOMBSTONE, "31531-02.html");
        assertThat(spawned).hasSize(1);
        final Attackable coffin = spawned.getFirst();

        play.talk(stranger, coffin);
        assertThat(bag.content()).isEmpty();
        play.talk(digger, coffin);
        play.talk(digger, coffin);

        assertThat(bag.content()).isEqualTo(Map.of(DRESS, 1L));
        assertThat(play.stepOf(digger, NAME)).isEqualTo(13);
        assertThat(play.stepOf(stranger, NAME)).isEqualTo(12);
        play.pass(Duration.ofSeconds(3));
        verify(spawns).despawn(coffin);
    }

    @Test
    void coffin_shouldBeDugOutAgain_whenItsTimeIsOver() {
        final Player player = player(12);

        play.click(player, TOMBSTONE, "31531-02.html");
        play.pass(Duration.ofSeconds(19));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(spawned.getFirst());
        play.click(player, TOMBSTONE, "31531-02.html");
        play.talk(player, spawned.getLast());

        assertThat(spawned).hasSize(2);
        assertThat(bag.content()).isEqualTo(Map.of(DRESS, 1L));
    }

    @Test
    void maid_shouldSpeakAfterFourWaits_countedAnewWithEachTalk() {
        final Player player = player(14);
        play.click(player, MAID, "31532-11.html");
        play.click(player, MAID, "31532-11.html");

        play.talk(player, MAID);
        for (int i = 0; i < 5; i++) {
            play.click(player, MAID, "31532-11.html");
        }
        play.talk(player, MAID);
        play.click(player, MAID, "31532-21.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(14);
        play.click(player, MAID, "31532-17.html");
        play.talk(player, MAID);
        play.click(player, MAID, "31532-21.html");

        assertThat(play.stepOf(player, NAME)).isEqualTo(15);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31532-11.html",
                        "31532-11.html",
                        "31532-10.html",
                        "31532-11.html",
                        "31532-11.html",
                        "31532-11.html",
                        "31532-11.html",
                        "31532-12.html",
                        "31532-13.html",
                        "31532-17.html",
                        "31532-18.html",
                        "31532-21.html");
    }

    @Test
    void agripel_shouldLetThePlayerChoose_onlyAfterHisStory_alsoWithoutTheRelic() {
        final Player player = player(16);

        play.click(player, AGRIPEL, "31348-16.html");
        play.click(player, AGRIPEL, "31348-13.html");
        play.click(player, AGRIPEL, "31348-10.html");
        play.click(player, AGRIPEL, "31348-16.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(16);
        play.click(player, AGRIPEL, "31348-13.html");
        play.click(player, AGRIPEL, "31348-17.html");
        play.click(player, AGRIPEL, "31348-16.html");

        assertThat(play.stepOf(player, NAME)).isEqualTo(18);
        assertThat(play.pagesOf(player)).containsExactly("31348-10.html", "31348-13.html", "31348-17.html");
    }

    @Test
    void lidia_shouldGiveRings_once() {
        final Player player = player(17);
        bag.with(MAP, 1);

        play.click(player, WIZARD, "31522-16.html");
        play.click(player, MAID, "31532-25.html");
        play.click(player, MAID, "31532-25.html");

        assertThat(bag.content()).isEqualTo(Map.of(EARRING, 1L, RING, 2L));
        verify(quests).rewardExperience(player, 572_277, 53_750);
    }

    @Test
    void hardin_shouldGiveANecklace_once() {
        final Player player = player(18);
        bag.with(MAP, 1);

        play.click(player, MAID, "31532-25.html");
        play.click(player, WIZARD, "31522-16.html");
        play.click(player, WIZARD, "31522-16.html");

        assertThat(bag.content()).isEqualTo(Map.of(EARRING, 1L, NECKLACE, 1L));
        verify(quests).rewardExperience(player, 572_277, 53_750);
    }

    private void drawFromTheTest(Runnable search) {
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            search.run();
        }
    }

    private Player player(int step) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(nextPlayerId++);
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        play.startQuest(player, NAME, step);
        return player;
    }
}
