/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00242_PossessorOfAPreciousSoul2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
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

/** Only a subclass may do this quest, so the record of the quests never comes as far as its items. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00242_PossessorOfAPreciousSoul2Test {
    private static final String NAME = "Q00242_PossessorOfAPreciousSoul2";
    private static final String NO_SUBCLASS = "no_sub.html";
    private static final int RESTRAINER_OF_GLORY = 27317;
    private static final int MATILD = 30738;
    private static final int KALIS = 30759;
    private static final int VIRGIL = 31742;
    private static final int KASSANDRA = 31743;
    private static final int FALLEN_UNICORN = 31746;
    private static final int PURE_UNICORN = 31747;
    private static final int CORNERSTONE = 31748;
    private static final int KNIGHT = 31751;
    private static final int ANGEL_CORPSE = 31752;
    private static final int GOLDEN_HAIR = 7590;
    private static final int ORB_OF_BINDING = 7595;
    private static final int SORCERY_INGREDIENT = 7596;
    private static final int CARADINE_LETTER = 7678;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Death death = mock(Death.class);
    private final Casting casting = mock(Casting.class);
    private final ScriptPlay play = new ScriptPlay(
            new Q00242_PossessorOfAPreciousSoul2(quests, bag, spawns, ScriptPlay.timers(), death, casting));
    private final Player player = subclass();

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        doAnswer(call -> {
                    Lives.end(call.<Npc>getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
        when(spawns.spawn(eq(PURE_UNICORN), any())).thenAnswer(_ -> play.npc(PURE_UNICORN));
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "from the step {0} to {4} by {3}")
    @CsvSource({
        "1, 31743, 31743-01.html, 31743-05.html, 2",
        "2, 31744, 31744-01.html, 31744-02.html, 3",
        "3, 31751, 31751-01.html, 31751-02.html, 4",
        "6, 30759, 30759-01.html, 30759-02.html, 7",
        "7, 30738, 30738-01.html, 30738-02.html, 8"
    })
    void link_shouldLeadToTheNextStep_once(int step, int npc, String first, String link, int next) {
        play.startQuest(player, NAME, step);

        play.talk(player, npc);
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
        play.click(player, npc, link);
        play.click(player, npc, link);

        assertThat(play.pagesOf(player)).containsExactly(first, link);
        assertThat(play.stepOf(player, NAME)).isEqualTo(next);
    }

    @Test
    void kassandra_shouldTellTheDream_pageByPage() {
        play.startQuest(player, NAME, 1);

        play.click(player, KASSANDRA, "31743-02.html");
        play.click(player, KASSANDRA, "31743-03.html");
        play.click(player, KASSANDRA, "31743-04.html");

        assertThat(play.pagesOf(player)).containsExactly("31743-02.html", "31743-03.html", "31743-04.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @Test
    void corpse_shouldGiveOneHair_withAChanceOfTwentyOnePercent() {
        final Attackable corpse = play.npc(ANGEL_CORPSE);
        play.startQuest(player, NAME, 4);
        doReturn(false).doCallRealMethod().when(bag).collect(player, corpse, GOLDEN_HAIR, 1, 1, 0.21);

        play.talk(player, corpse);
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
        play.talk(player, corpse);
        play.talk(player, corpse);

        assertThat(play.pagesOf(player)).containsExactly("31752-02.html", "31752-01.html", "31752-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(GOLDEN_HAIR, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(5);
        verify(death, times(2)).kill(corpse, null);
    }

    @Test
    void knight_shouldSendBackToTheCorpses_whoHasLostTheHair() {
        play.startQuest(player, NAME, 5);

        play.talk(player, KNIGHT);
        play.talk(player, ANGEL_CORPSE);
        play.talk(player, KNIGHT);

        assertThat(play.pagesOf(player)).containsExactly("31751-03.html", "31752-01.html", "31751-04.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(6);
    }

    @Test
    void matild_shouldGiveOneIngredient_andKalisShouldTakeIt() {
        play.startQuest(player, NAME, 7);
        bag.with(GOLDEN_HAIR, 1);

        play.click(player, MATILD, "30738-02.html");
        play.click(player, MATILD, "30738-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(GOLDEN_HAIR, 1L, SORCERY_INGREDIENT, 1L));

        bag.takeAll(player, SORCERY_INGREDIENT);
        play.click(player, KALIS, "30759-05.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(8);
        play.talk(player, MATILD);
        play.click(player, KALIS, "30759-05.html");

        assertThat(play.pagesOf(player))
                .containsExactly("30738-02.html", "30759-03.html", "30738-03.html", "30759-05.html");
        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(9);
    }

    @Test
    void restrainer_shouldGiveAnOrb_forEachCornerstoneThatStands() {
        play.startQuest(player, NAME, 9);

        killRestrainers(5);
        assertThat(bag.content()).isEqualTo(Map.of(ORB_OF_BINDING, 4L));
        play.talk(player, CORNERSTONE);
        killRestrainers(2);

        assertThat(bag.content()).isEqualTo(Map.of(ORB_OF_BINDING, 3L));
    }

    @Test
    void restrainer_shouldGiveTheOrbToTheMemberWhoNeedsIt_notToTheKiller() {
        final Player member = subclass();
        play.startQuest(player, NAME, 9);
        play.startQuest(member, NAME, 9);
        doReturn(4L).when(bag).count(player, ORB_OF_BINDING);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(player, member)))
                .when(party)
                .collectMembers(any());
        when(player.getParty()).thenReturn(party);
        when(player.isInParty()).thenReturn(true);

        killRestrainers(3);

        assertThat(bag.content()).isEqualTo(Map.of(ORB_OF_BINDING, 3L));
    }

    @Test
    void cornerstones_shouldTakeAnOrbEach_andTheFourthShouldLeadOn() {
        play.startQuest(player, NAME, 9);
        play.talk(player, CORNERSTONE);
        verifyNoInteractions(death, casting);
        bag.with(ORB_OF_BINDING, 5);

        for (int broken = 1; broken <= 4; broken++) {
            assertThat(play.stepOf(player, NAME)).isEqualTo(9);
            final Attackable cornerstone = play.npc(CORNERSTONE);
            play.talk(player, cornerstone);
            verify(death).kill(cornerstone, null);
            verify(casting).cast(eq(cornerstone), eq(player), any());
            assertThat(bag.content()).isEqualTo(Map.of(ORB_OF_BINDING, 5L - broken));
        }
        play.talk(player, CORNERSTONE);

        assertThat(play.stepOf(player, NAME)).isEqualTo(10);
        assertThat(bag.content()).isEqualTo(Map.of(ORB_OF_BINDING, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31748-01.html",
                        "31748-02.html",
                        "31748-02.html",
                        "31748-02.html",
                        "31748-02.html",
                        "noquest.htm");
    }

    @Test
    void unicorn_shouldChangeOnce_howeverManyAsk() {
        final Player friend = subclass();
        play.startQuest(player, NAME, 10);
        play.startQuest(friend, NAME, 10);
        final Attackable fallen = play.npc(FALLEN_UNICORN);

        play.talk(player, fallen);
        play.talk(friend, fallen);
        play.talk(player, fallen);
        play.pass(Duration.ofSeconds(2));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(2));

        verify(spawns).despawn(fallen);
        verify(spawns).spawn(eq(PURE_UNICORN), any());
    }

    @Test
    void unicorn_shouldChangeAgain_forTheNextPlayer_whenTheFirstHasLeft() {
        final Attackable pure = play.npc(PURE_UNICORN);
        when(spawns.spawn(eq(PURE_UNICORN), any())).thenReturn(pure);
        play.startQuest(player, NAME, 10);
        final Attackable fallen = play.npc(FALLEN_UNICORN);
        play.talk(player, fallen);
        WorldLoopExtension.runInPass(() -> Lives.end(player));

        play.pass(Duration.ofSeconds(3));
        verify(spawns).despawn(fallen);
        play.pass(Duration.ofSeconds(59));
        verify(spawns, never()).despawn(pure);
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(pure);

        // It comes back as the same object.
        final Player next = subclass();
        play.startQuest(next, NAME, 10);
        play.talk(next, fallen);
        play.pass(Duration.ofSeconds(3));
        verify(spawns, times(2)).despawn(fallen);
        verify(spawns, times(2)).spawn(eq(PURE_UNICORN), any());
    }

    @Test
    void pureUnicorn_shouldSendToVirgil_whoeverHasFreedIt() {
        final Player friend = subclass();
        final Attackable pure = play.npc(PURE_UNICORN);
        for (Player asking : List.of(player, friend)) {
            play.startQuest(asking, NAME, 10);

            play.talk(asking, pure);
            play.talk(asking, pure);

            assertThat(play.pagesOf(asking)).containsExactly("31747-01.html", "31747-02.html");
            assertThat(play.stepOf(asking, NAME)).isEqualTo(11);
        }
    }

    @Test
    void virgil_shouldGiveOneLetter_andEndTheQuest() {
        play.startQuest(player, NAME, 11);

        play.talk(player, VIRGIL);
        play.talk(player, VIRGIL);

        assertThat(play.pagesOf(player)).startsWith("31742-04.html").hasSize(2);
        assertThat(bag.content()).isEqualTo(Map.of(CARADINE_LETTER, 1L));
        verify(quests).rewardExperience(player, 455_764, 0);
        assertThat(WorldLoopExtension.<Boolean>callInPass(
                        () -> quests.byName(player, NAME).isCompleted()))
                .isTrue();
    }

    @Test
    void baseClass_shouldGetNothing() {
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));
        play.startQuest(player, NAME, 11);
        play.talk(player, VIRGIL);
        play.startQuest(player, NAME, 7);
        play.click(player, MATILD, "30738-02.html");

        assertThat(play.pagesOf(player)).containsExactly(NO_SUBCLASS, NO_SUBCLASS);
        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(7);
    }

    private Player subclass() {
        final Player someone = play.player();
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(someone, 1));
        return someone;
    }

    private void killRestrainers(int count) {
        for (int kill = 0; kill < count; kill++) {
            play.kill(player, RESTRAINER_OF_GLORY);
        }
    }
}
