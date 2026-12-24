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
class Q00457_LostAndFoundTest {
    private static final int GUMIEL = 32759;
    private static final int GUIDE_SOLINA = 22789;
    private static final int PACKAGED_BOOK = 15716;
    private static final String BEGIN = "32759-06.html";

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private final Spawns spawns = mock(Spawns.class);
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Player player;
    private Attackable gumiel;

    @BeforeEach
    void begin() {
        world = mockStatic(World.class);
        play = new ScriptPlay(new Q00457_LostAndFound(
                quests, bag, spawns, mock(Movements.class), mock(Speech.class), ScriptPlay.timers()));
        gumiel = play.npc(GUMIEL);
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
    void escort_shouldEarnTheBook_onlyWhenGumielIsLedToTheExit(
            boolean atTheExit, double distance, int seconds, int books, boolean over) {
        when(gumiel.calculateDistance3D(player)).thenReturn(distance);
        if (atTheExit) {
            standAtTheExit();
        }

        pass(seconds);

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

        hunt.run();
        verify(spawns, never()).spawn(eq(GUMIEL), any());

        play.pass(Duration.ofDays(1));
        hunt.run();
        verify(spawns, atLeastOnce()).spawn(eq(GUMIEL), any());
    }

    @Test
    void gumiel_shouldLeave_whenHeIsOut() {
        standAtTheExit();

        pass(1);
        pass(3);

        verify(spawns).despawn(gumiel);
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
