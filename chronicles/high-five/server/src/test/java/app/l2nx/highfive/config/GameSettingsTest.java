/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.MovedSettings;
import app.l2nx.boot.settings.MovedSettings.Moved;
import app.l2nx.boot.settings.Setting;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

class GameSettingsTest {
    @Nested
    class Defaults {
        static Stream<Setting<?>> settings() {
            return Stream.of(GameSettings.RELOADABLE, GameSettings.OF_THE_START).flatMap(List::stream);
        }

        /** Whoever never touched the old file gets the server they had. */
        @ParameterizedTest
        @MethodSource("settings")
        void defaults_shouldBeWhatTheOldFilesHeld(Setting<?> setting) {
            final Map<String, String> shipped = ofTheOldFiles().stream()
                    .filter(moved -> moved.name().startsWith(setting.prefix() + "."))
                    .collect(Collectors.toMap(Moved::name, Moved::now));
            assertThat(shipped).isNotEmpty();

            final Object actual = new Binder(new MapConfigurationPropertySource(shipped))
                    .bind(setting.prefix(), setting.get().getClass())
                    .get();

            assertThat(actual)
                    .usingRecursiveComparison()
                    .withEqualsForType((one, other) -> one.pattern().equals(other.pattern()), Pattern.class)
                    .isEqualTo(setting.get());
        }

        private static List<Moved> ofTheOldFiles() {
            return MovedSettings.read(GameSettings.class.getClassLoader(), GameSettings.MOVED)
                    .all();
        }
    }

    @Nested
    @ResourceLock("packet log")
    class PacketsInTheLog {
        @AfterEach
        void forget() {
            ReflectionTestUtils.setField(PacketLog.class, "switched", null);
        }

        @Test
        void packetLog_shouldFollowTheSettings_untilAGameMasterSwitchesIt() {
            assertThat(PacketLog.showsUnknown()).isTrue();
            assertThat(PacketLog.showsServer("ShortCutInit")).isFalse();

            PacketLog.turn(true);
            assertThat(PacketLog.showsServer("ShortCutInit")).isTrue();
            assertThat(PacketLog.showsServer("UserInfo"))
                    .as("left out by its name")
                    .isFalse();

            PacketLog.turn(false);
            assertThat(PacketLog.showsUnknown()).isFalse();
        }
    }
}
