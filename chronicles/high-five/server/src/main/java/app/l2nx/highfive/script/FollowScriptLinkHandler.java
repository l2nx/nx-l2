/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.html.DialogActionHandler;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerBypass;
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

    /** An old script may answer on a page of no NPC. */
    @Override
    public boolean needsNpc() {
        return false;
    }

    @Override
    public void follow(Player player, Npc npc, FollowScriptLink action, String input) {
        if (!scripts.owns(action.script())) {
            followOld(player, npc, action, input);
        } else if (npc != null) {
            scripts.click(action.script(), action.event(), player, npc);
        }
    }

    /** An old script finds the input in the text of the event. */
    private static void followOld(Player player, Npc npc, FollowScriptLink action, String input) {
        final String event = (input == null) ? action.event() : action.event() + " " + input;
        if (npc == null) {
            // The class master opens its popup without an NPC and learns of a click in it only here.
            EventDispatcher.getInstance()
                    .notifyEventAsync(new OnPlayerBypass(player, "Script " + action.script() + " " + event), player);
        }
        OldScriptEvents.send(player, action.script(), event, npc);
    }
}
