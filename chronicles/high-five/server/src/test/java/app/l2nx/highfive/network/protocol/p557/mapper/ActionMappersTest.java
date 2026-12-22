/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.action.view.OwnTargetSelected;
import app.l2nx.highfive.action.view.TargetCleared;
import app.l2nx.highfive.action.view.TargetSelected;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.protocol.game.p557.serverpackets.SActionFail;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate.Attribute;
import app.l2nx.protocol.game.p557.wire.SMyTargetSelected;
import app.l2nx.protocol.game.p557.wire.STargetSelected;
import app.l2nx.protocol.game.p557.wire.STargetUnselected;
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

    private static Object packet(ViewEvent event) {
        return Rows.packet(new ActionMappers().rows(), event);
    }

    @Test
    void cancelled_shouldBeActionFailWithoutACast() {
        assertThat(packet(ActionCancelled.INSTANCE)).isEqualTo(new SActionFail(0));
    }

    @Test
    void ownTarget_shouldBeTheColourOfTheNameAndTheHp() {
        assertThat(packet(OwnTargetSelected.builder()
                        .handle(7)
                        .levelDifference(-9)
                        .hp(150)
                        .maxHp(300)
                        .build()))
                .isEqualTo(List.of(
                        new SMyTargetSelected(7, -9),
                        SStatusUpdate.builder()
                                .objectId(7)
                                .attributes(List.of(
                                        new Attribute(SStatusUpdate.MAX_HP, 300),
                                        new Attribute(SStatusUpdate.CUR_HP, 150)))
                                .build()));
    }

    @Test
    void target_shouldBeShownToTheViewersWithThePlaceOfThePlayer() {
        assertThat(packet(TargetSelected.builder()
                        .handle(5)
                        .targetHandle(7)
                        .place(PLACE)
                        .build()))
                .isEqualTo(STargetSelected.builder()
                        .objectId(5)
                        .targetObjectId(7)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .build());
    }

    @Test
    void clearedTarget_shouldNameWhoHasNone() {
        assertThat(packet(new TargetCleared(5, PLACE)))
                .isEqualTo(
                        STargetUnselected.builder().objectId(5).x(1).y(-2).z(3).build());
    }
}
