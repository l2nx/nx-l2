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
package app.l2nx.highfive.scripts.ai.others.FortressArcherCaptain;

import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;

/**
 * The archer captain of a fortress greets the clan that owns it, and turns everyone else away.
 *
 * @author St3eT
 */
public final class FortressArcherCaptain implements Script {
    private static final int[] ARCHER_CAPTAINS = {
        35661, // Shanty Fortress
        35692, // Southern Fortress
        35730, // Hive Fortress
        35761, // Valley Fortress
        35799, // Ivory Fortress
        35830, // Narsell Fortress
        35861, // Bayou Fortress
        35899, // White Sands Fortress
        35930, // Borderland Fortress
        35968, // Swamp Fortress
        36006, // Archaic Fortress
        36037, // Floran Fortress
        36075, // Cloud Mountain
        36113, // Tanor Fortress
        36144, // Dragonspine Fortress
        36175, // Antharas's Fortress
        36213, // Western Fortress
        36251, // Hunter's Fortress
        36289, // Aaru Fortress
        36320, // Demon Fortress
        36358, // Monastic Fortress
    };

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ARCHER_CAPTAINS).firstTalk(this::welcome);
    }

    private void welcome(Talk talk) {
        final Clan owner = talk.npc().getFort().getOwnerClan();
        final boolean ofTheOwners = (owner != null)
                && (talk.player().getClan() != null)
                && (talk.player().getClanId() == owner.getId());
        talk.open(ofTheOwners ? "FortressArcherCaptain.html" : "FortressArcherCaptain-01.html");
    }
}
