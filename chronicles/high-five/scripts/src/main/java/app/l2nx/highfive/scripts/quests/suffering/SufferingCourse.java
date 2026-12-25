/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.suffering;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestStart;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptRegistration;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the quests take in which a party fights its way to the twins of the Hall of Suffering. */
@Component
@RequiredArgsConstructor
public class SufferingCourse {
    private static final int TEPIOS = 32603;
    /** Comes into the hall when the twins are dead. */
    private static final int TEPIOS_IN_THE_HALL = 32530;

    private static final int MIN_LEVEL = 75;
    private static final int MAX_LEVEL = 82;

    private static final int DEFEAT_THE_TWINS = 1;

    /** The chests stand in a row, the best one for the fastest run first, and so do the pages. */
    private static final int FIRST_CHEST = 13777;

    private static final int LAST_CHEST = 13786;
    /** What the script of the hall calls the chest the run has earned. */
    private static final String CHEST = "tag";

    private static final int NO_CHEST = -1;
    private static final int SCROLL_OF_ESCAPE = 736;
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);

    private final Quests quests;
    private final Items items;
    private final Parties parties;
    private final Reflections reflections;
    private final SeedOfInfinity seedOfInfinity;

    public void register(ScriptRegistration on, SufferingHall hall) {
        final QuestRegistration quest = quests.define(on, hall.questId());
        final QuestStart start = quest.start(TEPIOS)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL) && (player.getLevel() <= MAX_LEVEL),
                        "32603-00.html");
        if (hall.stage() != SufferingHall.ANY_STAGE) {
            start.requires(_ -> seedOfInfinity.stage() == hall.stage(), "32603-04.html");
        }
        start.offer("32603-01.htm").accept("32603-02.html");
        quest.talk(TEPIOS).atStep(DEFEAT_THE_TWINS).open("32603-01a.html");

        final End end = new End(
                hall,
                reflections.of(hall.template(), Object.class, Object::new),
                on.script().getClass());
        quest.talk(TEPIOS_IN_THE_HALL).atStep(DEFEAT_THE_TWINS).run(end::talk);
    }

    /** What Tepios does for the parties that have won one of the halls. */
    @RequiredArgsConstructor
    private final class End {
        private final SufferingHall hall;
        private final ReflectionScope<Object> run;
        private final Class<?> script;

        private void talk(QuestTalk talk) {
            final Npc tepios = talk.npc();
            final int chest = chestOf(tepios);
            if ((chest == NO_CHEST) || !hasPlayed(talk.player(), tepios)) {
                talk.open("32530-11.html");
            } else if (!parties.leadsParty(talk.player())) {
                talk.open("32530-10.html");
            } else {
                // First: whoever has the reward belongs to the run no more.
                Reentries.lockRunOf(tepios);
                parties.partyOf(talk.player()).stream()
                        .filter(member -> hasPlayed(member, tepios))
                        .toList()
                        .forEach(member -> dismiss(member, tepios, chest));
                run.endIn(tepios, TIME_TO_LEAVE);
                talk.open("32530-0" + (chest - FIRST_CHEST) + ".html");
            }
        }

        private int chestOf(Npc tepios) {
            final int chest = run.isInside(tepios) ? run.parameter(tepios, CHEST, NO_CHEST) : NO_CHEST;
            return (chest >= FIRST_CHEST) && (chest <= LAST_CHEST) ? chest : NO_CHEST;
        }

        private boolean hasPlayed(Player player, Npc tepios) {
            return (player.getInstanceId() == tepios.getInstanceId())
                    && run.members(tepios).contains(player)
                    && quests.of(player, script).isStarted();
        }

        /** Once: with the quest begun anew the player would still find the way back into the hall. */
        private void dismiss(Player player, Npc tepios, int chest) {
            if ((hall.mark() != SufferingHall.NO_MARK) && !items.has(player, hall.mark())) {
                items.give(player, hall.mark(), 1);
            }
            items.give(player, chest, 1);
            items.give(player, SCROLL_OF_ESCAPE, 1);
            run.release(tepios, player);
            quests.of(player, script).finishRepeatable();
        }
    }
}
