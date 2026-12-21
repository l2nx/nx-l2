/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.sevensigns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.sevensigns.SevenSignsFestivalScoreRepository;
import app.l2nx.highfive.repository.sevensigns.SevenSignsParticipantRepository;
import app.l2nx.highfive.repository.sevensigns.SevenSignsStatusRepository;
import app.l2nx.highfive.repository.sevensigns.model.Cabal;
import app.l2nx.highfive.repository.sevensigns.model.Seal;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsParticipant;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsStatus;
import app.l2nx.highfive.sevensigns.SevenSignsSky;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.util.Streamable;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("FeatureConfig")
@ResourceLock("SevenSigns")
class SevenSignsTest {
    private static final int PARTICIPANT = 0x10000001;
    private static final UUID PARTICIPANT_ID = UUID.randomUUID();
    private static final UUID SEVEN_SIGNS_ID = AggregateIds.named(SevenSignsAggregate.TYPE);

    private final SevenSignsParticipantRepository participants = mock(SevenSignsParticipantRepository.class);
    private final SevenSignsStatusRepository statuses = mock(SevenSignsStatusRepository.class);
    private final IdManager ids = mock(IdManager.class);
    private MockedStatic<IdManager> idBridge;
    private int maximumContribution;
    private SevenSigns signs;

    @BeforeEach
    void restore() {
        maximumContribution = FeatureConfig.ALT_MAXIMUM_PLAYER_CONTRIB;
        FeatureConfig.ALT_MAXIMUM_PLAYER_CONTRIB = 1_000_000;
        idBridge = mockStatic(IdManager.class);
        idBridge.when(IdManager::getInstance).thenReturn(ids);
        when(ids.handleOf(PARTICIPANT_ID)).thenReturn(PARTICIPANT);
        when(ids.findId(PARTICIPANT)).thenReturn(Optional.of(PARTICIPANT_ID));
        when(participants.findAll())
                .thenReturn(List.of(SevenSignsParticipant.builder()
                        .characterId(PARTICIPANT_ID)
                        .cabal(Cabal.DAWN)
                        .seal(Seal.GNOSIS)
                        .build()));
        when(statuses.findById(0))
                .thenReturn(Optional.of(SevenSignsStatus.builder()
                        .id(0)
                        .currentCycle(1)
                        .festivalCycle(1)
                        .activePeriod(SevenSignsPeriod.COMPETITION)
                        .build()));
        // The linked save of a test writes through it and leaves nothing linked for the next one.
        final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
        when(template.insertAll(any()))
                .thenAnswer(
                        call -> Streamable.of(call.<Iterable<?>>getArgument(0)).toList());
        when(template.updateAll(any()))
                .thenAnswer(
                        call -> Streamable.of(call.<Iterable<?>>getArgument(0)).toList());
        signs = new SevenSigns(participants, statuses, template);
        final SevenSignsFestival festival = new SevenSignsFestival(
                mock(SevenSignsFestivalScoreRepository.class), mock(JdbcAggregateOperations.class));
        WorldLoopExtension.runInPass(() -> festival.restoreFestivalData(signs.restoreSevenSignsData()));
    }

    @AfterEach
    void restoreConfig() {
        idBridge.close();
        FeatureConfig.ALT_MAXIMUM_PLAYER_CONTRIB = maximumContribution;
    }

    @Nested
    class Sky {
        @ParameterizedTest(name = "{0}, dawn {1} : dusk {2}")
        @CsvSource({
            "SEAL_VALIDATION, 5, 3, DAWN",
            "SEAL_VALIDATION, 3, 5, DUSK",
            "SEAL_VALIDATION, 4, 4, NORMAL",
            "COMPETITION, 5, 3, NORMAL"
        })
        void sky_shouldShowTheWinnerWhileTheSealsAreValidated(
                SevenSignsPeriod period, int dawn, int dusk, SevenSignsSky expected) {
            when(statuses.findById(0))
                    .thenReturn(Optional.of(SevenSignsStatus.builder()
                            .id(0)
                            .activePeriod(period)
                            .dawnFestivalScore(dawn)
                            .duskFestivalScore(dusk)
                            .build()));

            final SevenSignsSky actual = WorldLoopExtension.callInPass(() -> {
                signs.restoreSevenSignsData();
                return signs.sky();
            });

            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class ValueChange {
        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.mechanics.sevensigns.SevenSignsTest#valueChanges")
        void valueChange_shouldLinkTheSevenSignsToTheMove_whenMadeInsideOne(Consumer<SevenSigns> change) {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().link(List.of(UUID.randomUUID()), List.of());
                    change.accept(signs);
                });
                return WorldPartition.writeBehind().isLinked(SEVEN_SIGNS_ID);
            });

            assertThat(actual).isTrue();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.mechanics.sevensigns.SevenSignsTest#valueChanges")
        void valueChange_shouldLeaveTheSevenSignsToTheirWindow_whenMadeOutsideAMove(Consumer<SevenSigns> change) {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                change.accept(signs);
                return WorldPartition.writeBehind().isLinked(SEVEN_SIGNS_ID);
            });

            assertThat(actual).isFalse();
        }
    }

    static Stream<Named<Consumer<SevenSigns>>> valueChanges() {
        return Stream.of(
                Named.of("stone contribution", signs -> signs.addPlayerStoneContrib(PARTICIPANT, 1, 0, 0)),
                Named.of("reward taken", signs -> signs.getAncientAdenaReward(PARTICIPANT, true)),
                Named.of(
                        "cabal chosen for a fee",
                        signs -> signs.setPlayerInfo(PARTICIPANT, SevenSigns.CABAL_DUSK, SevenSigns.SEAL_AVARICE)));
    }
}
