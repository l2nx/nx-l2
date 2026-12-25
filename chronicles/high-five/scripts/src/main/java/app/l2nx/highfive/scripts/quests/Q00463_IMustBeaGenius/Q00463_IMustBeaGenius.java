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
package app.l2nx.highfive.scripts.quests.Q00463_IMustBeaGenius;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * I Must Be a Genius (463)<br>
 * @author Gnacik, malyelfik
 * @version 2010-08-19 Based on Freya PTS
 */
@RequiredArgsConstructor
public final class Q00463_IMustBeaGenius implements Script {
    // NPC
    private static final int GUTENHAGEN = 32069;

    // Items
    private static final int CORPSE_LOG = 15510;
    private static final int COLLECTION = 15511;

    // Golems, by the number each of them sends
    private static final Map<Integer, Integer> LOGS = Map.ofEntries(
            Map.entry(22801, 5),
            Map.entry(22802, 5),
            Map.entry(22803, 5),
            Map.entry(22804, -2),
            Map.entry(22805, -2),
            Map.entry(22806, -2),
            Map.entry(22807, -1),
            Map.entry(22809, 2),
            Map.entry(22810, -3),
            Map.entry(22811, 3),
            Map.entry(22812, 1));

    /** Of which of the daily choices a golem sends a number of its own drawing instead. */
    private static final Map<Integer, Integer> RANDOM_SENDERS =
            Map.of(22801, 0, 22802, 0, 22803, 0, 22804, 1, 22805, 1, 22806, 1, 22809, 2, 22810, 3);

    // Rewards
    private static final List<Outcome> OUTCOMES = List.of(
            outcome(198_725, 15_892, "32069-08.html"),
            outcome(278_216, 22_249, "32069-08.html"),
            outcome(317_961, 25_427, "32069-08.html"),
            outcome(357_706, 28_606, "32069-09.html"),
            outcome(397_451, 31_784, "32069-09.html"),
            outcome(596_176, 47_677, "32069-09.html"),
            outcome(715_411, 57_212, "32069-10.html"),
            outcome(794_901, 63_569, "32069-10.html"),
            outcome(914_137, 73_104, "32069-10.html"),
            outcome(1_192_352, 95_353, "32069-11.html"));

    // Misc
    private static final int MIN_LEVEL = 70;
    private static final int LEAST_NUMBER = 550;
    private static final int NUMBERS = 51;
    private static final int SENDER_CHOICES = 4;
    private static final int MOST_RANDOM_LOGS = 100;

    private static final int DATA_LOG_SEARCH = 1;
    private static final int SEARCH_COMPLETED = 2;

    /** How many logs the player has to have, exactly. */
    private static final QuestCounter NUMBER = QuestCounter.named("number");

    private static final QuestCounter RANDOM_SENDER = QuestCounter.named("chance");
    private static final QuestCounter DEVICE_HANDED_OVER = QuestCounter.named("deviceHandedOver");

    @Builder(toBuilder = true)
    private record Outcome(long exp, int sp, String page) {}

    private final Quests quests;
    private final Items items;
    private final Speech speech;

    private static Outcome outcome(long exp, int sp, String page) {
        return Outcome.builder().exp(exp).sp(sp).page(page).build();
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 463).items(COLLECTION, CORPSE_LOG);

        quest.start(GUTENHAGEN)
                .daily("32069-07.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32069-00.htm")
                .offer("32069-01.htm")
                .pages("32069-02.htm")
                .accept("32069-03.htm", click -> showNumber(click, "32069-03.htm"));
        quest.talk(GUTENHAGEN).atStep(DATA_LOG_SEARCH).open("32069-04.html");
        quest.talk(GUTENHAGEN).atStep(SEARCH_COMPLETED).run(this::handOverTheDevice);
        quest.link(GUTENHAGEN, "32069-05.htm").atStep(DATA_LOG_SEARCH).run(click -> showNumber(click, "32069-05.htm"));
        quest.link(GUTENHAGEN, "reward").atStep(SEARCH_COMPLETED).run(this::operateTheDevice);

        quest.kill(LOGS.keySet().stream().mapToInt(Integer::intValue).toArray())
                .atStep(DATA_LOG_SEARCH)
                .byKiller()
                .run(this::readTheLog);
    }

    /** Drawn with the first need of it: a quest begun without a number gets one as well. */
    private int numberOf(QuestProgress progress) {
        if (progress.get(NUMBER) == -1) {
            progress.set(NUMBER, LEAST_NUMBER + ClockBridge.random().nextInt(NUMBERS));
            progress.set(RANDOM_SENDER, ClockBridge.random().nextInt(SENDER_CHOICES));
        }
        return progress.get(NUMBER);
    }

    private void showNumber(QuestClick click, String page) {
        click.open(page, Map.of("num", String.valueOf(numberOf(click.progress()))));
    }

    private void readTheLog(QuestKill kill) {
        final int target = numberOf(kill.progress());
        final int golem = kill.npc().getId();
        final Integer sender = RANDOM_SENDERS.get(golem);
        final int logs = (sender != null) && (sender == kill.progress().get(RANDOM_SENDER))
                ? ClockBridge.random().nextInt(MOST_RANDOM_LOGS) + 1
                : LOGS.get(golem);

        if (logs > 0) {
            items.give(kill.player(), CORPSE_LOG, logs);
        } else if (items.count(kill.player(), CORPSE_LOG) >= -logs) {
            items.take(kill.player(), CORPSE_LOG, -logs);
        } else {
            return;
        }

        speech.say(
                kill.npc(), NpcStringId.ATT_ATTACK_S1_RO_ROGUE_S2, kill.player().getName(), String.valueOf(logs));
        quests.playFound(kill.player());
        if (items.count(kill.player(), CORPSE_LOG) == target) {
            items.takeAll(kill.player(), CORPSE_LOG);
            items.give(kill.player(), COLLECTION, 1);
            kill.progress().advanceTo(SEARCH_COMPLETED);
        }
    }

    private void handOverTheDevice(QuestTalk talk) {
        if (talk.progress().get(DEVICE_HANDED_OVER) == 0) {
            items.takeAll(talk.player(), COLLECTION);
            talk.progress().set(DEVICE_HANDED_OVER, 1);
            talk.open("32069-06.html");
        } else {
            talk.open("32069-06a.html");
        }
    }

    private void operateTheDevice(QuestClick click) {
        final Outcome outcome = OUTCOMES.get(ClockBridge.random().nextInt(OUTCOMES.size()));
        quests.rewardExperience(click.player(), outcome.exp(), outcome.sp());
        click.progress().finish();
        click.open(outcome.page());
    }
}
