/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import java.util.Calendar;

/** A hall that may be entered again only after 6:30 of the next day. */
public final class DailyReentry {
    private static final int RESET_HOUR = 6;
    private static final int RESET_MINUTE = 30;

    private DailyReentry() {}

    /** For everybody who may enter this run, and tells them. */
    public static void restrict(InstanceWorld run, int instanceId) {
        final long reentry = nextReset();
        final MessageShown message = MessageShown.builder(MessageKey.INSTANCE_ZONE_RESTRICTED)
                .instance(instanceId)
                .build();
        for (Player player : run.getAllowed()) {
            InstanceManager.getInstance().setInstanceTime(player, instanceId, reentry);
            player.tell(message);
        }
    }

    private static long nextReset() {
        final Calendar reset = ClockBridge.calendar();
        reset.set(Calendar.MINUTE, RESET_MINUTE);
        if (reset.get(Calendar.HOUR_OF_DAY) >= RESET_HOUR) {
            reset.add(Calendar.DATE, 1);
        }
        reset.set(Calendar.HOUR_OF_DAY, RESET_HOUR);
        return reset.getTimeInMillis();
    }
}
