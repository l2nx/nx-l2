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
package app.l2nx.highfive.scripts.quests.Q00211_TrialOfTheChallenger;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * Trial of the Challenger (211)
 * @author Mobius
 */
@RequiredArgsConstructor
public final class Q00211_TrialOfTheChallenger implements Script {
    // NPCs
    private static final int FILAUR = 30535;
    private static final int KASH = 30644;
    private static final int MARTIAN = 30645;
    private static final int RALDO = 30646;
    private static final int CHEST_OF_SHYSLASSYS = 30647;

    // Items
    private static final int LETTER_OF_KASH = 2628;
    private static final int WATCHERS_EYE1 = 2629;
    private static final int WATCHERS_EYE2 = 2630;
    private static final int SCROLL_OF_SHYSLASSYS = 2631;
    private static final int BROKEN_KEY = 2632;

    // Monsters
    private static final int SHYSLASSYS = 27110;
    private static final int GORR = 27112;
    private static final int BARAHAM = 27113;
    private static final int QUEEN_OF_SUCCUBUS = 27114;

    // Rewards
    private static final int ELVEN_NECKLACE_BEADS = 1904;
    private static final int WHITE_TUNIC_PATTERN = 1936;
    private static final int IRON_BOOTS_DESIGN = 1940;
    private static final int MANTICOR_SKIN_GAITERS_PATTERN = 1943;
    private static final int GAUNTLET_OF_REPOSE_PATTERN = 1946;
    private static final int MITHRIL_SCALE_GAITERS_MATERIAL = 2918;
    private static final int BRIGAMDINE_GAUNTLET_PATTERN = 2927;
    private static final int TOME_OF_BLOOD_PAGE = 2030;
    private static final int MARK_OF_CHALLENGER = 2627;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Misc
    private static final int MIN_LEVEL = 35;
    private static final Duration STAY_OF_THE_CHEST = Duration.ofSeconds(200);
    private static final Duration STAY_OF_RALDO = Duration.ofSeconds(100);

    private static final int KILL_SHYSLASSYS = 1;
    private static final int RETURN_TO_KASH = 2;
    private static final int MEET_MARTIAN = 3;
    private static final int KILL_GORR = 4;
    private static final int BRING_THE_EYE = 5;
    private static final int KILL_BARAHAM = 6;
    private static final int MEET_RALDO = 7;
    private static final int MEET_FILAUR = 8;
    private static final int KILL_THE_QUEEN = 9;
    private static final int MEET_RALDO_AGAIN = 10;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 211)
                .items(LETTER_OF_KASH, WATCHERS_EYE1, WATCHERS_EYE2, SCROLL_OF_SHYSLASSYS, BROKEN_KEY);

        quest.start(KASH)
                .requires(player -> player.isInCategory(CategoryType.WARRIOR_GROUP), "30644-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30644-01.html")
                .offer("30644-03.htm")
                .pages("30644-04.htm")
                .accept("30644-06.htm", this::begin);
        quest.talk(KASH).atStep(KILL_SHYSLASSYS).open("30644-07.html");
        quest.talk(KASH).atStep(RETURN_TO_KASH).run(this::bringTheScroll);
        quest.talk(KASH).atStep(MEET_MARTIAN).open("30644-09.html");
        quest.giveAgain(items, KASH, LETTER_OF_KASH, MEET_MARTIAN);
        quest.talk(KASH).atStep(MEET_FILAUR, KILL_THE_QUEEN, MEET_RALDO_AGAIN).open("30644-10.html");

        quest.talk(CHEST_OF_SHYSLASSYS).atAnyStep().open("30647-01.html");
        quest.link(CHEST_OF_SHYSLASSYS, "30647-02.html").atAnyStep().run(this::openTheChest);

        registerMartian(quest);

        // Whoever is at the step may talk to him, not only who has called him: he says the same to all, and stays.
        quest.talk(RALDO).atStep(MEET_RALDO).open("30646-01.html");
        quest.link(RALDO, "30646-02.html", "30646-03.html").atStep(MEET_RALDO).open();
        quest.link(RALDO, "30646-04.html").atStep(MEET_RALDO).run(click -> answerRaldo(click, "30646-04.html"));
        quest.link(RALDO, "30646-05.html").atStep(MEET_RALDO).run(click -> answerRaldo(click, "30646-05.html"));
        quest.talk(RALDO).atStep(MEET_FILAUR).open("30646-06.html");
        quest.talk(RALDO).atStep(MEET_RALDO_AGAIN).run(this::reward);

        quest.talk(FILAUR).atStep(MEET_FILAUR).run(this::askForTheField);
        quest.talk(FILAUR).atStep(KILL_THE_QUEEN).run(this::showTheWay);
        quest.talk(FILAUR).atStep(MEET_RALDO_AGAIN).open("30535-04.html");

        registerTheFights(quest);
    }

    private void registerMartian(QuestRegistration quest) {
        quest.talk(MARTIAN).atStep(MEET_MARTIAN).open("30645-01.html");
        quest.link(MARTIAN, "30645-02.html").atStep(MEET_MARTIAN).run(this::showTheLetter);
        quest.talk(MARTIAN).atStep(KILL_GORR).open("30645-03.html");
        quest.talk(MARTIAN).atStep(BRING_THE_EYE).run(this::bringTheEye);
        quest.talk(MARTIAN).atStep(KILL_BARAHAM).open("30645-05.html");
        quest.talk(MARTIAN).atStep(MEET_RALDO).open("30645-06.html");
        quest.talk(MARTIAN).atStep(MEET_FILAUR, KILL_THE_QUEEN).open("30645-09.html");
        quest.link(MARTIAN, "30645-07.html", "30645-08.html")
                .atStep(MEET_RALDO, MEET_FILAUR, KILL_THE_QUEEN)
                .open();
    }

    private void registerTheFights(QuestRegistration quest) {
        quest.kill(SHYSLASSYS).atStep(KILL_SHYSLASSYS).byKiller().run(this::defeatShyslassys);
        quest.kill(SHYSLASSYS)
                .atStep(RETURN_TO_KASH)
                .byKiller()
                .run(kill -> replaceTheTrophy(kill, SCROLL_OF_SHYSLASSYS));
        quest.kill(GORR).atStep(KILL_GORR).byKiller().run(this::defeatGorr);
        quest.kill(GORR).atStep(BRING_THE_EYE).byKiller().run(kill -> replaceTheTrophy(kill, WATCHERS_EYE1));
        // Raldo leaves soon: who has missed him calls him with the next victory.
        quest.kill(BARAHAM).atStep(KILL_BARAHAM, MEET_RALDO).byKiller().run(this::defeatBaraham);
        quest.kill(QUEEN_OF_SUCCUBUS)
                .atStep(KILL_THE_QUEEN, MEET_RALDO_AGAIN)
                .byKiller()
                .run(this::defeatTheQueen);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        if (SecondClassDiamonds.areDueTo(player)) {
            SecondClassDiamonds.given(player);
            items.give(player, DIMENSIONAL_DIAMOND, 61);
            click.open("30644-06.htm");
        } else {
            click.open("30644-05.htm");
        }
    }

    private void defeatShyslassys(QuestKill kill) {
        call(CHEST_OF_SHYSLASSYS, kill.npc(), STAY_OF_THE_CHEST);
        items.give(kill.player(), SCROLL_OF_SHYSLASSYS, 1);
        items.give(kill.player(), BROKEN_KEY, 1);
        kill.progress().advanceTo(RETURN_TO_KASH);
    }

    private void openTheChest(QuestClick click) {
        final Player player = click.player();
        if (!click.progress().isAtStep(RETURN_TO_KASH) || !items.take(player, BROKEN_KEY, 1)) {
            click.open("30647-04.html");
            return;
        }

        final RandomGenerator random = ClockBridge.random();
        if (random.nextInt(10) < 2) {
            player.tell(new SoundPlayed("ItemSound.quest_jackpot"));
            giveATreasure(player, random.nextInt(100));
            click.open("30647-03.html");
        } else {
            items.rewardAdena(player, random.nextInt(1000) + 1);
            click.open("30647-02.html");
        }
    }

    private void giveATreasure(Player player, int draw) {
        if (draw >= 90) {
            items.reward(player, MITHRIL_SCALE_GAITERS_MATERIAL, 1);
            items.reward(player, BRIGAMDINE_GAUNTLET_PATTERN, 1);
            items.reward(player, MANTICOR_SKIN_GAITERS_PATTERN, 1);
            items.reward(player, GAUNTLET_OF_REPOSE_PATTERN, 1);
            items.reward(player, IRON_BOOTS_DESIGN, 1);
        } else if (draw >= 70) {
            items.reward(player, TOME_OF_BLOOD_PAGE, 1);
            items.reward(player, ELVEN_NECKLACE_BEADS, 1);
        } else if (draw >= 40) {
            items.reward(player, WHITE_TUNIC_PATTERN, 1);
        } else {
            items.reward(player, IRON_BOOTS_DESIGN, 1);
        }
    }

    private void bringTheScroll(QuestTalk talk) {
        if (!items.take(talk.player(), SCROLL_OF_SHYSLASSYS, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), LETTER_OF_KASH, 1);
        talk.progress().advanceTo(MEET_MARTIAN);
        talk.open("30644-08.html");
    }

    private void showTheLetter(QuestClick click) {
        if (!items.has(click.player(), LETTER_OF_KASH)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(KILL_GORR);
        click.open("30645-02.html");
    }

    private void defeatGorr(QuestKill kill) {
        items.give(kill.player(), WATCHERS_EYE1, 1);
        kill.progress().advanceTo(BRING_THE_EYE);
    }

    private void bringTheEye(QuestTalk talk) {
        if (!items.take(talk.player(), WATCHERS_EYE1, 1)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().advanceTo(KILL_BARAHAM);
        talk.open("30645-04.html");
    }

    private void defeatBaraham(QuestKill kill) {
        call(RALDO, kill.npc(), STAY_OF_RALDO);
        if (!items.has(kill.player(), WATCHERS_EYE2)) {
            items.give(kill.player(), WATCHERS_EYE2, 1);
        }
        kill.progress().advanceTo(MEET_RALDO);
    }

    private void answerRaldo(QuestClick click, String page) {
        if (!items.take(click.player(), WATCHERS_EYE2, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(MEET_FILAUR);
        click.open(page);
    }

    private void askForTheField(QuestTalk talk) {
        talk.progress().advanceTo(KILL_THE_QUEEN);
        talk.open("30535-01.html");
    }

    private void showTheWay(QuestTalk talk) {
        Radar.flag(talk.player(), 151589, -174823, -1776);
        talk.open("30535-02.html");
    }

    private void defeatTheQueen(QuestKill kill) {
        call(RALDO, kill.npc(), STAY_OF_RALDO);
        kill.progress().advanceTo(MEET_RALDO_AGAIN);
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        quests.rewardExperience(player, 1_067_606, 69_242);
        items.rewardAdena(player, 194_556);
        items.give(player, MARK_OF_CHALLENGER, 1);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30646-07.html");
    }

    private void replaceTheTrophy(QuestKill kill, int trophy) {
        if (!items.has(kill.player(), trophy)) {
            items.give(kill.player(), trophy, 1);
            quests.playMilestone(kill.player());
        }
    }

    private void call(int npcId, Npc slain, Duration stay) {
        final Npc called = spawns.spawn(npcId, slain.getLocation());
        timers.with(called).after(stay, () -> spawns.despawn(called));
    }
}
