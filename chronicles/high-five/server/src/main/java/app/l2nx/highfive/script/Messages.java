/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.MessageParam.Numeric;
import app.l2nx.highfive.message.view.MessageShown;
import java.time.Duration;
import org.springframework.stereotype.Component;

/** The system messages of the client. */
@Component
public class Messages {
    public void show(Player player, MessageKey key, MessageParam... params) {
        player.getPort().emit(MessageShown.of(key, params));
    }

    public void showToEverybody(MessageKey key, MessageParam... params) {
        World.broadcastToAllOnlinePlayers(MessageShown.of(key, params));
    }

    /** @param what an item, a skill or a text of the player's own language */
    public void showPause(Player player, MessageParam what, Duration left) {
        show(
                player,
                MessageKey.S1_WILL_BE_AVAILABLE_FOR_RE_USE_AFTER_S2_HOUR_S_S3_MINUTE_S,
                what,
                new Numeric(left.toHours()),
                new Numeric(left.toMinutesPart()));
    }
}
