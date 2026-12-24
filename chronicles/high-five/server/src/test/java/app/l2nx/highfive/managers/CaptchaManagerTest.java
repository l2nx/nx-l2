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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clan.view.CrestShown;
import app.l2nx.highfive.config.custom.CaptchaConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.clan.enums.CrestType;
import app.l2nx.highfive.mechanics.captcha.ImageData;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.BackgroundTasksExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith({WorldLoopExtension.class, BackgroundTasksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock(BackgroundTasksExtension.LOCK)
class CaptchaManagerTest {
    private final Map<Integer, ImageData> current = Map.of(0, new ImageData());
    private final CaptchaManager manager = new CaptchaManager(current);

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
        private final int seconds = CaptchaConfig.VALIDATION_TIME;

        @AfterEach
        void restore() {
            CaptchaConfig.VALIDATION_TIME = seconds;
        }

        /** Whoever does not see the picture cannot answer, and is punished for it. */
        @Test
        void validationTasks_shouldShowThePicture_inEveryClient() {
            CaptchaConfig.VALIDATION_TIME = 60;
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
        private final boolean enabled = CaptchaConfig.ENABLE_CAPTCHA;
        private final int most = CaptchaConfig.KILL_COUNTER;
        private final boolean resets = CaptchaConfig.KILL_COUNTER_RESET;
        private final int resetTime = CaptchaConfig.KILL_COUNTER_RESET_TIME;

        @BeforeEach
        void aMinute() {
            CaptchaConfig.ENABLE_CAPTCHA = true;
            CaptchaConfig.KILL_COUNTER = 100;
            CaptchaConfig.KILL_COUNTER_RESET = true;
            CaptchaConfig.KILL_COUNTER_RESET_TIME = 60_000;
        }

        @AfterEach
        void restore() {
            CaptchaConfig.ENABLE_CAPTCHA = enabled;
            CaptchaConfig.KILL_COUNTER = most;
            CaptchaConfig.KILL_COUNTER_RESET = resets;
            CaptchaConfig.KILL_COUNTER_RESET_TIME = resetTime;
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
        private final int attempts = CaptchaConfig.CAPTCHA_ATTEMPTS;

        @BeforeEach
        void askThePlayer() {
            CaptchaConfig.CAPTCHA_ATTEMPTS = 3;
            final CaptchaManager.PlayerData data = manager.new PlayerData();
            data.captchaText = "aB12";
            pending.put(player.getObjectId(), data);
            CaptchaManagerTest.this
                    .<Int2ObjectMap<Future<?>>>field("beginValidation")
                    .put(player.getObjectId(), punishment);
        }

        @AfterEach
        void restore() {
            CaptchaConfig.CAPTCHA_ATTEMPTS = attempts;
        }

        @Test
        void banPunishment_shouldTellTheGameMastersWithOneMessage() {
            final int former = CaptchaConfig.PUNISHMENT;
            CaptchaConfig.PUNISHMENT = 2;
            final Player gameMaster = mock(Player.class);
            final ClientPort port = mock(ClientPort.class);
            when(gameMaster.getPort()).thenReturn(port);
            final GmListTable gameMasters = mock(GmListTable.class);
            when(gameMasters.getAllGms(true)).thenReturn(List.of(gameMaster));

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<GmListTable> tables = mockStatic(GmListTable.class)) {
                    tables.when(GmListTable::getInstance).thenReturn(gameMasters);
                    manager.banPunishment(player);
                } finally {
                    CaptchaConfig.PUNISHMENT = former;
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
