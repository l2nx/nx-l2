/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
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
class SocialClassesTest {
    private static final int PLAYER_ID = 1;
    private static final int LEADER_ID = 2;

    private final Player player = WorldTestObjects.player(PLAYER_ID);
    private final Clan clan = mock(Clan.class);
    private final ClanMember member = mock(ClanMember.class);
    private final ClanSubunits subunits = mock(ClanSubunits.class);

    private int in(int clanLevel, int subunit, int leads, boolean leader) {
        when(player.getClan()).thenReturn(clan);
        when(clan.getClanMember(PLAYER_ID)).thenReturn(member);
        when(clan.getLevel()).thenReturn(clanLevel);
        when(clan.getLeaderId()).thenReturn(leader ? PLAYER_ID : LEADER_ID);
        when(clan.getSubunits()).thenReturn(subunits);
        when(subunits.getLedBy(PLAYER_ID)).thenReturn(leads);
        when(member.getClan()).thenReturn(clan);
        when(member.getObjectId()).thenReturn(PLAYER_ID);
        when(member.getPledgeType()).thenReturn(subunit);
        return WorldLoopExtension.callInPass(() -> SocialClasses.of(player));
    }

    // Taken from the rule before it became a table, for every level a clan can have.
    @ParameterizedTest(name = "clan level {0}")
    @CsvSource({
        "0, 1, 1, 1, 1, 1, 1, 1",
        "3, 1, 1, 1, 1, 1, 1, 1",
        "4, 0, 0, 0, 0, 0, 0, 3",
        "5, 2, 2, 2, 2, 2, 2, 4",
        "6, 1, 0, 2, 3, 3, 4, 5",
        "7, 1, 2, 3, 4, 5, 6, 7",
        "8, 1, 3, 4, 5, 6, 7, 8",
        "9, 1, 4, 5, 6, 7, 8, 9",
        "10, 1, 5, 6, 7, 8, 9, 10",
        "11, 1, 6, 7, 8, 9, 10, 11",
        "12, 1, 1, 1, 1, 1, 1, 1"
    })
    void of_shouldFollowTheLevelOfTheClanAndTheRole(
            int level, int academy, int knight, int guard, int main, int leadsKnights, int leadsGuard, int leader) {
        final List<Integer> actual = List.of(
                in(level, Clan.SUBUNIT_ACADEMY, 0, false),
                in(level, Clan.SUBUNIT_KNIGHT4, 0, false),
                in(level, Clan.SUBUNIT_ROYAL2, 0, false),
                in(level, 0, Clan.SUBUNIT_ACADEMY, false),
                in(level, 0, Clan.SUBUNIT_KNIGHT1, false),
                in(level, 0, Clan.SUBUNIT_ROYAL1, false),
                in(level, 0, 0, true));

        assertThat(actual).containsExactly(academy, knight, guard, main, leadsKnights, leadsGuard, leader);
    }

    @ParameterizedTest(name = "noble {0}, hero {1}: {2}, as the leader of a clan of level 11: {3}")
    @CsvSource({"false, false, 0, 11", "true, false, 5, 11", "false, true, 8, 11", "true, true, 8, 11"})
    void of_shouldBeAtLeastThatOfANobleOrAHero(boolean noble, boolean hero, int withoutAClan, int asALeader) {
        when(player.isNoble()).thenReturn(noble);
        when(player.isHero()).thenReturn(hero);

        final int alone = WorldLoopExtension.callInPass(() -> SocialClasses.of(player));

        assertThat(List.of(alone, in(11, 0, 0, true))).containsExactly(withoutAClan, asALeader);
    }

    @ParameterizedTest(name = "noble {0}, hero {1}: {2}")
    @CsvSource({"true, false, 5", "false, true, 8"})
    void of_shouldRaiseAMemberOfALowerClass(boolean noble, boolean hero, int expected) {
        when(player.isNoble()).thenReturn(noble);
        when(player.isHero()).thenReturn(hero);

        assertThat(in(11, Clan.SUBUNIT_ACADEMY, 0, false)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "subunit {0}: in it {1}, leads it {2}")
    @CsvSource({"100, 5, 8", "200, 5, 8", "1001, 4, 7", "1002, 4, 7", "2001, 4, 7", "2002, 4, 7"})
    void of_shouldKnowEverySubunit(int subunit, int inIt, int leadsIt) {
        assertThat(List.of(in(9, subunit, 0, false), in(9, 0, subunit, false))).containsExactly(inIt, leadsIt);
    }

    @Test
    void of_shouldBeThatOfTheLeader_whateverSubunitTheyAreIn() {
        assertThat(in(8, Clan.SUBUNIT_ROYAL1, 0, true)).isEqualTo(8);
    }
}
