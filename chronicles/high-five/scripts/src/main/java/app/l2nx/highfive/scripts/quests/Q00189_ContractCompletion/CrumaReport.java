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
package app.l2nx.highfive.scripts.quests.Q00189_ContractCompletion;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The course of Contract Completion and of Vain Conclusion: what was read from the metal plate goes to Lorain, who
 * sends the player to ask Shegfield about the Cruma, and Kusto pays at the end.
 */
@Component
@RequiredArgsConstructor
public class CrumaReport {
    private static final int SHEGFIELD = 30068;
    private static final int HEAD_BLACKSMITH_KUSTO = 30512;
    private static final int RESEARCHER_LORAIN = 30673;

    private static final int MIN_LEVEL = 42;
    private static final int MAX_LEVEL_FOR_EXP_SP = 48;

    private static final int BRING_TO_LORAIN = 1;
    private static final int VISIT_SHEGFIELD = 2;
    private static final int RETURN_TO_LORAIN = 3;
    private static final int RETURN_TO_KUSTO = 4;

    private final Quests quests;
    private final Items items;

    /**
     * @param previous the quest that has to be completed before
     * @param client the NPC who gives the quest
     * @param findings what the client hands to the player for Lorain
     * @param pagesBeforeYes the pages between the offer and the answer
     */
    @Builder(toBuilder = true)
    public record Report(
            int questId,
            Class<? extends Script> previous,
            int client,
            int findings,
            long adena,
            String offerPage,
            String lowLevelPage,
            List<String> pagesBeforeYes,
            String acceptedPage,
            String waitingPage) {}

    public void register(ScriptRegistration on, Report report) {
        final QuestRegistration quest = quests.define(on, report.questId()).items(report.findings());

        quest.start(report.client())
                .onlyFor(player -> quests.of(player, report.previous()).isCompleted())
                .requires(player -> player.getLevel() >= MIN_LEVEL, report.lowLevelPage())
                .offer(report.offerPage())
                .pages(report.pagesBeforeYes().toArray(String[]::new))
                .accept(report.acceptedPage(), click -> {
                    items.give(click.player(), report.findings(), 1);
                    click.open(report.acceptedPage());
                });
        quest.talk(report.client()).atAnyStep().open(report.waitingPage());
        quest.giveAgain(items, report.client(), report.findings(), BRING_TO_LORAIN);

        quest.talk(RESEARCHER_LORAIN).atStep(BRING_TO_LORAIN).open("30673-01.html");
        quest.link(RESEARCHER_LORAIN, "30673-02.html")
                .atStep(BRING_TO_LORAIN)
                .run(click -> handOver(click, report.findings()));
        quest.talk(RESEARCHER_LORAIN).atStep(VISIT_SHEGFIELD).open("30673-03.html");
        quest.talk(RESEARCHER_LORAIN).atStep(RETURN_TO_LORAIN).run(this::sendToKusto);
        quest.talk(RESEARCHER_LORAIN).atStep(RETURN_TO_KUSTO).open("30673-05.html");

        quest.talk(SHEGFIELD).atStep(VISIT_SHEGFIELD).open("30068-01.html");
        quest.link(SHEGFIELD, "30068-02.html").atStep(VISIT_SHEGFIELD).open();
        quest.link(SHEGFIELD, "30068-03.html").atStep(VISIT_SHEGFIELD).run(click -> {
            click.progress().advanceTo(RETURN_TO_LORAIN);
            click.open("30068-03.html");
        });
        quest.talk(SHEGFIELD).atStep(RETURN_TO_LORAIN).open("30068-04.html");

        quest.talk(HEAD_BLACKSMITH_KUSTO).atStep(RETURN_TO_KUSTO).open("30512-01.html");
        quest.link(HEAD_BLACKSMITH_KUSTO, "30512-02.html")
                .atStep(RETURN_TO_KUSTO)
                .run(click -> reward(click, report.adena()));
    }

    private void handOver(QuestClick click, int findings) {
        click.progress().advanceTo(VISIT_SHEGFIELD);
        items.takeAll(click.player(), findings);
        click.open("30673-02.html");
    }

    private void sendToKusto(QuestTalk talk) {
        talk.progress().advanceTo(RETURN_TO_KUSTO);
        talk.open("30673-04.html");
    }

    private void reward(QuestClick click, long adena) {
        final Player player = click.player();
        items.rewardAdena(player, adena);
        if (player.getLevel() < MAX_LEVEL_FOR_EXP_SP) {
            quests.rewardExperience(player, 309467, 20614);
        }
        click.progress().finish();
        click.open("30512-02.html");
    }
}
