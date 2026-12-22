/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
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
class RelationsTest {
    private static final int CLAN = 61;
    private static final int OTHER_CLAN = 62;

    private final Player player = mock(Player.class);
    private final Player viewer = mock(Player.class);

    @Test
    void of_shouldBeEmpty_forTwoStrangers() {
        assertThat(relations()).isEqualTo(new Relations(0));
    }

    @Test
    void of_shouldTellTheClanAndTheAlliance() {
        final Clan clan = clan(CLAN);
        when(player.getClan()).thenReturn(clan);
        when(viewer.getClan()).thenReturn(clan);
        when(player.isClanLeader()).thenReturn(true);
        when(player.getAllyId()).thenReturn(5);

        assertThat(flags())
                .containsExactlyInAnyOrder(
                        Relation.CLAN_MEMBER, Relation.CLAN_LEADER, Relation.SAME_CLAN, Relation.ALLIANCE_MEMBER);
    }

    @ParameterizedTest(name = "the viewer declared {0}, the player answered {1}: {2}")
    @CsvSource({"true, false, ONE_SIDED_WAR", "true, true, MUTUAL_WAR", "false, true,", "false, false,"})
    void of_shouldTellAWar_thatTheClanOfTheViewerHasDeclared(boolean declared, boolean answered, Relation war) {
        final Clan clan = clan(CLAN);
        final Clan other = clan(OTHER_CLAN);
        when(player.getClan()).thenReturn(clan);
        when(viewer.getClan()).thenReturn(other);
        when(other.isAtWarWith(CLAN)).thenReturn(declared);
        when(clan.isAtWarWith(OTHER_CLAN)).thenReturn(answered);

        final Set<Relation> expected = EnumSet.of(Relation.CLAN_MEMBER);
        if (war != null) {
            expected.add(war);
        }
        assertThat(flags()).isEqualTo(expected);
    }

    @Test
    void of_shouldGiveThePlaceInTheParty_onlyToItsMembers() {
        final Party party = mock(Party.class);
        when(party.getMemberCount()).thenReturn(3);
        when(party.getMember(0)).thenReturn(viewer);
        when(party.getMember(1)).thenReturn(mock(Player.class));
        when(party.getMember(2)).thenReturn(player);
        when(player.getParty()).thenReturn(party);

        final Relations stranger = relations();
        when(viewer.getParty()).thenReturn(party);
        final Relations member = relations();

        assertThat(stranger.partyPlace()).isNull();
        assertThat(member.partyPlace()).isEqualTo(2);
    }

    @ParameterizedTest(name = "player on side {0}, viewer on side {1}")
    @CsvSource({
        "1, 1, SIEGE_ALLY, true",
        "1, 2, SIEGE_ENEMY, true",
        "2, 1, SIEGE_ENEMY, false",
        "2, 0, SIEGE_ENEMY, false"
    })
    void of_shouldTellTheSidesOfASiege(byte side, byte sideOfTheViewer, Relation expected, boolean attacker) {
        when(player.getSiegeState()).thenReturn(side);
        when(viewer.getSiegeState()).thenReturn(sideOfTheViewer);

        final Relations actual = relations();

        assertThat(actual.has(Relation.IN_SIEGE)).isTrue();
        assertThat(actual.has(expected)).isTrue();
        assertThat(actual.has(Relation.SIEGE_ATTACKER)).isEqualTo(attacker);
    }

    private Set<Relation> flags() {
        final Relations relations = relations();
        final Set<Relation> flags = EnumSet.noneOf(Relation.class);
        Arrays.stream(Relation.values()).filter(relations::has).forEach(flags::add);
        return flags;
    }

    private Relations relations() {
        try (MockedStatic<TerritoryWarManager> manager = mockStatic(TerritoryWarManager.class)) {
            final TerritoryWarManager wars = mock(TerritoryWarManager.class);
            when(wars.getRegisteredTerritoryId(any())).thenReturn(0);
            manager.when(TerritoryWarManager::getInstance).thenReturn(wars);
            return WorldLoopExtension.callInPass(() -> Relations.of(player, viewer));
        }
    }

    private static Clan clan(int id) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(id);
        return clan;
    }
}
