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
package app.l2nx.highfive.scripts.quests.Q00185_NikolasCooperation;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.MetallographErrand;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.Q00184_ArtOfPersuasion;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;

/**
 * Nikola's Cooperation (185)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00185_NikolasCooperation implements Script {
    private static final int METALLOGRAPH = 10363;
    private static final int BROKEN_METAL_PIECES = 10364;
    private static final int NIKOLAS_MAP = 10365;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        MetallographErrand.builder()
                .quests(quests)
                .items(items)
                .spawns(spawns)
                .script(getClass())
                .otherChoice(Q00184_ArtOfPersuasion.class)
                .metallograph(METALLOGRAPH)
                .brokenPieces(BROKEN_METAL_PIECES)
                .map(NIKOLAS_MAP)
                .build()
                .register(quests.define(on, 185));
    }
}
