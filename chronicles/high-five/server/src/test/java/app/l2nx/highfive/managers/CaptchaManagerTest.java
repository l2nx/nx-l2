/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.config.custom.CaptchaConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.mechanics.captcha.ImageData;
import app.l2nx.highfive.partition.BackgroundTasksExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.lang.reflect.Field;
import java.time.Duration;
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
        void answer_shouldEndTheCheck_whenTheCodeMatchesInAnyCase() {
            WorldLoopExtension.runInPass(() -> manager.answer(player, "Ab12"));

            assertThat(pending).isEmpty();
            verify(punishment).cancel(true);
        }

        @ParameterizedTest(name = "[{0}]")
        @NullSource
        @ValueSource(strings = "continue")
        void answer_shouldAskAgain_whenTheCodeIsWrongOrMissing(String code) {
            final ClientPort port = mock(ClientPort.class);
            when(player.getPort()).thenReturn(port);

            WorldLoopExtension.runInPass(() -> manager.answer(player, code));

            assertThat(pending).hasSize(1);
            verify(player).sendMessage("Incorrect code. You have 2 more attempt(s) left.");
            verify(port).emit(any(HtmlDialogShown.class));
        }

        @Test
        void open_shouldCountNoAttempt() {
            WorldLoopExtension.runInPass(() -> manager.open(player));

            assertThat(pending.get(player.getObjectId()).firstWindow).isFalse();
            verify(player, never()).sendMessage(anyString());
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
