/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Leaving a clan changes the rows of the clan and of the character or neither, whenever the server dies. */
class ClanDeparturesJdbcTest extends ClanLoopFixture {
    private void expel() {
        WorldLoopExtension.runInPass(() -> departures.expel(officer, memberName));
    }

    /** After each write the server could die: what the database holds then is what it starts with. */
    private void writeOneByOne() {
        for (int pass = 0; pass < 20; pass++) {
            WorldLoopExtension.runInPass(() -> {});
            while (!executor.isEmpty()) {
                executor.poll().run();
                assertThat(leadsASubunit()).as("both rows or none").isEqualTo(isStoredMember());
            }
        }
    }

    private boolean isStoredMember() {
        return is("SELECT EXISTS (SELECT 1 FROM characters WHERE id = ? AND clan_id IS NOT NULL)", memberId);
    }

    private boolean leadsASubunit() {
        return is("SELECT EXISTS (SELECT 1 FROM clan_subpledges WHERE leader_character_id = ?)", memberId);
    }

    private boolean isToLeadTheClan() {
        return is("SELECT EXISTS (SELECT 1 FROM clans WHERE new_leader_character_id = ?)", memberId);
    }

    private boolean hasAPenalty() {
        return is(
                "SELECT EXISTS (SELECT 1 FROM characters WHERE id = ? AND clan_join_penalty_ends_at IS NOT NULL)",
                memberId);
    }

    private boolean hasTheClanAPenalty() {
        return is("SELECT EXISTS (SELECT 1 FROM clans WHERE id = ? AND character_penalty_ends_at IS NOT NULL)", clanId);
    }

    private void assertExpelled() {
        assertThat(isStoredMember()).as("member").isFalse();
        assertThat(isToLeadTheClan()).as("next leader").isFalse();
        assertThat(hasAPenalty()).as("penalty of the character").isTrue();
        assertThat(hasTheClanAPenalty()).as("penalty of the clan").isTrue();
        assertNobodyIsHeld();
    }

    private void assertNobodyIsHeld() {
        WorldLoopExtension.runInPass(
                () -> assertThat(List.of(clanId, memberId)).noneMatch(WorldPartition.inFlightAggregates()::isInFlight));
    }

    @Test
    void absentMember_shouldBeExpelledFromTheRowsOfBoth() {
        expel();
        writeOneByOne();

        assertExpelled();
        assertThat(WorldLoopExtension.callInPass(() -> enter(memberId).getClan()))
                .isNull();
    }

    @Test
    void memberInTheWorld_shouldBeExpelledFromTheRowsOfBoth() {
        enter(memberId);

        expel();
        saveAll();
        writeOneByOne();

        assertExpelled();
    }

    @Test
    void leavingMember_shouldBeGoneFromTheRowsOfBoth_withoutAPenaltyOfTheClan() {
        final Player member = enter(memberId);

        WorldLoopExtension.runInPass(() -> departures.leave(member));
        saveAll();
        writeOneByOne();

        assertThat(isStoredMember()).isFalse();
        assertThat(isToLeadTheClan()).isFalse();
        assertThat(hasAPenalty()).isTrue();
        assertThat(hasTheClanAPenalty()).isFalse();
    }

    @ParameterizedTest(name = "noble: {0}")
    @ValueSource(booleans = {false, true})
    void leavingMember_shouldKeepTheTitle_onlyAsANoble(boolean noble) {
        JDBC.sql("UPDATE characters SET title = 'Baron', noble = ? WHERE id = ?")
                .params(noble, memberId)
                .update();
        final Player member = enter(memberId);

        WorldLoopExtension.runInPass(() -> departures.leave(member));

        assertThat(WorldLoopExtension.callInPass(member::getTitle)).isEqualTo(noble ? "Baron" : null);
    }

    /** The clan is busy with another write, and before that ends something changes. */
    private void expelWhileTheClanIsBusy(Runnable change) {
        WorldLoopExtension.runInPass(() ->
                assertThat(WorldPartition.inFlightAggregates().tryBegin(clanId)).isTrue());
        expel();
        assertThat(isStoredMember()).isTrue();
        change.run();
        WorldLoopExtension.runInPass(() -> WorldPartition.inFlightAggregates().end(clanId));
        WorldLoopExtension.settle(executor);
    }

    static List<Named<BiConsumer<ClanDeparturesJdbcTest, Clan>>> changesThatKeepTheMember() {
        return List.of(
                Named.of(
                        "the right is taken away",
                        (test, clan) -> clan.getRanks().setRights(RANK, 0)),
                Named.of("the officer is in no clan", (test, clan) -> test.departures.leave(test.officer)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("changesThatKeepTheMember")
    void expulsion_shouldLeaveNoTrace_whenItIsNotAllowedAnyMore(BiConsumer<ClanDeparturesJdbcTest, Clan> change) {
        expelWhileTheClanIsBusy(() -> WorldLoopExtension.runInPass(() -> change.accept(this, clan())));

        assertThat(isStoredMember()).isTrue();
        assertThat(leadsASubunit()).isTrue();
        assertThat(isToLeadTheClan()).isTrue();
        assertThat(hasAPenalty()).isFalse();
        assertThat(hasTheClanAPenalty()).isFalse();
        assertNobodyIsHeld();
    }

    @Test
    void expulsion_shouldGiveNoPenalty_whenTheClanIsBeingDissolved() {
        WorldLoopExtension.runInPass(() -> {
            assertThat(WorldPartition.inFlightAggregates().tryBegin(clanId)).isTrue();
            table.destroyClan(clan().getId());
        });
        expel();
        WorldLoopExtension.runInPass(() -> WorldPartition.inFlightAggregates().end(clanId));
        for (int pass = 0; pass < 10; pass++) {
            WorldLoopExtension.settle(executor);
        }

        assertThat(isStoredClan()).isFalse();

        assertThat(isStoredMember()).isFalse();
        assertThat(hasAPenalty()).isFalse();
        assertNobodyIsHeld();
    }

    @Test
    void expulsion_shouldGiveTheClanNoPenalty_whenTheMemberHasLeft() {
        expelWhileTheClanIsBusy(() -> {
            final Player member = enter(memberId);
            WorldLoopExtension.runInPass(() -> departures.leave(member));
        });
        saveAll();
        WorldLoopExtension.settle(executor);

        assertThat(isStoredMember()).isFalse();
        assertThat(hasTheClanAPenalty()).isFalse();
    }

    @Test
    void expulsion_shouldHappenInTheWorld_whenTheMemberHasEntered() {
        expelWhileTheClanIsBusy(() -> enter(memberId));
        saveAll();
        WorldLoopExtension.settle(executor);

        assertExpelled();
    }

    // What a clan begins, a member begins for it: an invitation, a siege, a war, a deposit, a new leader.
    @Test
    void dissolvedClan_shouldHaveNoMembersAtOnce_andLoseItsRowLast() {
        storeInTheWarehouse();
        final Player member = enter(memberId);
        final Clan clan = WorldLoopExtension.callInPass(this::clan);
        WorldLoopExtension.runInPass(() -> {
            clan.setLeader(clan.getClanMember(officer.getObjectId()));
            table.destroyClan(clan.getId());
            table.destroyClan(clan.getId());
        });

        // Whoever dies here leaves a clan that is still to be dissolved, never one that lives on.
        for (int pass = 0; pass < 20; pass++) {
            WorldLoopExtension.runInPass(() -> {
                if (clan.getMembers().isEmpty()) {
                    assertThat(List.of(officer, member))
                            .extracting(Player::getClan)
                            .containsOnlyNulls();
                    assertThat(officer.getClanCreateExpiryTime()).isPositive();
                }
            });
            while (!executor.isEmpty()) {
                executor.poll().run();
                assertThat(isStoredClan() && !isToBeDissolved() && !isStoredMember())
                        .isFalse();
                assertThat(isStoredClan() || !hasItems()).isTrue();
                assertThat(isStoredClan()
                                || is(
                                        "SELECT EXISTS (SELECT 1 FROM characters WHERE id = ? AND clan_create_penalty_ends_at IS NOT NULL)",
                                        officerId))
                        .isTrue();
            }
        }

        assertThat(isStoredClan()).isFalse();
        assertThat(isStoredMember()).isFalse();
    }

    private boolean isStoredInTheAlliance(UUID id) {
        return is(
                "SELECT EXISTS (SELECT 1 FROM clans WHERE id = ? AND (ally_clan_id IS NOT NULL OR ally_name IS NOT NULL))",
                id);
    }

    @Test
    void alliance_shouldEndForAllItsClansTogether_whenTheLeadingOneIsDissolved() {
        final UUID alliedId = insertClan();
        JDBC.sql("UPDATE clans SET ally_clan_id = ?, ally_name = 'Union' WHERE id IN (?, ?)")
                .params(clanId, clanId, alliedId)
                .update();
        WorldLoopExtension.runInPass(() -> {
            WorldPartition.writeBehind().unregister(clanId);
            table.load();
            officer.setClan(clan());
            table.destroyClan(clan().getId());
        });

        for (int pass = 0; pass < 20; pass++) {
            WorldLoopExtension.runInPass(() -> {});
            while (!executor.isEmpty()) {
                executor.poll().run();
                assertThat(isStoredInTheAlliance(alliedId))
                        .as("both clans or none")
                        .isEqualTo(isStoredInTheAlliance(clanId));
            }
        }

        assertThat(isStoredClan()).isFalse();
        assertThat(isStoredInTheAlliance(alliedId)).isFalse();
        final int allianceId = WorldLoopExtension.callInPass(
                () -> table.getClan(registry.handleOf(alliedId)).getAllyId());
        assertThat(allianceId).isZero();
    }

    // The leader was stored already: nobody of those left leads the clan.
    @Test
    void dissolution_shouldGoOnByItself_whenTheServerWasKilledAndTheLeaderIsGone() {
        storeInTheWarehouse();
        final Instant yesterday = Instant.ofEpochMilli(WorldLoopExtension.callInPass(ClockBridge::wallMillis))
                .minus(Duration.ofDays(1));
        JDBC.sql("UPDATE clans SET dissolving_ends_at = ? WHERE id = ?")
                .params(JdbcTimes.utc(yesterday), clanId)
                .update();
        WorldLoopExtension.runInPass(() -> {
            WorldPartition.writeBehind().unregister(clanId);
            table.load();
            assertThat(clan().getLeaderPlayer()).isNull();
        });

        for (int pass = 0; pass < 20; pass++) {
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.settle(executor);
        }

        assertThat(isStoredClan()).isFalse();
        assertThat(isStoredMember()).isFalse();
        assertThat(hasItems()).isFalse();
    }

    private void storeInTheWarehouse() {
        insertItem(clanId, POTION_ID, 5);
        JDBC.sql("UPDATE items SET location = 'CLANWH', location_slot = NULL WHERE owner_id = ?")
                .param(clanId)
                .update();
        WorldLoopExtension.runInPass(() -> clan().getWarehouse().restore());
    }

    private boolean isStoredClan() {
        return is("SELECT EXISTS (SELECT 1 FROM clans WHERE id = ?)", clanId);
    }

    private boolean isToBeDissolved() {
        return is("SELECT EXISTS (SELECT 1 FROM clans WHERE id = ? AND dissolving_ends_at IS NOT NULL)", clanId);
    }

    private boolean hasItems() {
        return is("SELECT EXISTS (SELECT 1 FROM items WHERE owner_id = ?)", clanId);
    }

    // Neither in the world nor absent: its rows are read, and a write now would be lost with the first save.
    @Test
    void expulsion_shouldWait_whileTheMemberIsLoading() {
        WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().startLoading(memberId));

        expel();
        WorldLoopExtension.settle(executor);
        assertThat(isStoredMember()).isTrue();

        WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().loadEnded(memberId));
        WorldLoopExtension.settle(executor);
        assertExpelled();
    }

    // A client may stay there for ever.
    @Test
    void expulsion_shouldCloseTheLoadingScreen() {
        final Player member = login(memberId);
        final GameClient client = client(memberId);
        final ClientPort port = client.port();
        // The player is spawned when the client asks to enter.
        WorldLoopExtension.runInPass(() -> {
            World.removeObject(member);
            member.setClient(client);
        });

        expel();
        WorldLoopExtension.settle(executor);

        assertExpelled();
        assertThat(WorldLoopExtension.callInPass(
                        () -> WorldPartition.loadedCharacters().find(memberId)))
                .isEmpty();
        verify(port)
                .emitAndClose(MessageShown.builder(MessageKey.CLAN_MEMBER_S1_HAS_BEEN_EXPELLED)
                        .text(memberName)
                        .build());
    }

    // Without a penalty they may come back at once, before the clan is saved by its own timer.
    @Test
    void expelledLeaderOfASubunit_shouldBeStoredAgain_whenTheyLeadItAgain() {
        expel();
        WorldLoopExtension.settle(executor);

        WorldLoopExtension.runInPass(() -> clan().getSubunits().get(100).setLeaderId(registry.handleOf(memberId)));
        saveAll();
        WorldLoopExtension.settle(executor);

        assertThat(leadsASubunit()).isTrue();
    }

    @Test
    void memberWhoEntersDuringTheCommit_shouldBeInNoClan() {
        expel();

        final Player member = login(memberId);

        assertThat(WorldLoopExtension.callInPass(member::getClan)).isNull();
        assertExpelled();
    }

    // The hold saves what is not saved yet, and only then the expulsion runs: the memory has moved on by then.
    @Test
    void reputation_shouldBeSaved_whenItGrowsDuringTheHold() {
        WorldLoopExtension.runInPass(() -> clan().addReputationScore(10));
        expel();
        WorldLoopExtension.runInPass(() -> clan().addReputationScore(100));
        WorldLoopExtension.settle(executor);
        saveAll();
        WorldLoopExtension.settle(executor);

        assertExpelled();
        assertThat(JDBC.sql("SELECT reputation_score FROM clans WHERE id = ?")
                        .param(clanId)
                        .query(Integer.class)
                        .single())
                .isEqualTo(1_110);
    }

    @Test
    void secondExpulsion_shouldDoNothing_whileTheFirstWaits() {
        expelWhileTheClanIsBusy(() -> {
            expel();
            expel();
        });

        assertExpelled();
    }

    // The database takes the row of the character and not that of the clan.
    @Test
    void refusedCommit_shouldLeaveBothRows() {
        JDBC.sql("ALTER TABLE clans ADD CONSTRAINT no_penalty CHECK (id <> '" + clanId
                        + "' OR character_penalty_ends_at IS NULL)")
                .update();
        try {
            expel();
            WorldLoopExtension.settle(executor);

            assertThat(isStoredMember()).isTrue();
            assertThat(leadsASubunit()).isTrue();
            assertNobodyIsHeld();
        } finally {
            JDBC.sql("ALTER TABLE clans DROP CONSTRAINT no_penalty").update();
        }
    }
}
