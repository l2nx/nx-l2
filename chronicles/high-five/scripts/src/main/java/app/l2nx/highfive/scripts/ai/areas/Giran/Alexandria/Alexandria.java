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
package app.l2nx.highfive.scripts.ai.areas.Giran.Alexandria;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Draw;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * Alexandria, the armor merchant of Giran, trades a little angel or a little devil for a pile of things.
 *
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Alexandria implements Script {
    private static final int ALEXANDRIA = 30098;
    private static final List<ItemHolder> PRICE = List.of(
            Items.adena(7_500_000),
            Items.item(5094, 50),
            Items.item(6471, 25),
            Items.item(9814, 4),
            Items.item(9815, 3),
            Items.item(9816, 5),
            Items.item(9817, 5));
    private static final int FIRST_LITTLE_ANGEL = 10315;
    private static final int FIRST_LITTLE_DEVIL = 10321;

    /** Of a thousand, for the six of a kind in the order of their ids. */
    private static final List<Integer> CHANCES = List.of(600, 10, 10, 5, 5, 370);

    /** Comes with the first of a kind. */
    private static final int ADDITION = 10408;

    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ALEXANDRIA)
                .firstTalk("30098.html")
                .pages("30098-02.html")
                .link("littleAngel", click -> trade(click, FIRST_LITTLE_ANGEL))
                .link("littleDevil", click -> trade(click, FIRST_LITTLE_DEVIL));
    }

    private void trade(Click click, int firstOfTheKind) {
        final List<Integer> kind = IntStream.range(firstOfTheKind, firstOfTheKind + CHANCES.size())
                .boxed()
                .toList();
        final Draw draw = items.exchangeForOneOf(click.player(), PRICE, kind, () -> OptionalInt.of(kind.get(drawn())));
        if (draw.outcome() == Exchanged.NOT_ENOUGH) {
            click.open("30098-04.html");
        } else if (draw.outcome().isDone()) {
            final boolean withAddition = draw.itemId().orElseThrow() == firstOfTheKind;
            if (withAddition) {
                items.give(click.player(), ADDITION, 1);
            }
            click.open(withAddition ? "30098-03a.html" : "30098-03.html");
        }
    }

    private static int drawn() {
        int left = ClockBridge.random().nextInt(1000);
        int number = 0;
        while (left >= CHANCES.get(number)) {
            left -= CHANCES.get(number++);
        }
        return number;
    }
}
