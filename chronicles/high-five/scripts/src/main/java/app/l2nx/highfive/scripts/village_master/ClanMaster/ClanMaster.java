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
package app.l2nx.highfive.scripts.village_master.ClanMaster;

import app.l2nx.highfive.clan.ClanSubunitManagement;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.village_master.ClanAdvisers;
import java.util.Map;

public final class ClanMaster implements Script {
    private static final String LEADERS_ONLY = "9000-07-no.htm";

    /** What only a clan leader may read, and what the others read instead. */
    private static final Map<String, String> FOR_LEADERS = Map.ofEntries(
            Map.entry("9000-03.htm", "9000-03-no.htm"),
            Map.entry("9000-04.htm", "9000-04-no.htm"),
            Map.entry("9000-05.htm", "9000-05-no.htm"),
            Map.entry("9000-07.htm", LEADERS_ONLY),
            Map.entry("9000-12a.htm", LEADERS_ONLY),
            Map.entry("9000-12b.htm", LEADERS_ONLY),
            Map.entry("9000-13a.htm", LEADERS_ONLY),
            Map.entry("9000-13b.htm", LEADERS_ONLY),
            Map.entry("9000-14a.htm", LEADERS_ONLY),
            Map.entry("9000-14b.htm", LEADERS_ONLY),
            Map.entry("9000-14g.htm", LEADERS_ONLY),
            Map.entry("9000-15.htm", LEADERS_ONLY));

    private static final int[] ORDERS_OF_KNIGHTS = {1001, 1002, 2001, 2002};

    @Override
    public void register(ScriptRegistration on) {
        final NpcHooks advisers = on.npc(ClanAdvisers.npcIds())
                .talk(talk -> talk.open("9000-01.htm"))
                .pages(
                        "9000-01.htm",
                        "9000-02.htm",
                        "9000-06.htm",
                        "9000-06a.htm",
                        "9000-12.htm",
                        "9000-13.htm",
                        "9000-13c.htm",
                        "9000-13d.htm",
                        "9000-14.htm",
                        "9000-14c.htm",
                        "9000-14d.htm",
                        "9000-14e.htm",
                        "9000-14f.htm",
                        "9000-14h.htm",
                        "9000-14i.htm",
                        "9000-14j.htm",
                        "9000-14k.htm",
                        "9000-16.htm");
        FOR_LEADERS.forEach((page, refusal) -> {
            on.requirePage(page);
            on.requirePage(refusal);
            advisers.link(page, click -> click.open(click.player().isClanLeader() ? page : refusal));
        });
        for (int order : ORDERS_OF_KNIGHTS) {
            advisers.link("reinforce " + order, click -> ClanSubunitManagement.reinforce(click.player(), order));
        }
    }
}
