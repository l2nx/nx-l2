/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import org.springframework.stereotype.Component;

/** The system messages of the client. */
@Component
public class Messages {
    public void show(Player player, MessageKey key, MessageParam... params) {
        player.getPort().emit(MessageShown.of(key, params));
    }
}
