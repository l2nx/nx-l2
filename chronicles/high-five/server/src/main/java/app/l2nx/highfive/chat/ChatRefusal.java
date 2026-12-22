/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;

/** Why a player may not speak on a channel, and how he hears of it. */
@FunctionalInterface
public interface ChatRefusal {
    /** For a channel the client does not even show to this player. */
    ChatRefusal SILENT = player -> {};

    static ChatRefusal of(MessageKey message) {
        return player -> player.getPort().emit(MessageShown.of(message));
    }

    static ChatRefusal of(TextKey text) {
        return of(ServerTextShown.of(text));
    }

    static ChatRefusal of(ServerTextShown text) {
        return player -> player.tell(text);
    }

    void tell(Player player);
}
