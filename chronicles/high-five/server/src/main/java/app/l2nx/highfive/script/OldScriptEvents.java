/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.NpcRef;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.script.model.LastScriptNpc;

/** Events of the scripts that do not register their reactions yet. */
// TODO: delete with the last of them (#384).
public final class OldScriptEvents {
    private OldScriptEvents() {}

    /** The next event without an NPC of its own is about this one. */
    public static void turnTo(Player player, Npc npc) {
        LastScriptNpc.KEY.attach(player, new LastScriptNpc(NpcRef.of(npc)));
    }

    /** The player is in the world now. */
    public static void enter(Player player) {
        ScriptManager.getInstance().forEachScript(script -> sendNear(player, script, "enter", null));
    }

    /**
     * Does nothing without an NPC near the player, unless the script answers on a page of no NPC.
     *
     * @param npc {@code null} for the one the player talks to
     */
    public static void send(Player player, String script, String event, Npc npc) {
        final Quest quest = ScriptManager.getInstance().getScript(script);
        if ((quest == null) || (event == null) || event.isEmpty()) {
            return;
        }
        if ((npc != null) || !quest.onEventWithoutNpc(event, player)) {
            sendNear(player, quest, event, npc);
        }
    }

    private static void sendNear(Player player, Quest quest, String event, Npc npc) {
        final Npc target = (npc != null) ? npc : Talks.npcOf(player);
        if (isNear(player, target)) {
            quest.notifyEvent(event, target, player);
            return;
        }
        final LastScriptNpc last = LastScriptNpc.KEY.get(player);
        final Npc lastNpc = (npc == null) && (last != null) ? last.npc().find() : null;
        if (isNear(player, lastNpc)) {
            quest.notifyEvent(event, lastNpc, player);
        }
    }

    private static boolean isNear(Player player, Npc npc) {
        return (npc != null) && player.isInsideRadius2D(npc, Npc.INTERACTION_DISTANCE);
    }
}
