/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.village_master.ClassTransfer;

import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ABYSS_WALKER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ARBALESTER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ARTISAN;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ASSASSIN;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.BERSERKER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.BISHOP;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.BLADEDANCER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.BOUNTY_HUNTER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.CLERIC;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.DARK_AVENGER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.DARK_FIGHTER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.DARK_MAGE;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.DARK_WIZARD;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.DESTROYER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.DWARVEN_FIGHTER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ELDER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ELEMENTAL_SUMMONER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ELVEN_FIGHTER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ELVEN_KNIGHT;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ELVEN_MAGE;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ELVEN_SCOUT;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ELVEN_WIZARD;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.FEMALE_SOLDIER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.FEMALE_SOULBREAKER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.FIGHTER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.FORTUNE_SEEKER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.GLADIATOR;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.HAWKEYE;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.INSPECTOR;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.KNIGHT;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.MAESTRO;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.MAGE;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.MALE_SOLDIER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.MALE_SOULBREAKER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.NECROMANCER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ORACLE;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ORC_FIGHTER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ORC_MAGE;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ORC_MONK;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ORC_RAIDER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ORC_SHAMAN;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.OVERLORD;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.PALADIN;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.PALUS_KNIGHT;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.PHANTOM_RANGER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.PHANTOM_SUMMONER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.PLAINS_WALKER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.PROPHET;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.ROGUE;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.SCAVENGER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.SHILLIEN_ELDER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.SHILLIEN_KNIGHT;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.SHILLIEN_ORACLE;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.SILVER_RANGER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.SORCERER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.SPELLHOWLER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.SPELLSINGER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.SWORDSINGER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.TEMPLE_KNIGHT;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.TREASURE_HUNTER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.TROOPER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.TYRANT;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.WARCRYER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.WARDER;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.WARLOCK;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.WARLORD;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.WARRIOR;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.WARSMITH;
import static app.l2nx.highfive.entity.actor.enums.player.PlayerClass.WIZARD;
import static app.l2nx.highfive.scripts.village_master.ClassTransfer.Answer.NO_MORE_TRANSFERS;
import static app.l2nx.highfive.scripts.village_master.ClassTransfer.Answer.after;
import static app.l2nx.highfive.scripts.village_master.ClassTransfer.Answer.lines;
import static app.l2nx.highfive.scripts.village_master.ClassTransfer.Answer.only;
import static app.l2nx.highfive.scripts.village_master.ClassTransfer.Answer.others;

import app.l2nx.highfive.scripts.quests.Q00062_PathOfTheTrooper.Q00062_PathOfTheTrooper;
import app.l2nx.highfive.scripts.quests.Q00063_PathOfTheWarder.Q00063_PathOfTheWarder;
import app.l2nx.highfive.scripts.quests.Q00064_CertifiedBerserker.Q00064_CertifiedBerserker;
import app.l2nx.highfive.scripts.quests.Q00065_CertifiedSoulBreaker.Q00065_CertifiedSoulBreaker;
import app.l2nx.highfive.scripts.quests.Q00066_CertifiedArbalester.Q00066_CertifiedArbalester;
import java.util.List;

/** The masters of the guilds, the classes they teach and what they ask for. A number is that of a page. */
final class TransferTable {
    private static final int MEDALLION_OF_WARRIOR = 1145;
    private static final int SWORD_OF_RITUAL = 1161;
    private static final int BEZIQUES_RECOMMENDATION = 1190;
    private static final int MARK_OF_FAITH = 1201;
    private static final int ELVEN_KNIGHT_BROOCH = 1204;
    private static final int REISAS_RECOMMENDATION = 1217;
    private static final int ETERNITY_DIAMOND = 1230;
    private static final int LEAF_OF_ORACLE = 1235;
    private static final int GAZE_OF_ABYSS = 1244;
    private static final int IRON_HEART = 1252;
    private static final int JEWEL_OF_DARKNESS = 1261;
    private static final int ORB_OF_ABYSS = 1270;
    private static final int BEAD_OF_SEASON = 1292;
    private static final int MARK_OF_RAIDER = 1592;
    private static final int KHAVATARI_TOTEM = 1615;
    private static final int MASK_OF_MEDIUM = 1631;
    private static final int FINAL_PASS_CERTIFICATE = 1635;
    private static final int RING_OF_RAVEN = 1642;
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
    private static final int GWAINS_RECOMMENDATION = 9753;
    private static final int ORKURUS_RECOMMENDATION = 9760;
    private static final int STEELRAZOR_EVALUATION = 9772;
    private static final int KAMAEL_INQUISITOR_MARK = 9782;
    private static final int SOUL_BREAKER_CERTIFICATE = 9806;

    static final List<Masters> ALL = List.of(
            Masters.builder()
                    // Pabris, Rains, Ramos, Schule
                    .npcIds(List.of(30066, 30288, 30373, 32094))
                    .firstLinked(1)
                    .lastLinked(17)
                    .greetings(List.of(lines(1, FIGHTER), lines(11, ELVEN_FIGHTER), others(18)))
                    .refusals(List.of(after(3, NO_MORE_TRANSFERS), after(2, 20), after(1, 19)))
                    .transfers(List.of(
                            new Transfer(FIGHTER, WARRIOR, Proof.of(MEDALLION_OF_WARRIOR), 21, 22, 24, 23),
                            new Transfer(FIGHTER, KNIGHT, Proof.of(SWORD_OF_RITUAL), 25, 26, 28, 27),
                            new Transfer(FIGHTER, ROGUE, Proof.of(BEZIQUES_RECOMMENDATION), 29, 30, 32, 31),
                            new Transfer(ELVEN_FIGHTER, ELVEN_KNIGHT, Proof.of(ELVEN_KNIGHT_BROOCH), 33, 34, 36, 35),
                            new Transfer(ELVEN_FIGHTER, ELVEN_SCOUT, Proof.of(REISAS_RECOMMENDATION), 37, 38, 40, 39)))
                    .build(),
            Masters.builder()
                    // Levian, Sylvain, Raymond, Marie, Celes
                    .npcIds(List.of(30037, 30070, 30289, 32095, 32098))
                    .firstLinked(1)
                    .lastLinked(14)
                    .greetings(List.of(lines(1, MAGE), lines(8, ELVEN_MAGE), others(15)))
                    .refusals(List.of(after(3, NO_MORE_TRANSFERS), after(2, 17), after(1, 16)))
                    .transfers(List.of(
                            new Transfer(MAGE, WIZARD, Proof.of(BEAD_OF_SEASON), 18, 19, 21, 20),
                            new Transfer(MAGE, CLERIC, Proof.of(MARK_OF_FAITH), 22, 23, 25, 24),
                            new Transfer(ELVEN_MAGE, ELVEN_WIZARD, Proof.of(ETERNITY_DIAMOND), 26, 27, 29, 28),
                            new Transfer(ELVEN_MAGE, ORACLE, Proof.of(LEAF_OF_ORACLE), 30, 31, 33, 32)))
                    .build(),
            Masters.builder()
                    // Xenos, Tobias, Tronix
                    .npcIds(List.of(30290, 30297, 30462))
                    .firstLinked(1)
                    .lastLinked(14)
                    .greetings(List.of(
                            only(DARK_FIGHTER, 1),
                            only(DARK_MAGE, 8),
                            after(2, 31).butOnlyIn(DARK_FIGHTER, DARK_MAGE),
                            after(1, 32).butOnlyIn(DARK_FIGHTER, DARK_MAGE),
                            others(33)))
                    .refusals(List.of())
                    .transfers(List.of(
                            new Transfer(DARK_FIGHTER, PALUS_KNIGHT, Proof.of(GAZE_OF_ABYSS), 16, 15, 17, 18),
                            new Transfer(DARK_FIGHTER, ASSASSIN, Proof.of(IRON_HEART), 20, 19, 21, 22),
                            new Transfer(DARK_MAGE, DARK_WIZARD, Proof.of(JEWEL_OF_DARKNESS), 24, 23, 25, 26),
                            new Transfer(DARK_MAGE, SHILLIEN_ORACLE, Proof.of(ORB_OF_ABYSS), 28, 27, 29, 30)))
                    .build(),
            Masters.builder()
                    // Osborn, Drikus, Castor, Finker
                    .npcIds(List.of(30500, 30505, 30508, 32097))
                    .firstLinked(1)
                    .lastLinked(8)
                    .greetings(List.of(lines(1, ORC_FIGHTER), lines(6, ORC_MAGE), others(23)))
                    .refusals(List.of(after(3, NO_MORE_TRANSFERS), after(2, 10), after(1, 9)))
                    .transfers(List.of(
                            new Transfer(ORC_FIGHTER, ORC_RAIDER, Proof.of(MARK_OF_RAIDER), 11, 12, 13, 14),
                            new Transfer(ORC_FIGHTER, ORC_MONK, Proof.of(KHAVATARI_TOTEM), 15, 16, 17, 18),
                            new Transfer(ORC_MAGE, ORC_SHAMAN, Proof.of(MASK_OF_MEDIUM), 19, 20, 21, 22)))
                    .build(),
            Masters.builder()
                    // Moke, Rikadio, Ranspo, Alder
                    .npcIds(List.of(30498, 30503, 30594, 32092))
                    .firstLinked(1)
                    .lastLinked(4)
                    .greetings(List.of(lines(1, SCAVENGER), only(DWARVEN_FIGHTER, 1), others(5)))
                    .refusals(List.of(after(3, NO_MORE_TRANSFERS), after(2, 7), after(1, 6)))
                    .transfers(List.of(new Transfer(DWARVEN_FIGHTER, SCAVENGER, Proof.of(RING_OF_RAVEN), 8, 9, 11, 10)))
                    .build(),
            Masters.builder()
                    // Tapoy, Mendio, Opix, Bolin
                    .npcIds(List.of(30499, 30504, 30595, 32093))
                    .firstLinked(1)
                    .lastLinked(4)
                    .greetings(List.of(lines(1, ARTISAN), only(DWARVEN_FIGHTER, 1), others(5)))
                    .refusals(List.of(after(3, NO_MORE_TRANSFERS), after(2, 7), after(1, 6)))
                    .transfers(List.of(
                            new Transfer(DWARVEN_FIGHTER, ARTISAN, Proof.of(FINAL_PASS_CERTIFICATE), 8, 9, 11, 10)))
                    .build(),
            Masters.builder()
                    // Hanarin, Yeniche, Gershwin, Holst, Khadava
                    .npcIds(List.of(32191, 32193, 32196, 32199, 32202))
                    .pagesOf(32191)
                    .firstLinked(2)
                    .lastLinked(9)
                    .greetings(List.of(
                            only(MALE_SOLDIER, 2),
                            only(FEMALE_SOLDIER, 6),
                            after(3, 12).butOnlyIn(MALE_SOLDIER, FEMALE_SOLDIER),
                            after(2, 11).butOnlyIn(MALE_SOLDIER, FEMALE_SOLDIER),
                            lines(10, MALE_SOLDIER, FEMALE_SOLDIER),
                            others(1)))
                    .refusals(List.of())
                    .transfers(List.of(
                            new Transfer(
                                    MALE_SOLDIER,
                                    TROOPER,
                                    Proof.ofQuest(Q00062_PathOfTheTrooper.class, GWAINS_RECOMMENDATION),
                                    13,
                                    14,
                                    15,
                                    16),
                            new Transfer(
                                    FEMALE_SOLDIER,
                                    WARDER,
                                    Proof.ofQuest(Q00063_PathOfTheWarder.class, STEELRAZOR_EVALUATION),
                                    18,
                                    17,
                                    19,
                                    20)))
                    .build(),
            Masters.builder()
                    // Hannavalt, Klaus, Siria, Sedrick, Marcus, Bernhard, Siegmund, Hector
                    .npcIds(List.of(30109, 30187, 30689, 30849, 30900, 31276, 31321, 31965))
                    .pagesOf(30109)
                    .firstLinked(2)
                    .lastLinked(36)
                    .greetings(List.of(
                            after(3, NO_MORE_TRANSFERS).butOnlyIn(FIGHTER, ELVEN_FIGHTER),
                            lines(2, WARRIOR),
                            lines(9, KNIGHT),
                            lines(16, ROGUE),
                            lines(23, ELVEN_KNIGHT),
                            lines(30, ELVEN_SCOUT),
                            lines(37, FIGHTER, ELVEN_FIGHTER),
                            others(38)))
                    .refusals(List.of(after(3, NO_MORE_TRANSFERS), after(2, 39)))
                    .transfers(List.of(
                            new Transfer(
                                    WARRIOR,
                                    GLADIATOR,
                                    Proof.of(MARK_OF_CHALLENGER, MARK_OF_TRUST, MARK_OF_DUELIST),
                                    40,
                                    41,
                                    43,
                                    42),
                            new Transfer(
                                    WARRIOR,
                                    WARLORD,
                                    Proof.of(MARK_OF_CHALLENGER, MARK_OF_TRUST, MARK_OF_CHAMPION),
                                    44,
                                    45,
                                    47,
                                    46),
                            new Transfer(
                                    KNIGHT,
                                    PALADIN,
                                    Proof.of(MARK_OF_DUTY, MARK_OF_TRUST, MARK_OF_HEALER),
                                    48,
                                    49,
                                    51,
                                    50),
                            new Transfer(
                                    KNIGHT,
                                    DARK_AVENGER,
                                    Proof.of(MARK_OF_DUTY, MARK_OF_TRUST, MARK_OF_WITCHCRAFT),
                                    52,
                                    53,
                                    55,
                                    54),
                            new Transfer(
                                    ROGUE,
                                    TREASURE_HUNTER,
                                    Proof.of(MARK_OF_SEEKER, MARK_OF_TRUST, MARK_OF_SEARCHER),
                                    56,
                                    57,
                                    59,
                                    58),
                            new Transfer(
                                    ROGUE,
                                    HAWKEYE,
                                    Proof.of(MARK_OF_SEEKER, MARK_OF_TRUST, MARK_OF_SAGITTARIUS),
                                    60,
                                    61,
                                    63,
                                    62),
                            new Transfer(
                                    ELVEN_KNIGHT,
                                    TEMPLE_KNIGHT,
                                    Proof.of(MARK_OF_DUTY, MARK_OF_LIFE, MARK_OF_HEALER),
                                    64,
                                    65,
                                    67,
                                    66),
                            new Transfer(
                                    ELVEN_KNIGHT,
                                    SWORDSINGER,
                                    Proof.of(MARK_OF_CHALLENGER, MARK_OF_LIFE, MARK_OF_DUELIST),
                                    68,
                                    69,
                                    71,
                                    70),
                            new Transfer(
                                    ELVEN_SCOUT,
                                    PLAINS_WALKER,
                                    Proof.of(MARK_OF_SEEKER, MARK_OF_LIFE, MARK_OF_SEARCHER),
                                    72,
                                    73,
                                    75,
                                    74),
                            new Transfer(
                                    ELVEN_SCOUT,
                                    SILVER_RANGER,
                                    Proof.of(MARK_OF_SEEKER, MARK_OF_LIFE, MARK_OF_SAGITTARIUS),
                                    76,
                                    77,
                                    79,
                                    78)))
                    .build(),
            Masters.builder()
                    // Jurek, Arkenias, Valleria, Scraide, Drikiyan, Valdis, Halaster, Javier
                    .npcIds(List.of(30115, 30174, 30176, 30694, 30854, 31331, 31755, 31996))
                    .pagesOf(30115)
                    .firstLinked(2)
                    .lastLinked(18)
                    .greetings(List.of(
                            after(3, NO_MORE_TRANSFERS).butOnlyIn(WIZARD, ELVEN_WIZARD),
                            lines(2, WIZARD),
                            lines(12, ELVEN_WIZARD),
                            only(MAGE, 19),
                            only(ELVEN_MAGE, 19),
                            others(20)))
                    .refusals(List.of(after(3, NO_MORE_TRANSFERS), after(2, 21)))
                    .transfers(List.of(
                            new Transfer(
                                    WIZARD,
                                    SORCERER,
                                    Proof.of(MARK_OF_SCHOLAR, MARK_OF_TRUST, MARK_OF_MAGUS),
                                    22,
                                    23,
                                    25,
                                    24),
                            new Transfer(
                                    WIZARD,
                                    NECROMANCER,
                                    Proof.of(MARK_OF_SCHOLAR, MARK_OF_TRUST, MARK_OF_WITCHCRAFT),
                                    26,
                                    27,
                                    29,
                                    28),
                            new Transfer(
                                    WIZARD,
                                    WARLOCK,
                                    Proof.of(MARK_OF_SCHOLAR, MARK_OF_TRUST, MARK_OF_SUMMONER),
                                    30,
                                    31,
                                    33,
                                    32),
                            new Transfer(
                                    ELVEN_WIZARD,
                                    SPELLSINGER,
                                    Proof.of(MARK_OF_SCHOLAR, MARK_OF_LIFE, MARK_OF_MAGUS),
                                    34,
                                    35,
                                    37,
                                    36),
                            new Transfer(
                                    ELVEN_WIZARD,
                                    ELEMENTAL_SUMMONER,
                                    Proof.of(MARK_OF_SCHOLAR, MARK_OF_LIFE, MARK_OF_SUMMONER),
                                    38,
                                    39,
                                    41,
                                    40)))
                    .build(),
            Masters.builder()
                    // Maximilian, Hollint, Orven, Squillari, Gregory, Innocentin, Baryl
                    .npcIds(List.of(30120, 30191, 30857, 30905, 31279, 31328, 31968))
                    .pagesOf(30120)
                    .firstLinked(2)
                    .lastLinked(12)
                    .greetings(List.of(
                            after(3, NO_MORE_TRANSFERS).butOnlyIn(CLERIC, ORACLE),
                            lines(2, CLERIC),
                            lines(9, ORACLE),
                            only(MAGE, 13),
                            only(ELVEN_MAGE, 13),
                            others(14)))
                    .refusals(List.of(after(3, NO_MORE_TRANSFERS), after(2, 15)))
                    .transfers(List.of(
                            new Transfer(
                                    CLERIC,
                                    BISHOP,
                                    Proof.of(MARK_OF_PILGRIM, MARK_OF_TRUST, MARK_OF_HEALER),
                                    16,
                                    17,
                                    19,
                                    18),
                            new Transfer(
                                    CLERIC,
                                    PROPHET,
                                    Proof.of(MARK_OF_PILGRIM, MARK_OF_TRUST, MARK_OF_REFORMER),
                                    20,
                                    21,
                                    23,
                                    22),
                            new Transfer(
                                    ORACLE,
                                    ELDER,
                                    Proof.of(MARK_OF_PILGRIM, MARK_OF_LIFE, MARK_OF_HEALER),
                                    24,
                                    25,
                                    27,
                                    26)))
                    .build(),
            Masters.builder()
                    // Brecson, Medown, Angus, Andromeda, Oltran, Xairakin, Samael, Tifaren, Drizzit, Helminter
                    .npcIds(List.of(30195, 30699, 30474, 31324, 30862, 30910, 31285, 31334, 31974, 32096))
                    .pagesOf(30474)
                    .firstLinked(1)
                    .lastLinked(25)
                    .greetings(List.of(
                            only(PALUS_KNIGHT, 1),
                            only(SHILLIEN_ORACLE, 8),
                            only(ASSASSIN, 12),
                            only(DARK_WIZARD, 19),
                            after(2, 54).butOnlyIn(DARK_FIGHTER, DARK_MAGE),
                            lines(55, DARK_FIGHTER, DARK_MAGE),
                            others(56)))
                    .refusals(List.of())
                    .transfers(List.of(
                            new Transfer(
                                    PALUS_KNIGHT,
                                    SHILLIEN_KNIGHT,
                                    Proof.of(MARK_OF_DUTY, MARK_OF_FATE, MARK_OF_WITCHCRAFT),
                                    27,
                                    26,
                                    28,
                                    29),
                            new Transfer(
                                    PALUS_KNIGHT,
                                    BLADEDANCER,
                                    Proof.of(MARK_OF_CHALLENGER, MARK_OF_FATE, MARK_OF_DUELIST),
                                    31,
                                    30,
                                    32,
                                    33),
                            new Transfer(
                                    SHILLIEN_ORACLE,
                                    SHILLIEN_ELDER,
                                    Proof.of(MARK_OF_PILGRIM, MARK_OF_FATE, MARK_OF_REFORMER),
                                    35,
                                    34,
                                    36,
                                    37),
                            new Transfer(
                                    ASSASSIN,
                                    ABYSS_WALKER,
                                    Proof.of(MARK_OF_SEEKER, MARK_OF_FATE, MARK_OF_SEARCHER),
                                    39,
                                    38,
                                    40,
                                    41),
                            new Transfer(
                                    ASSASSIN,
                                    PHANTOM_RANGER,
                                    Proof.of(MARK_OF_SEEKER, MARK_OF_FATE, MARK_OF_SAGITTARIUS),
                                    43,
                                    42,
                                    44,
                                    45),
                            new Transfer(
                                    DARK_WIZARD,
                                    SPELLHOWLER,
                                    Proof.of(MARK_OF_SCHOLAR, MARK_OF_FATE, MARK_OF_MAGUS),
                                    47,
                                    46,
                                    48,
                                    49),
                            new Transfer(
                                    DARK_WIZARD,
                                    PHANTOM_SUMMONER,
                                    Proof.of(MARK_OF_SCHOLAR, MARK_OF_FATE, MARK_OF_SUMMONER),
                                    51,
                                    50,
                                    52,
                                    53)))
                    .build(),
            Masters.builder()
                    // Penatus, Karia, Garvarentz, Ladanza, Tushku, Aklan, Lambac, Rahorakti, Shaka
                    .npcIds(List.of(30513, 30681, 30704, 30865, 30913, 31288, 31326, 31336, 31977))
                    .pagesOf(30513)
                    .firstLinked(3)
                    .lastLinked(16)
                    .greetings(List.of(
                            after(3, NO_MORE_TRANSFERS).butOnlyIn(ORC_FIGHTER, ORC_MAGE),
                            lines(2, ORC_RAIDER),
                            lines(6, ORC_MONK),
                            lines(10, ORC_SHAMAN),
                            lines(17, ORC_FIGHTER, ORC_MAGE),
                            others(18)))
                    .refusals(List.of(after(3, NO_MORE_TRANSFERS), after(2, 19)))
                    .transfers(List.of(
                            new Transfer(
                                    ORC_RAIDER,
                                    DESTROYER,
                                    Proof.of(MARK_OF_CHALLENGER, MARK_OF_GLORY, MARK_OF_CHAMPION),
                                    20,
                                    21,
                                    23,
                                    22),
                            new Transfer(
                                    ORC_MONK,
                                    TYRANT,
                                    Proof.of(MARK_OF_CHALLENGER, MARK_OF_GLORY, MARK_OF_DUELIST),
                                    24,
                                    25,
                                    27,
                                    26),
                            new Transfer(
                                    ORC_SHAMAN,
                                    OVERLORD,
                                    Proof.of(MARK_OF_PILGRIM, MARK_OF_GLORY, MARK_OF_LORD),
                                    28,
                                    29,
                                    31,
                                    30),
                            new Transfer(
                                    ORC_SHAMAN,
                                    WARCRYER,
                                    Proof.of(MARK_OF_PILGRIM, MARK_OF_GLORY, MARK_OF_WARSPIRIT),
                                    32,
                                    33,
                                    35,
                                    34)))
                    .build(),
            Masters.builder()
                    // Gesto, Croop, Baxt, Klump, Natools, Mona, Donal, Yasheni
                    .npcIds(List.of(30511, 30676, 30685, 30845, 30894, 31269, 31314, 31958))
                    .pagesOf(30511)
                    .firstLinked(3)
                    .lastLinked(5)
                    .greetings(List.of(
                            only(FORTUNE_SEEKER, NO_MORE_TRANSFERS),
                            lines(2, SCAVENGER),
                            only(DWARVEN_FIGHTER, 6),
                            others(7)))
                    .refusals(List.of(after(3, NO_MORE_TRANSFERS), after(2, 8)))
                    .transfers(List.of(new Transfer(
                            SCAVENGER,
                            BOUNTY_HUNTER,
                            Proof.of(MARK_OF_GUILDSMAN, MARK_OF_PROSPERITY, MARK_OF_SEARCHER),
                            9,
                            10,
                            12,
                            11)))
                    .build(),
            Masters.builder()
                    // Kusto, Flutter, Vergara, Ferris, Roman, Noel, Lombert, Newyear
                    .npcIds(List.of(30512, 30677, 30687, 30847, 30897, 31272, 31317, 31961))
                    .pagesOf(30512)
                    .firstLinked(3)
                    .lastLinked(5)
                    .greetings(List.of(
                            only(MAESTRO, NO_MORE_TRANSFERS), lines(2, ARTISAN), only(DWARVEN_FIGHTER, 6), others(7)))
                    .refusals(List.of(after(3, NO_MORE_TRANSFERS), after(2, 8)))
                    .transfers(List.of(new Transfer(
                            ARTISAN,
                            WARSMITH,
                            Proof.of(MARK_OF_GUILDSMAN, MARK_OF_PROSPERITY, MARK_OF_MAESTRO),
                            9,
                            10,
                            12,
                            11)))
                    .build(),
            Masters.builder()
                    // Valpor, Aetonic, Ferdinand, Vitus, Barta, Brome, Taine, Hagel, Zoldart
                    .npcIds(List.of(32146, 32205, 32209, 32213, 32217, 32221, 32225, 32229, 32233))
                    .pagesOf(32145)
                    .firstLinked(5)
                    .lastLinked(15)
                    .greetings(List.of(
                            // Soul breakers of either sex are greeted by all as their own.
                            only(MALE_SOLDIER, 2),
                            only(FEMALE_SOLDIER, 3),
                            only(TROOPER, 5),
                            after(3, 18).butOnlyIn(TROOPER, FEMALE_SOULBREAKER, INSPECTOR),
                            lines(16, TROOPER, FEMALE_SOULBREAKER, INSPECTOR),
                            lines(4, WARDER),
                            others(1)))
                    .refusals(List.of())
                    .transfers(List.of(
                            new Transfer(
                                    TROOPER,
                                    BERSERKER,
                                    Proof.ofQuest(Q00064_CertifiedBerserker.class, ORKURUS_RECOMMENDATION),
                                    21,
                                    20,
                                    22,
                                    23),
                            new Transfer(
                                    TROOPER,
                                    MALE_SOULBREAKER,
                                    Proof.ofQuest(Q00065_CertifiedSoulBreaker.class, SOUL_BREAKER_CERTIFICATE),
                                    25,
                                    24,
                                    26,
                                    27)))
                    .build(),
            Masters.builder()
                    // Maynard, Pieche, Eddy, Meldina, Miya, Liane, Raula, Ceci, Nizer
                    .npcIds(List.of(32145, 32206, 32210, 32214, 32218, 32222, 32226, 32230, 32234))
                    .pagesOf(32145)
                    .firstLinked(5)
                    .lastLinked(15)
                    .greetings(List.of(
                            only(MALE_SOLDIER, 2),
                            only(FEMALE_SOLDIER, 3),
                            only(WARDER, 11),
                            after(3, 19).butOnlyIn(WARDER, MALE_SOULBREAKER),
                            lines(17, WARDER, MALE_SOULBREAKER),
                            lines(10, TROOPER),
                            others(1)))
                    .refusals(List.of())
                    .transfers(List.of(
                            new Transfer(
                                    WARDER,
                                    FEMALE_SOULBREAKER,
                                    Proof.ofQuest(Q00065_CertifiedSoulBreaker.class, SOUL_BREAKER_CERTIFICATE),
                                    29,
                                    28,
                                    30,
                                    31),
                            new Transfer(
                                    WARDER,
                                    ARBALESTER,
                                    Proof.ofQuest(Q00066_CertifiedArbalester.class, KAMAEL_INQUISITOR_MARK),
                                    33,
                                    32,
                                    34,
                                    35)))
                    .build());

    private TransferTable() {}
}
