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
package app.l2nx.highfive.scripts.quests.Q00066_CertifiedArbalester;

import app.l2nx.highfive.clock.ClockBridge;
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
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Certified Arbalester (66)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00066_CertifiedArbalester implements Script {
    // NPCs
    private static final int WAREHOUSE_KEEPER_HOLVAS = 30058;
    private static final int MAGISTER_GAIUS = 30171;
    private static final int BLACKSMITH_POITAN = 30458;
    private static final int MAGISTER_CLAYTON = 30464;
    private static final int MAGISTER_GAUEN = 30717;
    private static final int MAGISTER_KAIENA = 30720;
    private static final int MASTER_RINDY = 32201;
    private static final int GRAND_MASTER_MELDINA = 32214;
    private static final int MASTER_SELSIA = 32220;

    // Items
    private static final int ENMITY_CRYSTAL = 9773;
    private static final int ENMITY_CRYSTAL_CORE = 9774;
    private static final int MANUSCRIPT_PAGE = 9775;
    private static final int ENCODED_PAGE_ON_THE_ANCIENT_RACE = 9776;
    private static final int KAMAEL_INQUISITOR_TRAINEE_MARK = 9777;
    private static final int FRAGMENT_OF_ATTACK_ORDERS = 9778;
    private static final int GRANDIS_ATTACK_ORDERS = 9779;
    private static final int MANASHENS_TALISMAN = 9780;
    private static final int RESEARCH_ON_THE_GIANTS_AND_THE_ANCIENT_RACE = 9781;

    // Reward
    private static final int DIMENSIONAL_DIAMOND = 7562;
    private static final int KAMAEL_INQUISITOR_MARK = 9782;

    // Monster
    private static final int GRANITIC_GOLEM = 20083;
    private static final int HANGMAN_TREE = 20144;
    private static final int AMBER_BASILISK = 20199;
    private static final int STRAIN = 20200;
    private static final int GHOUL = 20201;
    private static final int DEAD_SEEKER = 20202;
    private static final int GRANDIS = 20554;
    private static final int MANASHEN_GARGOYLE = 20563;
    private static final int TIMAK_ORC = 20583;
    private static final int TIMAK_ORC_ARCHER = 20584;
    private static final int DELU_LIZARDMAN_SHAMAN = 20781;
    private static final int WATCHMAN_OF_THE_PLAINS = 21102;
    private static final int ROUGHLY_HEWN_ROCK_GOLEM = 21103;
    private static final int DELU_LIZARDMAN_SUPPLIER = 21104;
    private static final int DELU_LIZARDMAN_AGENT = 21105;
    private static final int CURSED_SEER = 21106;
    private static final int DELU_LIZARDMAN_COMMANDER = 21107;

    // Quest Monster
    private static final int CRIMSON_LADY = 27336;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final int MATERIALS_NEEDED = 30;
    private static final int PIECES_NEEDED = 10;
    private static final double FRAGMENT_CHANCE = 0.78;
    private static final double TALISMAN_CHANCE = 0.84;
    private static final int ORCS_FOR_THE_LADY = 6;
    private static final Duration STAY_OF_THE_LADY = Duration.ofMinutes(10);

    private static final int LISTEN_TO_RINDY = 1;
    private static final int MEET_CLAYTON = 2;
    private static final int GATHER_THE_CRYSTALS = 3;
    private static final int BRING_THE_CRYSTALS = 4;
    private static final int MEET_POITAN = 5;
    private static final int MEET_HOLVAS = 6;
    private static final int GATHER_THE_PAGES = 7;
    private static final int BRING_THE_PAGES = 8;
    private static final int MEET_MELDINA = 9;
    private static final int MEET_SELSIA = 10;
    private static final int HUNT_GRANDIS = 11;
    private static final int COMPLETE_THE_ORDERS = 12;
    private static final int MEET_GAIUS = 13;
    private static final int HUNT_THE_GARGOYLES = 14;
    private static final int COMPLETE_THE_TALISMANS = 15;
    private static final int MEET_GAUEN = 16;
    private static final int MEET_KAIENA = 17;
    private static final int REPORT_TO_SELSIA = 18;
    private static final int HUNT_THE_LADY = 19;
    private static final int BRING_THE_RESEARCH = 20;

    // 1 once it is so
    private static final QuestCounter CLAYTON_HAS_THE_CRYSTALS = QuestCounter.named("claytonHasTheCrystals");
    private static final QuestCounter POITAN_HAS_THE_CORE = QuestCounter.named("poitanHasTheCore");
    private static final QuestCounter HOLVAS_HAS_THE_PAGES = QuestCounter.named("holvasHasThePages");
    private static final QuestCounter GAIUS_HAS_THE_ORDERS = QuestCounter.named("gaiusHasTheOrders");
    private static final QuestCounter GAUEN_HAS_THE_TALISMANS = QuestCounter.named("gauenHasTheTalismans");
    private static final QuestCounter SELSIA_HAS_THE_REPORT = QuestCounter.named("selsiaHasTheReport");

    private static final QuestCounter ORCS_KILLED = QuestCounter.named("orcsKilled");

    /** How far the first talk with Selsia has come, one of the values below. */
    private static final QuestCounter TALK_WITH_SELSIA = QuestCounter.named("talkWithSelsia");

    private static final int SHOW_THE_BADGE = 0;
    private static final int WELCOMED = 1;
    private static final int WILLING = 2;
    private static final int MISJUDGED = 3;
    private static final int UNDERSTOOD = 4;

    /**
     * What is gathered from many monsters.
     *
     * @param step of the hunt; at the next one the player has enough
     * @param handedIn 1 once it is, and the hunt is over
     */
    @Builder(toBuilder = true)
    private record Material(int item, int step, QuestCounter handedIn) {}

    private static final Material CRYSTALS = Material.builder()
            .item(ENMITY_CRYSTAL)
            .step(GATHER_THE_CRYSTALS)
            .handedIn(CLAYTON_HAS_THE_CRYSTALS)
            .build();
    private static final Material PAGES = Material.builder()
            .item(MANUSCRIPT_PAGE)
            .step(GATHER_THE_PAGES)
            .handedIn(HOLVAS_HAS_THE_PAGES)
            .build();

    /** @param chanceOfAnother of one more than the count */
    @Builder(toBuilder = true)
    private record Spoils(int count, double chance, double chanceOfAnother) {}

    private static final Spoils ONE = Spoils.builder().count(1).chance(1).build();

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    /** Who has called a Crimson Lady. */
    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 66)
                .items(
                        ENMITY_CRYSTAL,
                        ENMITY_CRYSTAL_CORE,
                        MANUSCRIPT_PAGE,
                        ENCODED_PAGE_ON_THE_ANCIENT_RACE,
                        KAMAEL_INQUISITOR_TRAINEE_MARK,
                        FRAGMENT_OF_ATTACK_ORDERS,
                        GRANDIS_ATTACK_ORDERS,
                        MANASHENS_TALISMAN,
                        RESEARCH_ON_THE_GIANTS_AND_THE_ANCIENT_RACE);

        registerRindy(quest);
        registerClayton(quest);
        registerPoitan(quest);
        registerHolvas(quest);
        registerMeldina(quest);
        registerTheFirstTalkWithSelsia(quest);
        registerGaius(quest);
        registerGauen(quest);
        registerKaiena(quest);
        registerTheLastMissionOfSelsia(quest);
        registerTheLady(quest);
    }

    private void registerRindy(QuestRegistration quest) {
        quest.start(MASTER_RINDY)
                .requires(
                        player -> (player.getPlayerClass() == PlayerClass.WARDER)
                                && !items.has(player, KAMAEL_INQUISITOR_MARK),
                        "32201-03.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32201-02.html")
                .offer("32201-01.htm")
                .accept("ACCEPT", this::begin);
        quest.link(MASTER_RINDY, "32201-08.html")
                .atStep(LISTEN_TO_RINDY)
                .run(click -> advanceAndOpen(click, MEET_CLAYTON, "32201-08.html"));
        quest.talk(MASTER_RINDY).atStep(LISTEN_TO_RINDY).run(talk -> {
            talk.progress().advanceTo(MEET_CLAYTON);
            talk.open("32201-09.html");
        });
        quest.talk(MASTER_RINDY).atStep(MEET_CLAYTON).open("32201-10.html");
        openThroughout(quest, MASTER_RINDY, "32201-11.html", GATHER_THE_CRYSTALS, MEET_MELDINA);
        openThroughout(quest, MASTER_RINDY, "32201-12.html", MEET_SELSIA, BRING_THE_RESEARCH);
        quest.talkAfterwards(MASTER_RINDY)
                .run(talk -> talk.open(
                        talk.player().getPlayerClass() == PlayerClass.ARBALESTER ? "32201-05.html" : "32201-06.html"));
    }

    private void registerClayton(QuestRegistration quest) {
        quest.talk(MAGISTER_CLAYTON).atStep(LISTEN_TO_RINDY).open("30464-01.html");
        quest.talk(MAGISTER_CLAYTON).atStep(MEET_CLAYTON).open("30464-02.html");
        quest.link(MAGISTER_CLAYTON, "30464-03.html", "30464-04.html", "30464-05.html")
                .atStep(MEET_CLAYTON)
                .open();
        quest.link(MAGISTER_CLAYTON, "30464-06.html")
                .atStep(MEET_CLAYTON)
                .run(click -> advanceAndOpen(click, GATHER_THE_CRYSTALS, "30464-06.html"));

        hunt(quest, CRYSTALS, spoilsWithAnother(0.08), DELU_LIZARDMAN_SHAMAN, DELU_LIZARDMAN_SUPPLIER);
        hunt(quest, CRYSTALS, spoilsWithChance(0.84), WATCHMAN_OF_THE_PLAINS);
        hunt(quest, CRYSTALS, spoilsWithChance(0.86), ROUGHLY_HEWN_ROCK_GOLEM);
        hunt(quest, CRYSTALS, spoilsWithAnother(0.24), DELU_LIZARDMAN_AGENT);
        hunt(quest, CRYSTALS, spoilsWithAnother(0.04), CURSED_SEER);
        hunt(quest, CRYSTALS, spoilsWithAnother(0.22).toBuilder().count(2).build(), DELU_LIZARDMAN_COMMANDER);

        quest.talk(MAGISTER_CLAYTON)
                .atStep(GATHER_THE_CRYSTALS, BRING_THE_CRYSTALS)
                .run(this::bringTheCrystals);
        quest.link(MAGISTER_CLAYTON, "30464-09.html")
                .atStep(BRING_THE_CRYSTALS)
                .run(once(CLAYTON_HAS_THE_CRYSTALS, click -> {
                    takeTheCore(click.player(), click.progress());
                    click.open("30464-09.html");
                }));
        quest.link(MAGISTER_CLAYTON, "30464-11.html").atStep(MEET_POITAN).open();
        quest.talk(MAGISTER_CLAYTON)
                .atStep(MEET_POITAN)
                .run(talk -> talk.open(isSo(talk.progress(), POITAN_HAS_THE_CORE) ? "30464-13.html" : "30464-12.html"));
        quest.giveAgain(
                items,
                MAGISTER_CLAYTON,
                ENMITY_CRYSTAL_CORE,
                progress -> !isSo(progress, POITAN_HAS_THE_CORE),
                MEET_POITAN);
        openThroughout(quest, MAGISTER_CLAYTON, "30464-13.html", MEET_HOLVAS, BRING_THE_RESEARCH);
    }

    private void registerPoitan(QuestRegistration quest) {
        openThroughout(quest, BLACKSMITH_POITAN, "30458-01.html", LISTEN_TO_RINDY, BRING_THE_CRYSTALS);
        quest.talk(BLACKSMITH_POITAN)
                .atStep(MEET_POITAN)
                .run(talk -> talk.open(isSo(talk.progress(), POITAN_HAS_THE_CORE) ? "30458-04.html" : "30458-02.html"));
        quest.link(BLACKSMITH_POITAN, "30458-03.html").atStep(MEET_POITAN).run(click -> {
            handIn(click.player(), click.progress(), ENMITY_CRYSTAL_CORE, POITAN_HAS_THE_CORE);
            click.open("30458-03.html");
        });
        openOnce(
                quest,
                BLACKSMITH_POITAN,
                MEET_POITAN,
                POITAN_HAS_THE_CORE,
                "30458-05.html",
                "30458-06.html",
                "30458-07.html",
                "30458-08.html");
        quest.link(BLACKSMITH_POITAN, "30458-09.html")
                .atStep(MEET_POITAN)
                .run(once(POITAN_HAS_THE_CORE, click -> advanceAndOpen(click, MEET_HOLVAS, "30458-09.html")));
        quest.talk(BLACKSMITH_POITAN).atStep(MEET_HOLVAS).open("30458-10.html");
    }

    private void registerHolvas(QuestRegistration quest) {
        openThroughout(quest, WAREHOUSE_KEEPER_HOLVAS, "30058-01.html", LISTEN_TO_RINDY, MEET_POITAN);
        quest.talk(WAREHOUSE_KEEPER_HOLVAS).atStep(MEET_HOLVAS).open("30058-02.html");
        quest.link(WAREHOUSE_KEEPER_HOLVAS, "30058-03.html", "30058-04.html")
                .atStep(MEET_HOLVAS)
                .open();
        quest.link(WAREHOUSE_KEEPER_HOLVAS, "30058-05.html")
                .atStep(MEET_HOLVAS)
                .run(click -> advanceAndOpen(click, GATHER_THE_PAGES, "30058-05.html"));

        hunt(quest, PAGES, spoilsWithAnother(0.1), GRANITIC_GOLEM, HANGMAN_TREE);
        hunt(quest, PAGES, spoilsWithChance(0.98), AMBER_BASILISK);
        hunt(quest, PAGES, spoilsWithChance(0.86), STRAIN);
        hunt(quest, PAGES, spoilsWithAnother(0.02), GHOUL, DEAD_SEEKER);

        quest.talk(WAREHOUSE_KEEPER_HOLVAS)
                .atStep(GATHER_THE_PAGES, BRING_THE_PAGES)
                .run(this::bringThePages);
        quest.link(WAREHOUSE_KEEPER_HOLVAS, "30058-08.html")
                .atStep(BRING_THE_PAGES)
                .run(once(HOLVAS_HAS_THE_PAGES, click -> {
                    takeTheEncodedPage(click.player(), click.progress());
                    click.open("30058-08.html");
                }));
        openThroughout(quest, WAREHOUSE_KEEPER_HOLVAS, "30058-10.html", MEET_MELDINA, BRING_THE_RESEARCH);
    }

    private void registerMeldina(QuestRegistration quest) {
        openThroughout(quest, GRAND_MASTER_MELDINA, "32214-01.html", LISTEN_TO_RINDY, BRING_THE_PAGES);
        quest.talk(GRAND_MASTER_MELDINA).atStep(MEET_MELDINA).open("32214-02.html");
        quest.link(GRAND_MASTER_MELDINA, "32214-03.html").atStep(MEET_MELDINA).open();
        quest.link(GRAND_MASTER_MELDINA, "32214-04.html").atStep(MEET_MELDINA).run(click -> {
            items.takeAll(click.player(), ENCODED_PAGE_ON_THE_ANCIENT_RACE);
            items.give(click.player(), KAMAEL_INQUISITOR_TRAINEE_MARK, 1);
            advanceAndOpen(click, MEET_SELSIA, "32214-04.html");
        });
        quest.talk(GRAND_MASTER_MELDINA)
                .atStep(MEET_SELSIA)
                .run(talk -> talk.open(
                        talk.progress().get(TALK_WITH_SELSIA) == SHOW_THE_BADGE ? "32214-05.html" : "32214-06.html"));
        quest.giveAgain(
                items,
                GRAND_MASTER_MELDINA,
                KAMAEL_INQUISITOR_TRAINEE_MARK,
                progress -> progress.get(TALK_WITH_SELSIA) == SHOW_THE_BADGE,
                MEET_SELSIA);
        openThroughout(quest, GRAND_MASTER_MELDINA, "32214-06.html", HUNT_GRANDIS, BRING_THE_RESEARCH);
    }

    private void registerTheFirstTalkWithSelsia(QuestRegistration quest) {
        openThroughout(quest, MASTER_SELSIA, "32220-01.html", LISTEN_TO_RINDY, MEET_MELDINA);
        quest.talk(MASTER_SELSIA).atStep(MEET_SELSIA).run(this::goOnWithSelsia);
        quest.link(MASTER_SELSIA, "32220-03.html").atStep(MEET_SELSIA).run(click -> {
            if (click.progress().get(TALK_WITH_SELSIA) == SHOW_THE_BADGE) {
                items.takeAll(click.player(), KAMAEL_INQUISITOR_TRAINEE_MARK);
                click.progress().set(TALK_WITH_SELSIA, WELCOMED);
                click.open("32220-03.html");
            } else {
                click.openNothingHere();
            }
        });
        answerSelsia(quest, "32220-05.html", WILLING, WELCOMED);
        answerSelsia(quest, "32220-06.html", WILLING, WILLING, MISJUDGED);
        answerSelsia(quest, "32220-09.html", WILLING, WILLING, MISJUDGED);
        answerSelsia(quest, "32220-10.html", WILLING, WILLING, MISJUDGED);
        answerSelsia(quest, "32220-11.html", MISJUDGED, WILLING, MISJUDGED);
        answerSelsia(quest, "32220-12.html", MISJUDGED, WILLING, MISJUDGED);
        answerSelsia(quest, "32220-13.html", MISJUDGED, WILLING, MISJUDGED);
        answerSelsia(quest, "32220-13a.html", UNDERSTOOD, WILLING, MISJUDGED);
        quest.link(MASTER_SELSIA, "32220-13b.html").atStep(MEET_SELSIA).run(click -> {
            if (click.progress().get(TALK_WITH_SELSIA) == UNDERSTOOD) {
                advanceAndOpen(click, HUNT_GRANDIS, "32220-13b.html");
            } else {
                click.openNothingHere();
            }
        });

        quest.kill(GRANDIS).atStep(HUNT_GRANDIS, COMPLETE_THE_ORDERS).byKiller().run(this::collectAFragment);
        quest.talk(MASTER_SELSIA).atStep(HUNT_GRANDIS).open("32220-15.html");
        quest.talk(MASTER_SELSIA).atStep(COMPLETE_THE_ORDERS).open("32220-16.html");
        openThroughout(quest, MASTER_SELSIA, "32220-17.html", MEET_GAIUS, MEET_KAIENA);
    }

    private void registerGaius(QuestRegistration quest) {
        openThroughout(quest, MAGISTER_GAIUS, "30171-01.html", LISTEN_TO_RINDY, COMPLETE_THE_ORDERS);
        quest.talk(MAGISTER_GAIUS)
                .atStep(MEET_GAIUS)
                .run(talk ->
                        talk.open(isSo(talk.progress(), GAIUS_HAS_THE_ORDERS) ? "30171-04.html" : "30171-02.html"));
        quest.link(MAGISTER_GAIUS, "30171-03.html").atStep(MEET_GAIUS).open();
        quest.link(MAGISTER_GAIUS, "30171-05.html").atStep(MEET_GAIUS).run(click -> {
            handIn(click.player(), click.progress(), GRANDIS_ATTACK_ORDERS, GAIUS_HAS_THE_ORDERS);
            click.open("30171-05.html");
        });
        openOnce(quest, MAGISTER_GAIUS, MEET_GAIUS, GAIUS_HAS_THE_ORDERS, "30171-06.html", "30171-07.html");
        quest.link(MAGISTER_GAIUS, "30171-08.html")
                .atStep(MEET_GAIUS)
                .run(once(GAIUS_HAS_THE_ORDERS, click -> advanceAndOpen(click, HUNT_THE_GARGOYLES, "30171-08.html")));

        quest.kill(MANASHEN_GARGOYLE)
                .atStep(HUNT_THE_GARGOYLES, COMPLETE_THE_TALISMANS)
                .byKiller()
                .run(kill -> {
                    if (collectAPiece(kill, MANASHENS_TALISMAN, TALISMAN_CHANCE, COMPLETE_THE_TALISMANS)) {
                        kill.progress().advanceQuietlyTo(MEET_GAUEN);
                    }
                });
        quest.talk(MAGISTER_GAIUS).atStep(HUNT_THE_GARGOYLES).open("30171-09.html");
        quest.talk(MAGISTER_GAIUS).atStep(COMPLETE_THE_TALISMANS).open("30171-10.html");
        quest.talk(MAGISTER_GAIUS)
                .atStep(MEET_GAUEN)
                .run(talk ->
                        talk.open(isSo(talk.progress(), GAUEN_HAS_THE_TALISMANS) ? "30171-12.html" : "30171-11.html"));
        quest.talk(MAGISTER_GAIUS).atStep(MEET_KAIENA).open("30171-13.html");
    }

    private void registerGauen(QuestRegistration quest) {
        openThroughout(quest, MAGISTER_GAUEN, "30717-01.html", LISTEN_TO_RINDY, COMPLETE_THE_TALISMANS);
        quest.talk(MAGISTER_GAUEN).atStep(MEET_GAUEN).run(talk -> {
            if (isSo(talk.progress(), GAUEN_HAS_THE_TALISMANS)) {
                talk.open("30717-04.html");
            } else {
                handIn(talk.player(), talk.progress(), MANASHENS_TALISMAN, GAUEN_HAS_THE_TALISMANS);
                talk.open("30717-02.html");
            }
        });
        openOnce(
                quest,
                MAGISTER_GAUEN,
                MEET_GAUEN,
                GAUEN_HAS_THE_TALISMANS,
                "30717-03.html",
                "30717-05.html",
                "30717-06.html",
                "30717-07.html",
                "30717-08.html");
        quest.link(MAGISTER_GAUEN, "30717-09.html")
                .atStep(MEET_GAUEN)
                .run(once(GAUEN_HAS_THE_TALISMANS, click -> advanceAndOpen(click, MEET_KAIENA, "30717-09.html")));
        openThroughout(quest, MAGISTER_GAUEN, "30717-10.html", MEET_KAIENA, BRING_THE_RESEARCH);
    }

    private void registerKaiena(QuestRegistration quest) {
        openThroughout(quest, MAGISTER_KAIENA, "30720-01.html", LISTEN_TO_RINDY, MEET_GAUEN);
        quest.talk(MAGISTER_KAIENA).atStep(MEET_KAIENA).open("30720-02.html");
        quest.link(MAGISTER_KAIENA, "30720-03.html").atStep(MEET_KAIENA).open();
        quest.link(MAGISTER_KAIENA, "30720-04.html")
                .atStep(MEET_KAIENA)
                .run(click -> advanceAndOpen(click, REPORT_TO_SELSIA, "30720-04.html"));
        openThroughout(quest, MAGISTER_KAIENA, "30720-05.html", REPORT_TO_SELSIA, BRING_THE_RESEARCH);
    }

    private void registerTheLastMissionOfSelsia(QuestRegistration quest) {
        quest.talk(MASTER_SELSIA).atStep(REPORT_TO_SELSIA).run(talk -> {
            talk.open(isSo(talk.progress(), SELSIA_HAS_THE_REPORT) ? "32220-20.html" : "32220-18.html");
            talk.progress().set(SELSIA_HAS_THE_REPORT, 1);
        });
        openOnce(
                quest,
                MASTER_SELSIA,
                REPORT_TO_SELSIA,
                SELSIA_HAS_THE_REPORT,
                "32220-19.html",
                "32220-21.html",
                "32220-22.html",
                "32220-23.html",
                "32220-24.html",
                "32220-25.html");
        quest.link(MASTER_SELSIA, "32220-26.html")
                .atStep(REPORT_TO_SELSIA)
                .run(once(SELSIA_HAS_THE_REPORT, click -> advanceAndOpen(click, HUNT_THE_LADY, "32220-26.html")));
    }

    private void registerTheLady(QuestRegistration quest) {
        quest.kill(TIMAK_ORC, TIMAK_ORC_ARCHER)
                .atStep(HUNT_THE_LADY, BRING_THE_RESEARCH)
                .byKiller()
                .run(this::drawOutTheLady);
        quest.kill(CRIMSON_LADY)
                .atStep(HUNT_THE_LADY, BRING_THE_RESEARCH)
                .byEveryMember()
                .run(this::takeTheResearch);
        quest.talk(MASTER_SELSIA).atStep(HUNT_THE_LADY, BRING_THE_RESEARCH).run(this::bringTheResearch);
    }

    /** The same page at every step from the first to the last. */
    private static void openThroughout(QuestRegistration quest, int npc, String page, int first, int last) {
        quest.talk(npc)
                .atStep(first, IntStream.rangeClosed(first, last).toArray())
                .open(page);
    }

    private static void openOnce(QuestRegistration quest, int npc, int step, QuestCounter counter, String... pages) {
        for (String page : pages) {
            quest.link(npc, page).atStep(step).run(once(counter, click -> click.open(page)));
        }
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

    private static boolean isSo(QuestProgress progress, QuestCounter counter) {
        return progress.get(counter) != 0;
    }

    private static void advanceAndOpen(QuestClick click, int step, String page) {
        click.progress().advanceTo(step);
        click.open(page);
    }

    private void handIn(Player player, QuestProgress progress, int item, QuestCounter handedIn) {
        items.takeAll(player, item);
        progress.set(handedIn, 1);
    }

    /** An answer of the player opens the page of its name, where the talk has come to one of these points. */
    private static void answerSelsia(QuestRegistration quest, String page, int next, int... from) {
        quest.link(MASTER_SELSIA, page).atStep(MEET_SELSIA).run(click -> {
            final int now = click.progress().get(TALK_WITH_SELSIA);
            if (IntStream.of(from).noneMatch(point -> point == now)) {
                click.openNothingHere();
                return;
            }

            click.progress().set(TALK_WITH_SELSIA, next);
            click.open(page);
        });
    }

    private static Spoils spoilsWithChance(double chance) {
        return ONE.toBuilder().chance(chance).build();
    }

    private static Spoils spoilsWithAnother(double chanceOfAnother) {
        return ONE.toBuilder().chanceOfAnother(chanceOfAnother).build();
    }

    private void hunt(QuestRegistration quest, Material material, Spoils spoils, int... monsters) {
        final int enough = material.step() + 1;
        quest.kill(monsters).atStep(material.step(), enough).byKiller().run(kill -> {
            if (isSo(kill.progress(), material.handedIn())) {
                return;
            }

            final int found =
                    ClockBridge.random().nextDouble() < spoils.chanceOfAnother() ? spoils.count() + 1 : spoils.count();
            if (items.collect(kill.player(), kill.npc(), material.item(), found, MATERIALS_NEEDED, spoils.chance())) {
                kill.progress().advanceQuietlyTo(enough);
            }
        });
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, 64);
            SecondClassDiamonds.given(player);
            click.open("32201-07a.htm");
        } else {
            click.open("32201-07.htm");
        }
    }

    private void bringTheCrystals(QuestTalk talk) {
        final Player player = talk.player();
        if (isSo(talk.progress(), CLAYTON_HAS_THE_CRYSTALS)) {
            takeTheCore(player, talk.progress());
            talk.open("30464-10.html");
        } else if (items.count(player, ENMITY_CRYSTAL) < MATERIALS_NEEDED) {
            talk.open("30464-07.html");
        } else {
            handIn(player, talk.progress(), ENMITY_CRYSTAL, CLAYTON_HAS_THE_CRYSTALS);
            talk.open("30464-08.html");
        }
    }

    private void takeTheCore(Player player, QuestProgress progress) {
        items.give(player, ENMITY_CRYSTAL_CORE, 1);
        progress.advanceTo(MEET_POITAN);
    }

    private void bringThePages(QuestTalk talk) {
        final Player player = talk.player();
        if (isSo(talk.progress(), HOLVAS_HAS_THE_PAGES)) {
            takeTheEncodedPage(player, talk.progress());
            talk.open("30058-09.html");
        } else if (items.count(player, MANUSCRIPT_PAGE) < MATERIALS_NEEDED) {
            talk.open("30058-06.html");
        } else {
            handIn(player, talk.progress(), MANUSCRIPT_PAGE, HOLVAS_HAS_THE_PAGES);
            talk.open("30058-07.html");
        }
    }

    private void takeTheEncodedPage(Player player, QuestProgress progress) {
        items.give(player, ENCODED_PAGE_ON_THE_ANCIENT_RACE, 1);
        progress.advanceTo(MEET_MELDINA);
    }

    private void goOnWithSelsia(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        switch (progress.get(TALK_WITH_SELSIA)) {
            case SHOW_THE_BADGE -> talk.open("32220-02.html");
            case WELCOMED -> talk.open("32220-04.html");
            case WILLING -> talk.open("32220-07.html");
            case MISJUDGED -> {
                progress.set(TALK_WITH_SELSIA, WILLING);
                talk.open("32220-08.html");
            }
            default -> {
                progress.advanceTo(HUNT_GRANDIS);
                talk.open("32220-14.html");
            }
        }
    }

    private void collectAFragment(QuestKill kill) {
        if (collectAPiece(kill, FRAGMENT_OF_ATTACK_ORDERS, FRAGMENT_CHANCE, COMPLETE_THE_ORDERS)) {
            items.takeAll(kill.player(), FRAGMENT_OF_ATTACK_ORDERS);
            items.give(kill.player(), GRANDIS_ATTACK_ORDERS, 1);
            kill.progress().advanceQuietlyTo(MEET_GAIUS);
        }
    }

    /**
     * The first piece shows what the others are for: it leads to a step of its own.
     *
     * @return whether the player has them all
     */
    private boolean collectAPiece(QuestKill kill, int piece, double chance, int stepOfTheOthers) {
        final Player player = kill.player();
        final boolean first = !kill.progress().isAtStep(stepOfTheOthers);
        final boolean all = items.collect(player, kill.npc(), piece, 1, 1, PIECES_NEEDED, chance, !first);
        if (first && items.has(player, piece)) {
            kill.progress().advanceTo(stepOfTheOthers);
        }
        return all;
    }

    private void drawOutTheLady(QuestKill kill) {
        final Player player = kill.player();
        if (items.has(player, RESEARCH_ON_THE_GIANTS_AND_THE_ANCIENT_RACE)) {
            return;
        }

        final int killed = kill.progress().get(ORCS_KILLED) + 1;
        if (killed < ORCS_FOR_THE_LADY) {
            kill.progress().set(ORCS_KILLED, killed);
            return;
        }

        kill.progress().set(ORCS_KILLED, 0);
        final Npc lady = spawns.spawnNear(CRIMSON_LADY, kill.npc().getLocation());
        calls.of(lady).set(lady, player);
        timers.with(lady).after(STAY_OF_THE_LADY, () -> {
            // The kill is told a while after the death.
            if (!lady.isDead()) {
                spawns.despawn(lady);
            }
        });
    }

    private void takeTheResearch(QuestKill kill) {
        final Player player = kill.player();
        if (!calls.of(kill.npc()).isCalledBy(player)
                || items.has(player, RESEARCH_ON_THE_GIANTS_AND_THE_ANCIENT_RACE)) {
            return;
        }

        items.give(player, RESEARCH_ON_THE_GIANTS_AND_THE_ANCIENT_RACE, 1);
        kill.progress().advanceTo(BRING_THE_RESEARCH);
    }

    private void bringTheResearch(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, RESEARCH_ON_THE_GIANTS_AND_THE_ANCIENT_RACE)) {
            talk.open("32220-27.html");
            return;
        }

        items.rewardAdena(player, 77_666);
        items.give(player, KAMAEL_INQUISITOR_MARK, 1);
        quests.rewardExperience(player, 429_546, 29_476);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("32220-28.html");
    }
}
