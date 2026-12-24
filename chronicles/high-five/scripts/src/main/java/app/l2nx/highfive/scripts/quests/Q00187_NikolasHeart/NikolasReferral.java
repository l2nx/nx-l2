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
package app.l2nx.highfive.scripts.quests.Q00187_NikolasHeart;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.function.Consumer;
import java.util.function.Predicate;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The course of Nikola's Heart and of Seal Removal: Lorain sends the player to Nikola, and Nikola sends them on to
 * somebody who can help and pays at the end.
 */
@Component
@RequiredArgsConstructor
public class NikolasReferral {
    public static final int MAESTRO_NIKOLA = 30621;
    private static final int RESEARCHER_LORAIN = 30673;

    private static final int MIN_LEVEL = 41;
    private static final int MAX_LEVEL_FOR_EXP_SP = 47;

    private static final int VISIT_NIKOLA = 1;
    public static final int VISIT_THE_HELPER = 2;

    private final Quests quests;
    private final Items items;

    /**
     * @param helper the NPC Nikola sends the player to
     * @param find what Lorain hands to the player at the start
     * @param nikolasWaitingPage what Nikola says once the player is on the way to the helper
     */
    @Builder(toBuilder = true)
    public record Referral(int questId, int helper, int find, long adena, String nikolasWaitingPage) {}

    /**
     * @param mayBegin who Lorain speaks of the quest to
     * @param accepted what else happens at the yes
     */
    public QuestRegistration register(
            ScriptRegistration on, Referral referral, Predicate<Player> mayBegin, Consumer<QuestClick> accepted) {
        final QuestRegistration quest = quests.define(on, referral.questId()).items(referral.find());
        final int helper = referral.helper();

        quest.start(RESEARCHER_LORAIN)
                .onlyFor(mayBegin)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30673-02.htm")
                .offer("30673-01.htm")
                .accept("30673-03.htm", click -> {
                    items.give(click.player(), referral.find(), 1);
                    accepted.accept(click);
                    click.open("30673-03.htm");
                });
        quest.talk(RESEARCHER_LORAIN).atAnyStep().open("30673-04.html");
        quest.giveAgain(items, RESEARCHER_LORAIN, referral.find(), VISIT_NIKOLA, VISIT_THE_HELPER);

        quest.talk(MAESTRO_NIKOLA).atStep(VISIT_NIKOLA).open("30621-01.html");
        quest.link(MAESTRO_NIKOLA, "30621-02.html").atStep(VISIT_NIKOLA).open();
        quest.link(MAESTRO_NIKOLA, "30621-03.html").atStep(VISIT_NIKOLA).run(click -> {
            click.progress().advanceTo(VISIT_THE_HELPER);
            click.open("30621-03.html");
        });
        quest.talk(MAESTRO_NIKOLA).atStep(VISIT_THE_HELPER).open(referral.nikolasWaitingPage());

        quest.talk(helper).atStep(VISIT_THE_HELPER).open(helper + "-01.html");
        quest.link(helper, helper + "-02.html").atStep(VISIT_THE_HELPER).open();
        quest.link(helper, helper + "-03.html").atStep(VISIT_THE_HELPER).run(click -> reward(click, referral));
        return quest;
    }

    private void reward(QuestClick click, Referral referral) {
        final Player player = click.player();
        items.rewardAdena(player, referral.adena());
        if (player.getLevel() < MAX_LEVEL_FOR_EXP_SP) {
            quests.rewardExperience(player, 285935, 18711);
        }
        click.progress().finish();
        click.open(referral.helper() + "-03.html");
    }
}
