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
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminHelpTest {
    private final Player admin = mock(Player.class);

    @Test
    void commands_shouldLeaveTheDescriptionOut_whenThereIsNone() {
        assertThat(commands(
                        "admin_commands page=0",
                        new AccessRight("admin_kick", null, false, 100),
                        new AccessRight("admin_ban", "Bans.", false, 100)))
                .contains("//kick", "//ban", "Bans.")
                .doesNotContain("null");
    }

    @Test
    void commands_shouldBeginWithTheFirstPage() {
        final AccessRight[] rights = IntStream.rangeClosed(1, 6)
                .mapToObj(i -> new AccessRight("admin_command" + i, "Does it.", false, 100))
                .toArray(AccessRight[]::new);

        assertThat(commands("admin_commands", rights))
                .contains("//command1", "//command5")
                .doesNotContain("//command6");
    }

    private String commands(String command, AccessRight... known) {
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(any(), anyString())).thenReturn("<html>%pages%%list%</html>");
        final AdminData rights = mock(AdminData.class);
        when(rights.getAdminCommandAccessRights()).thenReturn(List.of(known));

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<HtmCache> cache = mockStatic(HtmCache.class);
                    MockedStatic<AdminData> data = mockStatic(AdminData.class)) {
                cache.when(HtmCache::getInstance).thenReturn(pages);
                data.when(AdminData::getInstance).thenReturn(rights);
                new AdminHelp().onCommand(command, admin);
            }
        });

        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(admin).showHtml(page.capture());
        return page.getValue().getHtml();
    }
}
