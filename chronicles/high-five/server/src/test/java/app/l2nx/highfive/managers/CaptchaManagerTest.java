/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clan.view.CrestShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.clan.enums.CrestType;
import app.l2nx.highfive.mechanics.captcha.ImageData;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.BackgroundTasksExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.punishment.CaptchaSettings;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith({WorldLoopExtension.class, BackgroundTasksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.CAPTCHA")
@ResourceLock(BackgroundTasksExtension.LOCK)
class CaptchaManagerTest {
    private final Map<Integer, ImageData> current = Map.of(0, new ImageData());
    private final CaptchaManager manager = new CaptchaManager(current);
    private final ChangedSetting<CaptchaSettings> settings = ChangedSetting.of(GameSettings.CAPTCHA);

    @AfterEach
    void restore() {
        settings.close();
    }

    private static void rebuildInBackgroundAndApply() {
        BackgroundTasksExtension.runPending();
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class RebuildImages {
        @Test
        void rebuildImages_shouldSwapTheImagesInTheNextWorldPass_afterTheBackgroundBuild() {
            manager.rebuildImages();

            assertThat(BackgroundTasksExtension.pending()).hasSize(1);
            assertThat(manager.images()).isSameAs(current);

            BackgroundTasksExtension.runPending();

            assertThat(manager.images()).isSameAs(current);

            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(manager.images()).isNotSameAs(current).hasSize(1000);
        }

        @Test
        void rebuildImages_shouldNotStartASecondBuild_whileOneIsPending() {
            manager.rebuildImages();
            manager.rebuildImages();

            assertThat(BackgroundTasksExtension.pending()).hasSize(1);

            rebuildInBackgroundAndApply();
        }

        @Test
        void rebuildImages_shouldStartAgain_afterThePreviousBuildWasApplied() {
            manager.rebuildImages();
            rebuildInBackgroundAndApply();

            manager.rebuildImages();

            assertThat(BackgroundTasksExtension.pending()).hasSize(1);

            rebuildInBackgroundAndApply();
        }
    }

    @Nested
    class ValidationTasks {

        /** Whoever does not see the picture cannot answer, and is punished for it. */
        @Test
        void validationTasks_shouldShowThePicture_inEveryClient() {
            final ImageData image = current.get(0);
            image.captchaID = 19_001;
            image.captchaText = "ABCDE";
            image.image = new BufferedImage(256, 64, BufferedImage.TYPE_INT_ARGB);
            final Player player = mock(Player.class);

            WorldLoopExtension.runInPass(() -> manager.validationTasks(player));

            final ArgumentCaptor<CrestShown> crest = ArgumentCaptor.forClass(CrestShown.class);
            verify(player).tell(crest.capture());
            assertThat(crest.getValue().type()).isEqualTo(CrestType.PLEDGE);
            assertThat(crest.getValue().crestId()).isEqualTo(19_001);
            assertThat(crest.getValue().picture()).isNotEmpty();
        }
    }

    @Nested
    class UpdateCounter {

        @BeforeEach
        void aMinute() {
            settings.to("enabled=true", "kills-forgotten-after=1m");
        }

        @Test
        void updateCounter_shouldForgetWhoeverHasNotKilledForLong() {
            WorldLoopExtension.runInPass(() -> {
                kill(1);
                kill(2);
            });
            WorldLoopExtension.passAfter(Duration.ofSeconds(40));
            WorldLoopExtension.runInPass(() -> kill(1));
            WorldLoopExtension.passAfter(Duration.ofSeconds(40));

            WorldLoopExtension.runInPass(() -> kill(3));

            assertThat(CaptchaManagerTest.this.<Int2ObjectMap<?>>field("kills").keySet())
                    .containsExactly(1, 3);
        }

        private void kill(int killer) {
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(killer);
            when(player.controller()).thenReturn(player);
            manager.updateCounter(player, mock(Monster.class));
        }
    }

    @Nested
    class Answer {
        private final Player player = mock(Player.class);
        private final Int2ObjectMap<CaptchaManager.PlayerData> pending = field("validation");
        private final Future<?> punishment = mock(Future.class);

        @BeforeEach
        void askThePlayer() {
            settings.to("attempts=3");
            final CaptchaManager.PlayerData data = manager.new PlayerData();
            data.captchaText = "aB12";
            pending.put(player.getObjectId(), data);
            beginValidation();
        }

        @ParameterizedTest(name = "{0} of jail, doubled {1}")
        @CsvSource({"2m, false, 2, 2, 2", "2m, true, 2, 4, 8", "20h, true, 1200, 1440, 1440", "0s, true, 0, 0, 0"})
        void banPunishment_shouldJailForLongerEachTime(
                String length, boolean doubles, int first, int second, int third) {
            settings.to("punishment=jail", "jail.length=" + length, "jail.doubles=" + doubles);
            when(player.isOnline()).thenReturn(true);
            final PunishmentManager punishments = mock(PunishmentManager.class);
            final GmListTable nobody = mock(GmListTable.class);

            final List<Long> minutes = WorldLoopExtension.callInPass(() -> {
                try (MockedStatic<PunishmentManager> managers = mockStatic(PunishmentManager.class);
                        MockedStatic<GmListTable> tables = mockStatic(GmListTable.class)) {
                    managers.when(PunishmentManager::getInstance).thenReturn(punishments);
                    tables.when(GmListTable::getInstance).thenReturn(nobody);
                    for (int time = 0; time < 3; time++) {
                        beginValidation();
                        manager.banPunishment(player);
                    }
                }
                final long now = ClockBridge.wallMillis();
                final ArgumentCaptor<PunishmentTask> tasks = ArgumentCaptor.forClass(PunishmentTask.class);
                verify(punishments, times(3)).startPunishment(tasks.capture());
                return tasks.getAllValues().stream()
                        .map(PunishmentTask::getExpirationTime)
                        .map(end -> end == 0 ? 0 : TimeUnit.MILLISECONDS.toMinutes(end - now))
                        .toList();
            });

            assertThat(minutes).containsExactly((long) first, (long) second, (long) third);
        }

        private void beginValidation() {
            CaptchaManagerTest.this
                    .<Int2ObjectMap<Future<?>>>field("beginValidation")
                    .put(player.getObjectId(), punishment);
        }

        @Test
        void banPunishment_shouldTellTheGameMastersWithOneMessage() {
            settings.to("punishment=jail");
            final Player gameMaster = mock(Player.class);
            final ClientPort port = mock(ClientPort.class);
            when(gameMaster.getPort()).thenReturn(port);
            final GmListTable gameMasters = mock(GmListTable.class);
            when(gameMasters.getAllGms(true)).thenReturn(List.of(gameMaster));

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<GmListTable> tables = mockStatic(GmListTable.class)) {
                    tables.when(GmListTable::getInstance).thenReturn(gameMasters);
                    manager.banPunishment(player);
                }
            });

            verify(port).emitShared(any());
            verifyNoMoreInteractions(port);
        }

        @Test
        void answer_shouldEndTheCheck_whenTheCodeMatchesInAnyCase() {
            WorldLoopExtension.runInPass(() -> manager.answer(player, "Ab12"));

            assertThat(pending).isEmpty();
            verify(punishment).cancel(true);
        }

        @ParameterizedTest(name = "[{0}]")
        @NullSource
        @ValueSource(strings = "continue")
        void answer_shouldAskAgain_whenTheCodeIsWrongOrMissing(String code) {
            WorldLoopExtension.runInPass(() -> manager.answer(player, code));

            assertThat(pending).hasSize(1);
            verify(player)
                    .tell(ServerTextShown.builder(ServerText.CAPTCHA_WRONG_CODE)
                            .number(2)
                            .build());
            verify(player).showHtml(any());
        }

        @Test
        void open_shouldCountNoAttempt() {
            WorldLoopExtension.runInPass(() -> manager.open(player));

            assertThat(pending.get(player.getObjectId()).firstWindow).isFalse();
            verify(player, never()).tell(any(ServerTextShown.class));
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T field(String name) {
        try {
            final Field field = CaptchaManager.class.getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(manager);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
