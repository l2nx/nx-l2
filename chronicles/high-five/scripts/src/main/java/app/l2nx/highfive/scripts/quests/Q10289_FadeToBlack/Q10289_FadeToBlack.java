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
package app.l2nx.highfive.scripts.quests.Q10289_FadeToBlack;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10288_SecretMission.Q10288_SecretMission;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Fade to Black (10289)
 * @author Plim
 */
@RequiredArgsConstructor
public final class Q10289_FadeToBlack implements Script {
    // NPC
    private static final int GREYMORE = 32757;

    // Items
    private static final int MARK_OF_SPLENDOR = 15527;
    private static final int MARK_OF_DARKNESS = 15528;

    // Monster
    private static final int ANAYS = 25701;

    // Rewards: the recipes of Moirai armor are numbered in a row, as are the links that choose them
    private static final int FIRST_RECIPE = 15775;
    private static final int FIRST_CHOICE = 11;
    private static final int[] ADENA_WITH_THE_RECIPE = {
        420920, 420920, 420920, 0, 168360, 168360, 252540, 357780, 357780, 505100,
        505100, 505100, 505100, 505100, 505100, 496680, 496680, 563860, 509040, 454240,
    };

    // Misc
    private static final int MIN_LEVEL = 82;

    private static final int KILL_ANAYS = 1;
    private static final int RETURN_WITH_DARKNESS = 2;
    private static final int RETURN_WITH_SPLENDOR = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10289).items(MARK_OF_SPLENDOR, MARK_OF_DARKNESS);

        quest.start(GREYMORE)
                .requires(this::isReady, "32757-00.htm")
                .offer("32757-01.htm")
                .pages("32757-02.htm")
                .accept("32757-03.htm");
        quest.talk(GREYMORE).atStep(KILL_ANAYS).open("32757-04.html");
        quest.talk(GREYMORE).atStep(RETURN_WITH_DARKNESS, RETURN_WITH_SPLENDOR).open("32757-05.html");
        quest.talkAfterwards(GREYMORE).open("32757-10.html");
        quest.link(GREYMORE, "32757-06.html").atAnyStep().run(this::askAboutTheMark);
        for (int choice = 0; choice < ADENA_WITH_THE_RECIPE.length; choice++) {
            final int chosen = choice;
            quest.link(GREYMORE, Integer.toString(FIRST_CHOICE + choice))
                    .atStep(RETURN_WITH_SPLENDOR)
                    .run(click -> reward(click, chosen));
        }

        quest.kill(ANAYS).atStep(KILL_ANAYS).byEveryMember().runTogether(this::shareTheMarks);
    }

    private boolean isReady(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q10288_SecretMission.class).isCompleted();
    }

    private void askAboutTheMark(QuestClick click) {
        if (click.progress().isAtStep(RETURN_WITH_DARKNESS) && items.has(click.player(), MARK_OF_DARKNESS)) {
            click.open("32757-07.html");
        } else if (click.progress().isAtStep(RETURN_WITH_SPLENDOR) && items.has(click.player(), MARK_OF_SPLENDOR)) {
            click.open("32757-08.html");
        } else {
            click.open("32757-06.html");
        }
    }

    private void reward(QuestClick click, int choice) {
        final Player player = click.player();
        if (!items.has(player, MARK_OF_SPLENDOR)) {
            return;
        }

        items.reward(player, FIRST_RECIPE + choice, 1);
        if (ADENA_WITH_THE_RECIPE[choice] > 0) {
            items.rewardAdena(player, ADENA_WITH_THE_RECIPE[choice]);
        }
        final long marksOfDarkness = items.count(player, MARK_OF_DARKNESS);
        if (marksOfDarkness > 0) {
            quests.rewardExperience(player, 55983 * marksOfDarkness, 136500 * (int) marksOfDarkness);
        }
        click.progress().finish();
        click.open("32757-09.html");
    }

    /** One lucky player gets the good mark, the others the bad one. */
    private void shareTheMarks(List<QuestKill> kills) {
        final QuestKill lucky = kills.get(ClockBridge.random().nextInt(kills.size()));
        for (QuestKill kill : kills) {
            final boolean isLucky = kill == lucky;
            items.give(kill.player(), isLucky ? MARK_OF_SPLENDOR : MARK_OF_DARKNESS, 1);
            kill.progress().advanceTo(isLucky ? RETURN_WITH_SPLENDOR : RETURN_WITH_DARKNESS);
        }
    }
}
