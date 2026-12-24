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
package app.l2nx.highfive.scripts.quests.Q00214_TrialOfTheScholar;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import java.util.Arrays;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Trial Of The Scholar (214)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00214_TrialOfTheScholar implements Script {
    // NPCs
    private static final int HIGH_PRIEST_SYLVAIN = 30070;
    private static final int CAPTAIN_LUCAS = 30071;
    private static final int WAREHOUSE_KEEPER_VALKON = 30103;
    private static final int MAGISTER_DIETER = 30111;
    private static final int GRAND_MAGISTER_JUREK = 30115;
    private static final int TRADER_EDROC = 30230;
    private static final int WAREHOUSE_KEEPER_RAUT = 30316;
    private static final int BLACKSMITH_POITAN = 30458;
    private static final int MAGISTER_MIRIEN = 30461;
    private static final int MARIA = 30608;
    private static final int ASTROLOGER_CRETA = 30609;
    private static final int ELDER_CRONOS = 30610;
    private static final int DRUNKARD_TRIFF = 30611;
    private static final int ELDER_CASIAN = 30612;

    // Items
    private static final int MIRIENS_1ST_SIGIL = 2675;
    private static final int MIRIENS_2ND_SIGIL = 2676;
    private static final int MIRIENS_3RD_SIGIL = 2677;
    private static final int MARIAS_1ST_LETTER = 2679;
    private static final int MARIAS_2ND_LETTER = 2680;
    private static final int LUCASS_LETTER = 2681;
    private static final int LUCILLAS_HANDBAG = 2682;
    private static final int CRETAS_1ST_LETTER = 2683;
    private static final int CRERAS_PAINTING1 = 2684;
    private static final int CRERAS_PAINTING2 = 2685;
    private static final int CRERAS_PAINTING3 = 2686;
    private static final int BROWN_SCROLL_SCRAP = 2687;
    private static final int CRYSTAL_OF_PURITY1 = 2688;
    private static final int HIGH_PRIESTS_SIGIL = 2689;
    private static final int GRAND_MAGISTER_SIGIL = 2690;
    private static final int CRONOS_SIGIL = 2691;
    private static final int SYLVAINS_LETTER = 2692;
    private static final int SYMBOL_OF_SYLVAIN = 2693;
    private static final int JUREKS_LIST = 2694;
    private static final int MONSTER_EYE_DESTROYER_SKIN = 2695;
    private static final int SHAMANS_NECKLACE = 2696;
    private static final int SHACKLES_SCALP = 2697;
    private static final int SYMBOL_OF_JUREK = 2698;
    private static final int CRONOS_LETTER = 2699;
    private static final int DIETERS_KEY = 2700;
    private static final int CRETAS_2ND_LETTER = 2701;
    private static final int DIETERS_LETTER = 2702;
    private static final int DIETERS_DIARY = 2703;
    private static final int RAUTS_LETTER_ENVELOPE = 2704;
    private static final int TRIFFS_RING = 2705;
    private static final int SCRIPTURE_CHAPTER_1 = 2706;
    private static final int SCRIPTURE_CHAPTER_2 = 2707;
    private static final int SCRIPTURE_CHAPTER_3 = 2708;
    private static final int SCRIPTURE_CHAPTER_4 = 2709;
    private static final int VALKONS_REQUEST = 2710;
    private static final int POITANS_NOTES = 2711;
    private static final int STRONG_LIGUOR = 2713;
    private static final int CRYSTAL_OF_PURITY2 = 2714;
    private static final int CASIANS_LIST = 2715;
    private static final int GHOULS_SKIN = 2716;
    private static final int MEDUSAS_BLOOD = 2717;
    private static final int FETTERED_SOULS_ICHOR = 2718;
    private static final int ENCHANTED_GARGOYLES_NAIL = 2719;
    private static final int SYMBOL_OF_CRONOS = 2720;

    // Reward
    private static final int MARK_OF_SCHOLAR = 2674;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monsters
    private static final int MONSTER_EYE_DESTREOYER = 20068;
    private static final int MEDUSA = 20158;
    private static final int GHOUL = 20201;
    private static final int SHACKLE1 = 20235;
    private static final int BREKA_ORC_SHAMAN = 20269;
    private static final int SHACKLE2 = 20279;
    private static final int FETTERED_SOUL = 20552;
    private static final int GRANDIS = 20554;
    private static final int ENCHANTED_GARGOYLE = 20567;
    private static final int LETO_LIZARDMAN_WARRIOR = 20580;

    // Misc
    private static final int MIN_LEVEL = 35;
    private static final int SCRAPS = 5;
    private static final int SKINS_OF_A_MONSTER_EYE = 5;
    private static final int NECKLACES = 5;
    private static final int SCALPS = 2;
    private static final int SKINS_OF_A_GHOUL = 10;
    private static final int BOTTLES_OF_BLOOD = 12;
    private static final int ICHORS = 5;
    private static final int NAILS = 5;

    private static final int MEET_SYLVAIN = 1;
    private static final int MEET_MARIA = 2;
    private static final int ASK_LUCAS = 3;
    private static final int TELL_MARIA = 4;
    private static final int MEET_CRETA = 5;
    private static final int ASK_MARIA_FOR_CLUES = 6;
    private static final int BRING_THE_HANDBAG = 7;
    private static final int SHOW_MARIA_THE_SHADOW = 8;
    private static final int SHOW_LUCAS_THE_SHADOW = 9;
    private static final int TELL_MARIA_OF_THE_LIZARDMEN = 10;
    private static final int HUNT_THE_LIZARDMEN = 11;
    private static final int BRING_THE_SCROLL = 12;
    private static final int BRING_THE_CRYSTAL = 13;
    private static final int RETURN_FROM_SYLVAIN = 14;
    private static final int MEET_JUREK = 15;
    private static final int HUNT_FOR_EVIDENCE = 16;
    private static final int BRING_THE_EVIDENCE = 17;
    private static final int RETURN_FROM_JUREK = 18;
    private static final int MEET_CRONOS = 19;
    private static final int ASK_DIETER = 20;
    private static final int CONSULT_CRETA = 21;
    private static final int BRING_THE_ASTROLOGY = 22;
    private static final int ASK_EDROC = 23;
    private static final int ASK_RAUT = 24;
    private static final int FIND_TRIFF = 25;
    /** Chapters 2 and 3 and the notes of Poitan are found in any order; what the player holds tells how far each of them is. */
    private static final int FIND_THE_SCRIPTURES = 26;

    /** The same, once Casian has said that he needs all of them. */
    private static final int FIND_THE_REST_OF_THEM = 27;

    private static final int HUNT_FOR_INGREDIENTS = 28;
    private static final int BRING_THE_INGREDIENTS = 29;
    /** Nobody comes here without the four chapters: who has destroyed one since is not held up for it. */
    private static final int BRING_THE_SCRIPTURES = 30;

    private static final int RETURN_FROM_CRONOS = 31;

    /** The one thing without which the player cannot go on, by the step: in the part that Sylvain leads. */
    private static final Map<Integer, Integer> NEEDED_FOR_THE_CRYSTAL = Map.ofEntries(
            Map.entry(MEET_MARIA, SYLVAINS_LETTER),
            Map.entry(ASK_LUCAS, MARIAS_1ST_LETTER),
            Map.entry(TELL_MARIA, LUCASS_LETTER),
            Map.entry(MEET_CRETA, MARIAS_2ND_LETTER),
            Map.entry(ASK_MARIA_FOR_CLUES, CRETAS_1ST_LETTER),
            Map.entry(BRING_THE_HANDBAG, LUCILLAS_HANDBAG),
            Map.entry(SHOW_MARIA_THE_SHADOW, CRERAS_PAINTING1),
            Map.entry(SHOW_LUCAS_THE_SHADOW, CRERAS_PAINTING2),
            Map.entry(TELL_MARIA_OF_THE_LIZARDMEN, CRERAS_PAINTING3),
            Map.entry(HUNT_THE_LIZARDMEN, CRERAS_PAINTING3),
            Map.entry(BRING_THE_SCROLL, CRERAS_PAINTING3),
            Map.entry(BRING_THE_CRYSTAL, CRYSTAL_OF_PURITY1));
    /** As {@link #NEEDED_FOR_THE_CRYSTAL}, in the part that Cronos leads. */
    private static final Map<Integer, Integer> NEEDED_FOR_THE_SCRIPTURES = Map.ofEntries(
            Map.entry(ASK_DIETER, CRONOS_LETTER),
            Map.entry(CONSULT_CRETA, DIETERS_KEY),
            Map.entry(BRING_THE_ASTROLOGY, CRETAS_2ND_LETTER),
            Map.entry(ASK_EDROC, DIETERS_LETTER),
            Map.entry(ASK_RAUT, RAUTS_LETTER_ENVELOPE),
            Map.entry(FIND_TRIFF, STRONG_LIGUOR),
            Map.entry(FIND_THE_SCRIPTURES, SCRIPTURE_CHAPTER_1),
            Map.entry(FIND_THE_REST_OF_THEM, SCRIPTURE_CHAPTER_1));

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 214)
                .items(
                        MIRIENS_1ST_SIGIL,
                        MIRIENS_2ND_SIGIL,
                        MIRIENS_3RD_SIGIL,
                        MARIAS_1ST_LETTER,
                        MARIAS_2ND_LETTER,
                        LUCASS_LETTER,
                        LUCILLAS_HANDBAG,
                        CRETAS_1ST_LETTER,
                        CRERAS_PAINTING1,
                        CRERAS_PAINTING2,
                        CRERAS_PAINTING3,
                        BROWN_SCROLL_SCRAP,
                        CRYSTAL_OF_PURITY1,
                        HIGH_PRIESTS_SIGIL,
                        GRAND_MAGISTER_SIGIL,
                        CRONOS_SIGIL,
                        SYLVAINS_LETTER,
                        SYMBOL_OF_SYLVAIN,
                        JUREKS_LIST,
                        MONSTER_EYE_DESTROYER_SKIN,
                        SHAMANS_NECKLACE,
                        SHACKLES_SCALP,
                        SYMBOL_OF_JUREK,
                        CRONOS_LETTER,
                        DIETERS_KEY,
                        CRETAS_2ND_LETTER,
                        DIETERS_LETTER,
                        DIETERS_DIARY,
                        RAUTS_LETTER_ENVELOPE,
                        TRIFFS_RING,
                        SCRIPTURE_CHAPTER_1,
                        SCRIPTURE_CHAPTER_2,
                        SCRIPTURE_CHAPTER_3,
                        SCRIPTURE_CHAPTER_4,
                        VALKONS_REQUEST,
                        POITANS_NOTES,
                        STRONG_LIGUOR,
                        CRYSTAL_OF_PURITY2,
                        CASIANS_LIST,
                        GHOULS_SKIN,
                        MEDUSAS_BLOOD,
                        FETTERED_SOULS_ICHOR,
                        ENCHANTED_GARGOYLES_NAIL,
                        SYMBOL_OF_CRONOS);

        registerMirien(quest);
        registerSylvain(quest);
        registerMaria(quest);
        registerLucas(quest);
        registerCreta(quest);
        registerJurek(quest);
        registerCronos(quest);
        registerDieter(quest);
        registerTheWayToTriff(quest);
        registerValkon(quest);
        registerPoitan(quest);
        registerCasian(quest);
        registerTheHunt(quest);
    }

    private void registerMirien(QuestRegistration quest) {
        quest.start(MAGISTER_MIRIEN)
                .requires(
                        player -> (player.getPlayerClass() == PlayerClass.WIZARD)
                                || (player.getPlayerClass() == PlayerClass.ELVEN_WIZARD)
                                || (player.getPlayerClass() == PlayerClass.DARK_WIZARD),
                        "30461-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30461-02.html")
                .offer("30461-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(MAGISTER_MIRIEN)
                .atStep(
                        MEET_SYLVAIN,
                        MEET_MARIA,
                        ASK_LUCAS,
                        TELL_MARIA,
                        MEET_CRETA,
                        ASK_MARIA_FOR_CLUES,
                        BRING_THE_HANDBAG,
                        SHOW_MARIA_THE_SHADOW,
                        SHOW_LUCAS_THE_SHADOW,
                        TELL_MARIA_OF_THE_LIZARDMEN,
                        HUNT_THE_LIZARDMEN,
                        BRING_THE_SCROLL,
                        BRING_THE_CRYSTAL)
                .open("30461-05.html");
        quest.talk(MAGISTER_MIRIEN).atStep(RETURN_FROM_SYLVAIN).run(this::showTheSymbolOfSylvain);
        quest.talk(MAGISTER_MIRIEN)
                .atStep(MEET_JUREK, HUNT_FOR_EVIDENCE, BRING_THE_EVIDENCE)
                .open("30461-07.html");
        quest.talk(MAGISTER_MIRIEN).atStep(RETURN_FROM_JUREK).open("30461-08.html");
        quest.link(MAGISTER_MIRIEN, "30461-10.html").atStep(RETURN_FROM_JUREK).run(this::showTheSymbolOfJurek);
        quest.talk(MAGISTER_MIRIEN)
                .atStep(
                        MEET_CRONOS,
                        ASK_DIETER,
                        CONSULT_CRETA,
                        BRING_THE_ASTROLOGY,
                        ASK_EDROC,
                        ASK_RAUT,
                        FIND_TRIFF,
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES)
                .open("30461-13.html");
        quest.talk(MAGISTER_MIRIEN).atStep(RETURN_FROM_CRONOS).run(this::reward);
    }

    private void registerSylvain(QuestRegistration quest) {
        quest.talk(HIGH_PRIEST_SYLVAIN).atStep(MEET_SYLVAIN).open("30070-01.html");
        quest.talk(HIGH_PRIEST_SYLVAIN)
                .atStep(
                        MEET_MARIA,
                        ASK_LUCAS,
                        TELL_MARIA,
                        MEET_CRETA,
                        ASK_MARIA_FOR_CLUES,
                        BRING_THE_HANDBAG,
                        SHOW_MARIA_THE_SHADOW,
                        SHOW_LUCAS_THE_SHADOW,
                        TELL_MARIA_OF_THE_LIZARDMEN,
                        HUNT_THE_LIZARDMEN,
                        BRING_THE_SCROLL)
                .run(talk -> talk.open(
                        isStuck(talk.player(), talk.progress(), NEEDED_FOR_THE_CRYSTAL)
                                ? "30070-01.html"
                                : "30070-03.html"));
        quest.talk(HIGH_PRIEST_SYLVAIN).atStep(BRING_THE_CRYSTAL).run(this::bringTheCrystal);
        quest.link(HIGH_PRIEST_SYLVAIN, "30070-02.html").atAnyStep().run(this::promiseToBringTheCrystal);
        quest.talk(HIGH_PRIEST_SYLVAIN).atStep(RETURN_FROM_SYLVAIN).open("30070-05.html");
        quest.talk(HIGH_PRIEST_SYLVAIN)
                .atStep(
                        MEET_JUREK,
                        HUNT_FOR_EVIDENCE,
                        BRING_THE_EVIDENCE,
                        RETURN_FROM_JUREK,
                        MEET_CRONOS,
                        ASK_DIETER,
                        CONSULT_CRETA,
                        BRING_THE_ASTROLOGY,
                        ASK_EDROC,
                        ASK_RAUT,
                        FIND_TRIFF,
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES,
                        RETURN_FROM_CRONOS)
                .open("30070-06.html");
    }

    private void registerMaria(QuestRegistration quest) {
        quest.talk(MARIA).atStep(MEET_MARIA).open("30608-01.html");
        quest.link(MARIA, "30608-02.html").atStep(MEET_MARIA).run(this::askForTheCrystal);
        quest.talk(MARIA).atStep(ASK_LUCAS).open("30608-03.html");
        quest.talk(MARIA).atStep(TELL_MARIA).run(this::bringTheLetterOfLucas);
        quest.talk(MARIA).atStep(MEET_CRETA).open("30608-05.html");
        quest.talk(MARIA).atStep(ASK_MARIA_FOR_CLUES).open("30608-06.html");
        quest.link(MARIA, "30608-07.html").atStep(ASK_MARIA_FOR_CLUES).open();
        quest.link(MARIA, "30608-08.html").atStep(ASK_MARIA_FOR_CLUES).run(this::receiveTheHandbag);
        quest.talk(MARIA).atStep(BRING_THE_HANDBAG).open("30608-09.html");
        quest.talk(MARIA).atStep(SHOW_MARIA_THE_SHADOW).run(this::showMariaTheShadow);
        quest.talk(MARIA).atStep(SHOW_LUCAS_THE_SHADOW).open("30608-11.html");
        quest.talk(MARIA)
                .atStep(TELL_MARIA_OF_THE_LIZARDMEN, HUNT_THE_LIZARDMEN, BRING_THE_SCROLL)
                .run(this::talkAboutTheLizardmen);
        quest.link(MARIA, "30608-14.html").atStep(BRING_THE_SCROLL).run(this::receiveTheCrystal);
        quest.talk(MARIA).atStep(BRING_THE_CRYSTAL).open("30608-15.html");
        quest.talk(MARIA)
                .atStep(RETURN_FROM_SYLVAIN, MEET_JUREK, HUNT_FOR_EVIDENCE, BRING_THE_EVIDENCE, RETURN_FROM_JUREK)
                .open("30608-16.html");
        quest.talk(MARIA)
                .atStep(
                        MEET_CRONOS,
                        ASK_DIETER,
                        CONSULT_CRETA,
                        BRING_THE_ASTROLOGY,
                        ASK_EDROC,
                        ASK_RAUT,
                        FIND_TRIFF,
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES,
                        RETURN_FROM_CRONOS)
                .run(this::askForAnotherCrystal);
    }

    private void registerLucas(QuestRegistration quest) {
        quest.talk(CAPTAIN_LUCAS).atStep(ASK_LUCAS).run(this::askLucas);
        quest.talk(CAPTAIN_LUCAS)
                .atStep(TELL_MARIA, MEET_CRETA, ASK_MARIA_FOR_CLUES, BRING_THE_HANDBAG, SHOW_MARIA_THE_SHADOW)
                .open("30071-02.html");
        quest.talk(CAPTAIN_LUCAS).atStep(SHOW_LUCAS_THE_SHADOW).open("30071-03.html");
        quest.link(CAPTAIN_LUCAS, "30071-04.html").atStep(SHOW_LUCAS_THE_SHADOW).run(this::showLucasTheShadow);
        quest.talk(CAPTAIN_LUCAS)
                .atStep(TELL_MARIA_OF_THE_LIZARDMEN, HUNT_THE_LIZARDMEN, BRING_THE_SCROLL)
                .run(talk -> talk.open(hasTheScroll(talk.player()) ? "30071-06.html" : "30071-05.html"));
        quest.talk(CAPTAIN_LUCAS)
                .atStep(
                        BRING_THE_CRYSTAL,
                        RETURN_FROM_SYLVAIN,
                        MEET_JUREK,
                        HUNT_FOR_EVIDENCE,
                        BRING_THE_EVIDENCE,
                        RETURN_FROM_JUREK,
                        MEET_CRONOS,
                        ASK_DIETER,
                        CONSULT_CRETA,
                        BRING_THE_ASTROLOGY,
                        ASK_EDROC,
                        ASK_RAUT,
                        FIND_TRIFF,
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES,
                        RETURN_FROM_CRONOS)
                .open("30071-07.html");
    }

    private void registerCreta(QuestRegistration quest) {
        quest.talk(ASTROLOGER_CRETA).atStep(MEET_CRETA).open("30609-01.html");
        quest.link(ASTROLOGER_CRETA, "30609-02.html", "30609-03.html", "30609-04.html")
                .atStep(MEET_CRETA)
                .open();
        quest.link(ASTROLOGER_CRETA, "30609-05.html").atStep(MEET_CRETA).run(this::bringTheLetterOfMaria);
        quest.talk(ASTROLOGER_CRETA).atStep(ASK_MARIA_FOR_CLUES).open("30609-06.html");
        quest.talk(ASTROLOGER_CRETA).atStep(BRING_THE_HANDBAG).open("30609-07.html");
        quest.link(ASTROLOGER_CRETA, "30609-08.html").atStep(BRING_THE_HANDBAG).open();
        quest.link(ASTROLOGER_CRETA, "30609-09.html").atStep(BRING_THE_HANDBAG).run(this::bringTheHandbag);
        quest.talk(ASTROLOGER_CRETA)
                .atStep(
                        SHOW_MARIA_THE_SHADOW,
                        SHOW_LUCAS_THE_SHADOW,
                        TELL_MARIA_OF_THE_LIZARDMEN,
                        HUNT_THE_LIZARDMEN,
                        BRING_THE_SCROLL)
                .open("30609-10.html");
        quest.talk(ASTROLOGER_CRETA)
                .atStep(
                        BRING_THE_CRYSTAL,
                        RETURN_FROM_SYLVAIN,
                        MEET_JUREK,
                        HUNT_FOR_EVIDENCE,
                        BRING_THE_EVIDENCE,
                        RETURN_FROM_JUREK)
                .open("30609-11.html");
        quest.talk(ASTROLOGER_CRETA).atStep(CONSULT_CRETA).open("30609-12.html");
        quest.link(ASTROLOGER_CRETA, "30609-13.html").atStep(CONSULT_CRETA).open();
        quest.link(ASTROLOGER_CRETA, "30609-14.html").atStep(CONSULT_CRETA).run(this::showTheKey);
        quest.talk(ASTROLOGER_CRETA)
                .atStep(
                        MEET_CRONOS,
                        ASK_DIETER,
                        BRING_THE_ASTROLOGY,
                        ASK_EDROC,
                        ASK_RAUT,
                        FIND_TRIFF,
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES,
                        RETURN_FROM_CRONOS)
                .open("30609-15.html");
    }

    private void registerJurek(QuestRegistration quest) {
        quest.talk(GRAND_MAGISTER_JUREK).atStep(MEET_JUREK).open("30115-01.html");
        quest.link(GRAND_MAGISTER_JUREK, "30115-02.html").atStep(MEET_JUREK).open();
        quest.link(GRAND_MAGISTER_JUREK, "30115-03.html").atStep(MEET_JUREK).run(this::promiseToInvestigate);
        quest.talk(GRAND_MAGISTER_JUREK)
                .atStep(HUNT_FOR_EVIDENCE, BRING_THE_EVIDENCE)
                .run(this::bringTheEvidence);
        quest.talk(GRAND_MAGISTER_JUREK).atStep(RETURN_FROM_JUREK).open("30115-06.html");
        quest.talk(GRAND_MAGISTER_JUREK)
                .atStep(
                        MEET_SYLVAIN,
                        MEET_MARIA,
                        ASK_LUCAS,
                        TELL_MARIA,
                        MEET_CRETA,
                        ASK_MARIA_FOR_CLUES,
                        BRING_THE_HANDBAG,
                        SHOW_MARIA_THE_SHADOW,
                        SHOW_LUCAS_THE_SHADOW,
                        TELL_MARIA_OF_THE_LIZARDMEN,
                        HUNT_THE_LIZARDMEN,
                        BRING_THE_SCROLL,
                        BRING_THE_CRYSTAL,
                        RETURN_FROM_SYLVAIN,
                        MEET_CRONOS,
                        ASK_DIETER,
                        CONSULT_CRETA,
                        BRING_THE_ASTROLOGY,
                        ASK_EDROC,
                        ASK_RAUT,
                        FIND_TRIFF,
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES,
                        RETURN_FROM_CRONOS)
                .open("30115-07.html");
    }

    private void registerCronos(QuestRegistration quest) {
        quest.talk(ELDER_CRONOS).atStep(MEET_CRONOS).open("30610-01.html");
        quest.talk(ELDER_CRONOS)
                .atStep(
                        ASK_DIETER,
                        CONSULT_CRETA,
                        BRING_THE_ASTROLOGY,
                        ASK_EDROC,
                        ASK_RAUT,
                        FIND_TRIFF,
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS)
                .run(talk -> talk.open(
                        isStuck(talk.player(), talk.progress(), NEEDED_FOR_THE_SCRIPTURES)
                                ? "30610-01.html"
                                : "30610-11.html"));
        for (String page : new String[] {
            "30610-02.html",
            "30610-03.html",
            "30610-04.html",
            "30610-05.html",
            "30610-06.html",
            "30610-07.html",
            "30610-08.html",
            "30610-09.html"
        }) {
            quest.link(ELDER_CRONOS, page).atAnyStep().run(click -> {
                if (mayBegin(click, MEET_CRONOS, NEEDED_FOR_THE_SCRIPTURES)) {
                    click.open(page);
                }
            });
        }
        quest.link(ELDER_CRONOS, "30610-10.html").atAnyStep().run(this::promiseToFindTheScriptures);
        quest.talk(ELDER_CRONOS).atStep(BRING_THE_SCRIPTURES).open("30610-12.html");
        quest.link(ELDER_CRONOS, "30610-13.html").atStep(BRING_THE_SCRIPTURES).open();
        quest.link(ELDER_CRONOS, "30610-14.html").atStep(BRING_THE_SCRIPTURES).run(this::bringTheScriptures);
        quest.talk(ELDER_CRONOS).atStep(RETURN_FROM_CRONOS).open("30610-15.html");
    }

    private void registerDieter(QuestRegistration quest) {
        quest.talk(MAGISTER_DIETER).atStep(ASK_DIETER).open("30111-01.html");
        quest.link(MAGISTER_DIETER, "30111-02.html", "30111-03.html", "30111-04.html")
                .atStep(ASK_DIETER)
                .open();
        quest.link(MAGISTER_DIETER, "30111-05.html").atStep(ASK_DIETER).run(this::bringTheLetterOfCronos);
        quest.talk(MAGISTER_DIETER).atStep(CONSULT_CRETA).open("30111-06.html");
        quest.talk(MAGISTER_DIETER).atStep(BRING_THE_ASTROLOGY).open("30111-07.html");
        quest.link(MAGISTER_DIETER, "30111-08.html").atStep(BRING_THE_ASTROLOGY).open();
        quest.link(MAGISTER_DIETER, "30111-09.html").atStep(BRING_THE_ASTROLOGY).run(this::bringTheLetterOfCreta);
        quest.talk(MAGISTER_DIETER).atStep(ASK_EDROC).open("30111-10.html");
        quest.talk(MAGISTER_DIETER).atStep(ASK_RAUT).open("30111-11.html");
        quest.talk(MAGISTER_DIETER)
                .atStep(
                        FIND_TRIFF,
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS)
                .open("30111-12.html");
        quest.talk(MAGISTER_DIETER).atStep(BRING_THE_SCRIPTURES).open("30111-13.html");
        quest.link(MAGISTER_DIETER, "30111-14.html")
                .atStep(BRING_THE_SCRIPTURES)
                .open();
        quest.talk(MAGISTER_DIETER).atStep(RETURN_FROM_CRONOS).open("30111-15.html");
    }

    private void registerTheWayToTriff(QuestRegistration quest) {
        quest.talk(TRADER_EDROC).atStep(ASK_EDROC).open("30230-01.html");
        quest.link(TRADER_EDROC, "30230-02.html").atStep(ASK_EDROC).run(this::askEdroc);
        quest.talk(TRADER_EDROC).atStep(ASK_RAUT).open("30230-03.html");
        quest.talk(TRADER_EDROC)
                .atStep(
                        FIND_TRIFF,
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES)
                .open("30230-04.html");

        quest.talk(WAREHOUSE_KEEPER_RAUT).atStep(ASK_RAUT).open("30316-01.html");
        quest.link(WAREHOUSE_KEEPER_RAUT, "30316-02.html").atStep(ASK_RAUT).run(this::askRaut);
        quest.talk(WAREHOUSE_KEEPER_RAUT).atStep(FIND_TRIFF).open("30316-04.html");
        quest.link(WAREHOUSE_KEEPER_RAUT, "30316-03.html").atStep(FIND_TRIFF).open();
        quest.talk(WAREHOUSE_KEEPER_RAUT)
                .atStep(
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES)
                .open("30316-05.html");

        quest.talk(DRUNKARD_TRIFF).atStep(FIND_TRIFF).open("30611-01.html");
        quest.link(DRUNKARD_TRIFF, "30611-02.html", "30611-03.html")
                .atStep(FIND_TRIFF)
                .open();
        quest.link(DRUNKARD_TRIFF, "30611-04.html").atStep(FIND_TRIFF).run(this::treatTriff);
        quest.talk(DRUNKARD_TRIFF)
                .atStep(
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES,
                        RETURN_FROM_CRONOS)
                .open("30611-05.html");
        quest.link(DRUNKARD_TRIFF, "30611-06.html")
                .atStep(
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES,
                        RETURN_FROM_CRONOS)
                .open();
    }

    private void registerValkon(QuestRegistration quest) {
        quest.talk(WAREHOUSE_KEEPER_VALKON)
                .atStep(
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES)
                .run(this::talkToValkon);
        quest.link(WAREHOUSE_KEEPER_VALKON, "30103-02.html", "30103-03.html")
                .atStep(
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES)
                .open();
        quest.link(WAREHOUSE_KEEPER_VALKON, "30103-04.html")
                .atStep(
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES)
                .run(this::promiseToBringValkonACrystal);
    }

    private void registerPoitan(QuestRegistration quest) {
        quest.talk(BLACKSMITH_POITAN)
                .atStep(FIND_THE_SCRIPTURES, FIND_THE_REST_OF_THEM)
                .run(this::askPoitan);
        quest.talk(BLACKSMITH_POITAN)
                .atStep(HUNT_FOR_INGREDIENTS, BRING_THE_INGREDIENTS)
                .open("30458-03.html");
        quest.talk(BLACKSMITH_POITAN).atStep(BRING_THE_SCRIPTURES).open("30458-04.html");
    }

    private void registerCasian(QuestRegistration quest) {
        quest.talk(ELDER_CASIAN)
                .atStep(FIND_THE_SCRIPTURES, FIND_THE_REST_OF_THEM)
                .run(this::askCasian);
        quest.link(ELDER_CASIAN, "30612-03.html")
                .atStep(FIND_THE_SCRIPTURES, FIND_THE_REST_OF_THEM)
                .open();
        quest.link(ELDER_CASIAN, "30612-04.html")
                .atStep(FIND_THE_SCRIPTURES, FIND_THE_REST_OF_THEM)
                .run(this::promiseToFindIngredients);
        quest.talk(ELDER_CASIAN)
                .atStep(HUNT_FOR_INGREDIENTS, BRING_THE_INGREDIENTS)
                .run(talk -> talk.open(hasTheIngredients(talk.player()) ? "30612-06.html" : "30612-05.html"));
        quest.link(ELDER_CASIAN, "30612-07.html")
                .atStep(HUNT_FOR_INGREDIENTS, BRING_THE_INGREDIENTS)
                .run(this::bringTheIngredients);
        quest.talk(ELDER_CASIAN).atStep(BRING_THE_SCRIPTURES).open("30612-08.html");
    }

    /** Trophies the player has destroyed can be hunted for again, so each hunt goes on until they are handed over. */
    private void registerTheHunt(QuestRegistration quest) {
        quest.kill(LETO_LIZARDMAN_WARRIOR)
                .atStep(TELL_MARIA_OF_THE_LIZARDMEN, HUNT_THE_LIZARDMEN, BRING_THE_SCROLL)
                .byKiller()
                .run(this::collectAScrap);

        huntForEvidence(quest, MONSTER_EYE_DESTROYER_SKIN, SKINS_OF_A_MONSTER_EYE, MONSTER_EYE_DESTREOYER);
        huntForEvidence(quest, SHAMANS_NECKLACE, NECKLACES, BREKA_ORC_SHAMAN);
        huntForEvidence(quest, SHACKLES_SCALP, SCALPS, SHACKLE1, SHACKLE2);

        quest.kill(GRANDIS)
                .atStep(
                        FIND_THE_SCRIPTURES,
                        FIND_THE_REST_OF_THEM,
                        HUNT_FOR_INGREDIENTS,
                        BRING_THE_INGREDIENTS,
                        BRING_THE_SCRIPTURES)
                .byKiller()
                .run(this::findTheThirdChapter);

        huntForAnIngredient(quest, GHOULS_SKIN, SKINS_OF_A_GHOUL, GHOUL);
        huntForAnIngredient(quest, MEDUSAS_BLOOD, BOTTLES_OF_BLOOD, MEDUSA);
        huntForAnIngredient(quest, FETTERED_SOULS_ICHOR, ICHORS, FETTERED_SOUL);
        huntForAnIngredient(quest, ENCHANTED_GARGOYLES_NAIL, NAILS, ENCHANTED_GARGOYLE);
    }

    private void huntForEvidence(QuestRegistration quest, int trophy, int limit, int... prey) {
        quest.kill(prey)
                .atStep(HUNT_FOR_EVIDENCE, BRING_THE_EVIDENCE)
                .byKiller()
                .run(kill -> {
                    if (items.collectUntil(kill.player(), kill.npc(), trophy, 1, limit, 1, this::hasTheEvidence)) {
                        kill.progress().advanceQuietlyTo(BRING_THE_EVIDENCE);
                    }
                });
    }

    private void huntForAnIngredient(QuestRegistration quest, int trophy, int limit, int prey) {
        quest.kill(prey)
                .atStep(HUNT_FOR_INGREDIENTS, BRING_THE_INGREDIENTS)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), trophy, 1, limit)
                            && hasTheIngredients(kill.player())) {
                        kill.progress().advanceQuietlyTo(BRING_THE_INGREDIENTS);
                    }
                });
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        items.give(player, MIRIENS_1ST_SIGIL, 1);
        quests.playMilestone(player);
        if (SecondClassDiamonds.areDueTo(player)) {
            SecondClassDiamonds.given(player);
            items.give(player, DIMENSIONAL_DIAMOND, 168);
            click.open("30461-04a.htm");
        } else {
            click.open("30461-04.htm");
        }
    }

    /** The NPC who leads the part begins it with the player again. */
    private boolean isStuck(Player player, QuestProgress progress, Map<Integer, Integer> needed) {
        return needed.entrySet().stream()
                .anyMatch(step -> progress.isAtStep(step.getKey()) && !items.has(player, step.getValue()));
    }

    private boolean mayBegin(QuestClick click, int firstStep, Map<Integer, Integer> needed) {
        return click.progress().isAtStep(firstStep) || isStuck(click.player(), click.progress(), needed);
    }

    private void promiseToBringTheCrystal(QuestClick click) {
        if (!mayBegin(click, MEET_SYLVAIN, NEEDED_FOR_THE_CRYSTAL)) {
            return;
        }

        items.takeAll(click.player(), HIGH_PRIESTS_SIGIL, BROWN_SCROLL_SCRAP);
        items.give(click.player(), HIGH_PRIESTS_SIGIL, 1);
        items.give(click.player(), SYLVAINS_LETTER, 1);
        click.progress().advanceTo(MEET_MARIA);
        click.open("30070-02.html");
    }

    private void askForTheCrystal(QuestClick click) {
        if (items.take(click.player(), SYLVAINS_LETTER, 1)) {
            items.give(click.player(), MARIAS_1ST_LETTER, 1);
            click.progress().advanceTo(ASK_LUCAS);
            click.open("30608-02.html");
        }
    }

    private void askLucas(QuestTalk talk) {
        if (!items.take(talk.player(), MARIAS_1ST_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), LUCASS_LETTER, 1);
        talk.progress().advanceTo(TELL_MARIA);
        talk.open("30071-01.html");
    }

    private void bringTheLetterOfLucas(QuestTalk talk) {
        if (!items.take(talk.player(), LUCASS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), MARIAS_2ND_LETTER, 1);
        talk.progress().advanceTo(MEET_CRETA);
        talk.open("30608-04.html");
    }

    private void bringTheLetterOfMaria(QuestClick click) {
        if (items.take(click.player(), MARIAS_2ND_LETTER, 1)) {
            items.give(click.player(), CRETAS_1ST_LETTER, 1);
            click.progress().advanceTo(ASK_MARIA_FOR_CLUES);
            click.open("30609-05.html");
        }
    }

    private void receiveTheHandbag(QuestClick click) {
        if (items.take(click.player(), CRETAS_1ST_LETTER, 1)) {
            items.give(click.player(), LUCILLAS_HANDBAG, 1);
            click.progress().advanceTo(BRING_THE_HANDBAG);
            click.open("30608-08.html");
        }
    }

    private void bringTheHandbag(QuestClick click) {
        if (items.take(click.player(), LUCILLAS_HANDBAG, 1)) {
            items.give(click.player(), CRERAS_PAINTING1, 1);
            click.progress().advanceTo(SHOW_MARIA_THE_SHADOW);
            click.open("30609-09.html");
        }
    }

    private void showMariaTheShadow(QuestTalk talk) {
        if (!items.take(talk.player(), CRERAS_PAINTING1, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), CRERAS_PAINTING2, 1);
        talk.progress().advanceTo(SHOW_LUCAS_THE_SHADOW);
        talk.open("30608-10.html");
    }

    private void showLucasTheShadow(QuestClick click) {
        if (items.take(click.player(), CRERAS_PAINTING2, 1)) {
            items.give(click.player(), CRERAS_PAINTING3, 1);
            click.progress().advanceTo(TELL_MARIA_OF_THE_LIZARDMEN);
            click.open("30071-04.html");
        }
    }

    private void talkAboutTheLizardmen(QuestTalk talk) {
        if (hasTheScroll(talk.player())) {
            talk.open("30608-13.html");
            return;
        }

        if (talk.progress().isAtStep(TELL_MARIA_OF_THE_LIZARDMEN)) {
            talk.progress().advanceTo(HUNT_THE_LIZARDMEN);
        }
        talk.open("30608-12.html");
    }

    private void collectAScrap(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), BROWN_SCROLL_SCRAP, 1, SCRAPS)) {
            kill.progress().advanceQuietlyTo(BRING_THE_SCROLL);
        }
    }

    private void receiveTheCrystal(QuestClick click) {
        final Player player = click.player();
        if (hasTheScroll(player) && items.take(player, CRERAS_PAINTING3, 1)) {
            items.takeAll(player, BROWN_SCROLL_SCRAP);
            items.give(player, CRYSTAL_OF_PURITY1, 1);
            click.progress().advanceTo(BRING_THE_CRYSTAL);
            click.open("30608-14.html");
        }
    }

    private void bringTheCrystal(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, CRYSTAL_OF_PURITY1, 1)) {
            talk.open("30070-01.html");
            return;
        }

        items.takeAll(player, HIGH_PRIESTS_SIGIL);
        items.give(player, SYMBOL_OF_SYLVAIN, 1);
        talk.progress().advanceTo(RETURN_FROM_SYLVAIN);
        talk.open("30070-04.html");
    }

    private void showTheSymbolOfSylvain(QuestTalk talk) {
        final Player player = talk.player();
        items.takeAll(player, MIRIENS_1ST_SIGIL, SYMBOL_OF_SYLVAIN);
        items.give(player, MIRIENS_2ND_SIGIL, 1);
        talk.progress().advanceTo(MEET_JUREK);
        talk.open("30461-06.html");
    }

    private void promiseToInvestigate(QuestClick click) {
        items.give(click.player(), JUREKS_LIST, 1);
        items.give(click.player(), GRAND_MAGISTER_SIGIL, 1);
        click.progress().advanceTo(HUNT_FOR_EVIDENCE);
        click.open("30115-03.html");
    }

    private void bringTheEvidence(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasTheEvidence(player)) {
            talk.open("30115-04.html");
            return;
        }

        items.takeAll(
                player,
                GRAND_MAGISTER_SIGIL,
                JUREKS_LIST,
                MONSTER_EYE_DESTROYER_SKIN,
                SHAMANS_NECKLACE,
                SHACKLES_SCALP);
        items.give(player, SYMBOL_OF_JUREK, 1);
        talk.progress().advanceTo(RETURN_FROM_JUREK);
        talk.open("30115-05.html");
    }

    private void showTheSymbolOfJurek(QuestClick click) {
        final Player player = click.player();
        items.takeAll(player, MIRIENS_2ND_SIGIL, SYMBOL_OF_JUREK);
        items.give(player, MIRIENS_3RD_SIGIL, 1);
        click.progress().advanceTo(MEET_CRONOS);
        click.open("30461-10.html");
    }

    private void promiseToFindTheScriptures(QuestClick click) {
        if (!mayBegin(click, MEET_CRONOS, NEEDED_FOR_THE_SCRIPTURES)) {
            return;
        }

        items.takeAll(click.player(), CRONOS_SIGIL, DIETERS_DIARY, SCRIPTURE_CHAPTER_1, TRIFFS_RING);
        items.give(click.player(), CRONOS_SIGIL, 1);
        items.give(click.player(), CRONOS_LETTER, 1);
        click.progress().advanceTo(ASK_DIETER);
        click.open("30610-10.html");
    }

    private void bringTheLetterOfCronos(QuestClick click) {
        if (items.take(click.player(), CRONOS_LETTER, 1)) {
            items.give(click.player(), DIETERS_KEY, 1);
            click.progress().advanceTo(CONSULT_CRETA);
            click.open("30111-05.html");
        }
    }

    private void showTheKey(QuestClick click) {
        if (items.take(click.player(), DIETERS_KEY, 1)) {
            items.give(click.player(), CRETAS_2ND_LETTER, 1);
            click.progress().advanceTo(BRING_THE_ASTROLOGY);
            click.open("30609-14.html");
        }
    }

    private void bringTheLetterOfCreta(QuestClick click) {
        if (items.take(click.player(), CRETAS_2ND_LETTER, 1)) {
            items.give(click.player(), DIETERS_LETTER, 1);
            items.give(click.player(), DIETERS_DIARY, 1);
            click.progress().advanceTo(ASK_EDROC);
            click.open("30111-09.html");
        }
    }

    private void askEdroc(QuestClick click) {
        if (items.take(click.player(), DIETERS_LETTER, 1)) {
            items.give(click.player(), RAUTS_LETTER_ENVELOPE, 1);
            click.progress().advanceTo(ASK_RAUT);
            click.open("30230-02.html");
        }
    }

    private void askRaut(QuestClick click) {
        if (items.take(click.player(), RAUTS_LETTER_ENVELOPE, 1)) {
            items.give(click.player(), SCRIPTURE_CHAPTER_1, 1);
            items.give(click.player(), STRONG_LIGUOR, 1);
            click.progress().advanceTo(FIND_TRIFF);
            click.open("30316-02.html");
        }
    }

    private void treatTriff(QuestClick click) {
        if (items.take(click.player(), STRONG_LIGUOR, 1)) {
            items.give(click.player(), TRIFFS_RING, 1);
            click.progress().advanceTo(FIND_THE_SCRIPTURES);
            click.open("30611-04.html");
        }
    }

    private void talkToValkon(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, SCRIPTURE_CHAPTER_2)) {
            talk.open("30103-07.html");
        } else if (items.take(player, CRYSTAL_OF_PURITY2, 1)) {
            items.give(player, SCRIPTURE_CHAPTER_2, 1);
            talk.open("30103-06.html");
        } else {
            talk.open(items.has(player, VALKONS_REQUEST) ? "30103-05.html" : "30103-01.html");
        }
    }

    private void promiseToBringValkonACrystal(QuestClick click) {
        final Player player = click.player();
        if (Arrays.stream(new int[] {VALKONS_REQUEST, CRYSTAL_OF_PURITY2, SCRIPTURE_CHAPTER_2})
                .noneMatch(itemId -> items.has(player, itemId))) {
            items.give(player, VALKONS_REQUEST, 1);
            click.open("30103-04.html");
        }
    }

    private void askForAnotherCrystal(QuestTalk talk) {
        if (items.take(talk.player(), VALKONS_REQUEST, 1)) {
            items.give(talk.player(), CRYSTAL_OF_PURITY2, 1);
            talk.open("30608-18.html");
        } else {
            talk.open("30608-17.html");
        }
    }

    private void askPoitan(QuestTalk talk) {
        if (items.has(talk.player(), POITANS_NOTES)) {
            talk.open("30458-02.html");
        } else {
            items.give(talk.player(), POITANS_NOTES, 1);
            talk.open("30458-01.html");
        }
    }

    private void findTheThirdChapter(QuestKill kill) {
        if (!items.has(kill.player(), SCRIPTURE_CHAPTER_3)) {
            items.give(kill.player(), SCRIPTURE_CHAPTER_3, 1);
            quests.playMilestone(kill.player());
        }
    }

    private void askCasian(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, POITANS_NOTES)) {
            talk.openNothingHere();
        } else if (hasTheFirstThreeChapters(player)) {
            talk.open("30612-02.html");
        } else {
            if (talk.progress().isAtStep(FIND_THE_SCRIPTURES)) {
                talk.progress().advanceTo(FIND_THE_REST_OF_THEM);
            }
            talk.open("30612-01.html");
        }
    }

    private void promiseToFindIngredients(QuestClick click) {
        final Player player = click.player();
        if (items.has(player, POITANS_NOTES) && hasTheFirstThreeChapters(player)) {
            items.give(player, CASIANS_LIST, 1);
            click.progress().advanceTo(HUNT_FOR_INGREDIENTS);
            click.open("30612-04.html");
        }
    }

    private void bringTheIngredients(QuestClick click) {
        final Player player = click.player();
        if (hasTheIngredients(player)) {
            items.takeAll(
                    player,
                    POITANS_NOTES,
                    CASIANS_LIST,
                    GHOULS_SKIN,
                    MEDUSAS_BLOOD,
                    FETTERED_SOULS_ICHOR,
                    ENCHANTED_GARGOYLES_NAIL);
            items.give(player, SCRIPTURE_CHAPTER_4, 1);
            click.progress().advanceTo(BRING_THE_SCRIPTURES);
            click.open("30612-07.html");
        }
    }

    private void bringTheScriptures(QuestClick click) {
        final Player player = click.player();
        items.takeAll(player, CRONOS_SIGIL, DIETERS_DIARY, TRIFFS_RING);
        items.takeAll(player, SCRIPTURE_CHAPTER_1, SCRIPTURE_CHAPTER_2, SCRIPTURE_CHAPTER_3, SCRIPTURE_CHAPTER_4);
        items.give(player, SYMBOL_OF_CRONOS, 1);
        click.progress().advanceTo(RETURN_FROM_CRONOS);
        click.open("30610-14.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 319_628);
        items.give(player, MARK_OF_SCHOLAR, 1);
        quests.rewardExperience(player, 1_753_926, 113_754);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30461-14.html");
    }

    private boolean hasTheScroll(Player player) {
        return items.count(player, BROWN_SCROLL_SCRAP) >= SCRAPS;
    }

    private boolean hasTheEvidence(Player player) {
        return (items.count(player, MONSTER_EYE_DESTROYER_SKIN) >= SKINS_OF_A_MONSTER_EYE)
                && (items.count(player, SHAMANS_NECKLACE) >= NECKLACES)
                && (items.count(player, SHACKLES_SCALP) >= SCALPS);
    }

    private boolean hasTheFirstThreeChapters(Player player) {
        return items.hasAll(player, SCRIPTURE_CHAPTER_1, SCRIPTURE_CHAPTER_2, SCRIPTURE_CHAPTER_3);
    }

    private boolean hasTheIngredients(Player player) {
        return (items.count(player, GHOULS_SKIN) >= SKINS_OF_A_GHOUL)
                && (items.count(player, MEDUSAS_BLOOD) >= BOTTLES_OF_BLOOD)
                && (items.count(player, FETTERED_SOULS_ICHOR) >= ICHORS)
                && (items.count(player, ENCHANTED_GARGOYLES_NAIL) >= NAILS);
    }
}
