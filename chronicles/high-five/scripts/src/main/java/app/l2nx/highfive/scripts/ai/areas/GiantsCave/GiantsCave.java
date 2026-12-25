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
package app.l2nx.highfive.scripts.ai.areas.GiantsCave;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * The scouts of the Giants' Cave: six seconds after one has noticed an intruder, about half of those around it attack.
 *
 * @author Gnacik, St3eT
 */
@RequiredArgsConstructor
public final class GiantsCave implements Script {
    private static final int GAMLIN = 22668;
    private static final int LEOGUL = 22669;
    private static final Duration UNTIL_THE_ALARM = Duration.ofSeconds(6);
    private static final Duration UNTIL_IT_WATCHES_AGAIN = Duration.ofMinutes(2);
    private static final int HEARD_WITHIN = 450;

    private final Speech speech;
    private final NpcAi ai;
    private final Neighbours neighbours;
    private final Timers timers;

    private final ScriptState<Watch> watches = ScriptState.of(Watch.class, Watch::new);

    private static final class Watch {
        private boolean noticed;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(GAMLIN, LEOGUL)
                .attack(attack -> notice(attack.npc(), attack.player()))
                .aggroRange(approach -> {
                    if (notice(approach.npc(), approach.player())) {
                        speech.say(
                                approach.npc(),
                                ClockBridge.random().nextBoolean()
                                        ? NpcStringId.YOU_GUYS_ARE_DETECTED
                                        : NpcStringId.WHAT_KIND_OF_CREATURES_ARE_YOU);
                    }
                });
    }

    private boolean notice(Npc scout, Player intruder) {
        final Watch watch = watches.of(scout);
        if (watch.noticed) {
            return false;
        }
        watch.noticed = true;
        timers.with(scout, intruder).after(UNTIL_THE_ALARM, () -> raiseTheAlarm(scout, intruder));
        timers.with(scout).after(UNTIL_IT_WATCHES_AGAIN, () -> watch.noticed = false);
        return true;
    }

    private void raiseTheAlarm(Npc scout, Player intruder) {
        if (scout.isDead()) {
            return;
        }
        speech.shout(
                scout,
                scout.getId() == GAMLIN
                        ? NpcStringId.INTRUDER_DETECTED
                        : NpcStringId.OH_GIANTS_AN_INTRUDER_HAS_BEEN_DISCOVERED);
        neighbours.forEach(scout, HEARD_WITHIN, Attackable.class, other -> {
            if (ClockBridge.random().nextBoolean()) {
                ai.attack(other, intruder);
            }
        });
    }
}
