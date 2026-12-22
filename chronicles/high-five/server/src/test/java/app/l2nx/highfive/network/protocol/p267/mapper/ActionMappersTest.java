/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.action.view.OwnTargetSelected;
import app.l2nx.highfive.action.view.TargetCleared;
import app.l2nx.highfive.action.view.TargetSelected;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.world.view.PlaceView;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import org.junit.jupiter.api.Test;

class ActionMappersTest {
    private static final PlaceView PLACE = new Place(1, -2, 3, 4);

    private record Place(int x, int y, int z, int heading) implements PlaceView {
        @Override
        public Integer vehicle() {
            return null;
        }
    }

    @Test
    void cancelled_shouldBeActionFail() {
        assertThat(frames(ActionCancelled.INSTANCE)).containsExactly("1f");
    }

    @Test
    void ownTarget_shouldBeTheColourOfTheNameAndTheHp() {
        assertThat(frames(OwnTargetSelected.builder()
                        .handle(0x10000001)
                        .levelDifference(-9)
                        .hp(150)
                        .maxHp(300)
                        .build()))
                .containsExactly(
                        "b901000010f7ff00000000", "180100001002000000" + "0a0000002c010000" + "0900000096000000");
    }

    @Test
    void target_shouldBeShownToTheViewersWithThePlaceOfThePlayer() {
        assertThat(frames(TargetSelected.builder()
                        .handle(5)
                        .targetHandle(7)
                        .place(PLACE)
                        .build()))
                .containsExactly("230500000007000000" + "01000000feffffff03000000" + "00000000");
    }

    @Test
    void clearedTarget_shouldNameWhoHasNone() {
        assertThat(frames(new TargetCleared(5, PLACE)))
                .containsExactly("2405000000" + "01000000feffffff03000000" + "00000000");
    }

    private static List<String> frames(ViewEvent event) {
        return new P267Mappers(List.of(), List.of(new ActionMappers()))
                .serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT).stream()
                        .map(ActionMappersTest::hex)
                        .toList();
    }

    private static String hex(ByteBuf frame) {
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
