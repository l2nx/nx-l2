/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.augmentation.command.ApplyAugmentation;
import app.l2nx.highfive.augmentation.command.PlaceGemstones;
import app.l2nx.highfive.augmentation.command.PlaceItemForRemoval;
import app.l2nx.highfive.augmentation.command.PlaceItemToAugment;
import app.l2nx.highfive.augmentation.command.PlaceLifeStone;
import app.l2nx.highfive.augmentation.command.RemoveAugmentation;
import app.l2nx.highfive.augmentation.command.RollAugmentation;
import app.l2nx.highfive.warehouse.ItemAmount;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class AugmentationDecodersTest {
    @Test
    void place_shouldReadTheItemFirst() {
        assertThat(AugmentationDecoders.placeItem(body("07000000"), null)).isEqualTo(new PlaceItemToAugment(7));
        assertThat(AugmentationDecoders.placeStone(body("07000000" + "08000000"), null))
                .isEqualTo(new PlaceLifeStone(7, 8));
        assertThat(AugmentationDecoders.placeGemstones(
                        body("07000000" + "08000000" + "09000000" + "1900000000000000"), null))
                .isEqualTo(new PlaceGemstones(7, 8, new ItemAmount(9, 25)));
        assertThat(AugmentationDecoders.placeForRemoval(body("07000000"), null)).isEqualTo(new PlaceItemForRemoval(7));
        assertThat(AugmentationDecoders.remove(body("07000000"), null)).isEqualTo(new RemoveAugmentation(7));
    }

    @Test
    void roll_shouldReadWhatItsClientPaysWith() {
        assertThat(AugmentationDecoders.roll(body("07000000" + "08000000" + "00"), null))
                .isEqualTo(new RollAugmentation(7, 8, null));
        assertThat(AugmentationDecoders.apply(body("07000000" + "01000000" + "02000000" + "00000000"), null))
                .isEqualTo(new ApplyAugmentation(7, 1, 2));
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
