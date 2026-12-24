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
package app.l2nx.highfive.scripts.quests.Q00226_TestOfTheHealer;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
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
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Test Of The Healer(226)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00226_TestOfTheHealer implements Script {
    // NPCs
    private static final int MASTER_SORIUS = 30327;
    private static final int ALLANA = 30424;
    private static final int PERRIN = 30428;
    private static final int PRIEST_BANDELLOS = 30473;
    private static final int FATHER_GUPU = 30658;
    private static final int ORPHAN_GIRL = 30659;
    private static final int WINDY_SHAORING = 30660;
    private static final int MYSTERIOUS_DARK_ELF = 30661;
    private static final int PIPER_LONGBOW = 30662;
    private static final int SLEIN_SHINING_BLADE = 30663;
    private static final int CAIN_FLYING_KNIFE = 30664;
    private static final int SAINT_KRISTINA = 30665;
    private static final int DAURIN_HAMMERCRUSH = 30674;

    // Items
    private static final int REPORT_OF_PERRIN = 2810;
    private static final int CRISTINAS_LETTER = 2811;
    private static final int PICTURE_OF_WINDY = 2812;
    private static final int GOLDEN_STATUE = 2813;
    private static final int WINDYS_PEBBLES = 2814;
    private static final int ORDER_OF_SORIUS = 2815;
    private static final int SECRET_LETTER1 = 2816;
    private static final int SECRET_LETTER2 = 2817;
    private static final int SECRET_LETTER3 = 2818;
    private static final int SECRET_LETTER4 = 2819;

    // Reward
    private static final int MARK_OF_HEALER = 2820;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Quest Monster
    private static final int LERO_LIZARDMAN_AGENT = 27122;
    private static final int LERO_LIZARDMAN_LEADER = 27123;
    private static final int LERO_LIZARDMAN_ASSASSIN = 27124;
    private static final int LERO_LIZARDMAN_SNIPER = 27125;
    private static final int LERO_LIZARDMAN_WIZARD = 27126;
    private static final int LERO_LIZARDMAN_LORD = 27127;
    private static final int TATOMA = 27134;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final int DONATION = 100_000;
    private static final Duration STAY_OF_THE_CALLED = Duration.ofSeconds(200);
    private static final String BATTLE_AHEAD = "ItemSound.quest_before_battle";
    private static final List<String> TALES_OF_THE_ORPHANS =
            List.of("30659-01.html", "30659-02.html", "30659-03.html", "30659-04.html", "30659-05.html");

    private static final int MEET_PERRIN = 1;
    private static final int DEFEAT_TATOMA = 2;
    private static final int LISTEN_TO_PERRIN = 3;
    private static final int MEET_ALLANA = 4;
    private static final int VISIT_THE_ORPHANAGE = 5;
    private static final int HELP_THE_ORPHANAGE = 6;
    private static final int FIND_WINDY = 7;
    private static final int RETURN_TO_THE_ORPHANAGE = 8;
    private static final int MEET_SORIUS = 9;
    private static final int MEET_DAURIN = 10;
    private static final int DEFEAT_THE_LEADER = 11;
    private static final int SHOW_THE_LETTER = 12;
    private static final int FIND_THE_DARK_ELF = 13;
    private static final int DEFEAT_THE_ASSASSINS = 14;
    private static final int TRACK_THE_DARK_ELF = 15;
    private static final int DEFEAT_THE_SNIPERS = 16;
    private static final int TRACK_THE_DARK_ELF_AGAIN = 17;
    private static final int DEFEAT_THE_LORD = 18;
    private static final int CORNER_THE_DARK_ELF = 19;
    private static final int ASK_FOR_THE_SAINT = 20;
    private static final int MEET_THE_SAINT = 21;
    private static final int DELIVER_HER_LETTER = 22;
    private static final int RETURN = 23;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Timers timers;

    /** Who has called an enemy. */
    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    private final ScriptState<Enemies> enemies = ScriptState.of(Enemies.class, Enemies::new);

    /** Those who have come to this NPC and whose death leads on. */
    private static final class Enemies {
        private final List<CalledNpc> called = new ArrayList<>();
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 226)
                .items(
                        REPORT_OF_PERRIN,
                        CRISTINAS_LETTER,
                        PICTURE_OF_WINDY,
                        GOLDEN_STATUE,
                        WINDYS_PEBBLES,
                        ORDER_OF_SORIUS,
                        SECRET_LETTER1,
                        SECRET_LETTER2,
                        SECRET_LETTER3,
                        SECRET_LETTER4);

        registerBandellos(quest);
        registerPerrinAndAllana(quest);
        registerTheOrphanage(quest);
        registerSorius(quest);
        registerDaurin(quest);
        registerTheDarkElf(quest);
        registerTheScouts(quest);
        registerTheSaint(quest);
    }

    private void registerBandellos(QuestRegistration quest) {
        quest.start(PRIEST_BANDELLOS)
                .requires(player -> player.isInCategory(CategoryType.WHITE_MAGIC_GROUP), "30473-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30473-01.html")
                .offer("30473-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(PRIEST_BANDELLOS)
                .atStep(
                        MEET_PERRIN,
                        DEFEAT_TATOMA,
                        LISTEN_TO_PERRIN,
                        MEET_ALLANA,
                        VISIT_THE_ORPHANAGE,
                        HELP_THE_ORPHANAGE,
                        FIND_WINDY,
                        RETURN_TO_THE_ORPHANAGE,
                        MEET_SORIUS,
                        MEET_DAURIN,
                        DEFEAT_THE_LEADER,
                        SHOW_THE_LETTER,
                        FIND_THE_DARK_ELF,
                        DEFEAT_THE_ASSASSINS,
                        TRACK_THE_DARK_ELF,
                        DEFEAT_THE_SNIPERS,
                        TRACK_THE_DARK_ELF_AGAIN,
                        DEFEAT_THE_LORD,
                        CORNER_THE_DARK_ELF,
                        ASK_FOR_THE_SAINT,
                        MEET_THE_SAINT,
                        DELIVER_HER_LETTER)
                .open("30473-05.html");
        quest.talk(PRIEST_BANDELLOS).atStep(RETURN).run(this::report);
        quest.link(PRIEST_BANDELLOS, "30473-08.html").atStep(RETURN).run(this::showTheStatue);
        quest.link(PRIEST_BANDELLOS, "30473-09.html").atStep(RETURN).run(this::handOverTheStatue);
    }

    private void registerPerrinAndAllana(QuestRegistration quest) {
        quest.talk(PERRIN).atStep(MEET_PERRIN, DEFEAT_TATOMA).open("30428-01.html");
        quest.link(PERRIN, "30428-02.html").atStep(MEET_PERRIN, DEFEAT_TATOMA).run(this::threatenPerrin);
        quest.talk(PERRIN).atStep(LISTEN_TO_PERRIN).run(this::hearTheTruth);
        quest.talk(PERRIN).atStep(MEET_ALLANA).open("30428-04.html");
        quest.kill(TATOMA).atStep(DEFEAT_TATOMA).byEveryMember().run(kill -> {
            if (isCalledBy(kill)) {
                kill.progress().advanceTo(LISTEN_TO_PERRIN);
            }
        });

        quest.talk(ALLANA).atStep(MEET_ALLANA).run(talk -> {
            talk.progress().advanceTo(VISIT_THE_ORPHANAGE);
            talk.open("30424-01.html");
        });
        quest.talk(ALLANA)
                .atStep(VISIT_THE_ORPHANAGE, HELP_THE_ORPHANAGE, FIND_WINDY, RETURN_TO_THE_ORPHANAGE)
                .open("30424-02.html");
    }

    private void registerTheOrphanage(QuestRegistration quest) {
        quest.talk(FATHER_GUPU).atStep(VISIT_THE_ORPHANAGE).run(talk -> {
            talk.progress().advanceTo(HELP_THE_ORPHANAGE);
            talk.open("30658-01.html");
        });
        quest.talk(FATHER_GUPU).atStep(HELP_THE_ORPHANAGE).open("30658-01.html");
        quest.link(FATHER_GUPU, "30658-02.html").atStep(HELP_THE_ORPHANAGE).run(this::donate);
        quest.link(FATHER_GUPU, "30658-03.html").atStep(HELP_THE_ORPHANAGE).run(click -> {
            click.progress().advanceTo(MEET_SORIUS);
            click.open("30658-03.html");
        });
        quest.talk(FATHER_GUPU).atStep(FIND_WINDY).open("30658-04.html");
        quest.giveAgain(items, FATHER_GUPU, PICTURE_OF_WINDY, FIND_WINDY);
        quest.talk(FATHER_GUPU).atStep(RETURN_TO_THE_ORPHANAGE).run(this::bringThePebbles);
        quest.talk(FATHER_GUPU).atStep(MEET_SORIUS).open("30658-07.html");
        quest.link(FATHER_GUPU, "30658-07.html").atStep(MEET_SORIUS).open();

        quest.talk(WINDY_SHAORING).atStep(FIND_WINDY).open("30660-01.html");
        quest.link(WINDY_SHAORING, "30660-02.html").atStep(FIND_WINDY).open();
        quest.link(WINDY_SHAORING, "30660-03.html").atStep(FIND_WINDY).run(this::sendWindyHome);
        quest.talk(WINDY_SHAORING).atStep(RETURN_TO_THE_ORPHANAGE).open("30660-04.html");
        quest.giveAgain(items, WINDY_SHAORING, WINDYS_PEBBLES, RETURN_TO_THE_ORPHANAGE);

        quest.talk(ORPHAN_GIRL)
                .atAnyStep()
                .run(talk ->
                        talk.open(TALES_OF_THE_ORPHANS.get(ClockBridge.random().nextInt(TALES_OF_THE_ORPHANS.size()))));
    }

    private void registerSorius(QuestRegistration quest) {
        quest.talk(MASTER_SORIUS).atStep(MEET_SORIUS).run(talk -> {
            items.give(talk.player(), ORDER_OF_SORIUS, 1);
            talk.progress().advanceTo(MEET_DAURIN);
            talk.open("30327-01.html");
        });
        quest.talk(MASTER_SORIUS)
                .atStep(
                        MEET_DAURIN,
                        DEFEAT_THE_LEADER,
                        SHOW_THE_LETTER,
                        FIND_THE_DARK_ELF,
                        DEFEAT_THE_ASSASSINS,
                        TRACK_THE_DARK_ELF,
                        DEFEAT_THE_SNIPERS,
                        TRACK_THE_DARK_ELF_AGAIN,
                        DEFEAT_THE_LORD,
                        CORNER_THE_DARK_ELF,
                        ASK_FOR_THE_SAINT,
                        MEET_THE_SAINT)
                .open("30327-02.html");
        quest.talk(MASTER_SORIUS).atStep(DELIVER_HER_LETTER).run(this::deliverHerLetter);
        quest.talk(MASTER_SORIUS).atStep(RETURN).open("30327-04.html");
    }

    private void registerDaurin(QuestRegistration quest) {
        quest.talk(DAURIN_HAMMERCRUSH).atStep(MEET_DAURIN).open("30674-01.html");
        quest.link(DAURIN_HAMMERCRUSH, "30674-02.html").atStep(MEET_DAURIN).run(this::attackTheLizardmen);
        quest.talk(DAURIN_HAMMERCRUSH)
                .atStep(DEFEAT_THE_LEADER, SHOW_THE_LETTER)
                .run(this::bringTheFirstLetter);
        quest.talk(DAURIN_HAMMERCRUSH)
                .atStep(
                        FIND_THE_DARK_ELF,
                        DEFEAT_THE_ASSASSINS,
                        TRACK_THE_DARK_ELF,
                        DEFEAT_THE_SNIPERS,
                        TRACK_THE_DARK_ELF_AGAIN,
                        DEFEAT_THE_LORD,
                        CORNER_THE_DARK_ELF,
                        ASK_FOR_THE_SAINT,
                        MEET_THE_SAINT,
                        DELIVER_HER_LETTER,
                        RETURN)
                .open("30674-04.html");
        quest.kill(LERO_LIZARDMAN_LEADER)
                .atStep(DEFEAT_THE_LEADER, SHOW_THE_LETTER)
                .byEveryMember()
                .run(kill -> takeALetter(kill, SECRET_LETTER1, SHOW_THE_LETTER));
    }

    private void registerTheDarkElf(QuestRegistration quest) {
        quest.talk(MYSTERIOUS_DARK_ELF)
                .atStep(FIND_THE_DARK_ELF, DEFEAT_THE_ASSASSINS)
                .run(talk -> {
                    sendSoldiers(talk, LERO_LIZARDMAN_ASSASSIN, LERO_LIZARDMAN_ASSASSIN, LERO_LIZARDMAN_ASSASSIN);
                    leaveTheFight(talk, DEFEAT_THE_ASSASSINS, "30661-01.html");
                });
        quest.talk(MYSTERIOUS_DARK_ELF)
                .atStep(TRACK_THE_DARK_ELF, DEFEAT_THE_SNIPERS)
                .run(talk -> {
                    sendSoldiers(talk, LERO_LIZARDMAN_SNIPER, LERO_LIZARDMAN_SNIPER, LERO_LIZARDMAN_SNIPER);
                    leaveTheFight(talk, DEFEAT_THE_SNIPERS, "30661-02.html");
                });
        quest.talk(MYSTERIOUS_DARK_ELF)
                .atStep(TRACK_THE_DARK_ELF_AGAIN, DEFEAT_THE_LORD)
                .run(talk -> {
                    sendSoldiers(talk, LERO_LIZARDMAN_WIZARD, LERO_LIZARDMAN_WIZARD, LERO_LIZARDMAN_LORD);
                    leaveTheFight(talk, DEFEAT_THE_LORD, "30661-03.html");
                });
        quest.talk(MYSTERIOUS_DARK_ELF).atStep(CORNER_THE_DARK_ELF).run(talk -> {
            talk.progress().advanceTo(ASK_FOR_THE_SAINT);
            talk.open("30661-04.html");
        });
        quest.talk(MYSTERIOUS_DARK_ELF)
                .atStep(ASK_FOR_THE_SAINT, MEET_THE_SAINT)
                .open("30661-04.html");

        quest.kill(LERO_LIZARDMAN_ASSASSIN)
                .atStep(DEFEAT_THE_ASSASSINS)
                .byEveryMember()
                .run(kill -> takeALetter(kill, SECRET_LETTER2, TRACK_THE_DARK_ELF));
        quest.kill(LERO_LIZARDMAN_SNIPER)
                .atStep(DEFEAT_THE_SNIPERS)
                .byEveryMember()
                .run(kill -> takeALetter(kill, SECRET_LETTER3, TRACK_THE_DARK_ELF_AGAIN));
        quest.kill(LERO_LIZARDMAN_LORD)
                .atStep(DEFEAT_THE_LORD)
                .byEveryMember()
                .run(kill -> takeALetter(kill, SECRET_LETTER4, CORNER_THE_DARK_ELF));
    }

    /** Who has all four letters may go to the saint without another word of the dark elf. */
    private void registerTheScouts(QuestRegistration quest) {
        for (int scout : List.of(PIPER_LONGBOW, SLEIN_SHINING_BLADE, CAIN_FLYING_KNIFE)) {
            quest.talk(scout).atStep(FIND_THE_DARK_ELF, DEFEAT_THE_ASSASSINS).open(scout + "-01.html");
            quest.talk(scout)
                    .atStep(TRACK_THE_DARK_ELF, DEFEAT_THE_SNIPERS, TRACK_THE_DARK_ELF_AGAIN, DEFEAT_THE_LORD)
                    .open(scout + "-02.html");
            quest.talk(scout).atStep(CORNER_THE_DARK_ELF, ASK_FOR_THE_SAINT).run(talk -> {
                talk.progress().advanceTo(MEET_THE_SAINT);
                talk.open(scout + "-03.html");
            });
            quest.talk(scout).atStep(MEET_THE_SAINT).open(scout + "-03.html");
        }
    }

    private void registerTheSaint(QuestRegistration quest) {
        quest.talk(SAINT_KRISTINA)
                .atStep(
                        MEET_PERRIN,
                        DEFEAT_TATOMA,
                        LISTEN_TO_PERRIN,
                        MEET_ALLANA,
                        VISIT_THE_ORPHANAGE,
                        HELP_THE_ORPHANAGE,
                        FIND_WINDY,
                        RETURN_TO_THE_ORPHANAGE,
                        MEET_SORIUS,
                        MEET_DAURIN,
                        DEFEAT_THE_LEADER,
                        SHOW_THE_LETTER,
                        FIND_THE_DARK_ELF,
                        DEFEAT_THE_ASSASSINS,
                        TRACK_THE_DARK_ELF,
                        DEFEAT_THE_SNIPERS,
                        TRACK_THE_DARK_ELF_AGAIN,
                        DEFEAT_THE_LORD)
                .open("30665-03.html");
        quest.talk(SAINT_KRISTINA)
                .atStep(CORNER_THE_DARK_ELF, ASK_FOR_THE_SAINT, MEET_THE_SAINT)
                .open("30665-01.html");
        quest.link(SAINT_KRISTINA, "30665-02.html")
                .atStep(CORNER_THE_DARK_ELF, ASK_FOR_THE_SAINT, MEET_THE_SAINT)
                .run(this::askTheSaintToCome);
        quest.talk(SAINT_KRISTINA).atStep(DELIVER_HER_LETTER, RETURN).open("30665-04.html");
        quest.giveAgain(items, SAINT_KRISTINA, CRISTINAS_LETTER, DELIVER_HER_LETTER);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        quests.playMilestone(player);
        items.give(player, REPORT_OF_PERRIN, 1);
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, diamondsFor(player));
            SecondClassDiamonds.given(player);
            click.open("30473-04a.htm");
        } else {
            click.open("30473-04.htm");
        }
    }

    private static int diamondsFor(Player player) {
        return switch (player.getPlayerClass()) {
            case CLERIC -> 60;
            case KNIGHT -> 104;
            case ORACLE -> 45;
            default -> 72;
        };
    }

    private void threatenPerrin(QuestClick click) {
        final Player player = click.player();
        if (click.progress().isAtStep(MEET_PERRIN)) {
            click.progress().advanceTo(DEFEAT_TATOMA);
        }
        if (!isAnEnemyThere(click.npc(), player)) {
            ai.attack(callAnEnemy(TATOMA, click.npc(), player), player);
        }
        click.open("30428-02.html");
    }

    private void hearTheTruth(QuestTalk talk) {
        items.takeAll(talk.player(), REPORT_OF_PERRIN);
        talk.progress().advanceTo(MEET_ALLANA);
        talk.open("30428-03.html");
    }

    private void donate(QuestClick click) {
        if (!items.take(click.player(), Inventory.ADENA_ID, DONATION)) {
            click.open("30658-05.html");
            return;
        }

        items.give(click.player(), PICTURE_OF_WINDY, 1);
        click.progress().advanceTo(FIND_WINDY);
        click.open("30658-02.html");
    }

    private void sendWindyHome(QuestClick click) {
        if (!items.take(click.player(), PICTURE_OF_WINDY, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), WINDYS_PEBBLES, 1);
        click.progress().advanceTo(RETURN_TO_THE_ORPHANAGE);
        click.open("30660-03.html");
        spawns.despawn(click.npc());
    }

    private void bringThePebbles(QuestTalk talk) {
        if (!items.take(talk.player(), WINDYS_PEBBLES, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), GOLDEN_STATUE, 1);
        talk.progress().advanceTo(MEET_SORIUS);
        talk.open("30658-06.html");
    }

    private void attackTheLizardmen(QuestClick click) {
        final Player player = click.player();
        items.takeAll(player, ORDER_OF_SORIUS);
        click.progress().advanceQuietlyTo(DEFEAT_THE_LEADER);
        call(LERO_LIZARDMAN_AGENT, click.npc(), player);
        call(LERO_LIZARDMAN_AGENT, click.npc(), player);
        callAnEnemy(LERO_LIZARDMAN_LEADER, click.npc(), player);
        player.tell(new SoundPlayed(BATTLE_AHEAD));
        click.open("30674-02.html");
    }

    private void bringTheFirstLetter(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, SECRET_LETTER1)) {
            talk.progress().advanceTo(FIND_THE_DARK_ELF);
            talk.open("30674-03.html");
            return;
        }

        if (!isAnEnemyThere(talk.npc(), player)) {
            call(LERO_LIZARDMAN_AGENT, talk.npc(), player);
            callAnEnemy(LERO_LIZARDMAN_LEADER, talk.npc(), player);
        }
        talk.open("30674-02a.html");
    }

    private void sendSoldiers(QuestTalk talk, int... soldiers) {
        for (int soldier : soldiers) {
            call(soldier, talk.npc(), talk.player());
        }
        talk.player().tell(new SoundPlayed(BATTLE_AHEAD));
    }

    private void leaveTheFight(QuestTalk talk, int nextStep, String page) {
        talk.progress().advanceQuietlyTo(nextStep);
        talk.open(page);
        spawns.despawn(talk.npc());
    }

    private Npc call(int npcId, Npc beside, Player caller) {
        final Npc called = spawns.spawnNear(npcId, beside.getLocation());
        calls.of(called).set(called, caller);
        timers.with(called).after(STAY_OF_THE_CALLED, () -> {
            // The kill is told a while after the death.
            if (!called.isDead()) {
                spawns.despawn(called);
            }
        });
        return called;
    }

    private Npc callAnEnemy(int npcId, Npc beside, Player caller) {
        final Npc enemy = call(npcId, beside, caller);
        final List<CalledNpc> called = enemies.of(beside).called;
        called.removeIf(other -> !other.isThere());
        called.add(calls.of(enemy));
        return enemy;
    }

    private boolean isAnEnemyThere(Npc beside, Player caller) {
        return enemies.of(beside).called.stream().anyMatch(enemy -> enemy.isThere() && enemy.isCalledBy(caller));
    }

    private boolean isCalledBy(QuestKill kill) {
        return calls.of(kill.npc()).isCalledBy(kill.player());
    }

    private void takeALetter(QuestKill kill, int letter, int nextStep) {
        if (isCalledBy(kill) && !items.has(kill.player(), letter)) {
            items.give(kill.player(), letter, 1);
            kill.progress().advanceTo(nextStep);
        }
    }

    private void askTheSaintToCome(QuestClick click) {
        items.takeAll(click.player(), SECRET_LETTER1, SECRET_LETTER2, SECRET_LETTER3, SECRET_LETTER4);
        items.give(click.player(), CRISTINAS_LETTER, 1);
        click.progress().advanceTo(DELIVER_HER_LETTER);
        click.open("30665-02.html");
    }

    private void deliverHerLetter(QuestTalk talk) {
        if (!items.take(talk.player(), CRISTINAS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().advanceTo(RETURN);
        talk.open("30327-03.html");
    }

    private void report(QuestTalk talk) {
        if (items.has(talk.player(), GOLDEN_STATUE)) {
            talk.open("30473-07.html");
            return;
        }

        reward(talk.player(), 266_980, 1_476_566, 101_324);
        passTheTest(talk.player(), talk.progress());
        talk.open("30473-06.html");
    }

    private void showTheStatue(QuestClick click) {
        if (items.has(click.player(), GOLDEN_STATUE)) {
            click.open("30473-08.html");
        } else {
            click.openNothingHere();
        }
    }

    private void handOverTheStatue(QuestClick click) {
        if (!items.has(click.player(), GOLDEN_STATUE)) {
            click.openNothingHere();
            return;
        }

        reward(click.player(), 233_490, 738_283, 50_662);
        passTheTest(click.player(), click.progress());
        click.open("30473-09.html");
    }

    private void reward(Player player, long adena, long exp, int sp) {
        items.rewardAdena(player, adena);
        items.give(player, MARK_OF_HEALER, 1);
        quests.rewardExperience(player, exp, sp);
    }

    private void passTheTest(Player player, QuestProgress progress) {
        progress.finish();
        quests.celebrate(player);
    }
}
