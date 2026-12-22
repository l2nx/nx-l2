/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Two members who change together are both stored so or neither is, whenever the server dies. */
class ClanMemberPairsJdbcTest extends ClanLoopFixture {
    private static final int GUARD = 100;

    private UUID otherId;

    /** Another member, away as well, who is in the main unit; the first one goes to the guard. */
    @BeforeEach
    void addAnotherMember() {
        otherId = storedCharacter();
        JDBC.sql("UPDATE characters SET clan_id = ? WHERE id = ?")
                .params(clanId, otherId)
                .update();
        JDBC.sql("UPDATE characters SET pledge_type = ? WHERE id = ?")
                .params(GUARD, memberId)
                .update();
        WorldLoopExtension.runInPass(() -> {
            WorldPartition.writeBehind().unregister(clanId);
            table.load();
            final Clan clan = clan();
            officer.setClan(clan);
            clan.getClanMember(officer.getObjectId()).setPlayer(officer);
        });
    }

    private ClanMember member(UUID id) {
        return clan().getClanMember(registry.handleOf(id));
    }

    private void change(BooleanSupplier change) {
        WorldLoopExtension.runInPass(() -> pairs.change(member(memberId), member(otherId), change));
    }

    private boolean exchange() {
        final int place = member(memberId).getPledgeType();
        member(memberId).setPledgeType(member(otherId).getPledgeType());
        member(otherId).setPledgeType(place);
        return true;
    }

    private boolean link() {
        ClanMember.link(member(memberId), member(otherId));
        return true;
    }

    private boolean isInTheGuard(UUID id) {
        return is("SELECT pledge_type = " + GUARD + " FROM characters WHERE id = ?", id);
    }

    private boolean isLinked(UUID id) {
        return is("SELECT apprentice_id IS NOT NULL OR sponsor_id IS NOT NULL FROM characters WHERE id = ?", id);
    }

    /** After each write the server could die. */
    private void writeOneByOne(BooleanSupplier whole) {
        for (int pass = 0; pass < 20; pass++) {
            WorldLoopExtension.runInPass(() -> {});
            while (!executor.isEmpty()) {
                executor.poll().run();
                assertThat(whole.getAsBoolean()).as("both or neither").isTrue();
            }
        }
        WorldLoopExtension.runInPass(() ->
                assertThat(List.of(memberId, otherId)).noneMatch(WorldPartition.inFlightAggregates()::isInFlight));
    }

    @ParameterizedTest(name = "{0} of them in the game")
    @ValueSource(ints = {0, 1, 2})
    void exchange_shouldBeStoredForBothOrNeither(int inTheGame) {
        if (inTheGame > 0) {
            enter(memberId);
        }
        if (inTheGame > 1) {
            enter(otherId);
        }

        change(this::exchange);
        saveAll();
        writeOneByOne(() -> isInTheGuard(memberId) != isInTheGuard(otherId));

        assertThat(isInTheGuard(memberId)).isFalse();
        assertThat(isInTheGuard(otherId)).isTrue();
    }

    // The commit runs beside the saves of the two, which would take the place from before for stored.
    @Test
    void exchangeBack_shouldBeStoredToo_whenAskedDuringTheFirst() {
        enter(memberId);
        enter(otherId);
        WorldLoopExtension.settle(executor);

        change(this::exchange);
        change(this::exchange);
        writeOneByOne(() -> isInTheGuard(memberId) != isInTheGuard(otherId));

        assertThat(isInTheGuard(memberId)).isTrue();
        assertThat(isInTheGuard(otherId)).isFalse();
    }

    @Test
    void change_shouldWait_whileOneOfThemIsLoading() {
        WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().startLoading(memberId));

        change(this::exchange);
        WorldLoopExtension.settle(executor);
        assertThat(isInTheGuard(memberId)).isTrue();

        WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().loadEnded(memberId));
        writeOneByOne(() -> isInTheGuard(memberId) != isInTheGuard(otherId));
        assertThat(isInTheGuard(memberId)).isFalse();

        enter(memberId);
        change(this::exchange);
        saveAll();
        writeOneByOne(() -> isInTheGuard(memberId) != isInTheGuard(otherId));
        assertThat(isInTheGuard(memberId)).isTrue();
    }

    // The one who leaves takes the link away in memory only when the other is in the game.
    @ParameterizedTest(name = "while the link is written: {0}")
    @ValueSource(booleans = {false, true})
    void sponsorWhoLeavesAfterTheLink_shouldLeaveNoLink(boolean whileItIsWritten) {
        enter(memberId);
        final Player sponsor = enter(otherId);
        WorldLoopExtension.settle(executor);
        change(this::link);
        assertThat(executor).as("the write of the link").hasSize(1);
        if (!whileItIsWritten) {
            WorldLoopExtension.settle(executor);
            assertThat(isLinked(memberId)).isTrue();
        }

        WorldLoopExtension.runInPass(() -> departures.leave(sponsor));
        WorldLoopExtension.settle(executor);
        saveAll();
        WorldLoopExtension.settle(executor);

        assertThat(isLinked(memberId)).isFalse();
        assertThat(isLinked(otherId)).isFalse();
    }

    @Test
    void change_shouldLeaveNoTrace_whenItIsNotAllowedAnyMore() {
        change(() -> false);
        writeOneByOne(() -> isInTheGuard(memberId) && !isInTheGuard(otherId));
    }
}
