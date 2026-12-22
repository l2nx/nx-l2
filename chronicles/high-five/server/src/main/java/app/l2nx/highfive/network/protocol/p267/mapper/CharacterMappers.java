/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;

import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrExtraUserInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.UserInfo;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class CharacterMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(perViewer(OwnStateShown.class, CharacterMappers::ownState));
    }

    /** The event is about the character of the viewer, so its packets still read the character itself. */
    private static Object ownState(OwnStateShown event, GameClient viewer) {
        final Player player = viewer.getPlayer();
        return List.of(new UserInfo(player), new ExBrExtraUserInfo(player));
    }
}
