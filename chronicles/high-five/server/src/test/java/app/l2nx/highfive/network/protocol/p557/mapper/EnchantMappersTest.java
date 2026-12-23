/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.enchant.view.EnchantEnded;
import app.l2nx.highfive.enchant.view.EnchantEnded.End;
import app.l2nx.highfive.enchant.view.EnchantItemPlaced;
import app.l2nx.highfive.enchant.view.EnchantScrollPlaced;
import app.l2nx.highfive.enchant.view.ScrollWindowShown;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.protocol.game.p557.serverpackets.SChooseInventoryItem;
import app.l2nx.protocol.game.p557.serverpackets.SEnchantResult;
import app.l2nx.protocol.game.p557.serverpackets.SExPutEnchantTargetItemResult;
import app.l2nx.protocol.game.p557.wire.SExPutEnchantScrollItemResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EnchantMappersTest {
    @ParameterizedTest(name = "{0} with {1} crystals")
    @CsvSource({"SUCCEEDED, 0, 4, 0", "DESTROYED, 57, 0, 1", "DESTROYED, 0, 0, 4", "RESET, 0, 0, 3", "RETAINED, 0, 3, 6"
    })
    void ended_shouldNameTheEndByItsNumber(End end, int crystals, int level, int result) {
        final int crystal = crystals == 0 ? 0 : 1_458;

        assertThat(packet(new EnchantEnded(end, crystal, crystals, level)))
                .isEqualTo(SEnchantResult.builder()
                        .result(result)
                        .crystalItemTemplateId(crystal)
                        .crystalCount(crystals)
                        .level(level)
                        .build());
    }

    @Test
    void window_shouldOpenWithTheScroll_andTakeTheItem() {
        assertThat(packet(new ScrollWindowShown(955))).isEqualTo(new SChooseInventoryItem(955));
        assertThat(packet(new EnchantScrollPlaced(9))).isEqualTo(new SExPutEnchantScrollItemResult(9));
        assertThat(packet(new EnchantItemPlaced(7))).isEqualTo(new SExPutEnchantTargetItemResult(7));
        assertThat(packet(new EnchantItemPlaced(0)))
                .isEqualTo(new SExPutEnchantTargetItemResult(SExPutEnchantTargetItemResult.REFUSED));
    }

    private static Object packet(ViewEvent event) {
        return Rows.packet(new EnchantMappers().rows(), event);
    }
}
