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
package app.l2nx.highfive.entity.zone.type;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.tasks.player.TeleportTask;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.punishment.JailSettings;
import java.util.concurrent.TimeUnit;

/**
 * A jail zone
 * @author durgus
 */
@SingleWriter
public class JailZone extends ZoneType {
    private static final Location JAIL_IN_LOC = new Location(-114356, -249645, -2984);
    private static final Location JAIL_OUT_LOC = new Location(17836, 170178, -3507);

    private final ZoneMark pvp = new ZoneMark(ZoneId.PVP);
    private final ZoneMark noStore = new ZoneMark(ZoneId.NO_STORE);

    public JailZone(int id) {
        super(id);
    }

    @Override
    protected void onEnter(Creature creature) {
        if (creature.isPlayer()) {
            creature.setInsideZone(ZoneId.JAIL, true);
            creature.setInsideZone(ZoneId.NO_SUMMON_FRIEND, true);
            final JailSettings settings = GameSettings.JAIL.get();
            if (settings.pvp()) {
                pvp.give(creature);
                creature.tell(MessageKey.YOU_HAVE_ENTERED_A_COMBAT_ZONE);
            }

            if (settings.closesTrade()) {
                noStore.give(creature);
            }
        }
    }

    @Override
    protected void onExit(Creature creature) {
        if (creature instanceof Player player) {
            player.setInsideZone(ZoneId.JAIL, false);
            player.setInsideZone(ZoneId.NO_SUMMON_FRIEND, false);

            if (pvp.takeBack(creature)) {
                creature.tell(MessageKey.YOU_HAVE_LEFT_A_COMBAT_ZONE);
            }

            if (player.isJailed()) {
                WorldPartition.loop()
                        .schedule(new TeleportTask(player, JAIL_IN_LOC.clone()), 2000, TimeUnit.MILLISECONDS);
                creature.tell(ServerText.CANNOT_ESCAPE_JAIL);
            }

            noStore.takeBack(creature);
        }
    }

    public static Location getLocationIn() {
        WorldPartition.assertOwner();
        return JAIL_IN_LOC.clone();
    }

    public static Location getLocationOut() {
        WorldPartition.assertOwner();
        return JAIL_OUT_LOC.clone();
    }
}
