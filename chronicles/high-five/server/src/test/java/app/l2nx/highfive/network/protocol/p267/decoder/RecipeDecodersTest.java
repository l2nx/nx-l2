/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.command.CraftItem;
import app.l2nx.highfive.recipe.command.OpenWorkshop;
import app.l2nx.highfive.recipe.command.OrderCraft;
import app.l2nx.highfive.recipe.command.ShowWorkshop;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecipeDecodersTest {
    @Test
    void craft_shouldBeOnePieceForAClick() {
        assertThat(RecipeDecoders.craft(Unpooled.buffer().writeIntLE(9), null)).isEqualTo(new CraftItem(9, false));
        assertThat(RecipeDecoders.order(
                        Unpooled.buffer().writeIntLE(7).writeIntLE(9).writeLongLE(500), null))
                .isEqualTo(new OrderCraft(7, new WorkshopOffer(9, 500), false));
    }

    @Test
    void show_shouldNameNobody() {
        assertThat(RecipeDecoders.show(Unpooled.EMPTY_BUFFER, null))
                .isEqualTo(new ShowWorkshop(ShowWorkshop.THE_SELECTED));
    }

    @Test
    void open_shouldReadEveryOffer_andFailOnANegativePrice() {
        assertThat(RecipeDecoders.open(
                        Unpooled.buffer().writeIntLE(1).writeIntLE(9).writeLongLE(500), null))
                .isEqualTo(new OpenWorkshop(List.of(new WorkshopOffer(9, 500))));
        assertThatThrownBy(() -> RecipeDecoders.open(
                        Unpooled.buffer().writeIntLE(1).writeIntLE(9).writeLongLE(-1), null))
                .isInstanceOf(PacketDecodeException.class);
    }
}
