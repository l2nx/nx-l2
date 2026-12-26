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
package app.l2nx.highfive.scripts.ai.others.DivineBeast;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * @author UnAfraid
 */
@RequiredArgsConstructor
public final class DivineBeast implements Script {
    private static final int DIVINE_BEAST = 14870;
    private static final int DIVINE_SUMMONER = 258;
    private static final Duration BETWEEN_LOOKS = Duration.ofSeconds(2);

    private final Timers timers;
    private final Spawns spawns;

    private final ScriptState<Watch> watches = ScriptState.of(Watch.class, Watch::new);

    private static final class Watch {
        private TimerScope looks;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.summon(DIVINE_BEAST).appears(this::watch);
    }

    private void watch(Summon beast) {
        final Player owner = beast.getOwner();
        final Watch watch = watches.of(owner);
        // A beast appears again with each teleport of its owner.
        if ((watch.looks == null) || !watch.looks.isRunning()) {
            watch.looks = timers.with(owner);
            watch.looks.every(BETWEEN_LOOKS, () -> look(owner, watch));
        }
    }

    /** The owner may have called another servitor since the last look: that one does not depend on the shape. */
    private void look(Player owner, Watch watch) {
        final Summon summon = owner.getSummon();
        if ((summon == null) || (summon.getId() != DIVINE_BEAST)) {
            watch.looks.cancelAll();
        } else if (Shapes.idOf(owner) != DIVINE_SUMMONER) {
            watch.looks.cancelAll();
            spawns.dismiss(summon);
        }
    }
}
