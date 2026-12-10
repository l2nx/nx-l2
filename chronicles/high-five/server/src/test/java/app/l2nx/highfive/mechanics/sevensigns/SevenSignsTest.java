/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.sevensigns;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.sevensigns.SevenSignsParticipantRepository;
import app.l2nx.highfive.repository.sevensigns.SevenSignsStatusRepository;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsParticipant;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsStatus;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("FeatureConfig")
@ResourceLock("SevenSigns")
class SevenSignsTest {
    private static final int PARTICIPANT = 0x10000001;

    private final SevenSignsParticipantRepository participants = mock(SevenSignsParticipantRepository.class);
    private final SevenSignsStatusRepository statuses = mock(SevenSignsStatusRepository.class);
    private boolean lazyUpdate;
    private int maximumContribution;
    private SevenSigns signs;

    @BeforeEach
    void restore() {
        lazyUpdate = FeatureConfig.ALT_SEVENSIGNS_LAZY_UPDATE;
        maximumContribution = FeatureConfig.ALT_MAXIMUM_PLAYER_CONTRIB;
        FeatureConfig.ALT_SEVENSIGNS_LAZY_UPDATE = true;
        FeatureConfig.ALT_MAXIMUM_PLAYER_CONTRIB = 1_000_000;
        when(participants.findAll())
                .thenReturn(List.of(SevenSignsParticipant.builder()
                        .objectId(PARTICIPANT)
                        .cabal("dawn")
                        .seal(SevenSigns.SEAL_GNOSIS)
                        .build()));
        when(statuses.find())
                .thenReturn(SevenSignsStatus.builder()
                        .activePeriod(SevenSigns.PERIOD_COMPETITION)
                        .accumulatedBonuses(List.of())
                        .build());
        signs = new SevenSigns(participants, statuses);
        signs.restoreSevenSignsData();
        clearInvocations(participants);
    }

    @AfterEach
    void restoreConfig() {
        FeatureConfig.ALT_SEVENSIGNS_LAZY_UPDATE = lazyUpdate;
        FeatureConfig.ALT_MAXIMUM_PLAYER_CONTRIB = maximumContribution;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("app.l2nx.highfive.mechanics.sevensigns.SevenSignsTest#participantChanges")
    void participantChange_shouldSaveTheParticipant_whenUpdatesAreLazy(Consumer<SevenSigns> change) {
        WorldLoopExtension.runInPass(() -> change.accept(signs));

        verify(participants).save(any());
    }

    static Stream<Named<Consumer<SevenSigns>>> participantChanges() {
        return Stream.of(
                Named.of("stone contribution", signs -> signs.addPlayerStoneContrib(PARTICIPANT, 1, 0, 0)),
                Named.of("reward taken", signs -> signs.getAncientAdenaReward(PARTICIPANT, true)),
                Named.of(
                        "cabal chosen again",
                        signs -> signs.setPlayerInfo(PARTICIPANT, SevenSigns.CABAL_DUSK, SevenSigns.SEAL_AVARICE)));
    }
}
