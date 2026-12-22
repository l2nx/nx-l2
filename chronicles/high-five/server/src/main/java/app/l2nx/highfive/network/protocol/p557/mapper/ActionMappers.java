/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.action.view.ActionsListed;
import app.l2nx.highfive.action.view.OwnTargetSelected;
import app.l2nx.highfive.action.view.TargetCleared;
import app.l2nx.highfive.action.view.TargetSelected;
import app.l2nx.highfive.character.view.CoupleGestureAsked;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.serverpackets.SActionFail;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate.Attribute;
import app.l2nx.protocol.game.p557.wire.SExAskCoupleAction;
import app.l2nx.protocol.game.p557.wire.SExBasicActionList;
import app.l2nx.protocol.game.p557.wire.SMyTargetSelected;
import app.l2nx.protocol.game.p557.wire.STargetSelected;
import app.l2nx.protocol.game.p557.wire.STargetUnselected;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ActionMappers implements P557Table {
    private static final SActionFail NO_CAST = new SActionFail(0);

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ActionsListed.class, event -> new SExBasicActionList(event.numbers())),
                shared(CoupleGestureAsked.class, event -> new SExAskCoupleAction(event.gesture(), event.askerHandle())),
                shared(ActionCancelled.class, _ -> NO_CAST),
                shared(OwnTargetSelected.class, ActionMappers::ownTarget),
                shared(
                        TargetSelected.class,
                        event -> STargetSelected.builder()
                                .objectId(event.handle())
                                .targetObjectId(event.targetHandle())
                                .x(event.place().x())
                                .y(event.place().y())
                                .z(event.place().z())
                                .build()),
                shared(
                        TargetCleared.class,
                        event -> STargetUnselected.builder()
                                .objectId(event.handle())
                                .x(event.place().x())
                                .y(event.place().y())
                                .z(event.place().z())
                                .build()));
    }

    private static Object ownTarget(OwnTargetSelected event) {
        return List.of(
                new SMyTargetSelected(event.handle(), event.levelDifference()),
                SStatusUpdate.builder()
                        .objectId(event.handle())
                        .attributes(List.of(
                                new Attribute(SStatusUpdate.MAX_HP, event.maxHp()),
                                new Attribute(SStatusUpdate.CUR_HP, event.hp())))
                        .build());
    }
}
