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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.GeneralDilios;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * General Dilios drills his guards at the Keucereus Alliance Base: six salutes, one a minute, then a call to the adventurers.
 *
 * @author JIV, Sephiroth, Apocalipce
 */
@RequiredArgsConstructor
public final class GeneralDilios implements Script {
    private static final int GENERAL = 32549;
    private static final int GUARD = 32619;
    private static final int PARADE_GROUND = 900;
    private static final int SALUTE = 4;
    private static final int SALUTES_BEFORE_A_CALL = 5;

    private static final Duration BETWEEN_TWO_ORDERS = Duration.ofMinutes(1);
    private static final Duration UNTIL_THE_SALUTE = Duration.ofMillis(3_400);
    private static final Duration BETWEEN_TWO_STABS = Duration.ofMillis(1_500);
    private static final int STABS = 3;

    private static final List<NpcStringId> CALLS = List.of(
            NpcStringId
                    .MESSENGER_INFORM_THE_PATRONS_OF_THE_KEUCEREUS_ALLIANCE_BASE_WE_RE_GATHERING_BRAVE_ADVENTURERS_TO_ATTACK_TIAT_S_MOUNTED_TROOP_THAT_S_ROOTED_IN_THE_SEED_OF_DESTRUCTION,
            NpcStringId
                    .MESSENGER_INFORM_THE_BROTHERS_IN_KUCEREUS_CLAN_OUTPOST_BRAVE_ADVENTURERS_WHO_HAVE_CHALLENGED_THE_SEED_OF_INFINITY_ARE_CURRENTLY_INFILTRATING_THE_HALL_OF_EROSION_THROUGH_THE_DEFENSIVELY_WEAK_HALL_OF_SUFFERING,
            NpcStringId
                    .MESSENGER_INFORM_THE_PATRONS_OF_THE_KEUCEREUS_ALLIANCE_BASE_THE_SEED_OF_INFINITY_IS_CURRENTLY_SECURED_UNDER_THE_FLAG_OF_THE_KEUCEREUS_ALLIANCE);

    private final Speech speech;
    private final Timers timers;
    private final Neighbours neighbours;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(GENERAL).spawn(general -> giveAnOrderLater(general, 0));
    }

    private void giveAnOrderLater(Npc general, int given) {
        timers.with(general).after(BETWEEN_TWO_ORDERS, () -> {
            if (given < SALUTES_BEFORE_A_CALL) {
                speech.say(general, NpcStringId.STABBING_THREE_TIMES);
                timers.with(general).after(UNTIL_THE_SALUTE, () -> stab(general, STABS));
                giveAnOrderLater(general, given + 1);
            } else {
                speech.shout(general, CALLS.get(ClockBridge.random().nextInt(CALLS.size())));
                giveAnOrderLater(general, 0);
            }
        });
    }

    private void stab(Npc general, int times) {
        neighbours
                .of(general, PARADE_GROUND, GUARD)
                .forEach(guard -> Replication.emit(guard, GestureShown.of(guard, SALUTE)));
        if (times > 1) {
            timers.with(general).after(BETWEEN_TWO_STABS, () -> stab(general, times - 1));
        }
    }
}
