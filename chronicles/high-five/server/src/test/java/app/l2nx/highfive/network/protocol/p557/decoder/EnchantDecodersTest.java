/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.enchant.command.EnchantAttribute;
import app.l2nx.highfive.enchant.command.EnchantItem;
import app.l2nx.highfive.enchant.command.PutEnchantItem;
import app.l2nx.highfive.enchant.command.PutEnchantScroll;
import app.l2nx.highfive.enchant.command.PutEnchantSupport;
import app.l2nx.highfive.enchant.command.RemoveAttribute;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class EnchantDecodersTest {
    @Test
    void enchant_shouldReadTheItem_andKnowThatTheWindowStays() {
        assertThat(EnchantDecoders.enchant(body("07000000"), null)).isEqualTo(new EnchantItem(7, false, true));
    }

    @Test
    void put_shouldReadTheItem_andTheSupportItemBeforeIt() {
        assertThat(EnchantDecoders.putScroll(body("0900000007000000"), null)).isEqualTo(new PutEnchantScroll(9));
        assertThat(EnchantDecoders.putItem(body("07000000"), null)).isEqualTo(new PutEnchantItem(7));
        assertThat(EnchantDecoders.putSupport(body("0900000007000000"), null)).isEqualTo(new PutEnchantSupport(9, 7));
    }

    @Test
    void attribute_shouldReadTheItem_andNoItemToCloseTheWindow() {
        assertThat(EnchantDecoders.attribute(body("070000000300000000000000"), null))
                .isEqualTo(new EnchantAttribute(7, 3));
        assertThat(EnchantDecoders.attribute(body("ffffffff0000000000000000"), null))
                .isEqualTo(new EnchantAttribute(EnchantAttribute.NO_ITEM, 0));
        assertThat(EnchantDecoders.removeAttribute(body("0700000005000000"), null))
                .isEqualTo(new RemoveAttribute(7, (byte) 5));
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
