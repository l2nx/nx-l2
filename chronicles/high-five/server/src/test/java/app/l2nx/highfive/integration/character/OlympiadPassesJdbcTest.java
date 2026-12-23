/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.highfive.config.OlympiadConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.olympiad.OlympiadFightRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadNobleRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadNobleSnapshotRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadPassesRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadStatusRepository;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

/** A noble gets its passes once, whenever the server dies. */
@ResourceLock("OlympiadConfig")
class OlympiadPassesJdbcTest extends CharacterLoopFixture {
    private static final long OWED = 110_000;

    private final boolean enabled = OlympiadConfig.OLYMPIAD_ENABLED;
    private final int item = OlympiadConfig.OLYMPIAD_COMP_RITEM;
    private UUID characterId;
    private Player noble;
    private Olympiad olympiad;

    @BeforeEach
    void owePasses() {
        OlympiadConfig.OLYMPIAD_ENABLED = true;
        OlympiadConfig.OLYMPIAD_COMP_RITEM = POTION_ID;
        characterId = storedCharacter();
        JDBC.sql("DELETE FROM olympiad_passes").update();
        JDBC.sql("DELETE FROM olympiad_status").update();
        JDBC.sql("""
            INSERT INTO olympiad_status (id, current_cycle, period, validation_ends_at)
            VALUES (0, 3, 'VALIDATION', ?)\
            """)
                .param(WorldLoopExtension.WALL_START.plus(Duration.ofDays(1)).atOffset(ZoneOffset.UTC))
                .update();
        JDBC.sql("INSERT INTO olympiad_passes (character_id, passes) VALUES (?, ?)")
                .params(characterId, OWED)
                .update();
        noble = login(characterId);
        olympiad = new Olympiad(
                data.repository(OlympiadStatusRepository.class),
                data.repository(OlympiadNobleRepository.class),
                data.repository(OlympiadNobleSnapshotRepository.class),
                mock(OlympiadFightRepository.class),
                data.repository(OlympiadPassesRepository.class),
                queries,
                data.template());
        WorldLoopExtension.runInPass(olympiad::load);
    }

    @AfterEach
    void restore() {
        OlympiadConfig.OLYMPIAD_ENABLED = enabled;
        OlympiadConfig.OLYMPIAD_COMP_RITEM = item;
        JDBC.sql("DELETE FROM olympiad_status").update();
    }

    private long owed() {
        return JDBC.sql("SELECT coalesce(sum(passes), 0) FROM olympiad_passes")
                .query(Long.class)
                .single();
    }

    private long held() {
        return JDBC.sql("SELECT coalesce(sum(count), 0) FROM items WHERE owner_id = ? AND item_template_id = ?")
                .params(characterId, POTION_ID)
                .query(Long.class)
                .single();
    }

    @Test
    void claimPasses_shouldMoveThemIntoTheBag_inOneCommit() {
        final long before = held();

        WorldLoopExtension.runInPass(() -> olympiad.claimPasses(noble));
        // Its own save may come first: it must not carry the item alone.
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(characterId, CommitMode.SYNCHRONOUS, _ -> {}));
        while (!executor.isEmpty()) {
            assertThat(owed() + held() - before)
                    .as("what a dying server would leave")
                    .isEqualTo(OWED);
            executor.poll().run();
            WorldLoopExtension.passAfter(Duration.ofMillis(50));
        }

        assertThat(owed()).isZero();
        assertThat(held() - before).isEqualTo(OWED);
    }

    @Test
    void claimPasses_shouldGiveNothing_whenTheyAreClaimedAgain() {
        final long before = held();

        WorldLoopExtension.runInPass(() -> {
            olympiad.claimPasses(noble);
            olympiad.claimPasses(noble);
        });
        WorldLoopExtension.settle(executor);

        assertThat(WorldLoopExtension.callInPass(() -> olympiad.hasUnclaimedPasses(noble)))
                .isFalse();
        assertThat(held() - before).isEqualTo(OWED);
    }
}
