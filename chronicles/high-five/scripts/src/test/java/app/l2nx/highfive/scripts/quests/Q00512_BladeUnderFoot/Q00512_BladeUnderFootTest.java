/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00512_BladeUnderFoot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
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
class Q00512_BladeUnderFootTest {
    private static final String NAME = "Q00512_BladeUnderFoot";
    private static final int WARDEN = 36403;
    private static final int CASTLE = 1;
    private static final int MARK = 9798;
    private static final int EPAULETTE = 9912;

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00512_BladeUnderFoot(new Quests(), bag));

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}, the clan holds the castle {1}")
    @CsvSource({
        "69, 1, 36403-08.htm",
        "69, 2, 36403-08.htm",
        "70, 0, 36403-03.htm",
        "70, 2, 36403-03.htm",
        "70, 1, 36403-01.htm"
    })
    void warden_shouldAskTheClanOfTheCastle(int level, int castleOfTheClan, String page) {
        final Npc warden = play.npc(WARDEN);
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(CASTLE);
        when(warden.getCastle()).thenReturn(castle);
        final Clan clan = mock(Clan.class);
        when(clan.getCastleId()).thenReturn(castleOfTheClan);
        final Player player = play.player();
        when(player.getLevel()).thenReturn(level);
        when(player.getClan()).thenReturn(clan);

        play.talk(player, warden);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "leader {0}")
    @CsvSource({"25563, 175, 721", "25566, 176, 723", "25569, 177, 725"})
    void leaderOfAGang_shouldGiveItsMarks_sharedByTheParty(int leader, int alone, int shareOfTwo) {
        final Player killer = play.player();
        play.startQuest(killer, NAME, 1);
        play.kill(killer, leader);
        assertThat(bag.count(killer, MARK)).isEqualTo(alone);

        // The one bag of the test: a share for the one of the two who has the quest.
        final Party party = mock(Party.class);
        final Player stranger = play.player();
        when(party.getMemberCount()).thenReturn(2);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(stranger, killer)))
                .when(party)
                .collectMembers(any());
        for (Player member : List.of(stranger, killer)) {
            when(member.getParty()).thenReturn(party);
            when(member.isInParty()).thenReturn(true);
        }
        play.kill(stranger, leader);
        assertThat(bag.count(killer, MARK)).isEqualTo(alone + shareOfTwo);
    }

    @Test
    void marks_shouldBecomeAsManyEpaulettes_once() {
        final Player player = play.player();
        play.startQuest(player, NAME, 1);
        bag.with(MARK, 175);

        play.talk(player, WARDEN);
        play.talk(player, WARDEN);

        assertThat(bag.content()).isEqualTo(Map.of(EPAULETTE, 175L));
        assertThat(play.pagesOf(player)).containsExactly("36403-09.html", "36403-12.html");
    }

    @Test
    void whoQuits_shouldLoseTheQuest() {
        final Player player = play.player();
        play.startQuest(player, NAME, 1);

        play.click(player, WARDEN, "36403-10.html");
        play.click(player, WARDEN, "36403-11.html");
        play.kill(player, 25563);

        assertThat(play.pagesOf(player)).containsExactly("36403-10.html", "36403-11.html");
        assertThat(bag.content()).isEmpty();
    }
}
