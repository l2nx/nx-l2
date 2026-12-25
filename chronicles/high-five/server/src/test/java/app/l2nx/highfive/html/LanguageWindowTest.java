/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.boot.settings.Setting;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.LanguageSettings.Offered;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ResourceLock("GameSettings.LANGUAGES")
class LanguageWindowTest {
    private static final Offered ONE_OR_TWO =
            new Offered(List.of(Language.of("en")), List.of(Language.of("ru"), Language.of("en")));

    private final ChangedSetting<LanguageSettings> languages =
            ChangedSetting.of(GameSettings.LANGUAGES, new LanguageSettings(ONE_OR_TWO, "en", true));
    private final Player player = mock(Player.class);

    @BeforeEach
    void setUp() {
        playOn("p557");
    }

    @AfterEach
    void tearDown() {
        languages.close();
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
            languages.to(new LanguageSettings(ONE_OR_TWO, "en", false));

            assertNotAsked();
        }

        private void assertNotAsked() {
            assertThat(LanguageWindow.offer(player)).isFalse();
            verify(player, never()).setLang(anyString());
            verify(player, never()).showHtml(any());
        }
    }

    @Nested
    class Settings {
        @Test
        void default_shouldOfferAllFour_byWhatTheyCallThemselves() {
            assertThat(Setting.of(LanguageSettings.class).get().offered().p267())
                    .extracting(Language::name)
                    .containsExactly("русский", "English", "українська", "español");
        }

        @Test
        void settings_shouldRefuseAFallbackThatAProtocolDoesNotOffer() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new LanguageSettings(ONE_OR_TWO, "ru", true))
                    .withMessageContaining("ru");
        }
    }

    @Nested
    class Read {
        @ParameterizedTest(name = "{1} chosen, {2} read on {0}")
        @CsvSource({"p557, ru, ru", "p267, ru, en", "p557, el, en", "p557, , en"})
        void language_shouldBeTheDefault_whenTheProtocolDoesNotHaveTheChosenOne(
                String protocol, String chosen, String expected) {
            when(player.getLang()).thenReturn(chosen);

            assertThat(playOn(protocol).language()).isEqualTo(expected);
        }
    }

    @Test
    void language_shouldBeTheFallback_beforeTheClientHasNamedItsProtocol() {
        final GameConnection connection = mock(GameConnection.class);
        when(connection.channel()).thenReturn(new EmbeddedChannel());

        assertThat(new GameClient(connection).language()).isEqualTo("en");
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
