/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00457_LostAndFound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00457_LostAndFoundTest {
    // Of its own for each test: a Gumiel who waits leaves his timer behind.
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int GUMIEL = 32759;
    private static final int GUIDE_SOLINA = 22789;
    private static final int PACKAGED_BOOK = 15716;
    private static final String BEGIN = "32759-06.html";
    private static final String NAME = "Q00457_LostAndFound";
    private static final int THIS_GUMIEL = 101;
    private static final int ANOTHER_GUMIEL = 102;

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Player player;
    private Attackable gumiel;

    @BeforeEach
    void begin() {
        world = mockStatic(World.class);
        play = new ScriptPlay(
                new Q00457_LostAndFound(quests, bag, spawns, mock(Movements.class), speech, ScriptPlay.timers()));
        gumiel = play.npc(GUMIEL);
        when(gumiel.getObjectId()).thenReturn(THIS_GUMIEL);
        world.when(() -> World.findObject(THIS_GUMIEL)).thenReturn(gumiel);
        player = visitor(11);
        play.click(player, gumiel, BEGIN);
    }

    @AfterEach
    void close() {
        play.close();
        world.close();
    }

    @ParameterizedTest(name = "at the exit {0}, the player {1} away for {2} s: {3} books, over {4}")
    @CsvSource({
        "true, 100, 1, 1, true",
        "true, 1500, 1, 1, true",
        "false, 100, 30, 0, false",
        "false, 1500, 2, 0, false",
        "false, 1500, 3, 0, true",
        "false, 5001, 1, 0, true",
        "true, 5001, 1, 0, true"
    })
    void escort_shouldEarnTheBookInATalk_onlyWhenGumielIsLedToTheExit(
            boolean atTheExit, double distance, int seconds, int books, boolean over) {
        when(gumiel.calculateDistance3D(player)).thenReturn(distance);
        if (atTheExit) {
            standAtTheExit();
        }

        pass(seconds);
        assertThat(bag.count(player, PACKAGED_BOOK)).isZero();

        play.firstTalk(player, gumiel);
        play.firstTalk(player, gumiel);

        assertThat(bag.count(player, PACKAGED_BOOK)).isEqualTo(books);
        assertThat(isDoneToday(player)).isEqualTo(over);
    }

    @Test
    void escort_shouldFail_afterTenMinutes() {
        pass(599);
        assertThat(isDoneToday(player)).isFalse();

        pass(1);

        assertThat(isDoneToday(player)).isTrue();
    }

    @Test
    void gumiel_shouldGoWithOnePlayer_andBeFreeAgain_whenThatOneHasLeftTheWorld() {
        final Player other = visitor(12);

        play.click(other, gumiel, BEGIN);
        world.when(() -> World.getPlayer(11)).thenReturn(null);
        pass(1);
        play.firstTalk(other, gumiel);
        play.click(other, gumiel, BEGIN);
        play.firstTalk(other, gumiel);

        assertThat(play.pagesOf(other)).containsExactly("32759-01a.html", "32759.html", "32759-08.html");
    }

    @Test
    void gumiel_shouldBeFoundOnlyByWhoMayTakeTheQuest() {
        final Attackable guide = play.npc(GUIDE_SOLINA);
        final Runnable hunt = () -> {
            for (int kill = 0; kill < 1_000; kill++) {
                play.kill(player, guide);
            }
        };
        standAtTheExit();
        pass(1);
        play.firstTalk(player, gumiel);

        hunt.run();
        verify(spawns, never()).spawn(eq(GUMIEL), any());

        play.pass(Duration.ofDays(1));
        hunt.run();
        verify(spawns, atLeastOnce()).spawn(eq(GUMIEL), any());
    }

    @Test
    void gumiel_shouldLeave_afterHisThanks() {
        standAtTheExit();
        pass(4);
        verify(spawns, never()).despawn(gumiel);
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);

        play.firstTalk(player, gumiel);
        pass(3);

        verify(spawns).despawn(gumiel);
        assertThat(play.pagesOf(player)).containsExactly("32759-09.html");
    }

    @Test
    void gumiel_shouldPayOnlyWhomHeFollowed() {
        final Player other = visitor(12);
        play.startQuest(other, NAME, 2);
        standAtTheExit();
        pass(1);

        play.firstTalk(other, gumiel);

        assertThat(bag.count(other, PACKAGED_BOOK)).isZero();
        assertThat(play.pagesOf(other)).containsExactly("32759-01a.html");
    }

    /** The ten minutes run on at the exit, and the end is the same as on the way. */
    @Test
    void gumiel_shouldLeaveWithoutThanks_whenNobodyComesToTalk() {
        standAtTheExit();

        pass(600);

        verify(spawns).despawn(gumiel);
        verify(speech).whisper(gumiel, player, NpcStringId.TIME_IS_UP_AND_YOU_HAVE_FAILED_ANY_MORE_WILL_BE_DIFFICULT);
        assertThat(isDoneToday(player)).isTrue();
        assertThat(bag.count(player, PACKAGED_BOOK)).isZero();
    }

    /** It is far to the exit from the town where the dead wake up. */
    @Test
    void gumiel_shouldWait_whenThePlayerHasDiedAtTheExit() {
        standAtTheExit();
        pass(1);
        when(gumiel.calculateDistance3D(player)).thenReturn(100_000.0);
        pass(300);

        play.firstTalk(player, gumiel);

        assertThat(bag.count(player, PACKAGED_BOOK)).isOne();
    }

    @Test
    void gumiel_shouldWait_forWhoComesBackIntoTheGameInTime() {
        standAtTheExit();
        pass(1);
        world.when(() -> World.getPlayer(11)).thenReturn(null);
        pass(60);
        world.when(() -> World.getPlayer(11)).thenReturn(player);

        play.firstTalk(player, gumiel);

        assertThat(bag.count(player, PACKAGED_BOOK)).isOne();
    }

    @ParameterizedTest(name = "gone at the exit: {0}")
    @ValueSource(booleans = {false, true})
    void quest_shouldBeginAgain_withAnotherGumiel_whenThePlayerWasGoneTooLong(boolean atTheExit) {
        if (atTheExit) {
            standAtTheExit();
        }
        pass(1);
        world.when(() -> World.getPlayer(11)).thenReturn(null);
        pass(600);
        world.when(() -> World.getPlayer(11)).thenReturn(player);
        final Attackable another = play.npc(GUMIEL);
        when(another.getObjectId()).thenReturn(ANOTHER_GUMIEL);

        play.talk(player, another);
        play.click(player, another, BEGIN);
        play.firstTalk(player, another);

        assertThat(play.pagesOf(player)).containsExactly("32759-01.htm", "32759-08.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @Test
    void quest_shouldNotBeginAgain_whileGumielFollowsOrWaits() {
        final Attackable another = play.npc(GUMIEL);
        when(another.getObjectId()).thenReturn(ANOTHER_GUMIEL);

        play.talk(player, another);
        standAtTheExit();
        pass(1);
        play.talk(player, another);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "noquest.htm");
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
    }

    private void standAtTheExit() {
        world.when(() -> World.forFirstVisibleObjectInRange(eq(gumiel), eq(Npc.class), anyInt(), any(), any()))
                .thenAnswer(call -> {
                    call.<Consumer<Npc>>getArgument(4).accept(gumiel);
                    return null;
                });
    }

    private Player visitor(int id) {
        final Player visitor = play.player();
        when(visitor.getObjectId()).thenReturn(id);
        when(visitor.getLevel()).thenReturn(82);
        world.when(() -> World.getPlayer(id)).thenReturn(visitor);
        return visitor;
    }

    private void pass(int seconds) {
        for (int second = 0; second < seconds; second++) {
            play.pass(Duration.ofSeconds(1));
        }
    }

    private boolean isDoneToday(Player visitor) {
        return WorldLoopExtension.callInPass(
                () -> quests.of(visitor, Q00457_LostAndFound.class).isCompleted());
    }
}
