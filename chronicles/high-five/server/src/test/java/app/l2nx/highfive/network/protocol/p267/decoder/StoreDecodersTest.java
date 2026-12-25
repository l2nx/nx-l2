/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.item.InventorySettings;
import app.l2nx.highfive.trade.command.OpenBuyStore;
import app.l2nx.highfive.trade.command.OpenSellStore;
import app.l2nx.highfive.trade.command.WriteSign;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ResourceLock("GameSettings.INVENTORY")
class StoreDecodersTest {
    private static final String SEPARATELY = "00000000";
    private static final String ONE_ROW = "01000000";
    private static final String ARROW = "48070000";
    private static final String FOUR = "0400000000000000";
    private static final String UNKNOWN = "00000000";

    private final ChangedSetting<InventorySettings> slots =
            ChangedSetting.of(GameSettings.INVENTORY, "slots.dwarf=3", "slots.others=3", "slots.game-master=3");

    @AfterEach
    void restoreConfig() {
        slots.close();
    }

    @Test
    void list_shouldBeReadRowByRow() {
        assertThat(StoreDecoders.openSelling(body("01000000" + ONE_ROW + ARROW + FOUR + FOUR), null))
                .isEqualTo(new OpenSellStore(true, List.of(new OpenSellStore.Row(1_864, 4, 4))));
        assertThat(StoreDecoders.openBuying(body(ONE_ROW + ARROW + UNKNOWN + FOUR + FOUR + UNKNOWN.repeat(4)), null))
                .isEqualTo(new OpenBuyStore(List.of(new OpenBuyStore.Row(1_864, 4, 4))));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "a price below 0, 01000000, 48070000, 0400000000000000, ffffffffffffffff",
        "nothing of an item, 01000000, 48070000, 0000000000000000, 0400000000000000",
        "no item, 01000000, 00000000, 0400000000000000, 0400000000000000",
        "fewer rows than it says, 02000000, 48070000, 0400000000000000, 0400000000000000",
        "more rows than a packet may have, 04000000, 48070000, 0400000000000000, 0400000000000000",
        "fewer rows than none, ffffffff, 48070000, 0400000000000000, 0400000000000000"
    })
    void list_shouldBeRefused_whenItIsMalformed(String name, String size, String item, String count, String price) {
        final ByteBuf selling = body(SEPARATELY + size + item + count + price);
        final ByteBuf buying = body(size + item + UNKNOWN + count + price + UNKNOWN.repeat(4));

        assertThatThrownBy(() -> StoreDecoders.openSelling(selling, null)).isInstanceOf(PacketDecodeException.class);
        assertThatThrownBy(() -> StoreDecoders.openBuying(buying, null)).isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void sign_shouldBeReadUpToTheLengthTheClientAllows() {
        assertThat(StoreDecoders.signOfPackage(body("6100".repeat(29) + "0000"), null))
                .isEqualTo(new WriteSign(PrivateStoreType.PACKAGE_SELL, "a".repeat(29)));
        assertThat(StoreDecoders.signOfBuying(body("0000"), null)).isEqualTo(new WriteSign(PrivateStoreType.BUY, null));
        assertThatThrownBy(() -> StoreDecoders.signOfSelling(body("6100".repeat(30) + "0000"), null))
                .isInstanceOf(PacketDecodeException.class);
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
