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
package app.l2nx.highfive.scripts.ai.others.WarriorFishingBlock;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * A monster that somebody has fished out of the water goes for the angler, for not quite a minute.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class WarriorFishingBlock implements Script {
    private static final int[] CATCH = {
        18319, // Caught Frog
        18320, // Caught Undine
        18321, // Caught Rakul
        18322, // Caught Sea Giant
        18323, // Caught Sea Horse Soldier
        18324, // Caught Homunculus
        18325, // Caught Flava
        18326, // Caught Gigantic Eye
    };
    private static final List<NpcStringId> GREETINGS = List.of(
            NpcStringId.CROAK_CROAK_FOOD_LIKE_S1_IN_THIS_PLACE,
            NpcStringId.S1_HOW_LUCKY_I_AM,
            NpcStringId.PRAY_THAT_YOU_CAUGHT_A_WRONG_FISH_S1);
    private static final List<NpcStringId> THREATS = List.of(
            NpcStringId.DO_YOU_KNOW_WHAT_A_FROG_TASTES_LIKE,
            NpcStringId.I_WILL_SHOW_YOU_THE_POWER_OF_A_FROG,
            NpcStringId.I_WILL_SWALLOW_AT_A_MOUTHFUL);
    private static final List<NpcStringId> LAST_WORDS = List.of(
            NpcStringId.UGH_NO_CHANCE_HOW_COULD_THIS_ELDER_PASS_AWAY_LIKE_THIS,
            NpcStringId.CROAK_CROAK_A_FROG_IS_DYING,
            NpcStringId.A_FROG_TASTES_BAD_YUCK);
    private static final int CHANCE_OF_A_THREAT = 33;
    private static final int HATE_OF_THE_ANGLER = 2000;
    private static final Duration UNTIL_IT_LOOKS_AROUND = Duration.ofSeconds(2);
    private static final Duration STAYS = Duration.ofSeconds(40);

    private final NpcAi ai;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(CATCH)
                .spawn(caught -> timers.with(caught).after(UNTIL_IT_LOOKS_AROUND, () -> turnOnTheAngler(caught)))
                .attack(attack -> {
                    if (ClockBridge.random().nextInt(100) < CHANCE_OF_A_THREAT) {
                        speech.say(attack.npc(), oneOf(THREATS));
                    }
                })
                .kill(kill -> speech.say(kill.npc(), oneOf(LAST_WORDS)));
    }

    /** Fishing has made the angler its target. */
    private void turnOnTheAngler(Npc caught) {
        if (!(caught.getTarget() instanceof Player angler)) {
            spawns.despawn(caught);
            return;
        }
        speech.say(caught, oneOf(GREETINGS), angler.getName());
        ai.attack(caught, angler, HATE_OF_THE_ANGLER);
        timers.with(caught).after(STAYS, () -> {
            if (!caught.isDead()) {
                spawns.despawn(caught);
            }
        });
    }

    private static NpcStringId oneOf(List<NpcStringId> lines) {
        return lines.get(ClockBridge.random().nextInt(lines.size()));
    }
}
