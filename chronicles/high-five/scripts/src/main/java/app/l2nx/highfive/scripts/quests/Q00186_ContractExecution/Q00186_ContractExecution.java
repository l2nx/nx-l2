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
package app.l2nx.highfive.scripts.quests.Q00186_ContractExecution;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.Q00184_ArtOfPersuasion;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Contract Execution (186)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00186_ContractExecution implements Script {
    // NPCs
    private static final int MAESTRO_NIKOLA = 30621;
    private static final int RESEARCHER_LORAIN = 30673;
    private static final int BLUEPRINT_SELLER_LUKA = 31437;

    // Items
    private static final int LORAINES_CERTIFICATE = 10362;
    private static final int METALLOGRAPH_RESEARCH_REPORT = 10366;
    private static final int LETO_LIZARDMAN_ACCESSORY = 10367;

    // Misc
    private static final int MIN_LEVEL = 41;
    private static final int MAX_LEVEL_FOR_EXP_SP = 47;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_AN_ACCESSORY = Map.of(
            20577, 0.40, // Leto Lizardman
            20578, 0.44, // Leto Lizardman Archer
            20579, 0.46, // Leto Lizardman Soldier
            20580, 0.88, // Leto Lizardman Warrior
            20581, 0.50, // Leto Lizardman Shaman
            20582, 1.0); // Leto Lizardman Overlord

    private static final int BRING_THE_REPORT = 1;
    private static final int FIND_AN_ACCESSORY = 2;

    // The journal of the client has no step for it.
    private static final QuestCounter SHOWN_TO_LUKA = QuestCounter.named("shownToLuka");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 186).items(METALLOGRAPH_RESEARCH_REPORT, LETO_LIZARDMAN_ACCESSORY);

        quest.start(RESEARCHER_LORAIN)
                .onlyFor(this::hasTheCertificate)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30673-02.htm")
                .offer("30673-01.htm")
                .accept("30673-03.htm", this::begin);
        quest.talk(RESEARCHER_LORAIN).atAnyStep().open("30673-04.html");

        quest.talk(MAESTRO_NIKOLA).atStep(BRING_THE_REPORT).open("30621-01.html");
        quest.link(MAESTRO_NIKOLA, "30621-02.html").atStep(BRING_THE_REPORT).open();
        quest.link(MAESTRO_NIKOLA, "30621-03.html").atStep(BRING_THE_REPORT).run(this::handOverTheReport);
        quest.talk(MAESTRO_NIKOLA).atStep(FIND_AN_ACCESSORY).open("30621-04.html");

        quest.talk(BLUEPRINT_SELLER_LUKA).atStep(FIND_AN_ACCESSORY).run(this::askForTheAccessory);
        quest.link(BLUEPRINT_SELLER_LUKA, "31437-03.html")
                .atStep(FIND_AN_ACCESSORY)
                .run(this::offerTheAccessory);
        quest.link(BLUEPRINT_SELLER_LUKA, "31437-04.html")
                .atStep(FIND_AN_ACCESSORY)
                .run(this::showTheAccessory);
        quest.link(BLUEPRINT_SELLER_LUKA, "31437-06.html")
                .atStep(FIND_AN_ACCESSORY)
                .run(this::reward);

        CHANCES_OF_AN_ACCESSORY.forEach((lizardman, chance) -> quest.kill(lizardman)
                .atStep(FIND_AN_ACCESSORY)
                .byKiller()
                .run(kill -> items.collect(kill.player(), kill.npc(), LETO_LIZARDMAN_ACCESSORY, 1, 1, chance)));
    }

    private boolean hasTheCertificate(Player player) {
        return quests.of(player, Q00184_ArtOfPersuasion.class).isCompleted() && items.has(player, LORAINES_CERTIFICATE);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), METALLOGRAPH_RESEARCH_REPORT, 1);
        items.takeAll(click.player(), LORAINES_CERTIFICATE);
        click.open("30673-03.htm");
    }

    private void handOverTheReport(QuestClick click) {
        click.progress().advanceTo(FIND_AN_ACCESSORY);
        click.open("30621-03.html");
    }

    private void askForTheAccessory(QuestTalk talk) {
        if (talk.progress().get(SHOWN_TO_LUKA) > 0) {
            talk.open("31437-05.html");
        } else {
            talk.open(items.has(talk.player(), LETO_LIZARDMAN_ACCESSORY) ? "31437-02.html" : "31437-01.html");
        }
    }

    private void offerTheAccessory(QuestClick click) {
        if (items.has(click.player(), LETO_LIZARDMAN_ACCESSORY)) {
            click.open("31437-03.html");
        }
    }

    private void showTheAccessory(QuestClick click) {
        if (items.has(click.player(), LETO_LIZARDMAN_ACCESSORY)) {
            click.progress().set(SHOWN_TO_LUKA, 1);
            click.open("31437-04.html");
        }
    }

    private void reward(QuestClick click) {
        if (click.progress().get(SHOWN_TO_LUKA) > 0) {
            items.rewardAdena(click.player(), 105083);
            if (click.player().getLevel() < MAX_LEVEL_FOR_EXP_SP) {
                quests.rewardExperience(click.player(), 285935, 18711);
            }
            click.progress().finish();
            click.open("31437-06.html");
        }
    }
}
