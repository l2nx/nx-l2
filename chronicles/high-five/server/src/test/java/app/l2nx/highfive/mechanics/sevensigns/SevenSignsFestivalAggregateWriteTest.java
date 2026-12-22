/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.sevensigns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.sevensigns.SevenSignsFestivalScoreRepository;
import app.l2nx.highfive.repository.sevensigns.SevenSignsParticipantRepository;
import app.l2nx.highfive.repository.sevensigns.SevenSignsStatusRepository;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsStatus;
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
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/**
 * The festival scores: what memory holds after a change is what the database holds after a save. It sits in the
 * festival's package, since the cycle reset and the party of the last festival are not reachable from outside.
 */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class SevenSignsFestivalAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID FESTIVAL_ID = AggregateIds.named(SevenSignsFestivalAggregate.TYPE);
    private static final int CYCLE = 4;
    private static final int LEVEL_MAX_31 = 0;

    private final SevenSignsFestivalScoreRepository scoreRows =
            DATA.repository(SevenSignsFestivalScoreRepository.class);
    private final SevenSignsFestival festival = new SevenSignsFestival(scoreRows, DATA.template());
    private final SevenSigns signs = new SevenSigns(
            DATA.repository(SevenSignsParticipantRepository.class),
            DATA.repository(SevenSignsStatusRepository.class),
            DATA.template());
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final HeldItems items = new HeldItems();

    private int member;

    @BeforeEach
    void storeScores() {
        new IdManager(registry);
        signs.currentCycle = CYCLE;
        final CharInfoTable names = mock(CharInfoTable.class);
        when(names.getNameById(anyInt())).thenAnswer(call -> "member" + call.getArgument(0));
        bind(CharInfoTable.class, CharInfoTable::getInstance, names);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM seven_signs_festival_scores").update();
        final UUID memberId = insertCharacter();
        member = registry.handleOf(memberId);
        JDBC.sql("""
            INSERT INTO seven_signs_festival_scores (cycle, festival_id, cabal, scored_at, score, member_ids)
            VALUES (?, ?, 'DUSK', '2026-01-04T10:00:00Z', 10, ARRAY[?]::uuid[]),
                   (?, ?, 'DAWN', NULL, 0, '{}')\
            """).params(CYCLE, LEVEL_MAX_31, memberId, CYCLE, LEVEL_MAX_31).update();
        WorldLoopExtension.runInPass(() -> festival.restoreFestivalData(SevenSignsStatus.builder()
                .festivalCycle(2)
                .accumulatedBonus0(0)
                .accumulatedBonus1(0)
                .accumulatedBonus2(0)
                .accumulatedBonus3(0)
                .accumulatedBonus4(0)
                .build()));
    }

    @AfterEach
    void releaseBridges() {
        bridges.forEach(MockedStatic::close);
        items.close();
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private void scoreAsTheLastParty(int score) {
        festival.duskPreviousParticipants.put(LEVEL_MAX_31, List.of(member));
        final Player leader = mock(Player.class);
        when(leader.getObjectId()).thenReturn(member);
        festival.setFinalScore(leader, SevenSigns.CABAL_DUSK, LEVEL_MAX_31, score);
    }

    private void claimTheBonus() {
        final SevenSigns validation = mock(SevenSigns.class);
        when(validation.getPlayerCabal(member)).thenReturn(SevenSigns.CABAL_DUSK);
        when(validation.getCabalHighestScore()).thenReturn(SevenSigns.CABAL_DUSK);
        bind(SevenSigns.class, SevenSigns::getInstance, validation);
        festival.accumulatedBonuses.set(LEVEL_MAX_31, 40);
        final Player claimant = mock(Player.class);
        when(claimant.getObjectId()).thenReturn(member);
        when(claimant.getCharacterId()).thenReturn(registry.assignId(member));
        when(claimant.getInventory()).thenReturn(mock(PlayerInventory.class));
        items.template(Inventory.ANCIENT_ADENA_ID, "is_stackable", true);
        festival.distribAccumulatedBonus(claimant, mock(Npc.class));
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(FESTIVAL_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheScoresAsMemoryHoldsThem(Consumer<SevenSignsFestivalAggregateWriteTest> change) {
            WorldLoopExtension.runInPass(() -> change.accept(SevenSignsFestivalAggregateWriteTest.this));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(scoreRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(festival::scoreRows));
        }

        static Stream<Named<Consumer<SevenSignsFestivalAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of("insert: the scores of a new cycle", t -> {
                        t.signs.currentCycle = CYCLE + 1;
                        t.festival.resetFestivalData();
                    }),
                    Named.of("update: a higher score", t -> t.scoreAsTheLastParty(50)),
                    Named.of("update: a member claims the bonus", SevenSignsFestivalAggregateWriteTest::claimTheBonus),
                    Named.of(
                            "update: a deleted member leaves the party",
                            t -> t.festival.forgetCharacter(t.member, t.registry.assignId(t.member))));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(FESTIVAL_ID));

            assertThat(actual).isFalse();
        }
    }
}
