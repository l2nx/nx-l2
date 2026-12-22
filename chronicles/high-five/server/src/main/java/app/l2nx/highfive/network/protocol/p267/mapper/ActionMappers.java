/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.action.view.ActionsListed;
import app.l2nx.highfive.action.view.OwnTargetSelected;
import app.l2nx.highfive.action.view.TargetCleared;
import app.l2nx.highfive.action.view.TargetSelected;
import app.l2nx.highfive.character.view.CoupleGestureAsked;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExAskCoupleAction;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBasicActionList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TargetUnselected;
import app.l2nx.protocol.game.p267.serverpackets.SActionFail;
import app.l2nx.protocol.game.p267.serverpackets.SMyTargetSelected;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate.Attribute;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ActionMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ActionCancelled.class, _ -> SActionFail.INSTANCE),
                shared(ActionsListed.class, event -> new ExBasicActionList(event.numbers())),
                shared(CoupleGestureAsked.class, event -> new ExAskCoupleAction(event.askerHandle(), event.gesture())),
                shared(OwnTargetSelected.class, ActionMappers::ownTarget),
                shared(TargetSelected.class, app.l2nx.highfive.network.protocol.p267.serverpackets.TargetSelected::new),
                shared(TargetCleared.class, TargetUnselected::new));
    }

    private static Object ownTarget(OwnTargetSelected event) {
        return List.of(
                SMyTargetSelected.builder()
                        .objectId(event.handle())
                        .color(event.levelDifference())
                        .build(),
                new SStatusUpdate(
                        event.handle(),
                        List.of(
                                new Attribute(SStatusUpdate.MAX_HP, event.maxHp()),
                                new Attribute(SStatusUpdate.CUR_HP, event.hp()))));
    }
}
