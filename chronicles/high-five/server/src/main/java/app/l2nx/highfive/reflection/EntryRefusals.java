/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.AbstractPlayerGroup;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;

/** Why a group may not enter an instance. */
public final class EntryRefusals {
    private EntryRefusals() {}

    /** The whole group learns the reason; when its leader asks again and again, the leader alone. */
    public static void tell(Player leader, AbstractPlayerGroup group, ViewEvent reason) {
        if (leader.getClient().getFloodProtectors().admits(PacketLimit.GROUP_CHANGE)) {
            group.tell(reason);
        } else {
            leader.tell(reason);
        }
    }

    static void tell(Player leader, List<Player> group, ViewEvent reason) {
        if (leader.getClient().getFloodProtectors().admits(PacketLimit.GROUP_CHANGE)) {
            Replication.tell(group, reason);
        } else {
            leader.tell(reason);
        }
    }
}
