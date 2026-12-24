/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.security.ClientHardware;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class RequestHardWareInfoTest {
    private final GameClient client = mock(GameClient.class);

    @ParameterizedTest(name = "{0}")
    @CsvSource({"00-1A-2B-3C-4D-5E, 1", "001A2B3C4D5E, 1", "Victim CHARACTER BAN 0, 0", "<a>, 0", "'', 0"})
    void run_shouldKeepTheHardware_onlyWhenItsMacAddressIsOneWord(String macAddress, int kept) {
        run(macAddress);

        verify(client, times(kept)).reportHardware(any());
    }

    @Test
    void run_shouldCloseTheConnectionTheUsualWay_whenItsHardwareIsBanned() {
        final ClientPort port = mock(ClientPort.class);
        when(client.port()).thenReturn(port);
        when(client.isPunishedByHardware(PunishmentType.BAN)).thenReturn(true);

        run("001A2B3C4D5E");

        verify(port).emitAndClose(WorldLeft.INSTANCE);
    }

    @Test
    void run_shouldKnowNoName_whenTheClientSendsABlankOne() {
        run("001A2B3C4D5E", " ");

        final ArgumentCaptor<ClientHardware> reported = ArgumentCaptor.forClass(ClientHardware.class);
        verify(client).reportHardware(reported.capture());
        assertThat(reported.getValue())
                .extracting(ClientHardware::cpuName, ClientHardware::vgaName, ClientHardware::vgaDriverVersion)
                .containsOnlyNulls();
    }

    private void run(String macAddress) {
        run(macAddress, "Name");
    }

    private void run(String macAddress, String name) {
        final ByteBuf frame = Unpooled.buffer();
        string(frame, macAddress);
        frame.writeZero(6 * Integer.BYTES + 16);
        string(frame, name);
        frame.writeZero(Integer.BYTES + 1 + 6 * Integer.BYTES + 1 + 2 * Integer.BYTES + Short.BYTES);
        string(frame, name);
        string(frame, name);
        final RequestHardWareInfo packet = new RequestHardWareInfo();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }

    private static void string(ByteBuf frame, String text) {
        frame.writeCharSequence(text, StandardCharsets.UTF_16LE);
        frame.writeShortLE(0);
    }
}
