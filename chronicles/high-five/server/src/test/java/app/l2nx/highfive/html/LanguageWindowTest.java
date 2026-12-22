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

@ResourceLock("MultilingualSupportConfig")
class LanguageWindowTest {
    private final boolean enabled = MultilingualSupportConfig.MULTILANG_ENABLE;
    private final boolean command = MultilingualSupportConfig.MULTILANG_VOICED_ALLOW;
    private final List<String> allowed = MultilingualSupportConfig.MULTILANG_ALLOWED;
    private final Player player = mock(Player.class);

    @BeforeEach
    void setUp() {
        MultilingualSupportConfig.MULTILANG_ENABLE = true;
        MultilingualSupportConfig.MULTILANG_VOICED_ALLOW = true;
        MultilingualSupportConfig.MULTILANG_ALLOWED = List.of("ru", "en");
    }

    @AfterEach
    void tearDown() {
        MultilingualSupportConfig.MULTILANG_ENABLE = enabled;
        MultilingualSupportConfig.MULTILANG_VOICED_ALLOW = command;
        MultilingualSupportConfig.MULTILANG_ALLOWED = allowed;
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
            MultilingualSupportConfig.MULTILANG_ALLOWED = List.of("en");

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
    class LanguageOf {
        @ParameterizedTest(name = "{0} reads {1}")
        @CsvSource({"ru, ru", "el, en", ", en"})
        void languageOf_shouldBeTheDefault_whenTheServerDoesNotHaveTheChosenOne(String chosen, String expected) {
            assertThat(MultilingualSupportConfig.languageOf(chosen)).isEqualTo(expected);
        }
    }
}
