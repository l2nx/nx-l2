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
package app.l2nx.highfive.scripts.ai.others.HuntingGroundsTeleport;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * The priests of Dawn and Dusk offer those who have joined a side the way to the hunting grounds.
 *
 * @author Charus
 */
@RequiredArgsConstructor
public final class HuntingGroundsTeleport implements Script {
    private static final List<Town> TOWNS = List.of(
            new Town("gludin", 31078, 31085),
            new Town("gludio", 31079, 31086),
            new Town("dion", 31080, 31087),
            new Town("giran", 31081, 31088),
            new Town("heine", 31082, 31089),
            new Town("oren", 31083, 31090),
            new Town("aden", 31084, 31091),
            new Town("hw", 31168, 31169),
            new Town("goddard", 31692, 31693),
            new Town("rune", 31694, 31695),
            new Town("schuttgart", 31997, 31998));

    private final SevenSigns sevenSigns;

    /** @param name as in the names of its pages */
    private record Town(String name, int dawnPriest, int duskPriest) {}

    @Override
    public void register(ScriptRegistration on) {
        TOWNS.forEach(town -> {
            on.npc(town.dawnPriest()).talk(talk -> offer(talk, town, "dawn_tele-no.htm"));
            on.npc(town.duskPriest()).talk(talk -> offer(talk, town, "dusk_tele-no.htm"));
        });
    }

    private void offer(Talk talk, Town town, String pageWithoutASide) {
        final Player player = talk.player();
        final int cabal = sevenSigns.getPlayerCabal(player.getObjectId());
        if (cabal == SevenSigns.CABAL_NULL) {
            talk.open(pageWithoutASide);
            return;
        }
        final boolean low = sevenSigns.isSealValidationPeriod()
                && (cabal == sevenSigns.getSealOwner(SevenSigns.SEAL_GNOSIS))
                && (sevenSigns.getPlayerSeal(player.getObjectId()) == SevenSigns.SEAL_GNOSIS);
        talk.open((low ? "low_" : "hg_") + town.name() + ".htm");
    }
}
