/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00359_ForASleeplessDeadman;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestSubject;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00713_PathToBecomingALordAden.Q00713_PathToBecomingALordAden;
import app.l2nx.highfive.scripts.quests.lordship.CastleLords;
import app.l2nx.highfive.siege.FortContracts;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The end of the errand, which also counts for the lord of Aden. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00359_ForASleeplessDeadmanTest {
    private static final String NAME = "Q00359_ForASleeplessDeadman";
    private static final String PATH_OF_THE_LORD = "Q00713_PathToBecomingALordAden";
    private static final int ORVEN = 30857;
    private static final int PRAY = 3;
    private static final String END = "30857-10.html";

    private final Bag bag = spy(new Bag());
    private final Quests quests = new Quests();
    private final Clan clan = mock(Clan.class);
    private ScriptPlay play;
    private Player lord;

    @BeforeEach
    void setUp() {
        doNothing().when(bag).reward(any(), anyInt(), anyLong());
        play = new ScriptPlay(new Q00359_ForASleeplessDeadman(quests, bag));
        final CastleLords lords =
                new CastleLords(mock(CastleManager.class), mock(FortContracts.class), quests, mock(Speech.class));
        WorldLoopExtension.runInPass(() -> ScriptPlay.register(new Q00713_PathToBecomingALordAden(quests, lords)));
        lord = player(11, clan);
        when(clan.getLeaderPlayer()).thenReturn(lord);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    private Player player(int handle, Clan of) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(handle);
        when(player.getCharacterId()).thenReturn(new UUID(0, handle));
        when(player.getClan()).thenReturn(of);
        when(player.getLevel()).thenReturn(60);
        return player;
    }

    private void finishTheErrand(Player player) {
        play.startQuest(player, NAME, PRAY);
        play.click(player, ORVEN, END);
    }

    private boolean isCounted(int place, Player follower) {
        return WorldLoopExtension.callInPass(() -> quests.of(lord, Q00713_PathToBecomingALordAden.class)
                .isAbout(QuestSubject.named("follower" + place), follower.getCharacterId()));
    }

    @Test
    void end_shouldCountOneMoreFollower_forTheLordOfTheClan() {
        play.startQuest(lord, PATH_OF_THE_LORD, 2);
        final Player first = player(21, clan);
        final Player second = player(22, clan);

        finishTheErrand(first);
        assertThat(isCounted(1, first)).isTrue();
        assertThat(isCounted(2, second)).isFalse();
        finishTheErrand(second);

        assertThat(isCounted(2, second)).isTrue();
        assertThat(play.stepOf(lord, PATH_OF_THE_LORD)).isEqualTo(2);
        assertThat(play.pagesOf(first)).containsExactly(END);
        verify(bag).reward(eq(first), anyInt(), eq(4L));
    }

    @Test
    void fifthFollower_shouldBringTheLordOn() {
        play.startQuest(lord, PATH_OF_THE_LORD, 2);
        for (int handle = 21; handle <= 24; handle++) {
            finishTheErrand(player(handle, clan));
        }
        assertThat(play.stepOf(lord, PATH_OF_THE_LORD)).isEqualTo(2);

        finishTheErrand(player(25, clan));

        assertThat(play.stepOf(lord, PATH_OF_THE_LORD)).isEqualTo(4);
    }

    @Test
    void end_shouldBeAsEver_whenNoLordWaits() {
        final Player alone = player(31, null);
        final Player member = player(32, clan);
        final Player withoutALord = player(33, mock(Clan.class));

        for (Player player : new Player[] {alone, member, withoutALord}) {
            finishTheErrand(player);
            play.click(player, ORVEN, END);
            play.talk(player, ORVEN);

            assertThat(play.pagesOf(player)).containsExactly(END, "30857-01.htm");
            verify(bag).reward(eq(player), anyInt(), eq(4L));
        }
    }
}
