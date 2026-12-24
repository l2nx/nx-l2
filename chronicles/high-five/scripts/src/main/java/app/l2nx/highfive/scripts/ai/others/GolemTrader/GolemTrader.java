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
package app.l2nx.highfive.scripts.ai.others.GolemTrader;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * The Golem Trader leaves a while after it has appeared.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class GolemTrader implements Script {
    private static final int GOLEM_TRADER = 13128;
    private static final Duration STAY = Duration.ofMinutes(3);

    private final Timers timers;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(GOLEM_TRADER).spawn(npc -> timers.with(npc).after(STAY, () -> spawns.despawn(npc)));
    }
}
