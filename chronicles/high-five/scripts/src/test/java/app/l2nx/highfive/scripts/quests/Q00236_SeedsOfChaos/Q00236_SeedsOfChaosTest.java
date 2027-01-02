/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00236_SeedsOfChaos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00236_SeedsOfChaosTest {
    private static final String NAME = "Q00236_SeedsOfChaos";
    private static final int KURSTIN = 31387;
    private static final int WIZARD = 31522;
    private static final int RODENPICULA = 32237;
    private static final int ROCK = 32238;
    private static final int KATENAR_B = 32333;
    private static final int STAKATO_DRONE = 21516;
    private static final int SHOUT_OF_SPLENDOR = 21532;
    private static final int VAMPIRE_WIZARD = 21588;
    private static final int STAR = 5011;
    private static final int MEDALLION = 9743;
    private static final int JEWEL = 9744;
    private static final int CRYSTAL = 9745;
    private static final int SCROLL = 729;

    private final Quests quests = new Quests();
    private final Bag bag = new Bag();
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> spawned = new ArrayList<>();
    private ScriptPlay play;
    private int nextPlayerId = 268_400_000;

    @Builder(toBuilder = true)
    private record Visit(
            int step,
            int host,
            String call,
            String waits,
            String busy,
            String meets,
            String refuses,
            NpcStringId missed) {
        @Override
        public String toString() {
            return call;
        }
    }

    static List<Visit> visits() {
        final Visit katenar = Visit.builder()
                .host(WIZARD)
                .missed(NpcStringId.HMM_WHERE_DID_MY_FRIEND_GO)
                .build();
        final Visit harkilgamed = Visit.builder()
                .host(ROCK)
                .missed(NpcStringId.GRAAAH_WE_RE_BEING_ATTACKED)
                .build();
        final Visit inNeed = harkilgamed.toBuilder()
                .call("32238-02.html")
                .waits("32238-03.html")
                .busy("32238-04z.html")
                .meets("32236-01.html")
                .refuses("32236-02.html")
                .build();
        return List.of(
                katenar.toBuilder()
                        .step(4)
                        .call("31522-12a.html")
                        .waits("31522-13a.html")
                        .busy("31522-14a.html")
                        .meets("32235-01a.html")
                        .refuses("32235-01z.html")
                        .build(),
                katenar.toBuilder()
                        .step(7)
                        .call("31522-09b.html")
                        .waits("31522-10b.html")
                        .busy("31522-11b.html")
                        .meets("32332-01b.html")
                        .refuses("32332-01z.html")
                        .build(),
                katenar.toBuilder()
                        .step(9)
                        .call("31522-14b.html")
                        .waits("31522-15b.html")
                        .busy("31522-15bz.html")
                        .meets("32333-06bz.html")
                        .refuses("32333-06b.html")
                        .build(),
                inNeed.toBuilder().step(5).build(),
                inNeed.toBuilder().step(11).build(),
                harkilgamed.toBuilder()
                        .step(13)
                        .call("32238-06.html")
                        .waits("32238-07.html")
                        .busy("32238-08.html")
                        .meets("32334-08.html")
                        .refuses("32334-09.html")
                        .build());
    }

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00236_SeedsOfChaos(quests, bag, spawns, speech, ScriptPlay.timers()));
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
    @MethodSource("visits")
    void visitor_shouldLeaveAfterTwoMinutes_andTheNextPlayerMayCall(Visit visit) {
        final Npc host = play.npc(visit.host());
        final Player first = player(visit.step());
        final Player second = player(visit.step());
        bag.with(JEWEL, 1);

        play.click(first, host, visit.call());
        play.click(first, host, visit.call());
        play.click(second, host, visit.call());
        assertThat(spawned).hasSize(1);
        play.pass(Duration.ofSeconds(119));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(spawned.getFirst());
        verify(speech).say(spawned.getFirst(), visit.missed());
        play.click(second, host, visit.call());

        assertThat(spawned).hasSize(2);
        assertThat(play.pagesOf(first)).containsExactly(visit.call(), visit.waits());
        assertThat(play.pagesOf(second)).containsExactly(visit.busy(), visit.call());
    }

    @ParameterizedTest
    @MethodSource("visits")
    void visitor_shouldTalkWithWhoCalled_andOnlyThenTheNextPlayerMayCall(Visit visit) {
        final Npc host = play.npc(visit.host());
        final Player first = player(visit.step());
        final Player second = player(visit.step());
        final Player stranger = player(visit.step());
        bag.with(JEWEL, 1);
        play.click(first, host, visit.call());

        play.talk(stranger, spawned.getFirst());
        play.click(second, host, visit.call());
        assertThat(spawned).hasSize(1);
        play.talk(first, spawned.getFirst());
        play.click(second, host, visit.call());

        assertThat(spawned).hasSize(2);
        assertThat(play.pagesOf(stranger)).containsExactly(visit.refuses());
        assertThat(play.pagesOf(first)).containsExactly(visit.call(), visit.meets());
        assertThat(play.pagesOf(second)).containsExactly(visit.busy(), visit.call());
        play.pass(Duration.ofMinutes(2));
        verify(speech, never()).say(spawned.getFirst(), visit.missed());
        verify(speech).say(spawned.getLast(), visit.missed());
    }

    @ParameterizedTest
    @CsvSource({
        "4, 31522, 31522-12a.html, 32235-09a.html, 5, KEITNAR_DESPAWN",
        "7, 31522, 31522-09b.html, 32332-05b.html, 8, KEITNAR_A_DESPAWN",
        "5, 32238, 32238-02.html, 32236-07.html, 12, HARKILGAMED_DESPAWN",
        "13, 32238, 32238-06.html, 32334-17.html, 14, HARKILGAMED_A_DESPAWN"
    })
    void visitor_shouldLeadOn_andLeave_onlyForWhoCalled(
            int step, int host, String call, String answer, int next, String farewell) {
        final Player caller = player(step);
        final Player stranger = player(step);
        play.click(caller, host, call);
        final Attackable visitor = spawned.getFirst();

        play.click(stranger, visitor, answer);
        assertThat(play.stepOf(stranger, NAME)).isEqualTo(step);
        play.click(caller, visitor, answer);
        assertThat(play.stepOf(caller, NAME)).isEqualTo(next);
        play.click(player(next), visitor, farewell);
        verify(spawns, never()).despawn(any());
        play.click(caller, visitor, farewell);

        verify(spawns).despawn(visitor);
    }

    @Test
    void wizard_shouldCallForTheJewel_whileTheKatenarOfTheTestIsStillThere() {
        final Npc wizard = play.npc(WIZARD);
        final Player player = player(7);
        play.click(player, wizard, "31522-09b.html");
        play.talk(player, spawned.getFirst());
        play.click(player, spawned.getFirst(), "32332-05b.html");
        play.kill(player, VAMPIRE_WIZARD);
        assertThat(play.stepOf(player, NAME)).isEqualTo(9);

        play.click(player, wizard, "31522-14b.html");

        assertThat(spawned.getLast().getId()).isEqualTo(KATENAR_B);
        assertThat(play.pagesOf(player)).endsWith("31522-14b.html");
    }

    @ParameterizedTest(name = "{0} at the step {1}: the item {2} with the chance {3}")
    @CsvSource({
        "21516, 2, 9745, 0.2, 3",
        "21588, 8, 9744, 0.08, 9",
        "21589, 8, 9744, 0.08, 9",
        "21532, 12, 9743, 0.7, 12",
        "21533, 12, 9743, 0.7, 12",
        "21534, 12, 9743, 0.7, 12",
        "21535, 12, 9743, 0.7, 12",
        "21536, 12, 9743, 0.7, 12",
        "21537, 12, 9743, 0.7, 12",
        "21538, 12, 9743, 0.7, 12",
        "21539, 12, 9743, 0.7, 12",
        "21540, 12, 9743, 0.7, 12"
    })
    void monster_shouldGiveItsTrophy_withItsChance(int monster, int step, int trophy, double chance, int next) {
        final Player player = player(step);

        play.kill(player, monster);

        assertThat(bag.chanceOf(trophy)).isEqualTo(chance);
        assertThat(bag.content()).isEqualTo(Map.of(trophy, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(next);
    }

    @Test
    void lostCrystal_shouldSendThePlayerBackToTheHunt() {
        final Player player = player(3);

        play.talk(player, WIZARD);
        play.kill(player, STAKATO_DRONE);
        play.kill(player, STAKATO_DRONE);
        play.talk(player, WIZARD);

        assertThat(play.pagesOf(player)).containsExactly("31522-06a.html", "31522-07a.html");
        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(3);
    }

    @Test
    void lostJewel_shouldSendThePlayerBackToTheHunt_untilKurstinHasIt() {
        final Player player = player(9);

        play.click(player, WIZARD, "31522-14b.html");
        assertThat(spawned).isEmpty();
        play.kill(player, VAMPIRE_WIZARD);
        play.kill(player, VAMPIRE_WIZARD);
        assertThat(bag.content()).isEqualTo(Map.of(JEWEL, 1L));
        play.click(player, WIZARD, "31522-14b.html");
        play.talk(player, spawned.getFirst());
        assertThat(play.stepOf(player, NAME)).isEqualTo(10);
        play.click(player, KURSTIN, "31387-10.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(10);
        play.click(player, KURSTIN, "31387-03.html");
        play.click(player, KURSTIN, "31387-10.html");

        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(11);
    }

    @Test
    void medallions_shouldBeEnough_atSixtyTwo() {
        final Player player = player(12);
        bag.with(MEDALLION, 60);

        play.kill(player, SHOUT_OF_SPLENDOR);
        assertThat(play.stepOf(player, NAME)).isEqualTo(12);
        play.kill(player, SHOUT_OF_SPLENDOR);
        play.kill(player, SHOUT_OF_SPLENDOR);

        assertThat(bag.content()).isEqualTo(Map.of(MEDALLION, 62L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(13);
    }

    @ParameterizedTest
    @CsvSource({"14, false, 14", "15, true, 16", "16, true, 16", "17, true, 17", "19, true, 19", "20, true, 20"})
    void garden_shouldLetIn_andNeverSetAPlayerBack(int step, boolean expected, int stepAfterwards) {
        final Player player = player(step);

        final boolean letIn =
                WorldLoopExtension.callInPass(() -> Q00236_SeedsOfChaos.isExpectedInTheGarden(quests, player));
        WorldLoopExtension.runInPass(() -> Q00236_SeedsOfChaos.enterTheGarden(quests, player));

        assertThat(letIn).isEqualTo(expected);
        assertThat(play.stepOf(player, NAME)).isEqualTo(stepAfterwards);
    }

    @Test
    void rodenpicula_shouldGiveOneScrollForTheStar_andTellTheWayOutAfterwards() {
        final Player player = player(20);

        play.click(player, RODENPICULA, "32237-17.html");
        play.click(player, RODENPICULA, "32237-18.html");
        assertThat(play.pagesOf(player)).isEmpty();
        bag.with(STAR, 2);
        play.click(player, RODENPICULA, "32237-17.html");
        play.click(player, RODENPICULA, "32237-17.html");
        play.click(player, RODENPICULA, "32237-18.html");

        assertThat(bag.content()).isEqualTo(Map.of(STAR, 1L, SCROLL, 1L));
        assertThat(play.pagesOf(player)).containsExactly("32237-17.html", "32237-18.html");
    }

    private Player player(int step) {
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn("Player");
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(nextPlayerId++);
        when(player.getAppearance()).thenReturn(appearance);
        play.startQuest(player, NAME, step);
        return player;
    }
}
