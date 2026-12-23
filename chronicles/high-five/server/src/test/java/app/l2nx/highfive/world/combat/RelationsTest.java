/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.siege.SiegeSides;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RelationsTest {
    private static final int CLAN = 61;
    private static final int OTHER_CLAN = 62;
    private static final int CASTLE = 3;

    private final Player player = mock(Player.class);
    private final Player viewer = mock(Player.class);
    private final Siege siege = mock(Siege.class);
    private final Castle castle = mock(Castle.class);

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

    @ParameterizedTest(name = "player attacks: {0}, viewer attacks: {1}")
    @CsvSource({
        "true, true, SIEGE_ALLY",
        "true, false, SIEGE_ENEMY",
        "false, true, SIEGE_ENEMY",
        "false, false, SIEGE_ALLY",
        "false, , SIEGE_ENEMY"
    })
    void of_shouldTellTheSidesOfASiege(boolean attacks, Boolean viewerAttacks, Relation expected) {
        register(player, clan(CLAN), attacks);
        register(viewer, clan(OTHER_CLAN), viewerAttacks);

        final Relations actual = duringTheSiege();

        assertThat(actual.has(Relation.IN_SIEGE)).isTrue();
        assertThat(actual.has(expected)).isTrue();
        assertThat(actual.has(Relation.SIEGE_ATTACKER)).isEqualTo(attacks);
    }

    @Test
    void of_shouldTellTwoAttackersThatTheyAreEnemies_afterTheCastleHasFallen() {
        register(player, clan(CLAN), true);
        register(viewer, clan(OTHER_CLAN), true);
        when(castle.isFirstMidVictory()).thenReturn(true);
        when(castle.getOwner()).thenReturn(mock(Clan.class));

        final Relations actual = duringTheSiege();

        assertThat(actual.has(Relation.SIEGE_ENEMY)).isTrue();
        assertThat(actual.has(Relation.SIEGE_ALLY)).isFalse();
    }

    private void register(Player member, Clan clan, Boolean attacks) {
        when(member.getClan()).thenReturn(clan);
        if (attacks != null) {
            when(siege.checkIsAttacker(clan)).thenReturn(attacks);
            when(siege.checkIsDefender(clan)).thenReturn(!attacks);
        }
    }

    private Relations duringTheSiege() {
        when(siege.getCastle()).thenReturn(castle);
        WorldLoopExtension.runInPass(() -> SiegeSides.begun(CASTLE, siege));
        try {
            return relations();
        } finally {
            WorldLoopExtension.runInPass(() -> SiegeSides.ended(CASTLE));
        }
    }

    private Set<Relation> flags() {
        final Relations relations = relations();
        final Set<Relation> flags = EnumSet.noneOf(Relation.class);
        Arrays.stream(Relation.values()).filter(relations::has).forEach(flags::add);
        return flags;
    }

    private Relations relations() {
        return WorldLoopExtension.callInPass(() -> Relations.of(player, viewer));
    }

    private static Clan clan(int id) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(id);
        return clan;
    }
}
