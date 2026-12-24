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
package app.l2nx.highfive.scripts.quests.Q00249_PoisonedPlainsOfTheLizardmen;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Poisoned Plains of the Lizardmen (249)
 * @author Gnacik
 * @version 2010-08-04 Based on Freya PTS
 */
@RequiredArgsConstructor
public final class Q00249_PoisonedPlainsOfTheLizardmen implements Script {
    // NPCs
    private static final int MOUEN = 30196;
    private static final int JOHNNY = 32744;

    // Misc
    private static final int MIN_LEVEL = 82;

    private static final int TALK_TO_JOHNNY = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 249);

        quest.start(MOUEN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30196-00.htm")
                .offer("30196-01.htm")
                .pages("30196-02.htm")
                .accept("30196-03.htm");
        quest.talk(MOUEN).atStep(TALK_TO_JOHNNY).open("30196-04.htm");
        quest.talkAfterwards(MOUEN).open("30196-05.htm");

        quest.talk(JOHNNY).atStep(TALK_TO_JOHNNY).open("32744-01.htm");
        quest.talkAfterwards(JOHNNY).open("32744-04.htm");
        quest.link(JOHNNY, "32744-02.htm").atStep(TALK_TO_JOHNNY).open();
        quest.link(JOHNNY, "32744-03.htm").atStep(TALK_TO_JOHNNY).run(this::reward);
    }

    private void reward(QuestClick click) {
        items.rewardAdena(click.player(), 83056);
        quests.rewardExperience(click.player(), 477496, 58743);
        click.progress().finish();
        click.open("32744-03.htm");
    }
}
