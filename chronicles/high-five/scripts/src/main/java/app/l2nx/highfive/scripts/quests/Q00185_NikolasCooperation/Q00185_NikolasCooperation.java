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

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.MetallographErrand;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.MetallographErrand.Errand;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.Q00184_ArtOfPersuasion;
import lombok.RequiredArgsConstructor;

/**
 * Nikola's Cooperation (185)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00185_NikolasCooperation implements Script {
    private static final Errand ERRAND = Errand.builder()
            .questId(185)
            .otherChoice(Q00184_ArtOfPersuasion.class)
            .metallograph(10363)
            .brokenPieces(10364)
            .map(10365)
            .build();

    private final MetallographErrand errand;

    @Override
    public void register(ScriptRegistration on) {
        errand.register(on, ERRAND);
    }
}
