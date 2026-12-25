/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00510_AClansPrestige;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clan.ClanReputation;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.clanhunt.ClanHunts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00510_AClansPrestigeTest {
    private static final String NAME = "Q00510_AClansPrestige";
    private static final int VALDIS = 31331;
    private static final int CLAW = 8767;

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private final ClanReputation reputation = mock(ClanReputation.class);
    private final Clan clan = mock(Clan.class);
    private final ScriptPlay play =
            new ScriptPlay(new Q00510_AClansPrestige(quests, bag, new ClanHunts(quests, bag, reputation)));
    private final Player leader = play.player();
    private final Player member = play.player();

    @BeforeEach
    void setUp() {
        when(reputation.buyWithItems(any(), anyInt(), anyLong(), anyInt()))
                .thenAnswer(call ->
                        bag.take(call.<Player>getArgument(0), call.<Integer>getArgument(1), call.<Long>getArgument(2)));
        when(clan.getLevel()).thenReturn(5);
        when(clan.getLeaderPlayer()).thenReturn(leader);
        when(leader.getClan()).thenReturn(clan);
        when(leader.isClanLeader()).thenReturn(true);
        when(member.getClan()).thenReturn(clan);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "clan level {0}")
    @CsvSource({"4, 31331-0.htm", "5, 31331-1.htm"})
    void valdis_shouldAskTheLeader_ofAClanOfLevel5(int level, String page) {
        when(clan.getLevel()).thenReturn(level);

        play.talk(leader, VALDIS);
        play.talk(member, VALDIS);

        assertThat(play.pagesOf(leader)).containsExactly(page);
        assertThat(play.pagesOf(member)).containsExactly("31331-0.htm");
    }

    @ParameterizedTest(name = "{0} claws")
    @CsvSource({"1, 30", "9, 270", "10, 359", "11, 389"})
    void claws_shouldBePaidTogether_withABonusFromTen(int claws, int points) {
        play.startQuest(leader, NAME, 1);
        bag.with(CLAW, claws);

        play.talk(leader, VALDIS);
        play.talk(leader, VALDIS);

        verify(reputation).buyWithItems(leader, CLAW, claws, points);
        assertThat(play.pagesOf(leader)).containsExactly("31331-7.html", "31331-4.html");
    }

    @ParameterizedTest(name = "tyrannosaurus {0}")
    @ValueSource(ints = {22215, 22216, 22217})
    void claw_shouldGoToTheLeader_whoeverOfTheClanKills(int tyrannosaurus) {
        play.startQuest(leader, NAME, 1);

        play.kill(leader, tyrannosaurus);
        play.kill(member, tyrannosaurus);
        assertThat(bag.count(leader, CLAW)).isEqualTo(2);

        when(leader.getX()).thenReturn(100_000);
        play.kill(member, tyrannosaurus);
        assertThat(bag.count(leader, CLAW)).as("the leader is far away").isEqualTo(2);
    }

    @Test
    void claw_shouldNotFall_whenTheLeaderHasNotTakenTheQuest() {
        play.kill(member, 22215);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void whoLeadsNoClanAnyMore_shouldLoseTheQuest() {
        play.startQuest(leader, NAME, 1);
        when(leader.isClanLeader()).thenReturn(false);

        play.talk(leader, VALDIS);
        play.talk(leader, VALDIS);

        assertThat(play.pagesOf(leader)).containsExactly("31331-8.html", "31331-0.htm");
    }

    @Test
    void whoQuits_shouldBeAbleToBeginAgain() {
        play.startQuest(leader, NAME, 1);

        play.click(leader, VALDIS, "31331-5.html");
        play.click(leader, VALDIS, "31331-6.html");
        play.talk(leader, VALDIS);

        assertThat(play.pagesOf(leader)).containsExactly("31331-5.html", "31331-6.html", "31331-1.htm");
    }
}
