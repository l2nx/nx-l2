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
package app.l2nx.highfive.scripts.quests.Q00062_PathOfTheTrooper;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Trooper (62)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00062_PathOfTheTrooper implements Script {
    // NPCs
    private static final int MASTER_SHUBAIN = 32194;
    private static final int MASTER_GWAIN = 32197;

    // Items
    private static final int FELIM_LIZARDMAN_HEAD = 9749;
    private static final int VENOMOUS_SPIDERS_LEG = 9750;
    private static final int TUMRAN_BUGBEAR_HEART = 9751;
    private static final int SHUBAINS_RECOMMENDATION = 9752;

    // Reward
    private static final int GWAINS_RECOMMENDATION = 9753;

    // Monster
    private static final int FELIM_LIZARDMAN_WARRIOR = 20014;
    private static final int VENOMOUS_SPIDER = 20038;
    private static final int TUMRAN_BUGBEAR = 20062;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int HEADS_NEEDED = 5;
    private static final int LEGS_NEEDED = 10;
    private static final double HEART_CHANCE = 0.5;

    private static final int MEET_SHUBAIN = 1;
    private static final int HUNT_LIZARDMEN = 2;
    private static final int HUNT_SPIDERS = 3;
    private static final int RETURN_TO_GWAIN = 4;
    private static final int HUNT_THE_BUGBEAR = 5;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 62)
                .items(FELIM_LIZARDMAN_HEAD, VENOMOUS_SPIDERS_LEG, TUMRAN_BUGBEAR_HEART, SHUBAINS_RECOMMENDATION);

        quest.start(MASTER_GWAIN)
                .requires(player -> player.getRace() == Race.KAMAEL, "32197-04.html")
                .requires(player -> player.getPlayerClass() == PlayerClass.MALE_SOLDIER, "32197-03.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32197-02.html")
                .offer("32197-01.htm")
                .accept("ACCEPT", click -> click.open("32197-06.htm"));
        quest.talk(MASTER_GWAIN)
                .atStep(MEET_SHUBAIN, HUNT_LIZARDMEN, HUNT_SPIDERS)
                .open("32197-07.html");
        quest.talk(MASTER_GWAIN).atStep(RETURN_TO_GWAIN).run(this::takeTheRecommendation);
        quest.talk(MASTER_GWAIN).atStep(HUNT_THE_BUGBEAR).run(this::reward);
        quest.talkAfterwards(MASTER_GWAIN).open("32197-05.html");

        quest.talk(MASTER_SHUBAIN).atStep(MEET_SHUBAIN).open("32194-01.html");
        quest.link(MASTER_SHUBAIN, "32194-02.html").atStep(MEET_SHUBAIN).run(this::beginTheTraining);
        quest.talk(MASTER_SHUBAIN).atStep(HUNT_LIZARDMEN).run(this::takeTheHeads);
        quest.talk(MASTER_SHUBAIN).atStep(HUNT_SPIDERS).run(this::takeTheLegs);
        quest.talk(MASTER_SHUBAIN).atStep(RETURN_TO_GWAIN).open("32194-07.html");
        quest.giveAgain(items, MASTER_SHUBAIN, SHUBAINS_RECOMMENDATION, RETURN_TO_GWAIN);

        quest.kill(FELIM_LIZARDMAN_WARRIOR)
                .atStep(HUNT_LIZARDMEN)
                .byKiller()
                .run(kill -> items.collect(kill.player(), kill.npc(), FELIM_LIZARDMAN_HEAD, 1, HEADS_NEEDED));
        quest.kill(VENOMOUS_SPIDER)
                .atStep(HUNT_SPIDERS)
                .byKiller()
                .run(kill -> items.collect(kill.player(), kill.npc(), VENOMOUS_SPIDERS_LEG, 1, LEGS_NEEDED));
        quest.kill(TUMRAN_BUGBEAR)
                .atStep(HUNT_THE_BUGBEAR)
                .byKiller()
                .run(kill -> items.collect(kill.player(), kill.npc(), TUMRAN_BUGBEAR_HEART, 1, 1, HEART_CHANCE));
    }

    private void beginTheTraining(QuestClick click) {
        click.progress().advanceTo(HUNT_LIZARDMEN);
        click.open("32194-02.html");
    }

    private void takeTheHeads(QuestTalk talk) {
        if (items.count(talk.player(), FELIM_LIZARDMAN_HEAD) < HEADS_NEEDED) {
            talk.open("32194-03.html");
        } else {
            items.takeAll(talk.player(), FELIM_LIZARDMAN_HEAD);
            talk.progress().advanceTo(HUNT_SPIDERS);
            talk.open("32194-04.html");
        }
    }

    private void takeTheLegs(QuestTalk talk) {
        if (items.count(talk.player(), VENOMOUS_SPIDERS_LEG) < LEGS_NEEDED) {
            talk.open("32194-05.html");
        } else {
            items.takeAll(talk.player(), VENOMOUS_SPIDERS_LEG);
            items.give(talk.player(), SHUBAINS_RECOMMENDATION, 1);
            talk.progress().advanceTo(RETURN_TO_GWAIN);
            talk.open("32194-06.html");
        }
    }

    private void takeTheRecommendation(QuestTalk talk) {
        items.takeAll(talk.player(), SHUBAINS_RECOMMENDATION);
        talk.progress().advanceTo(HUNT_THE_BUGBEAR);
        talk.open("32197-08.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, TUMRAN_BUGBEAR_HEART)) {
            talk.open("32197-09.html");
            return;
        }

        items.rewardAdena(player, 163800);
        items.give(player, GWAINS_RECOMMENDATION, 1);
        rewardExperience(player);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("32197-10.html");
    }

    /** The higher the level, the less. */
    private void rewardExperience(Player player) {
        final int level = player.getLevel();
        if (level >= 20) {
            quests.rewardExperience(player, 320534, 20848);
        } else if (level == 19) {
            quests.rewardExperience(player, 456128, 27546);
        } else {
            quests.rewardExperience(player, 591724, 34244);
        }
    }
}
