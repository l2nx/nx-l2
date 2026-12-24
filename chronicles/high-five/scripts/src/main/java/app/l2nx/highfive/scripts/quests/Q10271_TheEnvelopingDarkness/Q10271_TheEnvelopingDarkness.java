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
package app.l2nx.highfive.scripts.quests.Q10271_TheEnvelopingDarkness;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10269_ToTheSeedOfDestruction.Q10269_ToTheSeedOfDestruction;
import lombok.RequiredArgsConstructor;

/**
 * The Enveloping Darkness (10271)
 * @author Gladicek
 */
@RequiredArgsConstructor
public final class Q10271_TheEnvelopingDarkness implements Script {
    // NPCs
    private static final int ORBYU = 32560;
    private static final int EL = 32556;
    private static final int MEDIBAL_CORPSE = 32528;

    // Item
    private static final int MEDIBAL_DOCUMENT = 13852;

    // Misc
    private static final int MIN_LEVEL = 75;

    private static final int SEE_EL = 1;
    private static final int FIND_THE_DOCUMENTS = 2;
    private static final int RETURN_TO_EL = 3;
    private static final int RETURN_TO_ORBYU = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10271).items(MEDIBAL_DOCUMENT);

        quest.start(ORBYU)
                .requires(this::isReady, "32560-02.html")
                .offer("32560-01.htm")
                .pages("32560-04.htm")
                .accept("32560-05.html");
        quest.talk(ORBYU).atStep(SEE_EL).open("32560-05.html");
        quest.talk(ORBYU).atStep(FIND_THE_DOCUMENTS).open("32560-06.html");
        quest.talk(ORBYU).atStep(RETURN_TO_EL).open("32560-07.html");
        quest.talk(ORBYU).atStep(RETURN_TO_ORBYU).run(this::reward);
        quest.talkAfterwards(ORBYU).open("32560-03.html");

        quest.talk(EL).atStep(SEE_EL).open("32556-01.html");
        quest.link(EL, "32556-03.html", "32556-04.html", "32556-05.html")
                .atStep(SEE_EL)
                .open();
        quest.link(EL, "32556-06.html").atStep(SEE_EL).run(this::sendForDocuments);
        quest.talk(EL).atStep(FIND_THE_DOCUMENTS).open("32556-07.html");
        quest.talk(EL).atStep(RETURN_TO_EL).open("32556-08.html");
        quest.link(EL, "32556-09.html").atStep(RETURN_TO_EL).run(this::handOverDocuments);
        quest.talk(EL).atStep(RETURN_TO_ORBYU).open("32556-09.html");
        quest.talkAfterwards(EL).open("32556-02.html");

        quest.talk(MEDIBAL_CORPSE).atStep(FIND_THE_DOCUMENTS).run(this::search);
        quest.talk(MEDIBAL_CORPSE).atStep(RETURN_TO_EL).run(this::searchAgain);
        quest.talk(MEDIBAL_CORPSE).atStep(RETURN_TO_ORBYU).open("32528-03.html");
        quest.talkAfterwards(MEDIBAL_CORPSE).open("32528-02.html");
    }

    private boolean isReady(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q10269_ToTheSeedOfDestruction.class).isCompleted();
    }

    private void sendForDocuments(QuestClick click) {
        click.progress().advanceTo(FIND_THE_DOCUMENTS);
        click.open("32556-06.html");
    }

    private void search(QuestTalk talk) {
        talk.progress().advanceTo(RETURN_TO_EL);
        items.give(talk.player(), MEDIBAL_DOCUMENT, 1);
        talk.open("32528-01.html");
    }

    /** El takes the documents only, so who has lost them finds them here again. */
    private void searchAgain(QuestTalk talk) {
        if (items.has(talk.player(), MEDIBAL_DOCUMENT)) {
            talk.open("32528-03.html");
            return;
        }

        items.give(talk.player(), MEDIBAL_DOCUMENT, 1);
        talk.open("32528-01.html");
    }

    private void handOverDocuments(QuestClick click) {
        if (items.has(click.player(), MEDIBAL_DOCUMENT)) {
            items.takeAll(click.player(), MEDIBAL_DOCUMENT);
            click.progress().advanceTo(RETURN_TO_ORBYU);
        }

        click.open("32556-09.html");
    }

    private void reward(QuestTalk talk) {
        items.rewardAdena(talk.player(), 62516);
        quests.rewardExperience(talk.player(), 377403, 37867);
        talk.progress().finish();
        talk.open("32560-08.html");
    }
}
