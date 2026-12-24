/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.ai.areas.CrumaTower.Alarm;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.world.spawn.Spawns;

/** The alarm of the destroyed device, which both quests of Nikola open. A device rings for one player at a time. */
public final class DeviceAlarm {
    /** The step of either quest at which its player searches the device. */
    public static final int STEP = 3;

    /** What became of the device: 0 while the player may touch it. */
    public static final QuestCounter OUTCOME = QuestCounter.named("device");

    public static final int OPENED = 1;
    public static final int CRUSHED = 2;

    static final int ALARM = 32367;
    static final ScriptState<Ringing> RINGING = ScriptState.of(Ringing.class, Ringing::new);

    private static final ScriptState<CalledNpc> ALARMS = ScriptState.of(CalledNpc.class, CalledNpc::new);
    private static final int HEADING = 16384;

    /** Kept with the alarm. */
    static final class Ringing {
        int playerId;
        Class<? extends Script> quest;
        int rightDigits;
    }

    private DeviceAlarm() {}

    public static boolean isRinging(Npc device) {
        return ALARMS.of(device).isThere();
    }

    public static boolean isRungBy(Player player, Npc device) {
        return ALARMS.of(device).isCalledBy(player);
    }

    /** @param quest the one the player is at */
    public static void ring(Spawns spawns, Npc device, Player player, Class<? extends Script> quest) {
        final Npc alarm =
                spawns.spawn(ALARM, new Location(player.getX() + 80, player.getY() + 60, player.getZ(), HEADING));
        ALARMS.of(device).set(alarm, player);
        final Ringing ringing = RINGING.of(alarm);
        ringing.playerId = player.getObjectId();
        ringing.quest = quest;
        player.tell(new SoundPlayed("ItemSound3.sys_siren"));
    }
}
