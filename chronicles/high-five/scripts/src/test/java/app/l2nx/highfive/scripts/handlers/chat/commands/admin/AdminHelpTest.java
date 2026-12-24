/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.data.holders.AccessRight;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminHelpTest {
    @Test
    void commands_shouldLeaveTheDescriptionOut_whenThereIsNone() {
        final Player admin = mock(Player.class);
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(any(), anyString())).thenReturn("<html>%pages%%list%</html>");
        final AdminData rights = mock(AdminData.class);
        when(rights.getAdminCommandAccessRights())
                .thenReturn(List.of(
                        new AccessRight("admin_kick", null, false, 100),
                        new AccessRight("admin_ban", "Bans.", false, 100)));

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<HtmCache> cache = mockStatic(HtmCache.class);
                    MockedStatic<AdminData> data = mockStatic(AdminData.class)) {
                cache.when(HtmCache::getInstance).thenReturn(pages);
                data.when(AdminData::getInstance).thenReturn(rights);
                new AdminHelp().onCommand("admin_commands page=0", admin);
            }
        });

        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(admin).showHtml(page.capture());
        assertThat(page.getValue().getHtml())
                .contains("//kick", "//ban", "Bans.")
                .doesNotContain("null");
    }
}
