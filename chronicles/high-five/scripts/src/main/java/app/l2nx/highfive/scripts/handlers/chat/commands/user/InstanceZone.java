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
package app.l2nx.highfive.scripts.handlers.chat.commands.user;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.handler.IUserCommandHandler;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import java.util.Map;
import java.util.Map.Entry;

/**
 * Instance Zone user command.
 * @author nille02
 */
public class InstanceZone implements IUserCommandHandler {
    private static final int[] COMMAND_IDS = {114};

    @Override
    public int[] getCommandList() {
        return COMMAND_IDS;
    }

    @Override
    public boolean onCommand(int id, Player player) {
        if (id != COMMAND_IDS[0]) {
            return false;
        }

        final InstanceWorld world = InstanceManager.getInstance().getPlayerWorld(player);
        if ((world != null) && (world.getTemplateId() >= 0)) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.INSTANT_ZONE_CURRENTLY_IN_USE_S1);
            sm.instance(world.getTemplateId());
            player.tell(sm.build());
        }

        final Map<Integer, Long> instanceTimes = InstanceManager.getInstance().getAllInstanceTimes(player);
        boolean firstMessage = true;
        if (instanceTimes != null) {
            for (Entry<Integer, Long> entry : instanceTimes.entrySet()) {
                final long remainingTime = (entry.getValue() - ClockBridge.wallMillis()) / 1000;
                if (remainingTime > 60) {
                    if (firstMessage) {
                        firstMessage = false;
                        player.tell(MessageKey.INSTANCE_ZONE_TIME_LIMIT);
                    }

                    final int hours = (int) (remainingTime / 3600);
                    final int minutes = (int) ((remainingTime % 3600) / 60);
                    final MessageShownBuilder sm = MessageShown.builder(
                            MessageKey.S1_WILL_BE_AVAILABLE_FOR_RE_USE_AFTER_S2_HOUR_S_S3_MINUTE_S);
                    sm.instance(entry.getKey());
                    sm.number(hours);
                    sm.number(minutes);
                    player.tell(sm.build());
                } else {
                    InstanceManager.getInstance().deleteInstanceTime(player, entry.getKey());
                }
            }
        }

        if (firstMessage) {
            player.tell(MessageKey.THERE_IS_NO_INSTANCE_ZONE_UNDER_A_TIME_LIMIT);
        }

        return true;
    }
}
