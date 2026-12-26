/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00351_BlackSwan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestSubject;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00711_PathToBecomingALordInnadril.Q00711_PathToBecomingALordInnadril;
import app.l2nx.highfive.scripts.quests.lordship.CastleLords;
import app.l2nx.highfive.scripts.quests.lordship.Confidants;
import app.l2nx.highfive.siege.FortContracts;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00351_BlackSwanTest {
    private static final String NAME = "Q00351_BlackSwan";
    private static final int IASON_HEINE = 30969;
    private static final int LIZARD_FANG = 4297;
    private static final int BARREL_OF_LEAGUE = 4298;
    private static final int BILL_OF_IASON_HEINE = 4407;

    private final Bag bag = spy(new Bag());
    private final Quests quests = new Quests();
    private final Clan clan = mock(Clan.class);
    private ScriptPlay play;
    private Player lord;
    private Player follower;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00351_BlackSwan(quests, bag));
        final CastleLords lords =
                new CastleLords(mock(CastleManager.class), mock(FortContracts.class), quests, mock(Speech.class));
        final Confidants confidants = new Confidants(lords, mock(IdManager.class));
        WorldLoopExtension.runInPass(
                () -> ScriptPlay.register(new Q00711_PathToBecomingALordInnadril(quests, lords, confidants)));
        lord = player(11);
        follower = player(21);
        when(clan.getLeaderPlayer()).thenReturn(lord);
        play.startQuest(lord, "Q00711_PathToBecomingALordInnadril", 5);
        play.startQuest(follower, NAME, 1);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    private Player player(int handle) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(handle);
        when(player.getCharacterId()).thenReturn(new UUID(0, handle));
        when(player.getClan()).thenReturn(clan);
        return player;
    }

    private boolean isCounted() {
        return WorldLoopExtension.callInPass(() -> quests.of(lord, Q00711_PathToBecomingALordInnadril.class)
                .isAbout(QuestSubject.named("follower1"), follower.getCharacterId()));
    }

    @Test
    void barrels_shouldCountForTheLordOfTheClan() {
        bag.with(LIZARD_FANG, 5);
        play.click(follower, IASON_HEINE, "30969-02.html");
        play.click(follower, IASON_HEINE, "30969-05.html");
        assertThat(isCounted()).isFalse();

        bag.with(BARREL_OF_LEAGUE, 2);
        play.click(follower, IASON_HEINE, "30969-05.html");

        assertThat(isCounted()).isTrue();
        assertThat(bag.count(follower, BILL_OF_IASON_HEINE)).isEqualTo(2);
        assertThat(bag.count(follower, BARREL_OF_LEAGUE)).isZero();
        assertThat(play.pagesOf(follower)).containsExactly("30969-04.html", "30969-05.html", "30969-06.html");
    }
}
