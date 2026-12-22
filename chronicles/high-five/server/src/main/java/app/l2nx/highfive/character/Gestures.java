/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.PacketLimit;

public final class Gestures {
    private Gestures() {}

    public static void make(Player player, int gesture) {
        if (Angling.isFishing(player)) {
            player.tell(MessageKey.YOU_CANNOT_DO_THAT_WHILE_FISHING_3);
        } else if (player.canMakeSocialAction()
                && player.getClient().getFloodProtectors().admits(PacketLimit.GESTURE)) {
            Replication.emit(player, GestureShown.of(player, gesture));
        } else {
            player.tell(ActionCancelled.INSTANCE);
        }
    }
}
