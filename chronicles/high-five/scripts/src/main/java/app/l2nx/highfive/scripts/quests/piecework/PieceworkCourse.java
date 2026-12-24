/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.piecework;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PieceworkCourse {
    private static final int NO_LIMIT = 0;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, Piecework work) {
        final QuestRegistration quest = quests.define(on, work.questId())
                .items(work.prices().stream().mapToInt(Piecework.Price::item).toArray());

        quest.start(work.npc())
                .requires(player -> player.getLevel() >= work.minLevel(), work.page("-01.htm"))
                .offer(work.page("-02.htm"))
                .accept(work.page("-03.htm"));
        quest.talk(work.npc()).atAnyStep().run(talk -> pay(talk, work));
        quest.link(work.npc(), work.page(work.quitPage())).atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open(work.page(work.quitPage()));
        });
        quest.link(work.npc(), work.page(work.continuePage())).atAnyStep().open();

        work.drops()
                .forEach((monster, drops) ->
                        quest.kill(monster).atAnyStep().byKiller().run(kill -> collect(kill, drops)));
    }

    private void collect(QuestKill kill, List<Piecework.Drop> drops) {
        if (drops.size() == 1) {
            final Piecework.Drop only = drops.getFirst();
            items.collect(kill.player(), kill.npc(), only.item(), 1, NO_LIMIT, only.chance());
            return;
        }

        // One roll for all of them: a champion would raise the chance of each, and the later ones would never come.
        double roll = ClockBridge.random().nextDouble();
        for (Piecework.Drop drop : drops) {
            if (roll < drop.chance()) {
                items.collect(kill.player(), kill.npc(), drop.item(), 1, NO_LIMIT);
                return;
            }
            roll -= drop.chance();
        }
    }

    private void pay(QuestTalk talk, Piecework work) {
        long pieces = 0;
        long adena = 0;
        for (Piecework.Price price : work.prices()) {
            final long count = items.count(talk.player(), price.item());
            pieces += count;
            adena += count * price.adena();
        }
        if (pieces == 0) {
            talk.open(work.page("-04.html"));
            return;
        }

        String page = "-05.html";
        final Piecework.Mark mark = work.mark();
        if ((mark != null) && (pieces >= mark.pieces())) {
            if (items.has(talk.player(), mark.item())) {
                page = mark.ownedPage();
            } else {
                items.give(talk.player(), mark.item(), 1);
                page = mark.givenPage();
            }
        }
        items.rewardAdena(talk.player(), pieces >= work.bonusFrom() ? adena + work.bonus() : adena);
        for (Piecework.Price price : work.prices()) {
            items.takeAll(talk.player(), price.item());
        }
        talk.open(work.page(page));
    }
}
