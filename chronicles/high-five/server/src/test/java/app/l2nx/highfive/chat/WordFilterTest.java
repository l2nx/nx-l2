/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.ServerConfig;
import java.util.List;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ResourceLock("ServerConfig")
@ResourceLock("GameSettings.CHAT")
class WordFilterTest {
    @ParameterizedTest(name = "on: {0}, by {1}")
    @CsvSource({"true, ^_^, a ^_^ b", "true, $1, a $1 b", "false, ^_^, a BadWord b"})
    void filtered_shouldPutTheReplacementThereAsItIsWritten(boolean enabled, String replacement, String expected) {
        final List<String> words = ServerConfig.FILTER_LIST;
        ServerConfig.FILTER_LIST = List.of("badword");
        try (ChangedSetting<?> _ = ChangedSetting.of(
                GameSettings.CHAT, "word-filter.enabled=" + enabled, "word-filter.replacement=" + replacement)) {
            assertThat(WordFilter.filtered("a BadWord b")).isEqualTo(expected);
        } finally {
            ServerConfig.FILTER_LIST = words;
        }
    }
}
