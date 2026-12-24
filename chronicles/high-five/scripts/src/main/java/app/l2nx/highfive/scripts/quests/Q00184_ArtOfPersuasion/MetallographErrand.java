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
package app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.areas.CrumaTower.Alarm.DeviceAlarm;
import app.l2nx.highfive.scripts.quests.Q00183_RelicExploration.Q00183_RelicExploration;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The errand of Art of Persuasion and of Nikola's Cooperation: a player is offered both and does one. They differ in
 * their items and in whom they do it for.
 */
@Component
@RequiredArgsConstructor
public class MetallographErrand {
    /** The link by which the quest before leads here. */
    public static final String FIRST_PAGE = "30621-03.htm";

    private static final int MAESTRO_NIKOLA = 30621;
    private static final int RESEARCHER_LORAIN = 30673;
    private static final int DESTROYED_DEVICE = 32366;

    private static final int LORAINES_CERTIFICATE = 10362;

    private static final int MIN_LEVEL = 40;
    private static final int MAX_LEVEL_FOR_EXP_SP = 46;

    private static final int MEET_LORAIN = 1;
    private static final int HEAR_LORAIN = 2;
    private static final int SEARCH_THE_DEVICE = DeviceAlarm.STEP;
    private static final int RETURN_WITH_THE_METALLOGRAPH = 4;
    private static final int RETURN_WITH_PIECES = 5;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;

    /** @param otherChoice the quest a player can no longer do after this one */
    @Builder(toBuilder = true)
    public record Errand(
            int questId, Class<? extends Script> otherChoice, int metallograph, int brokenPieces, int map) {}

    public void register(ScriptRegistration on, Errand errand) {
        final QuestRegistration quest =
                quests.define(on, errand.questId()).items(errand.metallograph(), errand.brokenPieces(), errand.map());

        quest.start(MAESTRO_NIKOLA)
                .onlyFor(player -> mayChoose(player, errand))
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30621-02.htm")
                .offer("30621-01.htm")
                .pages(FIRST_PAGE, "30621-04.htm", "30621-05.htm")
                .accept("30621-06.htm", click -> begin(click, errand));
        quest.talk(MAESTRO_NIKOLA).atStep(MEET_LORAIN).open("30621-07.html");

        quest.talk(RESEARCHER_LORAIN).atStep(MEET_LORAIN).open("30673-01.html");
        quest.link(RESEARCHER_LORAIN, "30673-02.html").atStep(MEET_LORAIN).open();
        quest.link(RESEARCHER_LORAIN, "30673-03.html").atStep(MEET_LORAIN).run(click -> handOverTheMap(click, errand));
        quest.talk(RESEARCHER_LORAIN).atStep(HEAR_LORAIN).open("30673-04.html");
        quest.link(RESEARCHER_LORAIN, "30673-05.html").atStep(HEAR_LORAIN).run(click -> {
            click.progress().advanceTo(SEARCH_THE_DEVICE);
            click.open("30673-05.html");
        });
        quest.talk(RESEARCHER_LORAIN).atStep(SEARCH_THE_DEVICE).open("30673-06.html");
        quest.talk(RESEARCHER_LORAIN)
                .atStep(RETURN_WITH_THE_METALLOGRAPH, RETURN_WITH_PIECES)
                .open("30673-07.html");
        quest.link(RESEARCHER_LORAIN, "30673-08.html")
                .atStep(RETURN_WITH_THE_METALLOGRAPH, RETURN_WITH_PIECES)
                .open();
        quest.link(RESEARCHER_LORAIN, "30673-09.html")
                .atStep(RETURN_WITH_THE_METALLOGRAPH, RETURN_WITH_PIECES)
                .run(click -> reward(click, errand));

        quest.talk(DESTROYED_DEVICE).atStep(SEARCH_THE_DEVICE).run(this::lookAtTheDevice);
        quest.link(DESTROYED_DEVICE, "32366-03.html")
                .atStep(SEARCH_THE_DEVICE)
                .run(click -> touchTheDevice(click, on.script().getClass()));
        quest.link(DESTROYED_DEVICE, "32366-06.html")
                .atStep(SEARCH_THE_DEVICE)
                .run(click -> search(click, DeviceAlarm.OPENED, errand.metallograph(), RETURN_WITH_THE_METALLOGRAPH));
        quest.link(DESTROYED_DEVICE, "32366-08.html")
                .atStep(SEARCH_THE_DEVICE)
                .run(click -> search(click, DeviceAlarm.CRUSHED, errand.brokenPieces(), RETURN_WITH_PIECES));
    }

    private boolean mayChoose(Player player, Errand errand) {
        return quests.of(player, Q00183_RelicExploration.class).isCompleted()
                && !quests.of(player, errand.otherChoice()).isStarted()
                && !quests.of(player, errand.otherChoice()).isCompleted();
    }

    private void begin(QuestClick click, Errand errand) {
        items.give(click.player(), errand.map(), 1);
        click.open("30621-06.htm");
    }

    private void handOverTheMap(QuestClick click, Errand errand) {
        items.takeAll(click.player(), errand.map());
        click.progress().advanceTo(HEAR_LORAIN);
        click.open("30673-03.html");
    }

    private void lookAtTheDevice(QuestTalk talk) {
        switch (talk.progress().get(DeviceAlarm.OUTCOME)) {
            case DeviceAlarm.OPENED -> talk.open("32366-05.html");
            case DeviceAlarm.CRUSHED -> talk.open("32366-07.html");
            default -> {
                if (DeviceAlarm.isRinging(talk.npc())) {
                    talk.open(DeviceAlarm.isRungBy(talk.player(), talk.npc()) ? "32366-03.html" : "32366-04.html");
                } else {
                    talk.open("32366-01.html");
                }
            }
        }
    }

    private void touchTheDevice(QuestClick click, Class<? extends Script> quest) {
        if ((click.progress().get(DeviceAlarm.OUTCOME) == 0) && !DeviceAlarm.isRinging(click.npc())) {
            DeviceAlarm.ring(spawns, click.npc(), click.player(), quest);
        }
    }

    private void search(QuestClick click, int outcome, int found, int nextStep) {
        if (click.progress().get(DeviceAlarm.OUTCOME) == outcome) {
            items.give(click.player(), found, 1);
            click.progress().advanceTo(nextStep);
            click.open(outcome == DeviceAlarm.OPENED ? "32366-06.html" : "32366-08.html");
        }
    }

    private void reward(QuestClick click, Errand errand) {
        final Player player = click.player();
        final boolean brought = items.has(player, errand.metallograph());
        if (brought) {
            items.give(player, LORAINES_CERTIFICATE, 1);
        }
        click.progress().finish();
        items.rewardAdena(player, 72527);
        if (player.getLevel() < MAX_LEVEL_FOR_EXP_SP) {
            quests.rewardExperience(player, 203717, 14032);
        }
        click.open(brought ? "30673-09.html" : "30673-10.html");
    }
}
