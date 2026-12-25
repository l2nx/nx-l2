/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.freight.command.SendFreight;
import app.l2nx.highfive.freight.command.ShowSendableFreight;
import app.l2nx.highfive.item.InventorySettings;
import app.l2nx.highfive.warehouse.ItemAmount;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ResourceLock("GameSettings.INVENTORY")
class FreightDecodersTest {
    private final ChangedSetting<InventorySettings> slots =
            ChangedSetting.of(GameSettings.INVENTORY, "slots.dwarf=2", "slots.others=2", "slots.game-master=2");

    @AfterEach
    void restore() {
        slots.close();
    }

    @Test
    void send_shouldReadTheReceiver_andTheItems() {
        assertThat(FreightDecoders.sendable(body("07000000"), null)).isEqualTo(new ShowSendableFreight(7));
        assertThat(FreightDecoders.send(body("07000000" + "01000000" + "08000000" + "0300000000000000"), null))
                .isEqualTo(new SendFreight(7, List.of(new ItemAmount(8, 3))));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "0700000000000000",
                "07000000" + "01000000" + "08000000" + "0000000000000000",
                "07000000" + "ffffff7f" + "08000000" + "0300000000000000"
            })
    void send_shouldRefuseNoItems_noneOfAnItem_andMoreThanItHas(String body) {
        assertThatThrownBy(() -> FreightDecoders.send(body(body), null)).isInstanceOf(PacketDecodeException.class);
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
