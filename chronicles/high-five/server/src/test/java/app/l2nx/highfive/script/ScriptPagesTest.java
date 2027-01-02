/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

class ScriptPagesTest {
    private static final Map<String, String> VALUES = Map.of(
            "clan1", "%clan2%",
            "clan2", "Wolves",
            "tag", "<a> & &lt;",
            "forged", "<a action=\"bypass Script Hall give\">",
            "playername", "Somebody",
            "objectId", "1");

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "%clan2%, Wolves",
        "%clan1% and %clan2%, %clan2% and Wolves",
        "%tag%, &lt;a&gt; &amp; &amp;lt;",
        "%forged%, &lt;a action='bypass Script Hall give'&gt;",
        "%playername% at %objectId%, Me at 77",
        "%nobodys% 50%, %nobodys% 50%"
    })
    void open_shouldFillTheValuesInAsText(String written, String expected) {
        assertThat(shown(written, Map.of())).isEqualTo("<html><body>" + expected + "</body></html>");
    }

    @Test
    void open_shouldKeepTheTagsOfTheMarkup_andFillNothingInIt() {
        final Map<String, String> markup = Map.of("row", "<a action=\"bypass Script Hall take\">%clan2%</a>");

        assertThat(shown("%row% %forged%", markup))
                .isEqualTo("<html><body><a action=\"bypass Script Hall take\">%clan2%</a>"
                        + " &lt;a action='bypass Script Hall give'&gt;</body></html>");
    }

    @Test
    void all_shouldBeThePagesOfTheFolderOfTheScript() {
        final HtmCache cache = mock(HtmCache.class);
        when(cache.pagesIn("data/scripts/hall")).thenReturn(Set.of("page.htm", "other.htm"));
        try (MockedStatic<HtmCache> caches = mockStatic(HtmCache.class)) {
            caches.when(HtmCache::getInstance).thenReturn(cache);

            assertThat(new ScriptPages("hall").all()).containsExactlyInAnyOrder("page.htm", "other.htm");
        }
    }

    private static String shown(String written, Map<String, String> markup) {
        final Player player = mock(Player.class);
        when(player.getName()).thenReturn("Me");
        final HtmCache cache = mock(HtmCache.class);
        when(cache.getHtm(any(), eq("data/scripts/hall/page.htm")))
                .thenReturn("<html><body>" + written + "</body></html>");
        try (MockedStatic<HtmCache> caches = mockStatic(HtmCache.class)) {
            caches.when(HtmCache::getInstance).thenReturn(cache);

            new ScriptPages("hall").open(player, 77, "page.htm", VALUES, markup);
        }

        final ArgumentCaptor<HtmlDialog> shown = ArgumentCaptor.captor();
        verify(player).showHtml(shown.capture());
        return shown.getValue().getHtml();
    }
}
