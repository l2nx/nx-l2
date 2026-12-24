/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.vitality.repository.CharacterRecommendation;
import app.l2nx.highfive.vitality.repository.CharacterRecommendationRepository;
import app.l2nx.highfive.vitality.repository.RecommendationTable;
import app.l2nx.highfive.vitality.view.RecommendationsShown;
import app.l2nx.highfive.vitality.view.RecommendationsShown.BonusTime;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
class RecommendationsTest {
    private static final UUID CHARACTER_ID = UUID.fromString("00000000-0000-7000-8000-000000000001");
    private static final LocalDate DAY = LocalDate.of(2026, 1, 5);

    private final CharacterRecommendationRepository stored = mock(CharacterRecommendationRepository.class);
    private final RecommendationTable table = new RecommendationTable(stored);
    private final Recommendations recommendations = new Recommendations(table, stored);
    private final Player player = player(1);
    private final ClientPort port = player.getPort();

    private final boolean enabled = PlayerConfig.NEVIT_ENABLED;

    @BeforeEach
    void enable() {
        PlayerConfig.NEVIT_ENABLED = true;
    }

    @AfterEach
    void restore() {
        PlayerConfig.NEVIT_ENABLED = enabled;
    }

    private static Player player(int objectId) {
        final Player player = WorldTestObjects.player(objectId);
        when(player.getCharacterId()).thenReturn(CHARACTER_ID);
        when(player.isOnline()).thenReturn(true);
        when(player.getLevel()).thenReturn(40);
        when(player.getPort()).thenReturn(mock(ClientPort.class));
        return player;
    }

    private static CharacterRecommendation row(int received, int leftToGive, long bonusTimeLeftMs) {
        return CharacterRecommendation.builder()
                .characterId(CHARACTER_ID)
                .received(received)
                .leftToGive(leftToGive)
                .bonusTimeLeftMs(bonusTimeLeftMs)
                .build();
    }

    /** Loads the row and does the rest in the same pass. */
    private void withRow(CharacterRecommendation row, Runnable rest) {
        when(stored.findAllById(any())).thenReturn(List.of(row));
        WorldLoopExtension.runInPass(() -> {
            recommendations.loaded(player, SavedRows.read(List.of(table), CHARACTER_ID));
            rest.run();
        });
    }

    private CharacterRecommendation rowNow() {
        return WorldLoopExtension.callInPass(() -> table.rows(player).getFirst());
    }

    private RecommendationsShown lastShown() {
        return (RecommendationsShown) shown().getLast();
    }

    private List<ViewEvent> shown() {
        final ArgumentCaptor<ViewEvent> events = ArgumentCaptor.forClass(ViewEvent.class);
        verify(port, atLeast(0)).emit(events.capture());
        return events.getAllValues();
    }

    @Nested
    class Loaded {
        @Test
        void loaded_shouldKeepTheStoredRow() {
            final CharacterRecommendation row =
                    row(4, 9, 1_800_000).toBuilder().dailyResetOn(DAY).build();

            withRow(row, () -> {});

            assertThat(rowNow()).isEqualTo(row);
        }

        @Test
        void loaded_shouldGiveTheSupplyOfADay_whenTheCharacterIsNew() {
            WorldLoopExtension.runInPass(() -> recommendations.loaded(player, SavedRows.NONE));

            assertThat(rowNow()).isEqualTo(row(0, 20, 3_600_000));
        }
    }

    @Nested
    class Entered {
        @Test
        void entered_shouldRunTheBonusTimeThatIsLeft_andShowItsEnd() {
            withRow(row(35, 9, 1_800_000), () -> recommendations.entered(player));

            WorldLoopExtension.passAfter(Duration.ofMinutes(30));

            final RecommendationsShown running = RecommendationsShown.builder()
                    .leftToGive(9)
                    .received(35)
                    .bonusSecondsLeft(1_800)
                    .bonusPercent(33)
                    .bonusTime(BonusTime.RUNNING)
                    .build();
            assertThat(shown())
                    .containsExactly(
                            running,
                            running.toBuilder()
                                    .bonusSecondsLeft(0)
                                    .bonusPercent(0)
                                    .bonusTime(BonusTime.OVER)
                                    .build());
            assertThat(rowNow().bonusTimeLeftMs()).isZero();
        }

        @Test
        void entered_shouldSupplyTenAfterTwoHours_andOneEveryHourAfterThem() {
            withRow(row(0, 0, 0), () -> recommendations.entered(player));

            WorldLoopExtension.passAfter(Duration.ofHours(2));
            assertThat(rowNow().leftToGive()).isEqualTo(10);
            WorldLoopExtension.passAfter(Duration.ofHours(1));

            assertThat(rowNow().leftToGive()).isEqualTo(11);
            assertThat(shown())
                    .contains(
                            MessageShown.of(MessageKey.RECOMMENDATIONS_OBTAINED, new MessageParam.Numeric(10)),
                            MessageShown.of(MessageKey.RECOMMENDATIONS_OBTAINED, new MessageParam.Numeric(1)));
        }

        @Test
        void entered_shouldStartNothing_whenThePlayerIsRestoredOffline() {
            when(player.isInOfflineMode()).thenReturn(true);
            withRow(row(35, 9, 1_800_000), () -> recommendations.entered(player));

            WorldLoopExtension.passAfter(Duration.ofHours(2));

            assertThat(rowNow()).isEqualTo(row(35, 9, 1_800_000));
        }

        @Test
        void entered_shouldLeaveTheTimeAlone_whenAPeaceZoneHasPausedIt() {
            withRow(row(35, 9, 1_800_000), () -> {
                Recommendations.pauseBonus(player);
                recommendations.entered(player);
            });
            WorldLoopExtension.passAfter(Duration.ofMinutes(10));

            WorldLoopExtension.runInPass(() -> Recommendations.endPause(player));

            assertThat(rowNow().bonusTimeLeftMs()).isEqualTo(1_800_000);
        }
    }

    @Nested
    class StartBonus {
        @Test
        void startBonus_shouldLeaveTheTimeAlone_whileItIsPaused() {
            withRow(row(35, 9, 1_800_000), () -> {
                recommendations.entered(player);
                Recommendations.pauseBonus(player);
                Recommendations.startBonus(player);
            });
            WorldLoopExtension.passAfter(Duration.ofMinutes(10));

            WorldLoopExtension.runInPass(() -> Recommendations.endPause(player));

            assertThat(rowNow().bonusTimeLeftMs()).isEqualTo(1_800_000);
        }

        @Test
        void startBonus_shouldRunTheTimeOn_onceThePauseEnds() {
            withRow(row(35, 9, 1_800_000), () -> {
                recommendations.entered(player);
                Recommendations.pauseBonus(player);
                Recommendations.endPause(player);
                Recommendations.startBonus(player);
            });

            WorldLoopExtension.passAfter(Duration.ofMinutes(10));

            assertThat(rowNow().bonusTimeLeftMs()).isEqualTo(1_200_000);
        }
    }

    @Nested
    class PauseBonus {
        @Test
        void pauseBonus_shouldHoldTheTimeThatIsLeft_andKeepTheBonus() {
            withRow(row(35, 9, 1_800_000), () -> recommendations.entered(player));
            WorldLoopExtension.passAfter(Duration.ofMinutes(10));
            WorldLoopExtension.runInPass(() -> Recommendations.pauseBonus(player));

            WorldLoopExtension.passAfter(Duration.ofMinutes(60));

            assertThat(rowNow().bonusTimeLeftMs()).isEqualTo(1_200_000);
            assertThat(WorldLoopExtension.callInPass(() -> Recommendations.multiplierOf(player)))
                    .isEqualTo(1.33, within(1e-9));
        }
    }

    @Nested
    class BonusRunOut {
        private double multiplier() {
            return WorldLoopExtension.callInPass(() -> Recommendations.multiplierOf(player));
        }

        /** In a peace zone or under Nevit's Hourglass. */
        @Test
        void pauseBonus_shouldGiveNothing_whenTheTimeIsOver() {
            withRow(row(35, 9, 1_800_000), () -> recommendations.entered(player));
            WorldLoopExtension.passAfter(Duration.ofMinutes(31));
            assertThat(multiplier()).isEqualTo(1);

            WorldLoopExtension.runInPass(() -> Recommendations.pauseBonus(player));

            assertThat(multiplier()).isEqualTo(1);
            assertThat(lastShown().bonusPercent()).isZero();
            assertThat(lastShown().bonusTime()).isEqualTo(BonusTime.OVER);
        }

        @Test
        void resetDaily_shouldGiveTheBonusBack_whileItIsPaused() {
            withRow(row(35, 9, 0), () -> {
                recommendations.entered(player);
                Recommendations.pauseBonus(player);
            });
            assertThat(multiplier()).isEqualTo(1);

            WorldLoopExtension.runInPass(() -> Recommendations.resetDaily(player, LocalDate.of(2026, 1, 6)));

            assertThat(multiplier()).isGreaterThan(1);
            assertThat(lastShown().bonusTime()).isEqualTo(BonusTime.PAUSED);
        }
    }

    @Nested
    class Leaving {
        @Test
        void leaving_shouldKeepTheTimeThatIsLeft_andStopTheTimers() {
            withRow(row(35, 9, 1_800_000), () -> recommendations.entered(player));
            WorldLoopExtension.passAfter(Duration.ofMinutes(10));
            WorldLoopExtension.runInPass(() -> recommendations.leaving(player));
            final int before = shown().size();

            WorldLoopExtension.passAfter(Duration.ofHours(3));

            assertThat(rowNow()).isEqualTo(row(35, 9, 1_200_000));
            assertThat(shown()).hasSize(before);
        }
    }

    @Nested
    class MultiplierOf {
        @ParameterizedTest(name = "level {0}, {1} received: {2}")
        @CsvSource({"1, 0, 1.0", "1, 1, 1.25", "40, 35, 1.33", "85, 90, 1.45", "85, 91, 1.5", "85, 255, 1.5"})
        void multiplierOf_shouldFollowTheLevelAndWhatIsReceived(int level, int received, double expected) {
            when(player.getLevel()).thenReturn(level);
            withRow(row(received, 0, 1_800_000), () -> recommendations.entered(player));

            final double actual = WorldLoopExtension.callInPass(() -> Recommendations.multiplierOf(player));

            assertThat(actual).isEqualTo(expected, within(1e-9));
        }
    }

    @Nested
    class Recommend {
        @Test
        void recommend_shouldTakeOneToGive_andAddOneReceived() {
            final Player target = player(2);

            withRow(row(4, 9, 0), () -> {
                recommendations.loaded(target, SavedRows.NONE);
                Recommendations.recommend(player, target);
            });

            assertThat(rowNow()).isEqualTo(row(4, 8, 0));
            assertThat(WorldLoopExtension.callInPass(() -> Recommendations.receivedBy(target)))
                    .isEqualTo(1);
        }
    }

    @Nested
    class ResetDaily {
        @Test
        void resetDaily_shouldLowerWhatIsReceivedOnce_whenItRunsTwiceOnADay() {
            withRow(row(45, 3, 0), () -> {
                Recommendations.resetDaily(player, DAY);
                Recommendations.resetDaily(player, DAY);
            });

            assertThat(rowNow())
                    .isEqualTo(
                            row(25, 20, 3_600_000).toBuilder().dailyResetOn(DAY).build());
        }
    }
}
