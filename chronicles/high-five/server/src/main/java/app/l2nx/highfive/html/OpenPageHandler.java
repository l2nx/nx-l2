/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.OpenPage;
import org.springframework.stereotype.Component;

@Component
class OpenPageHandler implements DialogActionHandler<OpenPage> {
    @Override
    public Class<OpenPage> actionType() {
        return OpenPage.class;
    }

    @Override
    public boolean needsNpc() {
        return false;
    }

    @Override
    public void follow(Player player, Npc npc, OpenPage action, String input) {
        final int npcHandle = (npc == null) ? 0 : npc.getObjectId();
        final HtmlDialog dialog = new HtmlDialog(npcHandle);
        dialog.setFile(player, "data/html/" + action.path());
        dialog.replace("%objectId%", npcHandle);
        DialogWindows.show(player, dialog);
    }
}
