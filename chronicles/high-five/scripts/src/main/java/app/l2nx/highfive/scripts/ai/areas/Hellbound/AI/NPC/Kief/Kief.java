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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Kief;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import lombok.RequiredArgsConstructor;

/**
 * Kief of the caravan gives the trust of the natives for badges and life force, and a magic bottle for stingers.
 *
 * @author DS
 */
@RequiredArgsConstructor
public final class Kief implements Script {
    private static final int KIEF = 32354;
    private static final int MAGIC_BOTTLE = 9672;
    private static final int MIN_LEVEL_FOR_A_BOTTLE = 7;
    private static final int SCORPION_POISON_STINGER = 10012;
    private static final int PRICE_OF_A_BOTTLE = 20;
    private static final int DARIONS_BADGE = 9674;
    private static final int TRUST_FOR_A_BADGE = 10;
    private static final int LEVEL_OF_LIFE_FORCE = 7;
    private static final int DIM_LIFE_FORCE = 9680;
    private static final int LIFE_FORCE = 9681;
    private static final int CONTAINED_LIFE_FORCE = 9682;

    private final Items items;
    private final Hellbound hellbound;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(KIEF)
                .firstTalk(this::greet)
                .pages("32354-11g.htm")
                .link("Badges", this::takeBadges)
                .link("Bottle", this::sellABottle)
                .link("dlf", click -> takeLifeForce(click, DIM_LIFE_FORCE, 20, "32354-11a.htm", "32354-11b.htm"))
                .link("lf", click -> takeLifeForce(click, LIFE_FORCE, 80, "32354-11c.htm", "32354-11d.htm"))
                .link(
                        "clf",
                        click -> takeLifeForce(click, CONTAINED_LIFE_FORCE, 200, "32354-11e.htm", "32354-11f.htm"));
    }

    private void greet(Talk talk) {
        talk.open(
                switch (hellbound.level()) {
                    case 1 -> "32354-01.htm";
                    case 2, 3 -> "32354-01a.htm";
                    case 4 -> "32354-01e.htm";
                    case 5 -> "32354-01d.htm";
                    case 6 -> "32354-01b.htm";
                    case 7 -> "32354-01c.htm";
                    default -> "32354-01f.htm";
                });
    }

    private void takeBadges(Click click) {
        final int level = hellbound.level();
        if ((level != 2) && (level != 3)) {
            click.open("32354-10a.htm");
        } else if (takeForTrust(click.player(), DARIONS_BADGE, TRUST_FOR_A_BADGE)) {
            click.open("32354-10.htm");
        }
    }

    private void takeLifeForce(Click click, int item, int trust, String page, String pageWithout) {
        if (hellbound.level() == LEVEL_OF_LIFE_FORCE) {
            click.open(takeForTrust(click.player(), item, trust) ? page : pageWithout);
        }
    }

    /** Takes all of them, or says {@code false}. */
    private boolean takeForTrust(Player player, int item, int trustForOne) {
        final long count = items.count(player, item);
        if (count == 0) {
            return false;
        }
        items.takeAll(player, item);
        hellbound.addTrust(count * trustForOne);
        return true;
    }

    private void sellABottle(Click click) {
        if (hellbound.level() < MIN_LEVEL_FOR_A_BOTTLE) {
            return;
        }
        final Exchanged outcome = items.exchange(
                click.player(), Items.item(SCORPION_POISON_STINGER, PRICE_OF_A_BOTTLE), Items.item(MAGIC_BOTTLE, 1));
        if (outcome != Exchanged.REFUSED) {
            click.open(outcome.isDone() ? "32354-11h.htm" : "32354-11i.htm");
        }
    }
}
