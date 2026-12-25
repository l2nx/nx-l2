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
package app.l2nx.highfive.scripts.village_master.AllianceMaster;

import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.village_master.ClanAdvisers;

public final class AllianceMaster implements Script {
    private static final String WITHOUT_A_CLAN = "9001-04.htm";

    @Override
    public void register(ScriptRegistration on) {
        on.requirePage("9001-02.htm");
        on.requirePage("9001-03.htm");
        on.requirePage(WITHOUT_A_CLAN);
        on.npc(ClanAdvisers.npcIds())
                .talk(talk -> talk.open("9001-01.htm"))
                .pages("9001-01.htm")
                .link("9001-02.htm", click -> openToAClan(click, "9001-02.htm"))
                .link("9001-03.htm", click -> openToAClan(click, "9001-03.htm"));
    }

    private static void openToAClan(Click click, String page) {
        click.open(click.player().getClan() == null ? WITHOUT_A_CLAN : page);
    }
}
