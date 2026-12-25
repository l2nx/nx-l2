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
package app.l2nx.highfive.scripts.quests.Q00063_PathOfTheWarder;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Warder (63)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00063_PathOfTheWarder implements Script {
    // NPCs
    private static final int MASTER_SIONE = 32195;
    private static final int MASTER_GOBIE = 32198;
    private static final int MASTER_TOBIAS = 30297;
    private static final int CAPTAIN_BATHIS = 30332;

    // Items
    private static final int ORDERS = 9762;
    private static final int ORGANIZATION_CHART = 9763;
    private static final int GOBIES_ORDERS = 9764;
    private static final int LETTER_TO_HUMANS = 9765;
    private static final int HUMANS_REPLY = 9766;
    private static final int LETTER_TO_THE_DARKELVES = 9767;
    private static final int DARK_ELVES_REPLY = 9768;
    private static final int REPORT_TO_SIONE = 9769;
    private static final int EMPTY_SOUL_CRYSTAL = 9770;
    private static final int TAKS_CAPTURED_SOUL = 9771;

    // Reward
    private static final int STEELRAZOR_EVALUATION = 9772;

    // Monster
    private static final int OL_MAHUM_PATROL = 20053;
    private static final int OL_MAHUM_NOVICE = 20782;
    private static final int MAILLE_LIZARDMAN = 20919;
    private static final int MAILLE_LIZARDMAN_SCOUT = 20920;
    private static final int MAILLE_LIZARDMAN_GUARD = 20921;

    // Quest Monster
    private static final int OL_MAHUM_OFFICER_TAK = 27337;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int ORDERS_NEEDED = 10;
    private static final int CHARTS_NEEDED = 5;
    private static final int LIZARDMEN_FOR_TAK = 5;
    private static final Duration STAY_OF_TAK = Duration.ofMinutes(10);

    private static final int TAKE_THE_TEST = 1;
    private static final int COLLECT_INFORMATION = 2;
    private static final int BRING_THE_INFORMATION = 3;
    private static final int DELIVER_THE_ORDERS = 4;
    private static final int VISIT_BATHIS = 5;
    private static final int RETURN_FROM_BATHIS = 6;
    private static final int VISIT_TOBIAS = 7;
    private static final int RETURN_FROM_TOBIAS = 8;
    private static final int DELIVER_THE_REPORT = 9;
    private static final int RETURN_TO_GOBIE = 10;
    private static final int CAPTURE_TAK = 11;
    private static final int BRING_TAK = 12;

    // 1 once it is so
    private static final QuestCounter BATHIS_HAS_THE_LETTER = QuestCounter.named("bathisHasTheLetter");
    private static final QuestCounter GOBIE_HAS_THE_HUMANS_REPLY = QuestCounter.named("gobieHasTheHumansReply");
    private static final QuestCounter TOBIAS_HAS_THE_LETTER = QuestCounter.named("tobiasHasTheLetter");
    private static final QuestCounter REPLY_OF_TOBIAS_IS_READY = QuestCounter.named("replyOfTobiasIsReady");
    private static final QuestCounter GOBIE_HAS_THE_ELVES_REPLY = QuestCounter.named("gobieHasTheElvesReply");
    private static final QuestCounter VOLUNTEERED = QuestCounter.named("volunteered");

    private static final QuestCounter LIZARDMEN_KILLED = QuestCounter.named("lizardmenKilled");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final NpcAi ai;

    /** Who has called a Tak. */
    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 63)
                .items(
                        ORDERS,
                        ORGANIZATION_CHART,
                        GOBIES_ORDERS,
                        LETTER_TO_HUMANS,
                        HUMANS_REPLY,
                        LETTER_TO_THE_DARKELVES,
                        DARK_ELVES_REPLY,
                        REPORT_TO_SIONE,
                        EMPTY_SOUL_CRYSTAL,
                        TAKS_CAPTURED_SOUL);

        registerSione(quest);
        registerTheErrandToBathis(quest);
        registerTheErrandToTobias(quest);
        registerTheHuntForTak(quest);
    }

    private void registerSione(QuestRegistration quest) {
        quest.start(MASTER_SIONE)
                .requires(player -> !items.has(player, STEELRAZOR_EVALUATION), "32195-03.html")
                .requires(player -> player.getPlayerClass() == PlayerClass.FEMALE_SOLDIER, "32195-04.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32195-02.html")
                .offer("32195-01.htm")
                .accept("ACCEPT", click -> click.open("32195-05.htm"));
        quest.link(MASTER_SIONE, "32195-06.html").atStep(TAKE_THE_TEST).open();
        quest.link(MASTER_SIONE, "32195-08.html")
                .atStep(TAKE_THE_TEST)
                .run(click -> advanceAndOpen(click, COLLECT_INFORMATION, "32195-08.html"));
        quest.talk(MASTER_SIONE).atStep(TAKE_THE_TEST).open("32195-07.html");
        quest.kill(OL_MAHUM_NOVICE)
                .atStep(COLLECT_INFORMATION, BRING_THE_INFORMATION)
                .byKiller()
                .run(kill -> collect(kill, ORDERS, ORDERS_NEEDED));
        quest.kill(OL_MAHUM_PATROL)
                .atStep(COLLECT_INFORMATION, BRING_THE_INFORMATION)
                .byKiller()
                .run(kill -> collect(kill, ORGANIZATION_CHART, CHARTS_NEEDED));
        quest.talk(MASTER_SIONE)
                .atStep(COLLECT_INFORMATION, BRING_THE_INFORMATION)
                .run(this::takeTheInformation);
        quest.talk(MASTER_SIONE).atStep(DELIVER_THE_ORDERS).open("32195-11.html");
        quest.giveAgain(items, MASTER_SIONE, GOBIES_ORDERS, DELIVER_THE_ORDERS);
        quest.talk(MASTER_SIONE)
                .atStep(
                        VISIT_BATHIS,
                        RETURN_FROM_BATHIS,
                        VISIT_TOBIAS,
                        RETURN_FROM_TOBIAS,
                        RETURN_TO_GOBIE,
                        CAPTURE_TAK,
                        BRING_TAK)
                .open("32195-12.html");
        quest.talk(MASTER_SIONE).atStep(DELIVER_THE_REPORT).run(talk -> {
            items.takeAll(talk.player(), REPORT_TO_SIONE);
            talk.progress().advanceTo(RETURN_TO_GOBIE);
            talk.open("32195-13.html");
        });
        quest.talkAfterwards(MASTER_SIONE, player -> items.has(player, STEELRAZOR_EVALUATION))
                .open("32195-03.html");
    }

    private void registerTheErrandToBathis(QuestRegistration quest) {
        quest.talk(MASTER_GOBIE)
                .atStep(TAKE_THE_TEST, COLLECT_INFORMATION, BRING_THE_INFORMATION)
                .open("32198-01.html");
        quest.talk(MASTER_GOBIE).atStep(DELIVER_THE_ORDERS).open("32198-02.html");
        quest.link(MASTER_GOBIE, "32198-03.html").atStep(DELIVER_THE_ORDERS).run(click -> {
            items.takeAll(click.player(), GOBIES_ORDERS);
            items.give(click.player(), LETTER_TO_HUMANS, 1);
            advanceAndOpen(click, VISIT_BATHIS, "32198-03.html");
        });
        quest.talk(MASTER_GOBIE).atStep(VISIT_BATHIS).open("32198-04.html");
        quest.giveAgain(
                items,
                MASTER_GOBIE,
                LETTER_TO_HUMANS,
                progress -> !isSo(progress, BATHIS_HAS_THE_LETTER),
                VISIT_BATHIS);

        quest.talk(CAPTAIN_BATHIS)
                .atStep(TAKE_THE_TEST, COLLECT_INFORMATION, BRING_THE_INFORMATION, DELIVER_THE_ORDERS)
                .open("30332-02.html");
        quest.talk(CAPTAIN_BATHIS)
                .atStep(VISIT_BATHIS)
                .run(talk ->
                        talk.open(isSo(talk.progress(), BATHIS_HAS_THE_LETTER) ? "30332-04.html" : "30332-01.html"));
        quest.link(CAPTAIN_BATHIS, "30332-03.html").atStep(VISIT_BATHIS).run(this::handTheLetterToBathis);
        quest.link(CAPTAIN_BATHIS, "30332-05.html")
                .atStep(VISIT_BATHIS)
                .run(once(BATHIS_HAS_THE_LETTER, click -> click.open("30332-05.html")));
        quest.link(CAPTAIN_BATHIS, "30332-06.html")
                .atStep(VISIT_BATHIS)
                .run(once(BATHIS_HAS_THE_LETTER, click -> advanceAndOpen(click, RETURN_FROM_BATHIS, "30332-06.html")));
        quest.giveAgain(
                items, CAPTAIN_BATHIS, HUMANS_REPLY, progress -> isSo(progress, BATHIS_HAS_THE_LETTER), VISIT_BATHIS);
        quest.giveAgain(
                items,
                CAPTAIN_BATHIS,
                HUMANS_REPLY,
                progress -> !isSo(progress, GOBIE_HAS_THE_HUMANS_REPLY),
                RETURN_FROM_BATHIS);
        quest.talk(CAPTAIN_BATHIS)
                .atStep(RETURN_FROM_BATHIS)
                .run(talk -> talk.open(
                        isSo(talk.progress(), GOBIE_HAS_THE_HUMANS_REPLY) ? "30332-08.html" : "30332-07.html"));
        quest.talk(CAPTAIN_BATHIS)
                .atStep(VISIT_TOBIAS, RETURN_FROM_TOBIAS, DELIVER_THE_REPORT, RETURN_TO_GOBIE, CAPTURE_TAK, BRING_TAK)
                .open("30332-08.html");

        quest.talk(MASTER_GOBIE).atStep(RETURN_FROM_BATHIS).run(this::bringTheHumansReply);
        quest.link(MASTER_GOBIE, "32198-07.html")
                .atStep(RETURN_FROM_BATHIS)
                .run(once(GOBIE_HAS_THE_HUMANS_REPLY, click -> click.open("32198-07.html")));
        quest.link(MASTER_GOBIE, "32198-08.html")
                .atStep(RETURN_FROM_BATHIS)
                .run(once(GOBIE_HAS_THE_HUMANS_REPLY, click -> {
                    items.give(click.player(), LETTER_TO_THE_DARKELVES, 1);
                    advanceAndOpen(click, VISIT_TOBIAS, "32198-08.html");
                }));
    }

    private void registerTheErrandToTobias(QuestRegistration quest) {
        quest.talk(MASTER_GOBIE).atStep(VISIT_TOBIAS).run(talk -> {
            if (isSo(talk.progress(), TOBIAS_HAS_THE_LETTER)) {
                talk.openNothingHere();
            } else {
                talk.open("32198-09.html");
            }
        });
        quest.giveAgain(
                items,
                MASTER_GOBIE,
                LETTER_TO_THE_DARKELVES,
                progress -> !isSo(progress, TOBIAS_HAS_THE_LETTER),
                VISIT_TOBIAS);

        quest.talk(MASTER_TOBIAS).atStep(VISIT_TOBIAS).run(this::visitTobias);
        quest.link(MASTER_TOBIAS, "30297-03.html")
                .atStep(VISIT_TOBIAS)
                .run(once(TOBIAS_HAS_THE_LETTER, click -> click.open("30297-03.html")));
        quest.link(MASTER_TOBIAS, "30297-04.html").atStep(VISIT_TOBIAS).run(once(TOBIAS_HAS_THE_LETTER, click -> {
            click.progress().set(REPLY_OF_TOBIAS_IS_READY, 1);
            click.open("30297-04.html");
        }));
        quest.link(MASTER_TOBIAS, "30297-06.html").atStep(VISIT_TOBIAS).run(once(REPLY_OF_TOBIAS_IS_READY, click -> {
            takeTheReplyOfTobias(click.player(), click.progress());
            click.open("30297-06.html");
        }));
        quest.talk(MASTER_TOBIAS)
                .atStep(RETURN_FROM_TOBIAS, DELIVER_THE_REPORT, RETURN_TO_GOBIE, CAPTURE_TAK, BRING_TAK)
                .open("30297-07.html");
        quest.giveAgain(
                items,
                MASTER_TOBIAS,
                DARK_ELVES_REPLY,
                progress -> !isSo(progress, GOBIE_HAS_THE_ELVES_REPLY),
                RETURN_FROM_TOBIAS);

        quest.talk(MASTER_GOBIE).atStep(RETURN_FROM_TOBIAS).run(this::bringTheElvesReply);
        quest.link(MASTER_GOBIE, "32198-12.html")
                .atStep(RETURN_FROM_TOBIAS)
                .run(once(GOBIE_HAS_THE_ELVES_REPLY, click -> {
                    takeTheReport(click.player(), click.progress());
                    click.open("32198-12.html");
                }));
        quest.talk(MASTER_GOBIE).atStep(DELIVER_THE_REPORT).open("32198-13.html");
        quest.giveAgain(items, MASTER_GOBIE, REPORT_TO_SIONE, DELIVER_THE_REPORT);
    }

    private void registerTheHuntForTak(QuestRegistration quest) {
        quest.talk(MASTER_GOBIE).atStep(RETURN_TO_GOBIE).run(this::hearOfTak);
        quest.link(MASTER_GOBIE, "32198-15.html").atStep(RETURN_TO_GOBIE).run(click -> {
            click.progress().set(VOLUNTEERED, 1);
            click.open("32198-15.html");
        });
        quest.link(MASTER_GOBIE, "32198-16.html").atStep(RETURN_TO_GOBIE).run(once(VOLUNTEERED, click -> {
            takeTheCrystal(click.player(), click.progress());
            click.open("32198-16.html");
        }));
        quest.kill(MAILLE_LIZARDMAN, MAILLE_LIZARDMAN_SCOUT, MAILLE_LIZARDMAN_GUARD)
                .atStep(CAPTURE_TAK, BRING_TAK)
                .byKiller()
                .run(this::drawOutTak);
        quest.kill(OL_MAHUM_OFFICER_TAK)
                .atStep(CAPTURE_TAK, BRING_TAK)
                .byEveryMember()
                .run(this::captureTak);
        quest.talk(MASTER_GOBIE).atStep(CAPTURE_TAK, BRING_TAK).run(this::bringTak);
        quest.giveAgain(items, MASTER_GOBIE, EMPTY_SOUL_CRYSTAL, CAPTURE_TAK);
        quest.talkAfterwards(MASTER_GOBIE, player -> items.has(player, STEELRAZOR_EVALUATION))
                .open("32198-20.html");
    }

    private static boolean isSo(QuestProgress progress, QuestCounter counter) {
        return progress.get(counter) != 0;
    }

    /** A link of a page that is shown from then on only. */
    private static Consumer<QuestClick> once(QuestCounter counter, Consumer<QuestClick> action) {
        return click -> {
            if (isSo(click.progress(), counter)) {
                action.accept(click);
            } else {
                click.openNothingHere();
            }
        };
    }

    private static void advanceAndOpen(QuestClick click, int step, String page) {
        click.progress().advanceTo(step);
        click.open(page);
    }

    private void collect(QuestKill kill, int document, int needed) {
        if (items.collectUntil(kill.player(), kill.npc(), document, 1, needed, 1, this::hasTheInformation)) {
            kill.progress().advanceQuietlyTo(BRING_THE_INFORMATION);
        }
    }

    private boolean hasTheInformation(Player player) {
        return (items.count(player, ORDERS) >= ORDERS_NEEDED)
                && (items.count(player, ORGANIZATION_CHART) >= CHARTS_NEEDED);
    }

    private void takeTheInformation(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasTheInformation(player)) {
            talk.open("32195-09.html");
            return;
        }

        items.takeAll(player, ORDERS, ORGANIZATION_CHART);
        items.give(player, GOBIES_ORDERS, 1);
        talk.progress().advanceTo(DELIVER_THE_ORDERS);
        talk.open("32195-10.html");
    }

    private void handTheLetterToBathis(QuestClick click) {
        if (isSo(click.progress(), BATHIS_HAS_THE_LETTER)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(click.player(), LETTER_TO_HUMANS);
        items.give(click.player(), HUMANS_REPLY, 1);
        click.progress().set(BATHIS_HAS_THE_LETTER, 1);
        click.open("30332-03.html");
    }

    private void bringTheHumansReply(QuestTalk talk) {
        if (isSo(talk.progress(), GOBIE_HAS_THE_HUMANS_REPLY)) {
            talk.open("32198-06.html");
            return;
        }

        items.takeAll(talk.player(), HUMANS_REPLY);
        talk.progress().set(GOBIE_HAS_THE_HUMANS_REPLY, 1);
        talk.open("32198-05.html");
    }

    private void visitTobias(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        if (!isSo(progress, TOBIAS_HAS_THE_LETTER)) {
            items.takeAll(talk.player(), LETTER_TO_THE_DARKELVES);
            progress.set(TOBIAS_HAS_THE_LETTER, 1);
            talk.open("30297-01.html");
        } else if (!isSo(progress, REPLY_OF_TOBIAS_IS_READY)) {
            talk.open("30297-02.html");
        } else {
            takeTheReplyOfTobias(talk.player(), progress);
            talk.open("30297-05.html");
        }
    }

    private void takeTheReplyOfTobias(Player player, QuestProgress progress) {
        items.give(player, DARK_ELVES_REPLY, 1);
        progress.advanceTo(RETURN_FROM_TOBIAS);
    }

    private void bringTheElvesReply(QuestTalk talk) {
        if (isSo(talk.progress(), GOBIE_HAS_THE_ELVES_REPLY)) {
            takeTheReport(talk.player(), talk.progress());
            talk.open("32198-11.html");
            return;
        }

        items.takeAll(talk.player(), DARK_ELVES_REPLY);
        talk.progress().set(GOBIE_HAS_THE_ELVES_REPLY, 1);
        talk.open("32198-10.html");
    }

    private void takeTheReport(Player player, QuestProgress progress) {
        items.give(player, REPORT_TO_SIONE, 1);
        progress.advanceTo(DELIVER_THE_REPORT);
    }

    private void hearOfTak(QuestTalk talk) {
        if (isSo(talk.progress(), VOLUNTEERED)) {
            takeTheCrystal(talk.player(), talk.progress());
            talk.open("32198-17.html");
        } else {
            talk.open("32198-14.html");
        }
    }

    private void takeTheCrystal(Player player, QuestProgress progress) {
        items.give(player, EMPTY_SOUL_CRYSTAL, 1);
        progress.advanceTo(CAPTURE_TAK);
    }

    private void drawOutTak(QuestKill kill) {
        if (items.has(kill.player(), TAKS_CAPTURED_SOUL)) {
            return;
        }

        final int killed = kill.progress().get(LIZARDMEN_KILLED) + 1;
        if (killed < LIZARDMEN_FOR_TAK) {
            kill.progress().set(LIZARDMEN_KILLED, killed);
            return;
        }

        kill.progress().set(LIZARDMEN_KILLED, 0);
        final Npc tak = spawns.spawnNear(OL_MAHUM_OFFICER_TAK, kill.npc().getLocation());
        calls.of(tak).set(tak, kill.player());
        timers.with(tak).after(STAY_OF_TAK, () -> {
            // The kill is told a while after the death.
            if (!tak.isDead()) {
                spawns.despawn(tak);
            }
        });
        ai.attack(tak, kill.player());
    }

    private void captureTak(QuestKill kill) {
        final Player player = kill.player();
        if (!calls.of(kill.npc()).isCalledBy(player) || items.has(player, TAKS_CAPTURED_SOUL)) {
            return;
        }

        items.takeAll(player, EMPTY_SOUL_CRYSTAL);
        items.give(player, TAKS_CAPTURED_SOUL, 1);
        kill.progress().advanceTo(BRING_TAK);
    }

    private void bringTak(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, TAKS_CAPTURED_SOUL)) {
            talk.progress().set(LIZARDMEN_KILLED, 0);
            talk.open("32198-18.html");
            return;
        }

        items.rewardAdena(player, 163_800);
        items.give(player, STEELRAZOR_EVALUATION, 1);
        rewardExperience(player);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("32198-19.html");
    }

    /** The higher the level, the less. */
    private void rewardExperience(Player player) {
        final int level = player.getLevel();
        if (level >= 20) {
            quests.rewardExperience(player, 320_534, 22_046);
        } else if (level == 19) {
            quests.rewardExperience(player, 456_128, 28_744);
        } else {
            quests.rewardExperience(player, 591_724, 35_442);
        }
    }
}
