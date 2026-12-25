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
package app.l2nx.highfive.scripts.ai.areas.IsleOfPrayer;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import java.time.Duration;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * Only who comes with the Kiss of Eva finds something in her gift box.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class EvasGiftBox implements Script {
    private static final int BOX = 32342;
    private static final int KISS_OF_EVA = 1073;
    private static final int RED_CORAL = 9692;
    private static final int CORAL_CHANCE = 33;
    private static final int CRYSTAL_FRAGMENT = 9693;

    private final Casting casting;
    private final Death death;
    private final Drops drops;
    private final NpcAi ai;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(BOX).spawn(this::stand).kill(this::open);
    }

    private void stand(Npc box) {
        ai.letWander(box, false);
        // The kiss counts that the player has at the moment they break it.
        death.tellOfTheKillAfter(box, Duration.ZERO);
    }

    private void open(Kill kill) {
        if (casting.levelOn(kill.player(), KISS_OF_EVA) == 1) {
            return;
        }
        final RandomGenerator random = ClockBridge.random();
        if (random.nextBoolean()) {
            drops.drop(kill.npc(), kill.player(), CRYSTAL_FRAGMENT, 1);
        }
        if (random.nextInt(100) < CORAL_CHANCE) {
            drops.drop(kill.npc(), kill.player(), RED_CORAL, 1);
        }
    }
}
