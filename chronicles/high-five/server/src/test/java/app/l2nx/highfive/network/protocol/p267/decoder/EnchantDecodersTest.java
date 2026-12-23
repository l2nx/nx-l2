/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.enchant.SkillEnchantKind;
import app.l2nx.highfive.enchant.command.EnchantAttribute;
import app.l2nx.highfive.enchant.command.EnchantItem;
import app.l2nx.highfive.enchant.command.EnchantSkill;
import app.l2nx.highfive.enchant.command.PutEnchantItem;
import app.l2nx.highfive.enchant.command.PutEnchantSupport;
import app.l2nx.highfive.enchant.command.RemoveAttribute;
import app.l2nx.highfive.enchant.command.ShowSkillEnchantPrice;
import app.l2nx.highfive.enchant.command.ShowSkillEnchants;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class EnchantDecodersTest {
    @Test
    void enchant_shouldReadTheItem_andKnowWhetherItsClientShowsABar() {
        assertThat(EnchantDecoders.enchant(body("07000000"), null)).isEqualTo(new EnchantItem(7, true, false));
    }

    @Test
    void put_shouldReadTheItem_andTheSupportItemBeforeIt() {
        assertThat(EnchantDecoders.putItem(body("07000000"), null)).isEqualTo(new PutEnchantItem(7));
        assertThat(EnchantDecoders.putSupport(body("0900000007000000"), null)).isEqualTo(new PutEnchantSupport(9, 7));
    }

    @Test
    void attribute_shouldReadTheItem_andNoItemToCloseTheWindow() {
        assertThat(EnchantDecoders.attribute(body("07000000"), null)).isEqualTo(new EnchantAttribute(7, 1));
        assertThat(EnchantDecoders.attribute(body("ffffffff"), null))
                .isEqualTo(new EnchantAttribute(EnchantAttribute.NO_ITEM, 1));
        assertThat(EnchantDecoders.removeAttribute(body("0700000005000000"), null))
                .isEqualTo(new RemoveAttribute(7, (byte) 5));
    }

    @Test
    void skill_shouldReadTheKindFromItsOpcode_andTheLevelInOneNumber() {
        assertThat(EnchantDecoders.enchantSkill(SkillEnchantKind.SAFE).decode(body("5901000066000000"), null))
                .isEqualTo(new EnchantSkill(SkillEnchantKind.SAFE, 345, 102));
        assertThat(EnchantDecoders.skillEnchants(body("5901000025000000"), null))
                .isEqualTo(new ShowSkillEnchants(345, 37));
        assertThat(EnchantDecoders.skillEnchantPrice(body("02000000" + "5901000065000000"), null))
                .isEqualTo(new ShowSkillEnchantPrice(SkillEnchantKind.UNTRAIN, 345, 101));
        assertThat(EnchantDecoders.skillEnchantPrice(body("04000000" + "5901000065000000"), null))
                .isEqualTo(new ShowSkillEnchantPrice(null, 345, 101));
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
