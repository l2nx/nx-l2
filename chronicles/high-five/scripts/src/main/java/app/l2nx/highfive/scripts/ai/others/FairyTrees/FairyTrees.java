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
package app.l2nx.highfive.scripts.ai.others.FairyTrees;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * A fairy tree that is felled from nearby sets its guardians on whoever has struck it.
 *
 * @author Charus
 */
@RequiredArgsConstructor
public final class FairyTrees implements Script {
    /** Of wind, star, twilight and abyss. */
    private static final int[] TREES = {27185, 27186, 27187, 27188};

    private static final int SOUL_OF_TREE_GUARDIAN = 27189;
    private static final int GUARDIANS = 20;
    private static final Duration GUARDIANS_STAY = Duration.ofSeconds(60);
    private static final SkillHolder VENOMOUS_POISON = new SkillHolder(4243, 1);
    private static final int NEARBY = 1500;

    private final Spawns spawns;
    private final Timers timers;
    private final NpcAi ai;
    private final Casting casting;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(TREES).spawn(this::takeRoot).kill(this::avenge);
    }

    private void takeRoot(Npc tree) {
        ai.letWander(tree, false);
        movements.immobilize(tree);
    }

    private void avenge(Kill kill) {
        if (kill.npc().calculateDistance3D(kill.player()) > NEARBY) {
            return;
        }
        for (int i = 0; i < GUARDIANS; i++) {
            final Npc guardian = spawns.spawn(SOUL_OF_TREE_GUARDIAN, new Location(kill.npc()));
            timers.with(guardian).after(GUARDIANS_STAY, () -> spawns.despawn(guardian));
            ai.attack(guardian, kill.attacker());
            if (ClockBridge.random().nextBoolean()) {
                casting.cast(guardian, kill.attacker(), VENOMOUS_POISON);
            }
        }
    }
}
