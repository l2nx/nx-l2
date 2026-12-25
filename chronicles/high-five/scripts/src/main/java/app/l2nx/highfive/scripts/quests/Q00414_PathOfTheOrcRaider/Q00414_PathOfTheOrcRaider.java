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
package app.l2nx.highfive.scripts.quests.Q00414_PathOfTheOrcRaider;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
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
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Orc Raider (414)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00414_PathOfTheOrcRaider implements Script {
    // NPCs
    private static final int PREFECT_KARUKIA = 30570;
    private static final int PREFECT_KASMAN = 30501;
    private static final int PREFECT_TAZEER = 31978;

    // Items
    private static final int GREEN_BLOOD = 1578;
    private static final int GOBLIN_DWELLING_MAP = 1579;
    private static final int KURUKA_RATMAN_TOOTH = 1580;
    private static final int BETRAYER_UMBAR_REPORT = 1589;
    private static final int BETRAYER_ZAKAN_REPORT = 1590;
    private static final int HEAD_OF_BETRAYER = 1591;
    private static final int TIMORA_ORC_HEAD = 8544;

    // Reward
    private static final int MARK_OF_RAIDER = 1592;

    // Quest Monster
    private static final int KURUKA_RATMAN_LEADER = 27045;
    private static final int UMBAR_ORC = 27054;
    private static final int TIMORA_ORC = 27320;

    // Monster
    private static final int GOBLIN_TOMB_RAIDER_LEADER = 20320;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int TEETH_NEEDED = 10;
    private static final int BETRAYERS = 2;
    private static final int NO_LIMIT = 0;
    private static final double HEAD_CHANCE = 0.2;
    private static final double TIMORA_HEAD_CHANCE = 0.6;
    private static final Duration STAY_OF_THE_RATMAN = Duration.ofMinutes(10);

    /** That the ratman comes: for certain with 20 of them. */
    private static final int PERCENT_FOR_EACH_BLOOD = 5;

    private static final int DEFEAT_THE_RATMEN = 1;
    private static final int BRING_THE_TEETH = 2;
    private static final int KILL_THE_BETRAYERS = 3;
    private static final int BRING_THE_HEADS = 4;
    private static final int VISIT_TAZEER = 5;
    private static final int DEFEAT_THE_TIMORA_ORC = 6;
    private static final int RETURN_TO_TAZEER = 7;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final NpcAi ai;

    /** Who has drawn a ratman. */
    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 414)
                .items(
                        GREEN_BLOOD,
                        GOBLIN_DWELLING_MAP,
                        KURUKA_RATMAN_TOOTH,
                        BETRAYER_UMBAR_REPORT,
                        BETRAYER_ZAKAN_REPORT,
                        HEAD_OF_BETRAYER,
                        TIMORA_ORC_HEAD);

        registerTheTestOfCourage(quest);
        registerTheJudgeInGludin(quest);
        registerTheJudgeInSchuttgart(quest);
    }

    private void registerTheTestOfCourage(QuestRegistration quest) {
        quest.start(PREFECT_KARUKIA)
                .offer("30570-01.htm")
                .requires(click -> click.player().getPlayerClass() != PlayerClass.ORC_RAIDER, "30570-02a.htm")
                .requires(click -> click.player().getPlayerClass() == PlayerClass.ORC_FIGHTER, "30570-03.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30570-02.htm")
                .requires(click -> !items.has(click.player(), MARK_OF_RAIDER), "30570-04.htm")
                .accept("ACCEPT", click -> {
                    items.give(click.player(), GOBLIN_DWELLING_MAP, 1);
                    click.open("30570-05.htm");
                });
        quest.talkAfterwards(PREFECT_KARUKIA, player -> items.has(player, MARK_OF_RAIDER))
                .open("30570-04.htm");

        quest.kill(GOBLIN_TOMB_RAIDER_LEADER)
                .atStep(DEFEAT_THE_RATMEN, BRING_THE_TEETH)
                .byKiller()
                .run(this::drawTheRatman);
        quest.kill(KURUKA_RATMAN_LEADER)
                .atStep(DEFEAT_THE_RATMEN, BRING_THE_TEETH)
                .byEveryMember()
                .run(this::takeATooth);
        quest.talk(PREFECT_KARUKIA)
                .atStep(DEFEAT_THE_RATMEN, BRING_THE_TEETH)
                .run(talk -> talk.open(hasAllTeeth(talk.player()) ? "30570-07.html" : "30570-06.html"));
        quest.giveAgain(items, PREFECT_KARUKIA, GOBLIN_DWELLING_MAP, DEFEAT_THE_RATMEN);
    }

    private void registerTheJudgeInGludin(QuestRegistration quest) {
        quest.link(PREFECT_KARUKIA, "30570-07a.html").atStep(BRING_THE_TEETH).run(click -> {
            if (handInTheTeeth(click)) {
                items.give(click.player(), BETRAYER_UMBAR_REPORT, 1);
                items.give(click.player(), BETRAYER_ZAKAN_REPORT, 1);
                advanceAndOpen(click, KILL_THE_BETRAYERS, "30570-07a.html");
            }
        });
        quest.talk(PREFECT_KARUKIA).atStep(KILL_THE_BETRAYERS, BRING_THE_HEADS).open("30570-08.html");
        quest.kill(UMBAR_ORC)
                .atStep(KILL_THE_BETRAYERS, BRING_THE_HEADS)
                .byKiller()
                .run(this::takeTheHeadOfABetrayer);
        quest.talk(PREFECT_KASMAN).atStep(KILL_THE_BETRAYERS, BRING_THE_HEADS).run(this::judgeInGludin);
    }

    private void registerTheJudgeInSchuttgart(QuestRegistration quest) {
        quest.link(PREFECT_KARUKIA, "30570-07b.html").atStep(BRING_THE_TEETH).run(click -> {
            if (handInTheTeeth(click)) {
                advanceAndOpen(click, VISIT_TAZEER, "30570-07b.html");
            }
        });
        quest.talk(PREFECT_KARUKIA).atStep(VISIT_TAZEER).open("30570-07b.html");
        quest.talk(PREFECT_TAZEER).atStep(VISIT_TAZEER).open("31978-01.html");
        quest.link(PREFECT_TAZEER, "31978-04.html").atStep(VISIT_TAZEER).open();
        quest.link(PREFECT_TAZEER, "31978-02.html")
                .atStep(VISIT_TAZEER)
                .run(click -> advanceAndOpen(click, DEFEAT_THE_TIMORA_ORC, "31978-02.html"));
        quest.kill(TIMORA_ORC)
                .atStep(DEFEAT_THE_TIMORA_ORC, RETURN_TO_TAZEER)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), TIMORA_ORC_HEAD, 1, 1, TIMORA_HEAD_CHANCE)) {
                        kill.progress().advanceQuietlyTo(RETURN_TO_TAZEER);
                    }
                });
        quest.talk(PREFECT_TAZEER)
                .atStep(DEFEAT_THE_TIMORA_ORC, RETURN_TO_TAZEER)
                .run(this::judgeInSchuttgart);
    }

    private static void advanceAndOpen(QuestClick click, int step, String page) {
        click.progress().advanceTo(step);
        click.open(page);
    }

    private boolean hasAllTeeth(Player player) {
        return items.count(player, KURUKA_RATMAN_TOOTH) >= TEETH_NEEDED;
    }

    private void drawTheRatman(QuestKill kill) {
        final Player player = kill.player();
        if (hasAllTeeth(player)) {
            return;
        }
        if (ClockBridge.random().nextInt(100) >= (items.count(player, GREEN_BLOOD) * PERCENT_FOR_EACH_BLOOD)) {
            items.collect(player, kill.npc(), GREEN_BLOOD, 1, NO_LIMIT);
            return;
        }

        items.takeAll(player, GREEN_BLOOD);
        final Npc ratman = spawns.summonNear(KURUKA_RATMAN_LEADER, kill.npc().getLocation());
        calls.of(ratman).set(ratman, player);
        timers.with(ratman).after(STAY_OF_THE_RATMAN, () -> {
            // The kill is told a while after the death.
            if (!ratman.isDead()) {
                spawns.despawn(ratman);
            }
        });
        ai.attack(ratman, player);
    }

    private void takeATooth(QuestKill kill) {
        final Player player = kill.player();
        if (!calls.of(kill.npc()).isCalledBy(player) || hasAllTeeth(player)) {
            return;
        }

        items.takeAll(player, GREEN_BLOOD);
        if (items.collect(player, kill.npc(), KURUKA_RATMAN_TOOTH, 1, TEETH_NEEDED)) {
            kill.progress().advanceQuietlyTo(BRING_THE_TEETH);
        }
    }

    private boolean handInTheTeeth(QuestClick click) {
        if (!items.take(click.player(), KURUKA_RATMAN_TOOTH, TEETH_NEEDED)) {
            click.openNothingHere();
            return false;
        }

        items.takeAll(click.player(), GOBLIN_DWELLING_MAP);
        return true;
    }

    /** Each head settles one of the two reports. */
    private void takeTheHeadOfABetrayer(QuestKill kill) {
        final Player player = kill.player();
        final boolean both = items.collect(player, kill.npc(), HEAD_OF_BETRAYER, 1, BETRAYERS, HEAD_CHANCE);
        if (items.has(player, HEAD_OF_BETRAYER)) {
            items.takeAll(player, BETRAYER_ZAKAN_REPORT);
        }
        if (both) {
            items.takeAll(player, BETRAYER_UMBAR_REPORT);
            kill.progress().advanceQuietlyTo(BRING_THE_HEADS);
        }
    }

    private void judgeInGludin(QuestTalk talk) {
        final Player player = talk.player();
        final long heads = items.count(player, HEAD_OF_BETRAYER);
        if (heads < BETRAYERS) {
            talk.open(heads == 0 ? "30501-01.html" : "30501-02.html");
            return;
        }

        items.rewardAdena(player, 163_800);
        items.give(player, MARK_OF_RAIDER, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320_534, 21_312);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456_128, 28_010);
        } else {
            quests.rewardExperience(player, 591_724, 34_708);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30501-03.html");
    }

    private void judgeInSchuttgart(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, TIMORA_ORC_HEAD)) {
            talk.open("31978-03.html");
            return;
        }

        items.rewardAdena(player, 81_900);
        items.give(player, MARK_OF_RAIDER, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 160_267, 10_656);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 228_064, 14_005);
        } else {
            quests.rewardExperience(player, 295_862, 17_354);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("31978-05.html");
    }
}
