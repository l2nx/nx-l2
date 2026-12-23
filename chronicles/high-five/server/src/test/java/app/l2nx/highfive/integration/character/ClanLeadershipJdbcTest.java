/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clan.ClanLeadership;
import app.l2nx.highfive.clan.ClanMemberships;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The change of the leader the member of the clan was named for, whatever has become of them by then. */
class ClanLeadershipJdbcTest extends ClanLoopFixture {
    @BeforeEach
    void officerLeads() {
        WorldLoopExtension.runInPass(() -> {
            clan().setLeader(clan().getClanMember(officer.getObjectId()));
            WorldPartition.writeBehind().join(clanId);
        });
        store();
    }

    private void store() {
        saveAll();
        WorldLoopExtension.settle(executor);
    }

    private boolean changeNamed() {
        return WorldLoopExtension.callInPass(() -> ClanLeadership.changeNamed(clan()));
    }

    private void leave(UUID characterId) {
        final Player leaving = enter(characterId);
        WorldLoopExtension.runInPass(() -> departures.leave(leaving));
        store();
    }

    private UUID storedLeader() {
        return JDBC.sql("SELECT leader_character_id FROM clans WHERE id = ?")
                .param(clanId)
                .query(UUID.class)
                .single();
    }

    private boolean isAnybodyNamed() {
        return is("SELECT new_leader_character_id IS NOT NULL FROM clans WHERE id = ?", clanId);
    }

    @Test
    void namedMember_shouldLeadTheClan_whenTheyAreAway() {
        assertThat(changeNamed()).isTrue();
        store();

        assertThat(storedLeader()).isEqualTo(memberId);
        assertThat(isAnybodyNamed()).isFalse();
        final Player leader = enter(memberId);
        assertThat(WorldLoopExtension.callInPass(leader::isClanLeader)).isTrue();
        assertThat(WorldLoopExtension.callInPass(officer::isClanLeader)).isFalse();
    }

    @Test
    void clan_shouldKeepItsLeader_whenTheNamedMemberHasLeft() {
        leave(memberId);

        assertThat(changeNamed()).isFalse();
        store();

        assertThat(storedLeader()).isEqualTo(officerId);
        assertThat(isAnybodyNamed()).isFalse();
    }

    // Only who has left the clan can be deleted.
    @Test
    void clan_shouldKeepItsLeader_whenTheNamedMemberIsDeleted_andTheServerStartsAgain() {
        leave(memberId);
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().unregister(clanId));
        JDBC.sql("DELETE FROM characters WHERE id = ?").param(memberId).update();
        WorldLoopExtension.runInPass(table::load);

        assertThat(changeNamed()).isFalse();

        assertThat(storedLeader()).isEqualTo(officerId);
    }

    // The rank of the leader is not stored, so nothing of it is left with who led the clan.
    @Test
    void formerLeader_shouldHaveTheirOwnRankAgain() {
        final int own = WorldLoopExtension.callInPass(() -> ClanMemberships.ownRankOf(officer));
        assertThat(WorldLoopExtension.callInPass(() -> ClanMemberships.rankOf(officer)))
                .isEqualTo(1);

        changeNamed();
        store();

        assertThat(WorldLoopExtension.callInPass(() -> ClanMemberships.rankOf(officer)))
                .isEqualTo(own)
                .isNotEqualTo(1);
        assertThat(is("SELECT power_grade IS DISTINCT FROM 1 FROM characters WHERE id = ?", officerId))
                .isTrue();
    }
}
