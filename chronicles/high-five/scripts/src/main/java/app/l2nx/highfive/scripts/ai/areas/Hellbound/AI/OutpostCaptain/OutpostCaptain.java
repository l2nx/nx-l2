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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.OutpostCaptain;

import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.ai.NpcAi;
import lombok.RequiredArgsConstructor;

/**
 * The outpost of the enceinte is shut while its captain lives; his death opens it and takes the island on.
 *
 * @author DS
 */
@RequiredArgsConstructor
public final class OutpostCaptain implements Script {
    private static final int CAPTAIN = 18466;
    private static final int[] DEFENDERS = {22357, 22358};
    private static final int GATE = 20250001;
    private static final int LEVEL_OF_THE_OUTPOST = 7;

    private final Hellbound hellbound;
    private final NpcAi ai;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(DEFENDERS).spawn(defender -> ai.letWander(defender, false));
        on.npc(CAPTAIN)
                .spawn(captain -> {
                    ai.letWander(captain, false);
                    Doors.close(Doors.get(GATE));
                })
                .kill(_ -> {
                    Doors.open(Doors.get(GATE));
                    if (hellbound.level() == LEVEL_OF_THE_OUTPOST) {
                        hellbound.setLevel(LEVEL_OF_THE_OUTPOST + 1);
                    }
                });
    }
}
