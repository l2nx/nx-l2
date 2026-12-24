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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Hude;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.shop.Multisells;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Hude of the caravan changes a certificate for the next one and trades with whoever has it.
 *
 * @author DS
 */
@RequiredArgsConstructor
public final class Hude implements Script {
    private static final int HUDE = 32298;
    private static final int BASIC_CERTIFICATE = 9850;
    private static final int STANDARD_CERTIFICATE = 9851;
    private static final int PREMIUM_CERTIFICATE = 9852;
    private static final int MARK_OF_BETRAYAL = 9676;
    private static final int LIFE_FORCE = 9681;
    private static final int CONTAINED_LIFE_FORCE = 9682;
    private static final int SCORPION_POISON_STINGER = 10012;
    private static final int MAP_OF_HELLBOUND = 9994;

    private static final int MIN_LEVEL_FOR_STANDARD = 4;
    private static final List<ItemHolder> PRICE_OF_STANDARD = List.of(
            Items.item(MARK_OF_BETRAYAL, 30),
            Items.item(SCORPION_POISON_STINGER, 60),
            Items.item(BASIC_CERTIFICATE, 1));
    private static final int MIN_LEVEL_FOR_PREMIUM = 6;
    private static final List<ItemHolder> PRICE_OF_PREMIUM = List.of(
            Items.item(LIFE_FORCE, 56), Items.item(CONTAINED_LIFE_FORCE, 14), Items.item(STANDARD_CERTIFICATE, 1));

    private static final int GOODS_FOR_STANDARD = 322980001;
    private static final int GOODS_FOR_PREMIUM = 322980002;

    private final Items items;
    private final Multisells multisells;
    private final Hellbound hellbound;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(HUDE)
                .firstTalk(this::greet)
                .link("scertif", this::certifyStandard)
                .link("pcertif", this::certifyPremium)
                .link("multisell1", this::sellForStandard)
                .link("multisell2", this::sellForPremium);
    }

    private void greet(Talk talk) {
        final Player player = talk.player();
        if (items.has(player, PREMIUM_CERTIFICATE)) {
            talk.open("32298-07.htm");
        } else if (items.has(player, STANDARD_CERTIFICATE)) {
            talk.open("32298-05.htm");
        } else {
            talk.open(items.has(player, BASIC_CERTIFICATE) ? "32298-03.htm" : "32298-01.htm");
        }
    }

    private void certifyStandard(Click click) {
        final Exchanged outcome = hellbound.level() < MIN_LEVEL_FOR_STANDARD
                ? Exchanged.NOT_ENOUGH
                : items.exchange(click.player(), PRICE_OF_STANDARD, List.of(Items.item(STANDARD_CERTIFICATE, 1)));
        if (outcome != Exchanged.REFUSED) {
            click.open(outcome.isDone() ? "32298-04a.htm" : "32298-04b.htm");
        }
    }

    private void certifyPremium(Click click) {
        final Exchanged outcome = hellbound.level() < MIN_LEVEL_FOR_PREMIUM
                ? Exchanged.NOT_ENOUGH
                : items.exchange(
                        click.player(),
                        PRICE_OF_PREMIUM,
                        List.of(Items.item(PREMIUM_CERTIFICATE, 1), Items.item(MAP_OF_HELLBOUND, 1)));
        if (outcome != Exchanged.REFUSED) {
            click.open(outcome.isDone() ? "32298-06a.htm" : "32298-06b.htm");
        }
    }

    private void sellForStandard(Click click) {
        if (items.has(click.player(), STANDARD_CERTIFICATE) || items.has(click.player(), PREMIUM_CERTIFICATE)) {
            multisells.open(click.npc(), click.player(), GOODS_FOR_STANDARD);
        }
    }

    private void sellForPremium(Click click) {
        if (items.has(click.player(), PREMIUM_CERTIFICATE)) {
            multisells.open(click.npc(), click.player(), GOODS_FOR_PREMIUM);
        }
    }
}
