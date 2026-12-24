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
package app.l2nx.highfive.scripts.quests.Q00139_ShadowFoxPart1;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00138_TempleChampionPart2.Q00138_TempleChampionPart2;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * Shadow Fox - 1 (139)
 * @author Nono
 */
@RequiredArgsConstructor
public final class Q00139_ShadowFoxPart1 implements Script {
    // NPC
    private static final int MIA = 30896;

    // Monsters
    private static final int[] MOBS = {
        20784, // Tasaba Lizardman
        20785, // Tasaba Lizardman Shaman
        21639, // Tasaba Lizardman
        21640, // Tasaba Lizardman Shaman
    };

    // Items
    private static final int FRAGMENT = 10345;
    private static final int CHEST = 10346;
    private static final int FRAGMENTS_NEEDED = 10;
    private static final int NO_LIMIT = 0;

    // Misc
    private static final int MIN_LEVEL = 37;
    private static final int MAX_REWARD_LEVEL = 42;
    private static final int DROP_PERCENT = 68;
    /** One drop in this many is the chest, the others are pieces of its key. */
    private static final int DROPS_FOR_A_CHEST = 11;

    private static final int TRIES_OF_THE_KEY = 20;
    private static final int TRIES_THAT_FAIL = 3;

    private static final int CONTACT_QUALIFICATION = 1;
    private static final int FIND_THE_RECORDS_CHEST = 2;

    private static final QuestCounter REQUEST_HEARD = QuestCounter.named("requestHeard");
    private static final QuestCounter EVIDENCE_HANDED_IN = QuestCounter.named("evidenceHandedIn");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 139).items(FRAGMENT, CHEST);

        quest.start(MIA)
                .requires(
                        player -> quests.of(player, Q00138_TempleChampionPart2.class)
                                .isCompleted(),
                        "30896-00.html")
                .offer("30896-01.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30896-03.htm")
                .link("30896-02.htm", player -> player.getLevel() < MIN_LEVEL ? "30896-03.htm" : "30896-02.htm")
                .accept("30896-04.htm");

        registerRequest(quest);
        registerEvidence(quest);
    }

    private void registerRequest(QuestRegistration quest) {
        quest.talk(MIA)
                .atStep(CONTACT_QUALIFICATION)
                .run(talk -> talk.open(talk.progress().get(REQUEST_HEARD) == 1 ? "30896-11.html" : "30896-05.html"));
        quest.link(
                        MIA,
                        "30896-06.html",
                        "30896-07.html",
                        "30896-08.html",
                        "30896-09.html",
                        "30896-10.html",
                        "30896-12.html")
                .atStep(CONTACT_QUALIFICATION)
                .open();
        quest.link(MIA, "30896-11.html").atStep(CONTACT_QUALIFICATION).run(click -> {
            click.progress().set(REQUEST_HEARD, 1);
            click.open("30896-11.html");
        });
        quest.link(MIA, "30896-13.html").atStep(CONTACT_QUALIFICATION).run(click -> {
            if (click.progress().get(REQUEST_HEARD) == 1) {
                click.progress().advanceTo(FIND_THE_RECORDS_CHEST);
                click.open("30896-13.html");
            }
        });
    }

    private void registerEvidence(QuestRegistration quest) {
        quest.kill(MOBS)
                .atStep(FIND_THE_RECORDS_CHEST)
                .byRandomMember(this::stillSearches)
                .run(this::search);
        quest.talk(MIA).atStep(FIND_THE_RECORDS_CHEST).run(this::askForTheEvidence);
        quest.link(MIA, "30896-17.html").atStep(FIND_THE_RECORDS_CHEST).run(this::tryTheKey);
        quest.link(MIA, "30896-18.html").atStep(FIND_THE_RECORDS_CHEST).run(click -> {
            if (click.progress().get(EVIDENCE_HANDED_IN) == 1) {
                click.open("30896-18.html");
            }
        });
        quest.link(MIA, "30896-19.html").atStep(FIND_THE_RECORDS_CHEST).run(this::reward);
    }

    private boolean stillSearches(Player player) {
        return quests.of(player, Q00139_ShadowFoxPart1.class).get(EVIDENCE_HANDED_IN) == 0;
    }

    private void search(QuestKill kill) {
        final RandomGenerator random = ClockBridge.random();
        if (random.nextInt(100) < DROP_PERCENT) {
            final int found = random.nextInt(DROPS_FOR_A_CHEST) == 0 ? CHEST : FRAGMENT;
            items.collect(kill.player(), kill.npc(), found, 1, NO_LIMIT);
        }
    }

    private boolean hasTheEvidence(Player player) {
        return (items.count(player, FRAGMENT) >= FRAGMENTS_NEEDED) && items.has(player, CHEST);
    }

    private void askForTheEvidence(QuestTalk talk) {
        if (talk.progress().get(EVIDENCE_HANDED_IN) == 1) {
            talk.open("30896-18.html");
        } else {
            talk.open(hasTheEvidence(talk.player()) ? "30896-15.html" : "30896-14.html");
        }
    }

    private void tryTheKey(QuestClick click) {
        final Player player = click.player();
        if (!hasTheEvidence(player)) {
            click.open("30896-14.html");
        } else if (ClockBridge.random().nextInt(TRIES_OF_THE_KEY) < TRIES_THAT_FAIL) {
            items.take(player, FRAGMENT, FRAGMENTS_NEEDED);
            items.take(player, CHEST, 1);
            click.open("30896-16.html");
        } else {
            items.takeAll(player, FRAGMENT, CHEST);
            click.progress().set(EVIDENCE_HANDED_IN, 1);
            click.open("30896-17.html");
        }
    }

    private void reward(QuestClick click) {
        if (click.progress().get(EVIDENCE_HANDED_IN) == 0) {
            return;
        }

        final Player player = click.player();
        items.rewardAdena(player, 14_050);
        if (player.getLevel() <= MAX_REWARD_LEVEL) {
            quests.rewardExperience(player, 30_000, 2_000);
        }
        click.progress().finish();
        click.open("30896-19.html");
    }
}
