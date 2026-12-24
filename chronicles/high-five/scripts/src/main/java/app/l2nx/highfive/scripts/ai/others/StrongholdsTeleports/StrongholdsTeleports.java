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
package app.l2nx.highfive.scripts.ai.others.StrongholdsTeleports;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;

/**
 * Strongholds teleport AI.<br>
 * Original Jython script by Kerberos.
 *
 * @author Plim
 */
public final class StrongholdsTeleports implements Script {
    private static final int[] TELEPORTERS = {32163, 32181, 32184, 32186};
    /** From this level on the page is the one that says no. */
    private static final int TOO_HIGH_LEVEL = 20;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(TELEPORTERS).firstTalk(StrongholdsTeleports::welcome);
    }

    private static void welcome(Talk talk) {
        final String page = talk.player().getLevel() <= TOO_HIGH_LEVEL ? ".htm" : "-no.htm";
        talk.open(talk.npc().getId() + page);
    }
}
