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
package app.l2nx.highfive.scripts.ai.others.BlackJudge;

import app.l2nx.highfive.combat.DeathPenalty;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * The Black Judge lightens the death penalty, for a price that rises with the grade of the player.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class BlackJudge implements Script {
    private static final int BLACK_JUDGE = 30981;
    private static final int[] COSTS = {3600, 8640, 25200, 50400, 86400, 144000};
    private static final int HIGHEST_PRICED_GRADE = 5;

    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(BLACK_JUDGE)
                .firstTalk("30981.html")
                .link("remove_info", this::tellThePrice)
                .link("remove_dp", this::lighten);
    }

    private void tellThePrice(Click click) {
        click.open("30981-0" + (gradeOf(click.player()) + 1) + ".html");
    }

    private void lighten(Click click) {
        final Player player = click.player();
        if (DeathPenalty.levelOf(player) <= 0) {
            click.open("30981-08.html");
        } else if (items.take(player, Inventory.ADENA_ID, COSTS[gradeOf(player)])) {
            DeathPenalty.lighten(player);
        } else {
            click.open("30981-07.html");
        }
    }

    private static int gradeOf(Player player) {
        return Math.min(player.getExpertiseLevel(), HIGHEST_PRICED_GRADE);
    }
}
