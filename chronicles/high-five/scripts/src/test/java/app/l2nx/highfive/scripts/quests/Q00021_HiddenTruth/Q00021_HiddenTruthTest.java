/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00021_HiddenTruth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00021_HiddenTruthTest {
    private static final String NAME = "Q00021_HiddenTruth";
    private static final int GHOST = 31524;
    private static final int TOMBSTONE = 31523;
    private static final int BROKEN_BOOKSHELF = 31526;
    private static final int MAX_PAGES = 5;
    private static final int HEAR_THE_GHOST = 2;
    private static final int FOLLOW_THE_PAGE = 3;
    private static final int READ_THE_BOOK = 4;

    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> spawned = new ArrayList<>();
    private ScriptPlay play;
    private Npc ghost;
    private int nextPlayerId = 268_400_000;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00021_HiddenTruth(
                new Quests(), new Bag(), spawns, mock(Movements.class), mock(Speech.class), ScriptPlay.timers()));
        ghost = play.npc(GHOST);
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            spawned.add(play.npc(call.getArgument(0)));
            return spawned.getLast();
        });
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void ghost_shouldSendAnotherPage_whenOneOfTheFiveIsGone() {
        for (int i = 0; i < MAX_PAGES; i++) {
            play.click(player(HEAR_THE_GHOST), ghost, "31524-06.html");
        }
        final Player late = player(HEAR_THE_GHOST);

        play.click(late, ghost, "31524-06.html");
        when(spawned.getFirst().isDecayed()).thenReturn(true);
        play.click(late, ghost, "31524-06.html");

        assertThat(play.pagesOf(late)).containsExactly("31524-06a.html", "31524-06.html");
    }

    @Test
    void ghost_shouldSendAPageForEachPlayer_andOnlyOne() {
        final Player first = player(FOLLOW_THE_PAGE);
        final Player second = player(FOLLOW_THE_PAGE);

        play.talk(first, ghost);
        play.talk(second, ghost);
        play.talk(first, ghost);

        assertThat(play.pagesOf(first)).containsExactly("31524-07.html", "31524-07b.html");
        assertThat(play.pagesOf(second)).containsExactly("31524-07.html");
    }

    @Test
    void page_shouldAnswerOnlyWhomItLeads_andSayWhenItHasArrived() {
        final Player owner = player(FOLLOW_THE_PAGE);
        final Player stranger = player(FOLLOW_THE_PAGE);
        play.talk(owner, ghost);
        final Attackable page = spawned.getFirst();

        play.talk(owner, page);
        play.finishRoute(page);
        play.talk(stranger, page);
        play.talk(owner, page);

        assertThat(play.pagesOf(owner)).containsExactly("31524-07.html", "31525-01.html", "31525-02.html");
        assertThat(play.pagesOf(stranger)).containsExactly("noquest.htm");
    }

    @Test
    void page_shouldLeave_fifteenSecondsAfterItsRoute() {
        play.talk(player(FOLLOW_THE_PAGE), ghost);
        final Attackable page = spawned.getFirst();
        play.finishRoute(page);

        play.pass(Duration.ofSeconds(14));
        verify(spawns, never()).despawn(page);
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(page);
    }

    @Test
    void tombstone_shouldWakeOneGhostAtATime() {
        final Npc tombstone = play.npc(TOMBSTONE);
        final Player first = player(1);
        final Player second = player(1);

        play.click(first, tombstone, "31523-03.html");
        play.click(second, tombstone, "31523-03.html");
        play.pass(Duration.ofMinutes(5));

        assertThat(play.pagesOf(first)).containsExactly("31523-03.html");
        assertThat(play.pagesOf(second)).containsExactly("31523-04.html");
        verify(spawns).despawn(spawned.getFirst());
        assertThat(spawned).hasSize(1);
    }

    @Test
    void brokenBookshelf_shouldRingTheChimesOnce() {
        final Player player = player(READ_THE_BOOK);

        play.talk(player, BROKEN_BOOKSHELF);
        play.talk(player, BROKEN_BOOKSHELF);

        verify(player).tell(new SoundPlayed("AmbSound.ed_chimes_05"));
        assertThat(play.pagesOf(player)).containsExactly("31526-10.html", "31526-11.html");
    }

    private Player player(int step) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(nextPlayerId++);
        play.startQuest(player, NAME, step);
        return player;
    }
}
