/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.handlers.punishments;

import app.l2nx.highfive.character.view.StatusIconsShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IPunishmentHandler;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.scripts.ScriptText;

/**
 * This class handles chat ban punishment.
 * @author UnAfraid
 */
public class ChatBanHandler implements IPunishmentHandler {
    @Override
    public void onStart(PunishmentTask task) {
        task.forEachOnlinePlayer(player -> applyToPlayer(task, player));
    }

    @Override
    public void onEnd(PunishmentTask task) {
        task.forEachOnlinePlayer(this::removeFromPlayer);
    }

    /**
     * Applies all punishment effects from the player.
     * @param task
     * @param player
     */
    private void applyToPlayer(PunishmentTask task, Player player) {
        final long delay = ((task.getExpirationTime() - ClockBridge.wallMillis()) / 1000) + 1;
        if (delay > 0) {
            player.tell(MessageKey.CHAT_DISABLED);
            player.tell(ServerTextShown.builder(ScriptText.CHAT_BANNED_FOR)
                    .number(delay / 3600)
                    .number((delay % 3600) / 60)
                    .build());
        } else {
            player.tell(ScriptText.CHAT_BANNED_FOREVER);
        }

        player.getPort().emit(StatusIconsShown.of(player));
    }

    /**
     * Removes any punishment effects from the player.
     * @param player
     */
    private void removeFromPlayer(Player player) {
        player.tell(MessageKey.CHAT_ENABLED);
        player.getPort().emit(StatusIconsShown.of(player));
    }

    @Override
    public PunishmentType getType() {
        return PunishmentType.CHAT_BAN;
    }
}
