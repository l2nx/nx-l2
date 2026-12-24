/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.admin.view.PacketForged;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.replication.Replication;
import java.util.HexFormat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

class AdminPForgeTest {
    private final Player player = mock(Player.class);
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final MockedStatic<AdminHtml> menu = mockStatic(AdminHtml.class);
    private final MockedStatic<Replication> around = mockStatic(Replication.class);

    @BeforeEach
    void aGameMasterOf557() {
        final GameClient client = mock(GameClient.class);
        when(client.protocol()).thenReturn("p557");
        when(player.getClient()).thenReturn(client);
        when(player.getObjectId()).thenReturn(7);
        final HtmCache cache = mock(HtmCache.class);
        when(cache.getHtm(any(), anyString())).thenReturn("%opcodes% %format% %send_bypass%");
        pages.when(HtmCache::getInstance).thenReturn(cache);
    }

    @AfterEach
    void closeStatics() {
        around.close();
        menu.close();
        pages.close();
    }

    private static void assertForged(PacketForged packet, String bytes) {
        assertThat(packet.protocol()).isEqualTo("p557");
        assertThat(HexFormat.of().formatHex(packet.body())).isEqualTo(bytes);
    }

    @Test
    void send_shouldTellTheGameMasterWhatItPutTogether() {
        assertThat(new AdminPForge().onCommand("admin_forge_send sc 0xFE;0x42 ds $oid $ttitle", player))
                .isTrue();

        final ArgumentCaptor<PacketForged> packet = ArgumentCaptor.forClass(PacketForged.class);
        verify(player).tell(packet.capture());
        assertForged(packet.getValue(), "fe4200" + "07000000" + "0000");
    }

    @Test
    void send_shouldTellEverybodyAround_whenItIsABroadcast() {
        new AdminPForge().onCommand("admin_forge_send sb 0x12", player);

        final ArgumentCaptor<PacketForged> packet = ArgumentCaptor.forClass(PacketForged.class);
        around.verify(() -> Replication.emit(eq(player), packet.capture()));
        assertForged(packet.getValue(), "12");
        verify(player, never()).tell(any(ViewEvent.class));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "admin_forge_send",
                "admin_forge_send sc",
                "admin_forge_send cs 0x12",
                "admin_forge_send sc 0x123",
                "admin_forge_send sc 1;2;3;4",
                "admin_forge_send sb ;",
                "admin_forge_send sc 0x12 d $tname",
                "admin_forge_send sc 0x12 dd 1",
                "admin_forge_send sc 0x12 z 1",
                "admin_forge_values",
                "admin_forge_values ; d"
            })
    void command_shouldSayWhatIsWrong_andSendNothing(String command) {
        assertThat(new AdminPForge().onCommand(command, player)).isFalse();

        verify(player).sendSysMessage(anyString());
        verify(player, never()).tell(any(ViewEvent.class));
    }

    @Test
    void values_shouldAskForEachFieldOfTheFormat() {
        assertThat(new AdminPForge().onCommand("admin_forge_values 0xFE 0x42  ; ds", player))
                .isTrue();

        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(player).showHtml(page.capture());
        assertThat(page.getValue().shown().html()).contains("0xFE;0x42 ds $v0 $v1");
    }
}
