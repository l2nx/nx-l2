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
package app.l2nx.highfive.scripts.custom.EchoCrystals;

import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * @author Plim
 */
@RequiredArgsConstructor
public final class EchoCrystals implements Script {
    private static final int KANTABILON = 31042;
    private static final int OCTAVIA = 31043;
    private static final int PRICE = 200;

    private static final List<Score> SCORES = List.of(
            // Theme of Journey
            Score.builder()
                    .itemId(4410)
                    .crystalId(4411)
                    .done("01")
                    .noAdena("02")
                    .noScore("03")
                    .build(),
            // Theme of Battle
            Score.builder()
                    .itemId(4409)
                    .crystalId(4412)
                    .done("04")
                    .noAdena("05")
                    .noScore("06")
                    .build(),
            // Theme of Love
            Score.builder()
                    .itemId(4408)
                    .crystalId(4413)
                    .done("07")
                    .noAdena("08")
                    .noScore("09")
                    .build(),
            // Theme of Solitude
            Score.builder()
                    .itemId(4420)
                    .crystalId(4414)
                    .done("10")
                    .noAdena("11")
                    .noScore("12")
                    .build(),
            // Theme of the Feast
            Score.builder()
                    .itemId(4421)
                    .crystalId(4415)
                    .done("13")
                    .noAdena("14")
                    .noScore("15")
                    .build(),
            // Theme of Comedy
            Score.builder()
                    .itemId(4419)
                    .crystalId(4417)
                    .done("16")
                    .noAdena("05")
                    .noScore("06")
                    .build(),
            // Theme of Celebration
            Score.builder()
                    .itemId(4418)
                    .crystalId(4416)
                    .done("17")
                    .noAdena("05")
                    .noScore("06")
                    .build());

    private final Items items;

    @Builder(toBuilder = true)
    private record Score(int itemId, int crystalId, String done, String noAdena, String noScore) {}

    @Override
    public void register(ScriptRegistration on) {
        on.requirePage("1.htm");
        final NpcHooks maestros = on.npc(KANTABILON, OCTAVIA).talk(talk -> talk.open("1.htm"));
        SCORES.forEach(score -> maestros.link(String.valueOf(score.itemId()), click -> makeCrystal(click, score)));
    }

    private void makeCrystal(Click click, Score score) {
        final String page;
        if (!items.has(click.player(), score.itemId())) {
            page = score.noScore();
        } else if (items.take(click.player(), Inventory.ADENA_ID, PRICE)) {
            items.give(click.player(), score.crystalId(), 1);
            page = score.done();
        } else {
            page = score.noAdena();
        }
        click.open(click.npc().getId() + "-" + page + ".htm");
    }
}
