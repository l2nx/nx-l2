/*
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
package app.l2nx.highfive.scripts.quests.Q00246_PossessorOfAPreciousSoul3;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00242_PossessorOfAPreciousSoul2.Q00242_PossessorOfAPreciousSoul2;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * Possessor Of A PreciousSoul part 3 (246)<br>
 * Original Jython script by disKret.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00246_PossessorOfAPreciousSoul3 implements Script {
    // NPCs
    private static final int LADD = 30721;
    private static final int CARADINE = 31740;
    private static final int OSSIAN = 31741;
    private static final int PILGRIM_OF_SPLENDOR = 21541;
    private static final int JUDGE_OF_SPLENDOR = 21544;
    private static final int BARAKIEL = 25325;
    private static final int[] MOBS = {
        21535, // Signet of Splendor
        21536, // Crown of Splendor
        21537, // Fang of Splendor
        21538, // Fang of Splendor
        21539, // Wailing of Splendor
        21540, // Wailing of Splendor
    };

    // Items
    private static final int CARADINE_LETTER = 7678;
    private static final int CARADINE_LETTER_LAST = 7679;
    private static final int WATERBINDER = 7591;
    private static final int EVERGREEN = 7592;
    private static final int RAIN_SONG = 7593;
    private static final int RELIC_BOX = 7594;
    private static final int FRAGMENTS = 21725;

    // Misc
    private static final int MIN_LEVEL = 65;
    private static final int FRAGMENTS_OF_A_STAFF = 100;
    private static final double CHANCE_FOR_DROP = 0.3;
    private static final double CHANCE_FOR_DROP_FRAGMENTS = 0.6;
    private static final String NO_SUBCLASS = "no_sub.html";

    private static final int MEET_OSSIAN = 1;
    private static final int FIND_THE_RING_AND_THE_NECKLACE = 2;
    private static final int BRING_THE_RING_AND_THE_NECKLACE = 3;
    private static final int FIND_THE_STAFF = 4;
    private static final int BRING_THE_STAFF = 5;
    private static final int BRING_THE_BOX = 6;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 246).items(WATERBINDER, EVERGREEN, FRAGMENTS, RAIN_SONG, RELIC_BOX);

        quest.start(CARADINE)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q00242_PossessorOfAPreciousSoul2.class)
                                        .isCompleted(),
                        "31740-2.html")
                .offer("31740-1.htm")
                .requires(click -> playsSubclass(click.player()), NO_SUBCLASS)
                .accept("31740-4.html", click -> {
                    items.takeAll(click.player(), CARADINE_LETTER);
                    click.open("31740-4.html");
                });
        talk(quest, CARADINE, talk -> talk.open("31740-5.html"));

        registerOssian(quest);
        registerTheHunt(quest);

        talk(quest, LADD, talk -> {
            if (talk.progress().isAtStep(BRING_THE_BOX)) {
                talk.open("30721-1.html");
            } else {
                talk.openNothingHere();
            }
        });
        link(quest, LADD, BRING_THE_BOX, "30721-2.html", this::reward);
    }

    private void registerOssian(QuestRegistration quest) {
        talk(quest, OSSIAN, this::talkToOssian);
        link(quest, OSSIAN, MEET_OSSIAN, "31741-2.html", click -> {
            click.progress().advanceTo(FIND_THE_RING_AND_THE_NECKLACE);
            click.open("31741-2.html");
        });
        link(quest, OSSIAN, BRING_THE_RING_AND_THE_NECKLACE, "31741-5.html", click -> {
            if (!hasTheRingAndTheNecklace(click.player())) {
                click.open("31741-4.html");
                return;
            }

            items.takeAll(click.player(), WATERBINDER, EVERGREEN);
            click.progress().advanceTo(FIND_THE_STAFF);
            click.open("31741-5.html");
        });
        link(quest, OSSIAN, BRING_THE_STAFF, "31741-9.html", click -> {
            if (!hasTheStaff(click.player())) {
                click.open("31741-8.html");
                return;
            }

            items.takeAll(click.player(), RAIN_SONG, FRAGMENTS);
            items.give(click.player(), RELIC_BOX, 1);
            click.progress().advanceTo(BRING_THE_BOX);
            click.open("31741-9.html");
        });
        quest.giveAgain(items, OSSIAN, RELIC_BOX, BRING_THE_BOX);
    }

    private void registerTheHunt(QuestRegistration quest) {
        quest.kill(PILGRIM_OF_SPLENDOR)
                .atStep(FIND_THE_RING_AND_THE_NECKLACE, BRING_THE_RING_AND_THE_NECKLACE)
                .byRandomMember(player -> !items.has(player, WATERBINDER))
                .run(kill -> find(kill, WATERBINDER));
        quest.kill(JUDGE_OF_SPLENDOR)
                .atStep(FIND_THE_RING_AND_THE_NECKLACE, BRING_THE_RING_AND_THE_NECKLACE)
                .byRandomMember(player -> !items.has(player, EVERGREEN))
                .run(kill -> find(kill, EVERGREEN));

        quest.kill(BARAKIEL)
                .atStep(FIND_THE_STAFF, BRING_THE_STAFF)
                .byEveryMember()
                .run(kill -> {
                    if (!hasTheStaff(kill.player())) {
                        items.give(kill.player(), RAIN_SONG, 1);
                        kill.progress().advanceTo(BRING_THE_STAFF);
                    }
                });
        quest.kill(MOBS).atStep(FIND_THE_STAFF, BRING_THE_STAFF).byKiller().run(kill -> {
            if (!hasTheStaff(kill.player())
                    && items.collect(
                            kill.player(), kill.npc(), FRAGMENTS, 1, FRAGMENTS_OF_A_STAFF, CHANCE_FOR_DROP_FRAGMENTS)) {
                kill.progress().advanceQuietlyTo(BRING_THE_STAFF);
            }
        });
    }

    private void talkToOssian(QuestTalk talk) {
        final Player player = talk.player();
        if (talk.progress().isAtStep(MEET_OSSIAN)) {
            talk.open("31741-1.html");
        } else if (talk.progress().isAtStep(FIND_THE_RING_AND_THE_NECKLACE)) {
            talk.open("31741-4.html");
        } else if (talk.progress().isAtStep(BRING_THE_RING_AND_THE_NECKLACE)) {
            talk.open(hasTheRingAndTheNecklace(player) ? "31741-3.html" : "31741-4.html");
        } else if (talk.progress().isAtStep(FIND_THE_STAFF)) {
            talk.open("31741-8.html");
        } else if (talk.progress().isAtStep(BRING_THE_STAFF)) {
            talk.open(hasTheStaff(player) ? "31741-7.html" : "31741-8.html");
        } else {
            talk.open("31741-11.html");
        }
    }

    private void find(QuestKill kill, int relic) {
        if (items.collectUntil(
                kill.player(), kill.npc(), relic, 1, 1, CHANCE_FOR_DROP, this::hasTheRingAndTheNecklace)) {
            kill.progress().advanceQuietlyTo(BRING_THE_RING_AND_THE_NECKLACE);
        }
    }

    private boolean hasTheRingAndTheNecklace(Player player) {
        return items.hasAll(player, WATERBINDER, EVERGREEN);
    }

    /** The whole one or its fragments. */
    private boolean hasTheStaff(Player player) {
        return items.has(player, RAIN_SONG) || (items.count(player, FRAGMENTS) >= FRAGMENTS_OF_A_STAFF);
    }

    private void reward(QuestClick click) {
        if (!items.take(click.player(), RELIC_BOX, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), CARADINE_LETTER_LAST, 1);
        quests.rewardExperience(click.player(), 719_843, 0);
        click.progress().finish();
        click.open("30721-2.html");
    }

    private static void talk(QuestRegistration quest, int npc, Consumer<QuestTalk> handler) {
        quest.talk(npc).atAnyStep().run(talk -> {
            if (playsSubclass(talk.player())) {
                handler.accept(talk);
            } else {
                talk.open(NO_SUBCLASS);
            }
        });
    }

    private static void link(QuestRegistration quest, int npc, int step, String event, Consumer<QuestClick> handler) {
        quest.link(npc, event).atStep(step).run(click -> {
            if (playsSubclass(click.player())) {
                handler.accept(click);
            } else {
                click.open(NO_SUBCLASS);
            }
        });
    }

    private static boolean playsSubclass(Player player) {
        return PlayerClasses.of(player).isSubclassInPlay();
    }
}
