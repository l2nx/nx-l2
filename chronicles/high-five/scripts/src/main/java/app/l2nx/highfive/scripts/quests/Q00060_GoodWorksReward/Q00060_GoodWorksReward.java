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
package app.l2nx.highfive.scripts.quests.Q00060_GoodWorksReward;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00211_TrialOfTheChallenger.Q00211_TrialOfTheChallenger;
import app.l2nx.highfive.scripts.quests.Q00212_TrialOfDuty.Q00212_TrialOfDuty;
import app.l2nx.highfive.scripts.quests.Q00213_TrialOfTheSeeker.Q00213_TrialOfTheSeeker;
import app.l2nx.highfive.scripts.quests.Q00214_TrialOfTheScholar.Q00214_TrialOfTheScholar;
import app.l2nx.highfive.scripts.quests.Q00215_TrialOfThePilgrim.Q00215_TrialOfThePilgrim;
import app.l2nx.highfive.scripts.quests.Q00216_TrialOfTheGuildsman.Q00216_TrialOfTheGuildsman;
import app.l2nx.highfive.scripts.quests.Q00217_TestimonyOfTrust.Q00217_TestimonyOfTrust;
import app.l2nx.highfive.scripts.quests.Q00218_TestimonyOfLife.Q00218_TestimonyOfLife;
import app.l2nx.highfive.scripts.quests.Q00219_TestimonyOfFate.Q00219_TestimonyOfFate;
import app.l2nx.highfive.scripts.quests.Q00220_TestimonyOfGlory.Q00220_TestimonyOfGlory;
import app.l2nx.highfive.scripts.quests.Q00221_TestimonyOfProsperity.Q00221_TestimonyOfProsperity;
import app.l2nx.highfive.scripts.quests.Q00222_TestOfTheDuelist.Q00222_TestOfTheDuelist;
import app.l2nx.highfive.scripts.quests.Q00223_TestOfTheChampion.Q00223_TestOfTheChampion;
import app.l2nx.highfive.scripts.quests.Q00224_TestOfSagittarius.Q00224_TestOfSagittarius;
import app.l2nx.highfive.scripts.quests.Q00225_TestOfTheSearcher.Q00225_TestOfTheSearcher;
import app.l2nx.highfive.scripts.quests.Q00226_TestOfTheHealer.Q00226_TestOfTheHealer;
import app.l2nx.highfive.scripts.quests.Q00227_TestOfTheReformer.Q00227_TestOfTheReformer;
import app.l2nx.highfive.scripts.quests.Q00228_TestOfMagus.Q00228_TestOfMagus;
import app.l2nx.highfive.scripts.quests.Q00229_TestOfWitchcraft.Q00229_TestOfWitchcraft;
import app.l2nx.highfive.scripts.quests.Q00230_TestOfTheSummoner.Q00230_TestOfTheSummoner;
import app.l2nx.highfive.scripts.quests.Q00231_TestOfTheMaestro.Q00231_TestOfTheMaestro;
import app.l2nx.highfive.scripts.quests.Q00232_TestOfTheLord.Q00232_TestOfTheLord;
import app.l2nx.highfive.scripts.quests.Q00233_TestOfTheWarSpirit.Q00233_TestOfTheWarSpirit;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Good Work's Reward (60)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00060_GoodWorksReward implements Script {
    // NPCs
    private static final int GROCER_HELVERIA = 30081;
    private static final int BLACK_MARKETEER_OF_MAMMON = 31092;
    private static final int BLUEPRINT_SELLER_DAEGER = 31435;
    private static final int MARK = 32487;

    // Items
    private static final int BLOODY_CLOTH_FRAGMENT = 10867;
    private static final int HELVETIAS_ANTIDOTE = 10868;

    // Reward
    private static final int MARK_OF_CHALLENGER = 2627;
    private static final int MARK_OF_DUTY = 2633;
    private static final int MARK_OF_SEEKER = 2673;
    private static final int MARK_OF_SCHOLAR = 2674;
    private static final int MARK_OF_PILGRIM = 2721;
    private static final int MARK_OF_TRUST = 2734;
    private static final int MARK_OF_DUELIST = 2762;
    private static final int MARK_OF_SEARCHER = 2809;
    private static final int MARK_OF_HEALER = 2820;
    private static final int MARK_OF_REFORMER = 2821;
    private static final int MARK_OF_MAGUS = 2840;
    private static final int MARK_OF_MAESTRO = 2867;
    private static final int MARK_OF_WARSPIRIT = 2879;
    private static final int MARK_OF_GUILDSMAN = 3119;
    private static final int MARK_OF_LIFE = 3140;
    private static final int MARK_OF_FATE = 3172;
    private static final int MARK_OF_GLORY = 3203;
    private static final int MARK_OF_PROSPERITY = 3238;
    private static final int MARK_OF_CHAMPION = 3276;
    private static final int MARK_OF_SAGITTARIUS = 3293;
    private static final int MARK_OF_WITCHCRAFT = 3307;
    private static final int MARK_OF_SUMMONER = 3336;
    private static final int MARK_OF_LORD = 3390;

    // Quest Monster
    private static final int PURSUER = 27340;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final long PRICE_OF_THE_ANTIDOTE = 3_000_000;
    private static final long REFUND_FOR_A_TEST = 1_000_000;
    private static final int ALL_TESTS = 3;
    private static final Duration STAY_OF_THE_PURSUER = Duration.ofMinutes(1);

    private static final int LOOK_FOR_MARK = 1;
    private static final int EXAMINE_MARK = 2;
    private static final int ASK_DAEGER_FOR_HELP = 3;
    private static final int ASK_HELVETIA_FOR_THE_ANTIDOTE = 4;
    private static final int WAIT_FOR_HELVETIA = 5;
    private static final int OBTAIN_MONEY = 6;
    private static final int BRING_THE_ANTIDOTE = 7;
    private static final int RETURN_TO_DAEGER = 8;
    private static final int WAIT_FOR_MARK = 9;
    private static final int MEET_THE_BLACK_MARKETEER = 10;

    /** A second class takes one of each: a trial, a testimony and a test. */
    private static final List<List<Class<?>>> TESTS_OF_A_CLASS = List.of(
            List.of(
                    Q00211_TrialOfTheChallenger.class,
                    Q00212_TrialOfDuty.class,
                    Q00213_TrialOfTheSeeker.class,
                    Q00214_TrialOfTheScholar.class,
                    Q00215_TrialOfThePilgrim.class,
                    Q00216_TrialOfTheGuildsman.class),
            List.of(
                    Q00217_TestimonyOfTrust.class,
                    Q00218_TestimonyOfLife.class,
                    Q00219_TestimonyOfFate.class,
                    Q00220_TestimonyOfGlory.class,
                    Q00221_TestimonyOfProsperity.class),
            List.of(
                    Q00222_TestOfTheDuelist.class,
                    Q00223_TestOfTheChampion.class,
                    Q00224_TestOfSagittarius.class,
                    Q00225_TestOfTheSearcher.class,
                    Q00226_TestOfTheHealer.class,
                    Q00227_TestOfTheReformer.class,
                    Q00228_TestOfMagus.class,
                    Q00229_TestOfWitchcraft.class,
                    Q00230_TestOfTheSummoner.class,
                    Q00231_TestOfTheMaestro.class,
                    Q00232_TestOfTheLord.class,
                    Q00233_TestOfTheWarSpirit.class));

    /** The page that lists the second classes, without its ending: one instead of the money, one for who comes back. */
    private static final Map<PlayerClass, String> CHOICES = Map.ofEntries(
            Map.entry(PlayerClass.WARRIOR, "31092-05"),
            Map.entry(PlayerClass.KNIGHT, "31092-06"),
            Map.entry(PlayerClass.ROGUE, "31092-07"),
            Map.entry(PlayerClass.WIZARD, "31092-08"),
            Map.entry(PlayerClass.CLERIC, "31092-09"),
            Map.entry(PlayerClass.ELVEN_KNIGHT, "31092-10"),
            Map.entry(PlayerClass.ELVEN_SCOUT, "31092-11"),
            Map.entry(PlayerClass.ELVEN_WIZARD, "31092-12"),
            Map.entry(PlayerClass.ORACLE, "31092-13"),
            Map.entry(PlayerClass.PALUS_KNIGHT, "31092-14"),
            Map.entry(PlayerClass.ASSASSIN, "31092-15"),
            Map.entry(PlayerClass.DARK_WIZARD, "31092-16"),
            Map.entry(PlayerClass.SHILLIEN_ORACLE, "31092-17"),
            Map.entry(PlayerClass.ORC_RAIDER, "31092-18"),
            Map.entry(PlayerClass.ORC_MONK, "31092-19"),
            Map.entry(PlayerClass.ORC_SHAMAN, "31092-20"),
            Map.entry(PlayerClass.SCAVENGER, "31092-21"),
            Map.entry(PlayerClass.ARTISAN, "31092-22"));

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final NpcAi ai;
    private final Speech speech;

    /** Of Mark, whom somebody helps already, and of the pursuer, who has come for one player. */
    private final ScriptState<CalledNpc> pursuers = ScriptState.of(CalledNpc.class, CalledNpc::new);

    /** The marks a second class takes. */
    private enum SecondClass {
        GLADIATOR("REPLY_6", PlayerClass.WARRIOR, MARK_OF_CHALLENGER, MARK_OF_TRUST, MARK_OF_DUELIST),
        WARLORD("REPLY_7", PlayerClass.WARRIOR, MARK_OF_CHALLENGER, MARK_OF_TRUST, MARK_OF_CHAMPION),
        PALADIN("REPLY_8", PlayerClass.KNIGHT, MARK_OF_DUTY, MARK_OF_TRUST, MARK_OF_HEALER),
        DARK_AVENGER("REPLY_9", PlayerClass.KNIGHT, MARK_OF_DUTY, MARK_OF_TRUST, MARK_OF_WITCHCRAFT),
        TREASURE_HUNTER("REPLY_10", PlayerClass.ROGUE, MARK_OF_SEEKER, MARK_OF_TRUST, MARK_OF_SEARCHER),
        HAWKEYE("REPLY_11", PlayerClass.ROGUE, MARK_OF_SEEKER, MARK_OF_TRUST, MARK_OF_SAGITTARIUS),
        SORCERER("REPLY_12", PlayerClass.WIZARD, MARK_OF_SCHOLAR, MARK_OF_TRUST, MARK_OF_MAGUS),
        NECROMANCER("REPLY_13", PlayerClass.WIZARD, MARK_OF_SCHOLAR, MARK_OF_TRUST, MARK_OF_WITCHCRAFT),
        WARLOCK("REPLY_14", PlayerClass.WIZARD, MARK_OF_SCHOLAR, MARK_OF_TRUST, MARK_OF_SUMMONER),
        BISHOP("REPLY_15", PlayerClass.CLERIC, MARK_OF_PILGRIM, MARK_OF_TRUST, MARK_OF_HEALER),
        PROPHET("REPLY_16", PlayerClass.CLERIC, MARK_OF_PILGRIM, MARK_OF_TRUST, MARK_OF_REFORMER),
        TEMPLE_KNIGHT("REPLY_17", PlayerClass.ELVEN_KNIGHT, MARK_OF_DUTY, MARK_OF_LIFE, MARK_OF_HEALER),
        SWORDSINGER("REPLY_18", PlayerClass.ELVEN_KNIGHT, MARK_OF_CHALLENGER, MARK_OF_LIFE, MARK_OF_DUELIST),
        PLAINS_WALKER("REPLY_19", PlayerClass.ELVEN_SCOUT, MARK_OF_SEEKER, MARK_OF_LIFE, MARK_OF_SEARCHER),
        SILVER_RANGER("REPLY_20", PlayerClass.ELVEN_SCOUT, MARK_OF_SEEKER, MARK_OF_LIFE, MARK_OF_SAGITTARIUS),
        SPELLSINGER("REPLY_21", PlayerClass.ELVEN_WIZARD, MARK_OF_SCHOLAR, MARK_OF_LIFE, MARK_OF_MAGUS),
        ELEMENTAL_SUMMONER("REPLY_22", PlayerClass.ELVEN_WIZARD, MARK_OF_SCHOLAR, MARK_OF_LIFE, MARK_OF_SUMMONER),
        ELDER("REPLY_23", PlayerClass.ORACLE, MARK_OF_PILGRIM, MARK_OF_LIFE, MARK_OF_HEALER),
        SHILLIEN_KNIGHT("REPLY_24", PlayerClass.PALUS_KNIGHT, MARK_OF_DUTY, MARK_OF_FATE, MARK_OF_WITCHCRAFT),
        BLADEDANCER("REPLY_25", PlayerClass.PALUS_KNIGHT, MARK_OF_CHALLENGER, MARK_OF_FATE, MARK_OF_DUELIST),
        ABYSS_WALKER("REPLY_26", PlayerClass.ASSASSIN, MARK_OF_SEEKER, MARK_OF_FATE, MARK_OF_SEARCHER),
        PHANTOM_RANGER("REPLY_27", PlayerClass.ASSASSIN, MARK_OF_SEEKER, MARK_OF_FATE, MARK_OF_SAGITTARIUS),
        SPELLHOWLER("REPLY_28", PlayerClass.DARK_WIZARD, MARK_OF_SCHOLAR, MARK_OF_FATE, MARK_OF_MAGUS),
        PHANTOM_SUMMONER("REPLY_29", PlayerClass.DARK_WIZARD, MARK_OF_SCHOLAR, MARK_OF_FATE, MARK_OF_SUMMONER),
        SHILLIEN_ELDER("REPLY_30", PlayerClass.SHILLIEN_ORACLE, MARK_OF_PILGRIM, MARK_OF_FATE, MARK_OF_REFORMER),
        DESTROYER("REPLY_31", PlayerClass.ORC_RAIDER, MARK_OF_CHALLENGER, MARK_OF_GLORY, MARK_OF_CHAMPION),
        TYRANT("REPLY_32", PlayerClass.ORC_MONK, MARK_OF_CHALLENGER, MARK_OF_GLORY, MARK_OF_DUELIST),
        OVERLORD("REPLY_33", PlayerClass.ORC_SHAMAN, MARK_OF_PILGRIM, MARK_OF_GLORY, MARK_OF_LORD),
        WARCRYER("REPLY_34", PlayerClass.ORC_SHAMAN, MARK_OF_PILGRIM, MARK_OF_GLORY, MARK_OF_WARSPIRIT),
        BOUNTY_HUNTER("REPLY_35", PlayerClass.SCAVENGER, MARK_OF_GUILDSMAN, MARK_OF_PROSPERITY, MARK_OF_SEARCHER),
        WARSMITH("REPLY_36", PlayerClass.ARTISAN, MARK_OF_GUILDSMAN, MARK_OF_PROSPERITY, MARK_OF_MAESTRO);

        private final String link;
        private final PlayerClass firstClass;
        private final int[] marks;

        SecondClass(String link, PlayerClass firstClass, int... marks) {
            this.link = link;
            this.firstClass = firstClass;
            this.marks = marks;
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 60).items(BLOODY_CLOTH_FRAGMENT, HELVETIAS_ANTIDOTE);

        registerDaeger(quest);
        registerMark(quest);
        registerHelvetia(quest);
        registerTheBlackMarketeer(on, quest);
    }

    private void registerDaeger(QuestRegistration quest) {
        quest.start(BLUEPRINT_SELLER_DAEGER)
                .requires(player -> player.getRace() != Race.KAMAEL, "31435-06.htm")
                .requires(Q00060_GoodWorksReward::waitsForASecondClass, "31435-04.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31435-03.htm")
                .offer("31435-01.htm")
                .pages("31435-02.htm")
                .accept("31435-07.htm");
        quest.talk(BLUEPRINT_SELLER_DAEGER).atStep(LOOK_FOR_MARK, EXAMINE_MARK).open("31435-08.html");
        quest.talk(BLUEPRINT_SELLER_DAEGER).atStep(ASK_DAEGER_FOR_HELP).open("31435-09.html");
        quest.link(BLUEPRINT_SELLER_DAEGER, "31435-10.html")
                .atStep(ASK_DAEGER_FOR_HELP)
                .run(click -> {
                    click.progress().advanceTo(ASK_HELVETIA_FOR_THE_ANTIDOTE);
                    click.open("31435-10.html");
                });
        quest.talk(BLUEPRINT_SELLER_DAEGER)
                .atStep(ASK_HELVETIA_FOR_THE_ANTIDOTE)
                .open("31435-11.html");
        quest.talk(BLUEPRINT_SELLER_DAEGER)
                .atStep(WAIT_FOR_HELVETIA, OBTAIN_MONEY, BRING_THE_ANTIDOTE)
                .open("31435-12.html");
        quest.talk(BLUEPRINT_SELLER_DAEGER).atStep(RETURN_TO_DAEGER).open("31435-13.html");
        quest.link(BLUEPRINT_SELLER_DAEGER, "31435-14.html")
                .atStep(RETURN_TO_DAEGER)
                .run(click -> {
                    click.progress().advanceTo(WAIT_FOR_MARK);
                    click.open("31435-14.html");
                });
        quest.talk(BLUEPRINT_SELLER_DAEGER).atStep(WAIT_FOR_MARK).run(talk -> {
            talk.progress().advanceTo(MEET_THE_BLACK_MARKETEER);
            talk.open("31435-15.html");
        });
        quest.talk(BLUEPRINT_SELLER_DAEGER).atStep(MEET_THE_BLACK_MARKETEER).open("31435-16.html");
    }

    private void registerMark(QuestRegistration quest) {
        quest.talk(MARK).atStep(LOOK_FOR_MARK).run(this::findMark);
        quest.link(MARK, "32487-04.html").atStep(LOOK_FOR_MARK).run(this::wakeMark);
        quest.kill(PURSUER).atStep(LOOK_FOR_MARK).byEveryMember().runTogether(this::defeatThePursuer);
        quest.talk(MARK).atStep(EXAMINE_MARK).run(talk -> {
            items.give(talk.player(), BLOODY_CLOTH_FRAGMENT, 1);
            talk.progress().advanceTo(ASK_DAEGER_FOR_HELP);
            talk.open("32487-06.html");
        });
        quest.talk(MARK)
                .atStep(ASK_DAEGER_FOR_HELP, ASK_HELVETIA_FOR_THE_ANTIDOTE, WAIT_FOR_HELVETIA, OBTAIN_MONEY)
                .open("32487-07.html");
        quest.giveAgain(items, MARK, BLOODY_CLOTH_FRAGMENT, ASK_DAEGER_FOR_HELP, ASK_HELVETIA_FOR_THE_ANTIDOTE);
        quest.talk(MARK).atStep(BRING_THE_ANTIDOTE).open("32487-09.html");
        quest.link(MARK, "32487-10.html").atStep(BRING_THE_ANTIDOTE).run(this::healMark);
    }

    private void registerHelvetia(QuestRegistration quest) {
        quest.talk(GROCER_HELVERIA).atStep(ASK_HELVETIA_FOR_THE_ANTIDOTE).open("30081-01.html");
        quest.link(GROCER_HELVERIA, "30081-02.html")
                .atStep(ASK_HELVETIA_FOR_THE_ANTIDOTE)
                .open();
        quest.link(GROCER_HELVERIA, "30081-03.html")
                .atStep(ASK_HELVETIA_FOR_THE_ANTIDOTE)
                .run(this::handOverTheCloth);
        quest.talk(GROCER_HELVERIA).atStep(WAIT_FOR_HELVETIA).open("30081-04.html");
        quest.talk(GROCER_HELVERIA).atStep(OBTAIN_MONEY).open("30081-08.html");
        quest.link(GROCER_HELVERIA, "30081-05.html")
                .atStep(WAIT_FOR_HELVETIA, OBTAIN_MONEY)
                .run(this::buyTheAntidote);
        quest.link(GROCER_HELVERIA, "30081-07.html").atStep(WAIT_FOR_HELVETIA).run(click -> {
            click.progress().advanceTo(OBTAIN_MONEY);
            click.open("30081-07.html");
        });
        quest.talk(GROCER_HELVERIA).atStep(BRING_THE_ANTIDOTE).run(this::replaceTheAntidote);
    }

    private void registerTheBlackMarketeer(ScriptRegistration on, QuestRegistration quest) {
        quest.talk(BLACK_MARKETEER_OF_MAMMON).atStep(MEET_THE_BLACK_MARKETEER).run(this::hearOfTheReward);
        quest.link(BLACK_MARKETEER_OF_MAMMON, "REPLY_1")
                .atStep(MEET_THE_BLACK_MARKETEER)
                .run(click -> click.open("31092-02.html"));
        quest.link(BLACK_MARKETEER_OF_MAMMON, "REPLY_2")
                .atStep(MEET_THE_BLACK_MARKETEER)
                .run(this::askForTheMoney);
        quest.link(BLACK_MARKETEER_OF_MAMMON, "REPLY_3")
                .atStep(MEET_THE_BLACK_MARKETEER)
                .run(this::takeTheMoney);
        quest.link(BLACK_MARKETEER_OF_MAMMON, "REPLY_4")
                .atStep(MEET_THE_BLACK_MARKETEER)
                .run(this::takeMarksInsteadOfMoney);

        // The marks are chosen when the quest is over, as late as the player likes.
        quest.talkAfterwards(BLACK_MARKETEER_OF_MAMMON)
                .run(talk -> talk.open(waitsForASecondClass(talk.player()) ? "31092-23.html" : "31092-24.html"));
        on.npc(BLACK_MARKETEER_OF_MAMMON).link("REPLY_5", this::thinkOfAClass);
        for (SecondClass wanted : SecondClass.values()) {
            on.npc(BLACK_MARKETEER_OF_MAMMON).link(wanted.link, click -> chooseAClass(click, wanted));
        }
    }

    private void findMark(QuestTalk talk) {
        final CalledNpc pursuer = pursuers.of(talk.npc());
        if (!pursuer.isThere()) {
            talk.open("32487-01.html");
        } else {
            talk.open(pursuer.isCalledBy(talk.player()) ? "32487-03.html" : "32487-02.html");
        }
    }

    private void wakeMark(QuestClick click) {
        final CalledNpc ofMark = pursuers.of(click.npc());
        if (ofMark.isThere()) {
            click.open("32487-05.html");
            return;
        }

        final Player player = click.player();
        final Npc pursuer = spawns.spawn(PURSUER, new Location(player.getX() + 50, player.getY() + 50, player.getZ()));
        ofMark.set(pursuer, player);
        pursuers.of(pursuer).set(pursuer, player);
        timers.with(pursuer).after(STAY_OF_THE_PURSUER, () -> {
            // The kill is told a while after the death.
            if (!pursuer.isDead()) {
                speech.say(pursuer, NpcStringId.YOU_HAVE_GOOD_LUCK_I_SHALL_RETURN);
                spawns.despawn(pursuer);
            }
        });
        speech.say(
                pursuer,
                NpcStringId.S1_I_MUST_KILL_YOU_BLAME_YOUR_OWN_CURIOSITY,
                player.getAppearance().getVisibleName());
        ai.attack(pursuer, player);
        click.open("32487-04.html");
    }

    private void defeatThePursuer(List<QuestKill> kills) {
        final Npc pursuer = kills.getFirst().npc();
        kills.stream()
                .filter(kill -> pursuers.of(pursuer).isCalledBy(kill.player()))
                .findFirst()
                .ifPresentOrElse(
                        kill -> {
                            kill.progress().advanceTo(EXAMINE_MARK);
                            speech.say(pursuer, NpcStringId.YOU_ARE_STRONG_THIS_WAS_A_MISTAKE);
                        },
                        () -> speech.say(pursuer, NpcStringId.WHO_ARE_YOU_TO_JOIN_IN_THE_BATTLE_HOW_UPSETTING));
    }

    private void handOverTheCloth(QuestClick click) {
        if (!items.take(click.player(), BLOODY_CLOTH_FRAGMENT, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(WAIT_FOR_HELVETIA);
        click.open("30081-03.html");
    }

    private void buyTheAntidote(QuestClick click) {
        if (items.take(click.player(), Inventory.ADENA_ID, PRICE_OF_THE_ANTIDOTE)) {
            items.give(click.player(), HELVETIAS_ANTIDOTE, 1);
            click.progress().advanceTo(BRING_THE_ANTIDOTE);
            click.open("30081-05.html");
        } else {
            click.progress().advanceTo(OBTAIN_MONEY);
            click.open("30081-06.html");
        }
    }

    private void replaceTheAntidote(QuestTalk talk) {
        if (items.owns(talk.player(), HELVETIAS_ANTIDOTE)) {
            talk.open("30081-10.html");
        } else {
            items.give(talk.player(), HELVETIAS_ANTIDOTE, 1);
            talk.open("30081-09.html");
        }
    }

    private void healMark(QuestClick click) {
        if (!items.take(click.player(), HELVETIAS_ANTIDOTE, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(RETURN_TO_DAEGER);
        click.open("32487-10.html");
    }

    private void hearOfTheReward(QuestTalk talk) {
        if (waitsForASecondClass(talk.player())) {
            talk.open("31092-01.html");
            return;
        }

        items.give(talk.player(), Inventory.ADENA_ID, PRICE_OF_THE_ANTIDOTE);
        talk.progress().finish();
        talk.open("31092-01a.html");
    }

    private void askForTheMoney(QuestClick click) {
        final long passed = testsPassedBy(click.player());
        if (passed == 0) {
            click.open("31092-03a.html");
        } else {
            click.open(passed == ALL_TESTS ? "31092-03b.html" : "31092-03.html");
        }
    }

    private void takeTheMoney(QuestClick click) {
        final long passed = testsPassedBy(click.player());
        if (passed == 0) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), Inventory.ADENA_ID, passed * REFUND_FOR_A_TEST);
        click.progress().finish();
        click.open(passed == ALL_TESTS ? "31092-04a.html" : "31092-04b.html");
    }

    private void takeMarksInsteadOfMoney(QuestClick click) {
        final String page = CHOICES.get(click.player().getPlayerClass());
        if (page == null) {
            click.openNothingHere();
            return;
        }

        click.progress().finish();
        click.open(page + ".html");
    }

    private void thinkOfAClass(Click click) {
        final String page = CHOICES.get(click.player().getPlayerClass());
        if ((page == null) || !hasHelpedMark(click.player())) {
            click.openNothingHere();
            return;
        }

        click.open(page + "a.html");
    }

    private void chooseAClass(Click click, SecondClass wanted) {
        final Player player = click.player();
        if ((player.getPlayerClass() != wanted.firstClass) || !hasHelpedMark(player)) {
            click.openNothingHere();
            return;
        }

        for (int mark : wanted.marks) {
            if (!items.has(player, mark)) {
                items.give(player, mark, 1);
            }
        }
        click.open("31092-25.html");
    }

    private boolean hasHelpedMark(Player player) {
        return quests.of(player, getClass()).isCompleted();
    }

    /** @return how many of the three kinds the player has behind them */
    private long testsPassedBy(Player player) {
        return TESTS_OF_A_CLASS.stream()
                .filter(kind ->
                        kind.stream().anyMatch(test -> quests.of(player, test).isCompleted()))
                .count();
    }

    private static boolean waitsForASecondClass(Player player) {
        return player.isInCategory(CategoryType.SECOND_CLASS_GROUP);
    }
}
