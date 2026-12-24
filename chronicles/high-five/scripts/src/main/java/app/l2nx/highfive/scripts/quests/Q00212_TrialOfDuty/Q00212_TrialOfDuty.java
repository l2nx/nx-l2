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
package app.l2nx.highfive.scripts.quests.Q00212_TrialOfDuty;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Trial of Duty (212)
 * @author jurchiks
 */
@RequiredArgsConstructor
public final class Q00212_TrialOfDuty implements Script {
    // NPCs
    private static final int HANNAVALT = 30109;
    private static final int DUSTIN = 30116;
    private static final int SIR_COLLIN_WINDAWOOD = 30311;
    private static final int SIR_ARON_TANFORD = 30653;
    private static final int SIR_KIEL_NIGHTHAWK = 30654;
    private static final int ISAEL_SILVERSHADOW = 30655;
    private static final int SPIRIT_OF_SIR_TALIANUS = 30656;

    // Items
    private static final int LETTER_OF_DUSTIN = 2634;
    private static final int KNIGHTS_TEAR = 2635;
    private static final int MIRROR_OF_ORPIC = 2636;
    private static final int TEAR_OF_CONFESSION = 2637;
    private static final int REPORT_PIECE = 2638;
    private static final int TALIANUSS_REPORT = 2639;
    private static final int TEAR_OF_LOYALTY = 2640;
    private static final int MILITAS_ARTICLE = 2641;
    private static final int SAINTS_ASHES_URN = 2642;
    private static final int ATHEBALDTS_SKULL = 2643;
    private static final int ATHEBALDTS_RIBS = 2644;
    private static final int ATHEBALDTS_SHIN = 2645;
    private static final int LETTER_OF_WINDAWOOD = 2646;
    private static final int OLD_KNIGHTS_SWORD = 3027;
    /** In the order in which the overlords lose them. */
    private static final int[] BONES = {ATHEBALDTS_SKULL, ATHEBALDTS_RIBS, ATHEBALDTS_SHIN};

    // Monsters
    private static final int HANGMAN_TREE = 20144;
    private static final int SKELETON_MARAUDER = 20190;
    private static final int SKELETON_RAIDER = 20191;
    private static final int STRAIN = 20200;
    private static final int GHOUL = 20201;
    private static final int BREKA_ORC_OVERLORD = 20270;
    private static final int LETO_LIZARDMAN = 20577;
    private static final int LETO_LIZARDMAN_ARCHER = 20578;
    private static final int LETO_LIZARDMAN_SOLDIER = 20579;
    private static final int LETO_LIZARDMAN_WARRIOR = 20580;
    private static final int LETO_LIZARDMAN_SHAMAN = 20581;
    private static final int LETO_LIZARDMAN_OVERLORD = 20582;
    private static final int SPIRIT_OF_SIR_HEROD = 27119;

    // Rewards
    private static final int MARK_OF_DUTY = 2633;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Misc
    private static final int MIN_LEVEL = 35;
    private static final int PIECES = 10;
    private static final int ARTICLES = 20;
    private static final int TREES_IN_VAIN = 3;
    private static final Duration STAY_OF_A_SPIRIT = Duration.ofMinutes(10);

    private static final int MEET_TANFORD = 1;
    private static final int FREE_HEROD = 2;
    private static final int BRING_THE_TEAR = 3;
    private static final int MEET_NIGHTHAWK = 4;
    private static final int FIND_THE_REPORT = 5;
    private static final int BRING_THE_REPORT = 6;
    private static final int FREE_TALIANUS = 7;
    private static final int MEET_TALIANUS = 8;
    private static final int BRING_THE_CONFESSION = 9;
    private static final int MEET_SILVERSHADOW = 10;
    private static final int HUNT_FOR_THE_ARTICLES = 11;
    private static final int BRING_THE_ARTICLES = 12;
    private static final int MEET_DUSTIN = 13;
    private static final int HUNT_FOR_THE_BONES = 14;
    private static final int BRING_THE_BONES = 15;
    private static final int DELIVER_THE_ASHES = 16;
    private static final int RETURN_TO_DUSTIN = 17;
    private static final int RETURN = 18;

    /** Slain in vain since the last spirit: the more of them, the likelier the next one calls it. */
    private static final QuestCounter SKELETONS = QuestCounter.named("skeletons");

    private static final QuestCounter TREES = QuestCounter.named("trees");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    /** Who has called a spirit. */
    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 212)
                .items(
                        LETTER_OF_DUSTIN,
                        KNIGHTS_TEAR,
                        MIRROR_OF_ORPIC,
                        TEAR_OF_CONFESSION,
                        REPORT_PIECE,
                        TALIANUSS_REPORT,
                        TEAR_OF_LOYALTY,
                        MILITAS_ARTICLE,
                        SAINTS_ASHES_URN,
                        ATHEBALDTS_SKULL,
                        ATHEBALDTS_RIBS,
                        ATHEBALDTS_SHIN,
                        LETTER_OF_WINDAWOOD,
                        OLD_KNIGHTS_SWORD);

        quest.start(HANNAVALT)
                .requires(player -> player.isInCategory(CategoryType.KNIGHT_GROUP), "30109-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30109-01.html")
                .offer("30109-03.htm")
                .accept("quest_accept", this::begin);
        quest.talk(HANNAVALT).atStep(MEET_TANFORD).open("30109-04.htm");
        quest.talk(HANNAVALT).atStep(RETURN).run(this::reward);

        registerHerod(quest);
        registerTalianus(quest);
        registerTheMilitia(quest);
        registerAthebaldt(quest);
    }

    private void registerHerod(QuestRegistration quest) {
        quest.talk(SIR_ARON_TANFORD).atStep(MEET_TANFORD).run(this::takeTheSword);
        quest.talk(SIR_ARON_TANFORD).atStep(FREE_HEROD).run(this::remindOfHerod);
        quest.talk(SIR_ARON_TANFORD).atStep(BRING_THE_TEAR).run(this::bringTheTear);
        quest.talk(SIR_ARON_TANFORD).atStep(MEET_NIGHTHAWK).open("30653-04.html");

        quest.kill(SKELETON_MARAUDER, SKELETON_RAIDER)
                .atStep(FREE_HEROD, BRING_THE_TEAR)
                .byKiller()
                .run(this::lookForHerod);
        quest.kill(SPIRIT_OF_SIR_HEROD)
                .atStep(FREE_HEROD, BRING_THE_TEAR)
                .byEveryMember()
                .run(this::freeHerod);
    }

    private void registerTalianus(QuestRegistration quest) {
        quest.talk(SIR_KIEL_NIGHTHAWK).atStep(MEET_NIGHTHAWK).run(this::askForTheReport);
        quest.talk(SIR_KIEL_NIGHTHAWK).atStep(FIND_THE_REPORT, BRING_THE_REPORT).run(this::showTheReport);
        quest.talk(SIR_KIEL_NIGHTHAWK).atStep(FREE_TALIANUS, MEET_TALIANUS).open("30654-04.html");
        quest.giveAgain(items, SIR_KIEL_NIGHTHAWK, MIRROR_OF_ORPIC, FREE_TALIANUS, MEET_TALIANUS);
        quest.giveAgain(items, SIR_KIEL_NIGHTHAWK, TALIANUSS_REPORT, FREE_TALIANUS, MEET_TALIANUS);
        quest.talk(SIR_KIEL_NIGHTHAWK).atStep(BRING_THE_CONFESSION).run(this::bringTheConfession);
        quest.talk(SIR_KIEL_NIGHTHAWK).atStep(MEET_SILVERSHADOW).open("30654-06.html");

        quest.kill(STRAIN, GHOUL)
                .atStep(FIND_THE_REPORT, BRING_THE_REPORT)
                .byKiller()
                .run(this::findAPiece);
        quest.kill(HANGMAN_TREE)
                .atStep(FREE_TALIANUS, MEET_TALIANUS, BRING_THE_CONFESSION)
                .byKiller()
                .run(this::lookForTalianus);
        quest.talk(SPIRIT_OF_SIR_TALIANUS)
                .atStep(MEET_TALIANUS, BRING_THE_CONFESSION)
                .run(this::hearTheConfession);
    }

    private void registerTheMilitia(QuestRegistration quest) {
        quest.talk(ISAEL_SILVERSHADOW).atStep(MEET_SILVERSHADOW).run(this::askForTheArticles);
        quest.talk(ISAEL_SILVERSHADOW)
                .atStep(HUNT_FOR_THE_ARTICLES, BRING_THE_ARTICLES)
                .run(this::bringTheArticles);
        quest.talk(ISAEL_SILVERSHADOW).atStep(MEET_DUSTIN).open("30655-05.html");
        quest.giveAgain(items, ISAEL_SILVERSHADOW, TEAR_OF_LOYALTY, MEET_DUSTIN);

        quest.kill(
                        LETO_LIZARDMAN,
                        LETO_LIZARDMAN_ARCHER,
                        LETO_LIZARDMAN_SOLDIER,
                        LETO_LIZARDMAN_WARRIOR,
                        LETO_LIZARDMAN_SHAMAN,
                        LETO_LIZARDMAN_OVERLORD)
                .atStep(HUNT_FOR_THE_ARTICLES, BRING_THE_ARTICLES)
                .byKiller()
                .run(this::findAnArticle);
    }

    private void registerAthebaldt(QuestRegistration quest) {
        quest.talk(DUSTIN).atStep(MEET_DUSTIN).open("30116-01.html");
        quest.link(DUSTIN, "30116-02.html", "30116-03.html", "30116-04.html")
                .atStep(MEET_DUSTIN)
                .open();
        quest.link(DUSTIN, "30116-05.html").atStep(MEET_DUSTIN).run(this::promiseToFindTheBones);
        quest.talk(DUSTIN).atStep(HUNT_FOR_THE_BONES, BRING_THE_BONES).run(this::bringTheBones);
        quest.talk(DUSTIN).atStep(DELIVER_THE_ASHES).open("30116-09.html");
        quest.giveAgain(items, DUSTIN, SAINTS_ASHES_URN, DELIVER_THE_ASHES);
        quest.talk(DUSTIN).atStep(RETURN_TO_DUSTIN).run(this::bringTheAnswer);
        quest.talk(DUSTIN).atStep(RETURN).open("30116-10.html");
        quest.giveAgain(items, DUSTIN, LETTER_OF_DUSTIN, RETURN);

        quest.talk(SIR_COLLIN_WINDAWOOD).atStep(DELIVER_THE_ASHES).run(this::deliverTheAshes);
        quest.talk(SIR_COLLIN_WINDAWOOD).atStep(RETURN_TO_DUSTIN).open("30311-02.html");
        quest.giveAgain(items, SIR_COLLIN_WINDAWOOD, LETTER_OF_WINDAWOOD, RETURN_TO_DUSTIN);

        quest.kill(BREKA_ORC_OVERLORD)
                .atStep(HUNT_FOR_THE_BONES, BRING_THE_BONES)
                .byKiller()
                .run(this::findABone);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        if (SecondClassDiamonds.areDueTo(player)) {
            SecondClassDiamonds.given(player);
            items.reward(player, DIMENSIONAL_DIAMOND, player.getPlayerClass() == PlayerClass.KNIGHT ? 45 : 61);
            click.open("30109-04a.htm");
        } else {
            click.open("30109-04.htm");
        }
    }

    private void takeTheSword(QuestTalk talk) {
        if (!items.has(talk.player(), OLD_KNIGHTS_SWORD)) {
            items.give(talk.player(), OLD_KNIGHTS_SWORD, 1);
        }
        talk.progress().advanceTo(FREE_HEROD);
        talk.open("30653-01.html");
    }

    /** The sword is no quest item: {@code giveAgain} refuses it, and it may also lie in the warehouse. */
    private void remindOfHerod(QuestTalk talk) {
        if (!items.owns(talk.player(), OLD_KNIGHTS_SWORD)) {
            items.give(talk.player(), OLD_KNIGHTS_SWORD, 1);
        }
        talk.open("30653-02.html");
    }

    private void lookForHerod(QuestKill kill) {
        if (items.has(kill.player(), KNIGHTS_TEAR)) {
            return;
        }

        final int inVain = kill.progress().get(SKELETONS);
        if (ClockBridge.random().nextInt(100) < (inVain * 10)) {
            call(kill, SPIRIT_OF_SIR_HEROD);
            kill.progress().set(SKELETONS, 0);
        } else {
            kill.progress().set(SKELETONS, inVain + 1);
        }
    }

    private void freeHerod(QuestKill kill) {
        final Player player = kill.player();
        if (calls.of(kill.npc()).isCalledBy(player)
                && (kill.npc().getKillingBlowWeapon() == OLD_KNIGHTS_SWORD)
                && !items.has(player, KNIGHTS_TEAR)) {
            items.give(player, KNIGHTS_TEAR, 1);
            kill.progress().advanceTo(BRING_THE_TEAR);
        }
    }

    private void bringTheTear(QuestTalk talk) {
        if (!items.take(talk.player(), KNIGHTS_TEAR, 1)) {
            remindOfHerod(talk);
            return;
        }

        items.takeAll(talk.player(), OLD_KNIGHTS_SWORD);
        talk.progress().advanceTo(MEET_NIGHTHAWK);
        talk.open("30653-03.html");
    }

    private void askForTheReport(QuestTalk talk) {
        talk.progress().advanceTo(FIND_THE_REPORT);
        talk.open("30654-01.html");
    }

    private void findAPiece(QuestKill kill) {
        final Player player = kill.player();
        if (!items.has(player, TALIANUSS_REPORT) && items.collect(player, kill.npc(), REPORT_PIECE, 1, PIECES)) {
            items.takeAll(player, REPORT_PIECE);
            items.give(player, TALIANUSS_REPORT, 1);
            kill.progress().advanceQuietlyTo(BRING_THE_REPORT);
        }
    }

    private void showTheReport(QuestTalk talk) {
        if (!items.has(talk.player(), TALIANUSS_REPORT)) {
            talk.open("30654-02.html");
            return;
        }

        items.give(talk.player(), MIRROR_OF_ORPIC, 1);
        talk.progress().advanceTo(FREE_TALIANUS);
        talk.open("30654-03.html");
    }

    private void lookForTalianus(QuestKill kill) {
        final Player player = kill.player();
        if (items.has(player, TEAR_OF_CONFESSION)) {
            return;
        }

        final int inVain = kill.progress().get(TREES);
        if (ClockBridge.random().nextInt(100) >= ((inVain - TREES_IN_VAIN) * 33)) {
            kill.progress().set(TREES, inVain + 1);
            return;
        }

        call(kill, SPIRIT_OF_SIR_TALIANUS);
        kill.progress().set(TREES, 0);
        if (kill.progress().isAtStep(BRING_THE_CONFESSION)) {
            quests.playMilestone(player);
        } else {
            kill.progress().advanceTo(MEET_TALIANUS);
        }
    }

    /** He tells it once more to who has called him again because the tear is lost. */
    private void hearTheConfession(QuestTalk talk) {
        final Player player = talk.player();
        final boolean again = talk.progress().isAtStep(BRING_THE_CONFESSION);
        if (!calls.of(talk.npc()).isCalledBy(player)
                || (again ? items.has(player, TEAR_OF_CONFESSION) : !handOverMirrorAndReport(player))) {
            talk.openNothingHere();
            return;
        }

        items.give(player, TEAR_OF_CONFESSION, 1);
        talk.progress().advanceTo(BRING_THE_CONFESSION);
        talk.open("30656-01.html");
        spawns.despawn(talk.npc());
    }

    private boolean handOverMirrorAndReport(Player player) {
        return items.take(player, List.of(Items.item(MIRROR_OF_ORPIC, 1), Items.item(TALIANUSS_REPORT, 1)));
    }

    private void bringTheConfession(QuestTalk talk) {
        if (!items.take(talk.player(), TEAR_OF_CONFESSION, 1)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().advanceTo(MEET_SILVERSHADOW);
        talk.open("30654-05.html");
    }

    private void askForTheArticles(QuestTalk talk) {
        if (talk.player().getLevel() < MIN_LEVEL) {
            talk.open("30655-01.html");
            return;
        }

        talk.progress().advanceTo(HUNT_FOR_THE_ARTICLES);
        talk.open("30655-02.html");
    }

    private void findAnArticle(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), MILITAS_ARTICLE, 1, ARTICLES)) {
            kill.progress().advanceQuietlyTo(BRING_THE_ARTICLES);
        }
    }

    private void bringTheArticles(QuestTalk talk) {
        if (!items.take(talk.player(), MILITAS_ARTICLE, ARTICLES)) {
            talk.open("30655-03.html");
            return;
        }

        items.give(talk.player(), TEAR_OF_LOYALTY, 1);
        talk.progress().advanceTo(MEET_DUSTIN);
        talk.open("30655-04.html");
    }

    private void promiseToFindTheBones(QuestClick click) {
        if (!items.take(click.player(), TEAR_OF_LOYALTY, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(HUNT_FOR_THE_BONES);
        click.open("30116-05.html");
    }

    private void findABone(QuestKill kill) {
        final Player player = kill.player();
        Arrays.stream(BONES)
                .filter(bone -> !items.has(player, bone))
                .findFirst()
                .ifPresent(bone -> {
                    items.give(player, bone, 1);
                    if (items.hasAll(player, BONES)) {
                        kill.progress().advanceTo(BRING_THE_BONES);
                    } else {
                        quests.playFound(player);
                    }
                });
    }

    private void bringTheBones(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, BONES)) {
            talk.open("30116-06.html");
            return;
        }

        items.takeAll(player, BONES);
        items.give(player, SAINTS_ASHES_URN, 1);
        talk.progress().advanceTo(DELIVER_THE_ASHES);
        talk.open("30116-07.html");
    }

    private void deliverTheAshes(QuestTalk talk) {
        if (!items.take(talk.player(), SAINTS_ASHES_URN, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), LETTER_OF_WINDAWOOD, 1);
        talk.progress().advanceTo(RETURN_TO_DUSTIN);
        talk.open("30311-01.html");
    }

    private void bringTheAnswer(QuestTalk talk) {
        if (!items.take(talk.player(), LETTER_OF_WINDAWOOD, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), LETTER_OF_DUSTIN, 1);
        talk.progress().advanceTo(RETURN);
        talk.open("30116-08.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, LETTER_OF_DUSTIN)) {
            talk.openNothingHere();
            return;
        }

        quests.rewardExperience(player, 762_576, 49_458);
        items.rewardAdena(player, 138_968);
        items.give(player, MARK_OF_DUTY, 1);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30109-05.html");
    }

    private void call(QuestKill kill, int spiritId) {
        final Npc spirit = spawns.spawn(spiritId, kill.npc().getLocation());
        calls.of(spirit).set(spirit, kill.player());
        timers.with(spirit).after(STAY_OF_A_SPIRIT, () -> {
            // The kill is told a while after the death.
            if (!spirit.isDead()) {
                spawns.despawn(spirit);
            }
        });
    }
}
