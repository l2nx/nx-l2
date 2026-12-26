/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.html.DialogActionHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class FollowScriptLinkHandler implements DialogActionHandler<FollowScriptLink> {
    private final Scripts scripts;

    @Override
    public Class<FollowScriptLink> actionType() {
        return FollowScriptLink.class;
    }

    /** A script may answer on a page of no NPC. */
    @Override
    public boolean needsNpc() {
        return false;
    }

    @Override
    public void follow(Player player, Npc npc, FollowScriptLink action, String input) {
        if (!scripts.owns(action.script())) {
            followOld(player, npc, action, input);
        } else if (npc == null) {
            scripts.click(action.script(), action.event(), player);
        } else {
            scripts.click(action.script(), action.event(), player, npc, input);
        }
    }

    /** An old script finds the input in the text of the event. */
    private static void followOld(Player player, Npc npc, FollowScriptLink action, String input) {
        final String event = (input == null) ? action.event() : action.event() + " " + input;
        OldScriptEvents.send(player, action.script(), event, npc);
    }
}
