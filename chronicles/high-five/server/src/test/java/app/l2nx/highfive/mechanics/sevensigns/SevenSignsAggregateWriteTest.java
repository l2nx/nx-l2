/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.sevensigns;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.sevensigns.SevenSignsFestivalScoreRepository;
import app.l2nx.highfive.repository.sevensigns.SevenSignsParticipantRepository;
import app.l2nx.highfive.repository.sevensigns.SevenSignsStatusRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/**
 * Every table of the Seven Signs: what memory holds after a change is what the database holds after a save. It sits in
 * the package of the Seven Signs, since the cycle reset is not reachable from outside.
 */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("FeatureConfig")
class SevenSignsAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID SEVEN_SIGNS_ID = AggregateIds.named(SevenSignsAggregate.TYPE);

    private final SevenSignsParticipantRepository participantRows =
            DATA.repository(SevenSignsParticipantRepository.class);
    private final SevenSignsStatusRepository statusRows = DATA.repository(SevenSignsStatusRepository.class);
    private final SevenSigns signs = new SevenSigns(participantRows, statusRows, DATA.template());
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private SevenSignsFestival festival;
    private int maximumContribution;
    private int participant;

    @BeforeEach
    void storeSevenSigns() {
        maximumContribution = FeatureConfig.ALT_MAXIMUM_PLAYER_CONTRIB;
        FeatureConfig.ALT_MAXIMUM_PLAYER_CONTRIB = 1_000_000;
        new IdManager(registry);
        festival = new SevenSignsFestival(DATA.repository(SevenSignsFestivalScoreRepository.class), DATA.template());
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM seven_signs_festival_scores").update();
        JDBC.sql("DELETE FROM seven_signs_participants").update();
        JDBC.sql("""
            UPDATE seven_signs_status
            SET current_cycle = 3, festival_cycle = 2, active_period = 'COMPETITION', saved_at = NULL,
                previous_winner = 'DUSK', dawn_stone_score = 40, dusk_stone_score = 25, avarice_owner = 'DAWN',
                gnosis_dawn_score = 1, accumulated_bonus_2 = 30
            WHERE id = 0\
            """).update();
        final UUID participantId = insertCharacter();
        participant = registry.handleOf(participantId);
        JDBC.sql("""
            INSERT INTO seven_signs_participants (
                character_id, cabal, seal, red_stones, ancient_adena_amount, contribution_score)
            VALUES (?, 'DAWN', 'GNOSIS', 1, 10, 10)\
            """).param(participantId).update();
        WorldLoopExtension.runInPass(signs::load);
    }

    @AfterEach
    void restoreConfig() {
        FeatureConfig.ALT_MAXIMUM_PLAYER_CONTRIB = maximumContribution;
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(SEVEN_SIGNS_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteEveryTableAsMemoryHoldsIt(Consumer<SevenSignsAggregateWriteTest> change) {
            WorldLoopExtension.runInPass(() -> change.accept(SevenSignsAggregateWriteTest.this));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            WorldLoopExtension.runInPass(() -> {
                assertThat(participantRows.findAll()).containsExactlyInAnyOrderElementsOf(signs.participantRows());
                assertThat(statusRows.findAll()).containsExactlyElementsOf(signs.statusRows());
            });
        }

        static Stream<Named<Consumer<SevenSignsAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of(
                            "seven_signs_participants: insert",
                            t -> t.signs.setPlayerInfo(
                                    t.registry.handleOf(insertCharacter()),
                                    SevenSigns.CABAL_DUSK,
                                    SevenSigns.SEAL_STRIFE)),
                    Named.of(
                            "seven_signs_participants: update of a contribution",
                            t -> t.signs.addPlayerStoneContrib(t.participant, 2, 1, 3)),
                    Named.of(
                            "seven_signs_participants: update of a reward taken",
                            t -> t.signs.getAncientAdenaReward(t.participant, true)),
                    Named.of(
                            "seven_signs_participants: delete of a deleted character",
                            t -> t.signs.forgetCharacter(t.participant, t.registry.assignId(t.participant))),
                    Named.of("seven_signs_status: update", t -> t.signs.addFestivalScore(SevenSigns.CABAL_DAWN, 5)),
                    Named.of("seven_signs_status: update at the cycle reset", t -> t.festival.resetFestivalData()));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(SEVEN_SIGNS_ID));

            assertThat(actual).isFalse();
        }
    }
}
