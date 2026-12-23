/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.view.CraftShown;
import app.l2nx.highfive.recipe.view.RecipeBookShown;
import app.l2nx.highfive.recipe.view.WorkshopCraftShown;
import app.l2nx.highfive.recipe.view.WorkshopEditorShown;
import app.l2nx.highfive.recipe.view.WorkshopShown;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;

/** The layouts, field by field. */
class RecipeMappersTest {
    private static final List<WorkshopOffer> OFFERS = List.of(new WorkshopOffer(9, 500));

    @ParameterizedTest
    @MethodSource("layouts")
    void event_shouldBeWritten(ViewEvent event, String expected) {
        assertThat(hex(event)).isEqualTo(expected);
    }

    static Stream<Arguments> layouts() {
        return Stream.of(
                argumentSet(
                        "book",
                        new RecipeBookShown(true, 300, List.of(9, 4)),
                        "dc" + "00000000" + "2c010000" + "02000000" + "09000000" + "01000000" + "04000000"
                                + "02000000"),
                argumentSet(
                        "craft",
                        new CraftShown(9, false, 100, 300, true),
                        "dd" + "09000000" + "01000000" + "64000000" + "2c010000" + "01000000"),
                argumentSet(
                        "editor",
                        new WorkshopEditorShown(7, 1_000, true, List.of(9), OFFERS),
                        "de" + "07000000" + "e8030000" + "00000000" + "01000000" + "09000000" + "01000000" + "01000000"
                                + "09000000" + "00000000" + "f401000000000000"),
                argumentSet(
                        "workshop",
                        new WorkshopShown(7, 100, 300, 1_000, OFFERS),
                        "df" + "07000000" + "64000000" + "2c010000" + "e803000000000000" + "01000000" + "09000000"
                                + "00000000" + "f401000000000000"),
                argumentSet(
                        "craft of a workshop",
                        new WorkshopCraftShown(7, new WorkshopOffer(9, 500), 100, 300),
                        "e0" + "07000000" + "09000000" + "64000000" + "2c010000" + "ffffffff"));
    }

    private static String hex(ViewEvent event) {
        final P267Mappers mappers = new P267Mappers(List.of(), List.of(new RecipeMappers()));
        final ByteBuf frame = mappers.serialize(event, Mockito.mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
