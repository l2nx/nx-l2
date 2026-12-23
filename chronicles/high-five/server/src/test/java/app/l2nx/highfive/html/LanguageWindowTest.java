/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ResourceLock("MultilingualSupportConfig")
class LanguageWindowTest {
    private final boolean command = MultilingualSupportConfig.MULTILANG_VOICED_ALLOW;
    private final Map<String, List<String>> allowed = MultilingualSupportConfig.MULTILANG_ALLOWED;
    private final Map<String, String> names = MultilingualSupportConfig.MULTILANG_NAMES;
    private final Player player = mock(Player.class);

    @BeforeEach
    void setUp() {
        MultilingualSupportConfig.MULTILANG_VOICED_ALLOW = true;
        MultilingualSupportConfig.MULTILANG_ALLOWED = Map.of("p267", List.of("en"), "p557", List.of("ru", "en"));
        MultilingualSupportConfig.MULTILANG_NAMES = Map.of("ru", "русский", "en", "English");
        playOn("p557");
    }

    @AfterEach
    void tearDown() {
        MultilingualSupportConfig.MULTILANG_VOICED_ALLOW = command;
        MultilingualSupportConfig.MULTILANG_ALLOWED = allowed;
        MultilingualSupportConfig.MULTILANG_NAMES = names;
    }

    @Nested
    class Offer {
        @Test
        void offer_shouldAskAndKeepTheDefault_soThatItIsNotAskedAgain() {
            final HtmCache cache = mock(HtmCache.class);
            when(cache.getHtm(any(), anyString())).thenReturn("%list%");
            try (MockedStatic<HtmCache> pages = mockStatic(HtmCache.class)) {
                pages.when(HtmCache::getInstance).thenReturn(cache);

                assertThat(LanguageWindow.offer(player)).isTrue();
            }

            verify(player).setLang("en");
            final ArgumentCaptor<HtmlDialog> window = ArgumentCaptor.captor();
            verify(player).showHtml(window.capture());
            assertThat(window.getValue().getHtml())
                    .contains("voice .lang ru", "RU русский", "voice .lang en", "EN English");
            assertThat(window.getValue().getScope())
                    .as("a window of its own, the tutorial has another")
                    .isNotEqualTo(HtmlDialog.tutorial("").getScope());
        }

        @Test
        void offer_shouldNotAsk_whenThePlayerHasChosen_evenALanguageTheServerNoLongerHas() {
            when(player.getLang()).thenReturn("el");

            assertNotAsked();
        }

        @Test
        void offer_shouldNotAsk_whenThereIsNothingToChooseFrom() {
            playOn("p267");

            assertNotAsked();
        }

        @Test
        void offer_shouldNotAsk_whenTheCommandOfTheButtonsIsOff() {
            MultilingualSupportConfig.MULTILANG_VOICED_ALLOW = false;

            assertNotAsked();
        }

        private void assertNotAsked() {
            assertThat(LanguageWindow.offer(player)).isFalse();
            verify(player, never()).setLang(anyString());
            verify(player, never()).showHtml(any());
        }
    }

    @Nested
    class Names {
        @Test
        void load_shouldKnowWhatEachAllowedLanguageCallsItself() {
            final String defaultLanguage = MultilingualSupportConfig.MULTILANG_DEFAULT;
            try {
                MultilingualSupportConfig.load();

                assertThat(MultilingualSupportConfig.MULTILANG_NAMES)
                        .containsExactlyInAnyOrderEntriesOf(
                                Map.of("ru", "русский", "en", "English", "uk", "українська", "es", "español"));
            } finally {
                MultilingualSupportConfig.MULTILANG_DEFAULT = defaultLanguage;
            }
        }
    }

    @Nested
    class Language {
        @ParameterizedTest(name = "{1} chosen, {2} read on {0}")
        @CsvSource({"p557, ru, ru", "p267, ru, en", "p557, el, en", "p557, , en"})
        void language_shouldBeTheDefault_whenTheProtocolDoesNotHaveTheChosenOne(
                String protocol, String chosen, String expected) {
            when(player.getLang()).thenReturn(chosen);

            assertThat(playOn(protocol).language()).isEqualTo(expected);
        }
    }

    private GameClient playOn(String protocol) {
        final GameProtocolAdapter adapter = mock(GameProtocolAdapter.class);
        when(adapter.id()).thenReturn(protocol);
        final GameConnection connection = mock(GameConnection.class);
        when(connection.adapter()).thenReturn(adapter);
        when(connection.channel()).thenReturn(new EmbeddedChannel());
        final GameClient client = new GameClient(connection);
        client.setPlayer(player);
        when(player.getClient()).thenReturn(client);
        return client;
    }
}
