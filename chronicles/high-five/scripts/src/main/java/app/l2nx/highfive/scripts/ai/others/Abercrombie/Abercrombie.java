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
package app.l2nx.highfive.scripts.ai.others.Abercrombie;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import lombok.RequiredArgsConstructor;

/**
 * The mercenary supplier Abercrombie greets a player by the Golden Ram badge they hold.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Abercrombie implements Script {
    private static final int ABERCROMBIE = 31555;
    private static final int GOLDEN_RAM_BADGE_RECRUIT = 7246;
    private static final int GOLDEN_RAM_BADGE_SOLDIER = 7247;

    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ABERCROMBIE).firstTalk(this::welcome);
    }

    private void welcome(Talk talk) {
        if (items.has(talk.player(), GOLDEN_RAM_BADGE_RECRUIT)) {
            talk.open("31555-07.html");
        } else if (items.has(talk.player(), GOLDEN_RAM_BADGE_SOLDIER)) {
            talk.open("31555-01.html");
        } else {
            talk.open("31555-09.html");
        }
    }
}
