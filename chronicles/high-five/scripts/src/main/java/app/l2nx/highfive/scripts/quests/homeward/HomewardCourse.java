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
package app.l2nx.highfive.scripts.quests.homeward;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course of the errands for a lost traveller: give them what they need to get home, then see their family. */
@Component
@RequiredArgsConstructor
public class HomewardCourse {
    private static final int SEE_THE_FAMILY = 1;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;

    public void register(ScriptRegistration on, HomewardErrand errand) {
        final QuestRegistration quest = quests.define(on, errand.questId());

        quest.start(errand.traveller())
                .requires(player -> player.getLevel() >= errand.minLevel(), errand.page("-01a.htm"))
                .offer(errand.page("-01.htm"))
                .pages(errand.page("-03.html"))
                .requires(
                        click -> items.count(click.player(), errand.need().getId())
                                >= errand.need().getCount(),
                        errand.page("-05.htm"))
                .accept(errand.page("-04.htm"), click -> sendOff(click, errand));
        quest.talk(errand.traveller()).atStep(SEE_THE_FAMILY).open(errand.startedPage());
        quest.talk(errand.family()).atStep(SEE_THE_FAMILY).run(talk -> thank(talk, errand));
    }

    private void sendOff(QuestClick click, HomewardErrand errand) {
        items.take(click.player(), errand.need().getId(), errand.need().getCount());
        spawns.despawn(click.npc());
        click.open(errand.acceptedPage().get());
    }

    private void thank(QuestTalk talk, HomewardErrand errand) {
        final String page = errand.reward().apply(talk.player());
        talk.progress().finishRepeatable();
        talk.open(page);
    }
}
