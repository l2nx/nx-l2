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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Typhoon;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Around Typhoon it storms all the time, and once more for whoever comes near.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class Typhoon implements Script {
    private static final int TYPHOON = 25539;
    private static final SkillHolder GUST = new SkillHolder(5434, 1);
    private static final Duration BETWEEN_GUSTS = Duration.ofSeconds(5);

    private final Casting casting;
    private final Spawns spawns;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(TYPHOON).spawn(this::storm).aggroRange(approach -> casting.castBeside(approach.npc(), GUST));
        // A raid boss stands there before the scripts are loaded.
        on.whenLoaded(() -> {
            final Npc typhoon = spawns.find(TYPHOON);
            if (typhoon != null) {
                storm(typhoon);
            }
        });
    }

    private void storm(Npc typhoon) {
        timers.with(typhoon).every(BETWEEN_GUSTS, () -> {
            if (!typhoon.isDead()) {
                casting.castBeside(typhoon, GUST);
            }
        });
    }
}
