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
package app.l2nx.highfive.scripts.ai.others.WeaverOlf;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Draw;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.OptionalInt;
import lombok.RequiredArgsConstructor;

/**
 * Weaver Olf removes the seal of pins, pouches, rune clips and ornaments.
 *
 * @author Gigiikun, Bloodshed, Adry_85
 */
@RequiredArgsConstructor
public final class WeaverOlf implements Script {
    private static final int OLF_KANORE = 32610;
    private static final int OLF_ADAMS = 32612;

    /** The link names the grade: 0 is C, 1 is B, 2 is A, 3 is S. */
    private static final List<Unseal> UNSEALS = List.of(
            new Unseal("0_grade_pin", 3200, 13898, 13905, 13904, 13903, 13902),
            new Unseal("1_grade_pin", 11800, 13899, 13909, 13908, 13907, 13906),
            new Unseal("2_grade_pin", 26500, 13900, 13913, 13912, 13911, 13910),
            new Unseal("3_grade_pin", 136600, 13901, 13917, 13916, 13915, 13914),
            new Unseal("0_grade_pouch", 3200, 13918, 13925, 13924, 13923, 13922),
            new Unseal("1_grade_pouch", 11800, 13919, 13929, 13928, 13927, 13926),
            new Unseal("2_grade_pouch", 26500, 13920, 13933, 13932, 13931, 13930),
            new Unseal("3_grade_pouch", 136600, 13921, 13937, 13936, 13935, 13934),
            new Unseal("2_grade_clip", 26500, 14902, 14909, 14908, 14907, 14906),
            new Unseal("3_grade_clip", 136600, 14903, 14913, 14912, 14911, 14910),
            new Unseal("2_grade_ornament", 26500, 14904, 14917, 14916, 14915, 14914),
            new Unseal("3_grade_ornament", 136600, 14905, 14921, 14920, 14919, 14918));

    /** Each attempt draws one number below {@code ROLL}; a result takes what is drawn up to and with its bound. */
    private static final int ROLL = 200;

    private static final int TOP_GRADE_UP_TO = 1;
    private static final int HIGH_GRADE_UP_TO = 10;
    private static final int MID_GRADE_UP_TO = 40;
    private static final int LOW_GRADE_UP_TO = 100;

    private final Items items;
    private final Speech speech;

    private record Unseal(String link, int price, int sealed, int topGrade, int highGrade, int midGrade, int lowGrade) {
        List<Integer> results() {
            return List.of(topGrade, highGrade, midGrade, lowGrade);
        }

        /** Every other attempt fails. */
        OptionalInt draw() {
            final int drawn = ClockBridge.random().nextInt(ROLL);
            if (drawn <= TOP_GRADE_UP_TO) {
                return OptionalInt.of(topGrade);
            }
            if (drawn <= HIGH_GRADE_UP_TO) {
                return OptionalInt.of(highGrade);
            }
            if (drawn <= MID_GRADE_UP_TO) {
                return OptionalInt.of(midGrade);
            }
            return drawn <= LOW_GRADE_UP_TO ? OptionalInt.of(lowGrade) : OptionalInt.empty();
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        registerWeaver(on, OLF_KANORE);
        registerWeaver(on, OLF_ADAMS);
    }

    private void registerWeaver(ScriptRegistration on, int weaver) {
        final NpcHooks hooks = on.npc(weaver)
                .talk(talk -> talk.open(weaver + "-1.htm"))
                .pages(weaver + "-2.htm", weaver + "-3.htm", weaver + "-4.htm", weaver + "-5.htm");
        for (Unseal unseal : UNSEALS) {
            hooks.link(unseal.link(), click -> unseal(click, unseal));
        }
    }

    private void unseal(Click click, Unseal unseal) {
        final Player player = click.player();
        if (!items.has(player, unseal.sealed())) {
            click.open(click.npc().getId() + "-no.htm");
            return;
        }

        final Draw draw = items.exchangeForOneOf(
                player,
                List.of(Items.adena(unseal.price()), Items.item(unseal.sealed(), 1)),
                unseal.results(),
                unseal::draw);
        if (draw.outcome() == Exchanged.NOT_ENOUGH) {
            click.open(click.npc().getId() + "-low.htm");
        } else if (draw.outcome().isDone() && draw.itemId().isEmpty()) {
            speech.say(click.npc(), NpcStringId.WHAT_A_PREDICAMENT_MY_ATTEMPTS_WERE_UNSUCCESSFUL);
        }
    }
}
