/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.Q00335_TheSongOfTheHunter;

import app.l2nx.highfive.scripts.quests.Q00335_TheSongOfTheHunter.Hunt.Leader;
import app.l2nx.highfive.scripts.quests.Q00335_TheSongOfTheHunter.Hunt.Prey;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * What somebody asks of the Hunters Guild; Tor hands it on to one hunter at a time.
 *
 * @param paper what the hunter holds as long as the request is open
 * @param page also the link with which the hunter takes the request
 * @param line of the list of Tor
 */
@Builder(toBuilder = true)
record HunterRequest(int paper, Rank rank, String page, String line, int adena, Hunt hunt) {
    /** From the ordinary to the rare. */
    enum Rank {
        C,
        B,
        A
    }

    static final List<HunterRequest> FIRST_CIRCLE = List.of(
            HunterRequest.builder()
                    .paper(3727)
                    .rank(Rank.C)
                    .page("30745-10a.html")
                    .line("C: 40 Totems of Kadesh")
                    .adena(2_090)
                    .hunt(Hunt.builder()
                            .trophy(3769) // Charm of Kadesh
                            .needed(40)
                            .prey(List.of(
                                    Prey.of(20578, 0.90), // Leto Lizardman Archer
                                    Prey.of(20579, 0.93))) // Leto Lizardman Soldier
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3728)
                    .rank(Rank.C)
                    .page("30745-10b.html")
                    .line("C: 50 Jade Necklaces of Timak")
                    .adena(6_340)
                    .hunt(Hunt.builder()
                            .trophy(3770) // Timak Jade Necklace
                            .needed(50)
                            .prey(List.of(
                                    Prey.of(20586, 0.95), // Timak Orc Warrior
                                    Prey.of(20588, 1.00))) // Timak Orc Overlord
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3729)
                    .rank(Rank.C)
                    .page("30745-10c.html")
                    .line("C: 50 Enchanted Golem Shards")
                    .adena(9_480)
                    .hunt(Hunt.builder()
                            .trophy(3771) // Enchanted Golem Shard
                            .needed(50)
                            .prey(List.of(Prey.of(20565, 1.00))) // Enchanted Stone Golem
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3730)
                    .rank(Rank.C)
                    .page("30745-10d.html")
                    .line("C: 30 Pieces Monster Eye Meat")
                    .adena(9_110)
                    .hunt(Hunt.builder()
                            .trophy(3772) // Giant Monster Eye Meat
                            .needed(30)
                            .prey(List.of(Prey.of(20556, 0.60))) // Giant Monstereye
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3731)
                    .rank(Rank.C)
                    .page("30745-10e.html")
                    .line("C: 40 Eggs of Dire Wyrm")
                    .adena(8_690)
                    .hunt(Hunt.builder()
                            .trophy(3773) // Dire Wyrm Egg
                            .needed(40)
                            .prey(List.of(Prey.of(20557, 0.90))) // Dire Wyrm
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3732)
                    .rank(Rank.C)
                    .page("30745-10f.html")
                    .line("C: 100 Claws of Guardian Basilisk")
                    .adena(9_480)
                    .hunt(Hunt.builder()
                            .trophy(3774) // Guardian Basilisk Talon
                            .needed(100)
                            .prey(List.of(Prey.builder()
                                    .monster(20550)
                                    .trophies(1)
                                    .percentOfOneMore(60)
                                    .chance(1.00)
                                    .build())) // Guardian Basilisk
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3733)
                    .rank(Rank.C)
                    .page("30745-10g.html")
                    .line("C: 50 Revenant Chains ")
                    .adena(11_280)
                    .hunt(Hunt.builder()
                            .trophy(3775) // Revenant's Chains
                            .needed(50)
                            .prey(List.of(Prey.of(20552, 1.00))) // Fettered Soul
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3734)
                    .rank(Rank.C)
                    .page("30745-10h.html")
                    .line("C: 30 Windsus Tusks")
                    .adena(9_640)
                    .hunt(Hunt.builder()
                            .trophy(3776) // Windsus Tusk
                            .needed(30)
                            .prey(List.of(Prey.of(20553, 0.63))) // Windsus
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3735)
                    .rank(Rank.C)
                    .page("30745-10i.html")
                    .line("C: 100 Skulls of Grandis")
                    .adena(9_180)
                    .hunt(Hunt.builder()
                            .trophy(3777) // Grandis's Skull
                            .needed(100)
                            .prey(List.of(Prey.builder()
                                    .monster(20554)
                                    .trophies(2)
                                    .chance(1.00)
                                    .build())) // Grandis
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3736)
                    .rank(Rank.C)
                    .page("30745-10j.html")
                    .line("C: 50 Taik Obsidian Amulets")
                    .adena(5_160)
                    .hunt(Hunt.builder()
                            .trophy(3778) // Taik Obsidian Amulet
                            .needed(50)
                            .prey(List.of(
                                    Prey.of(20631, 1.00), // Taik Orc Archer
                                    Prey.of(20632, 0.93))) // Taik Orc Warrior
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3737)
                    .rank(Rank.C)
                    .page("30745-10k.html")
                    .line("C: 30 Heads of Karul Bugbear")
                    .adena(3_140)
                    .hunt(Hunt.builder()
                            .trophy(3779) // Karul Bugbear Head
                            .needed(30)
                            .prey(List.of(Prey.of(20600, 0.60))) // Karul Bugbear
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3738)
                    .rank(Rank.C)
                    .page("30745-10l.html")
                    .line("C: 40 Ivory Charms of Tamlin")
                    .adena(3_160)
                    .hunt(Hunt.builder()
                            .trophy(3780) // Tamlin Ivory Charm
                            .needed(40)
                            .prey(List.of(
                                    Prey.of(20601, 0.72), // Tamlin Orc
                                    Prey.of(20602, 0.90))) // Tamlin Orc Archer
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3739)
                    .rank(Rank.B)
                    .page("30745-11a.html")
                    .line("B: Situation Preparation - Leto Chief")
                    .adena(6_370)
                    .hunt(Hunt.builder()
                            .trophy(3781) // Fang of Narak
                            .needed(1)
                            .leader(Leader.builder()
                                    .monster(27157) // Leto Chief Narak
                                    .trophies(1)
                                    .percent(20)
                                    .followers(Set.of(20582)) // Leto Lizardman Overlord
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3740)
                    .rank(Rank.B)
                    .page("30745-11b.html")
                    .line("B: 50 Enchanted Gargoyle Horns")
                    .adena(19_080)
                    .hunt(Hunt.builder()
                            .trophy(3782) // Enchanted Gargoyle's Horn
                            .needed(50)
                            .prey(List.of(Prey.of(20567, 0.60))) // Enchanted Gargoyle
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3741)
                    .rank(Rank.B)
                    .page("30745-11c.html")
                    .line("B: 50 Coiled Serpent Totems")
                    .adena(19_080)
                    .hunt(Hunt.builder()
                            .trophy(3783) // Coiled Serpent Totem
                            .needed(50)
                            .prey(List.of(
                                    Prey.of(20269, 0.93), // Breka Orc Shaman
                                    Prey.of(20271, 1.00))) // Breka Orc Warrior
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3742)
                    .rank(Rank.B)
                    .page("30745-11d.html")
                    .line("B: Situation Preparation - Sorcerer Catch of Leto")
                    .adena(5_790)
                    .hunt(Hunt.builder()
                            .trophy(3784) // Totem of Kadesh
                            .needed(1)
                            .leader(Leader.builder()
                                    .monster(27156) // Leto Shaman Ketz
                                    .trophies(1)
                                    .percent(20)
                                    .followers(Set.of(20581)) // Leto Lizardman Shaman
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3743)
                    .rank(Rank.B)
                    .page("30745-11e.html")
                    .line("B: Situation Preparation - Timak Raider Kaikee")
                    .adena(8_560)
                    .hunt(Hunt.builder()
                            .trophy(3785) // Kaiki's Head
                            .needed(1)
                            .leader(Leader.builder()
                                    .monster(27158) // Timak Raider Kaikee
                                    .trophies(1)
                                    .percent(20)
                                    .followers(Set.of(20586)) // Timak Orc Warrior
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3744)
                    .rank(Rank.B)
                    .page("30745-11f.html")
                    .line("B: 30 Kronbe Venom Sacs")
                    .adena(8_320)
                    .hunt(Hunt.builder()
                            .trophy(3786) // Kronbe Venom Sac
                            .needed(30)
                            .prey(List.of(Prey.of(20603, 0.60))) // Kronbe Spider
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3745)
                    .rank(Rank.A)
                    .page("30745-12a.html")
                    .line("A: 30 Charms of Eva")
                    .adena(30_310)
                    .hunt(Hunt.builder()
                            .trophy(3787) // Eva's Charm
                            .needed(30)
                            .prey(List.of(Prey.of(20562, 0.60))) // Spore Zombie
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3746)
                    .rank(Rank.A)
                    .page("30745-12b.html")
                    .line("A: Titan's Tablet")
                    .adena(27_540)
                    .hunt(Hunt.builder()
                            .trophy(3788) // Titan's Tablet
                            .needed(1)
                            .leader(Leader.builder()
                                    .monster(27160) // Gok Magok
                                    .trophies(1)
                                    .percent(20)
                                    .followers(Set.of(20554)) // Grandis
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3747)
                    .rank(Rank.A)
                    .page("30745-12c.html")
                    .line("A: Book of Shunaiman")
                    .adena(20_560)
                    .hunt(Hunt.builder()
                            .trophy(3789) // Book of Shunaiman
                            .needed(1)
                            .leader(Leader.builder()
                                    .monster(27164) // Karul Chief Orooto
                                    .trophies(1)
                                    .percent(20)
                                    .followers(Set.of(20600)) // Karul Bugbear
                                    .build())
                            .build())
                    .build());

    static final List<HunterRequest> SECOND_CIRCLE = List.of(
            HunterRequest.builder()
                    .paper(3748)
                    .rank(Rank.C)
                    .page("30745-13a.html")
                    .line("C: 40 Rotted Tree Spores")
                    .adena(6_850)
                    .hunt(Hunt.builder()
                            .trophy(3790) // Rotting Tree Spores
                            .needed(40)
                            .prey(List.of(Prey.of(20558, 0.77))) // Rotting tree
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3749)
                    .rank(Rank.C)
                    .page("30745-13b.html")
                    .line("C: 40 Trisalim Venom Sacs")
                    .adena(7_250)
                    .hunt(Hunt.builder()
                            .trophy(3791) // Trisalim Venom Sac
                            .needed(40)
                            .prey(List.of(
                                    Prey.of(20560, 0.76), // Trisalim Spider
                                    Prey.of(20561, 0.85))) // Trisalim Tarantula
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3750)
                    .rank(Rank.C)
                    .page("30745-13c.html")
                    .line("C: 50 Totems of Taik Orc")
                    .adena(7_160)
                    .hunt(Hunt.builder()
                            .trophy(3792) // Taik Orc Totem
                            .needed(50)
                            .prey(List.of(
                                    Prey.of(20633, 0.63), // Taik Orc Shaman
                                    Prey.of(20634, 0.99))) // Taik Orc Captain
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3751)
                    .rank(Rank.C)
                    .page("30745-13d.html")
                    .line("C: 40 Harit Barbed Necklaces")
                    .adena(6_580)
                    .hunt(Hunt.builder()
                            .trophy(3793) // Harit Barbed Necklace
                            .needed(40)
                            .prey(List.of(
                                    Prey.of(20641, 0.98), // Harit Lizardman Grunt
                                    Prey.of(20642, 0.98), // Harit Lizardman Archer
                                    Prey.of(20643, 1.00))) // Harit Lizardman Warrior
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3752)
                    .rank(Rank.C)
                    .page("30745-13e.html")
                    .line("C: 20 Coins of Ancient Empire")
                    .adena(10_100)
                    .hunt(Hunt.builder()
                            .trophy(3794) // Coin of Old Empire
                            .needed(20)
                            .prey(List.of(
                                    Prey.of(20661, 0.60), // Hatar Ratman Thief
                                    Prey.of(20662, 0.62))) // Hatar Ratman Boss
                            .leader(Leader.builder()
                                    .monster(27149) // Gremlin Filcher
                                    .trophies(3)
                                    .percent(10)
                                    .followers(Set.of(
                                            20661, // Hatar Ratman Thief
                                            20662)) // Hatar Ratman Boss
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3753)
                    .rank(Rank.C)
                    .page("30745-13f.html")
                    .line("C: 30 Skins of Farkran")
                    .adena(13_000)
                    .hunt(Hunt.builder()
                            .trophy(3795) // Skin of Farcran
                            .needed(30)
                            .prey(List.of(Prey.of(20667, 1.00))) // Farcran
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3754)
                    .rank(Rank.C)
                    .page("30745-13g.html")
                    .line("C: 40 Tempest Shards")
                    .adena(7_660)
                    .hunt(Hunt.builder()
                            .trophy(3796) // Tempest Shard
                            .needed(40)
                            .prey(List.of(Prey.of(20589, 0.59))) // Fline
                            .leader(Leader.builder()
                                    .monster(27149) // Gremlin Filcher
                                    .trophies(5)
                                    .percent(10)
                                    .followers(Set.of(
                                            20589, // Fline
                                            20590)) // Liele
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3755)
                    .rank(Rank.C)
                    .page("30745-13h.html")
                    .line("C: 40 Tsunami Shards")
                    .adena(7_660)
                    .hunt(Hunt.builder()
                            .trophy(3797) // Tsunami Shard
                            .needed(40)
                            .prey(List.of(Prey.of(20590, 0.61))) // Liele
                            .leader(Leader.builder()
                                    .monster(27149) // Gremlin Filcher
                                    .trophies(5)
                                    .percent(10)
                                    .followers(Set.of(20590)) // Liele
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3756)
                    .rank(Rank.C)
                    .page("30745-13i.html")
                    .line("C: 40 Manes of Pan Ruem")
                    .adena(11_260)
                    .hunt(Hunt.builder()
                            .trophy(3798) // Satyr Mane
                            .needed(40)
                            .prey(List.of(
                                    Prey.of(20592, 0.90), // Satyr
                                    Prey.of(20598, 1.00))) // Satyr Elder
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3757)
                    .rank(Rank.C)
                    .page("30745-13j.html")
                    .line("C: hamadryad shards")
                    .adena(7_660)
                    .hunt(Hunt.builder()
                            .trophy(3799) // Hamadryad Shard
                            .needed(40)
                            .prey(List.of(Prey.of(20594, 0.74))) // Forest Runner
                            .leader(Leader.builder()
                                    .monster(27149) // Gremlin Filcher
                                    .trophies(5)
                                    .percent(10)
                                    .followers(Set.of(20594)) // Forest Runner
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3758)
                    .rank(Rank.C)
                    .page("30745-13k.html")
                    .line("C: 30 Manes of Vanor Silenos")
                    .adena(8_810)
                    .hunt(Hunt.builder()
                            .trophy(3800) // Vanor Silenos Mane
                            .needed(30)
                            .prey(List.of(
                                    Prey.of(20682, 0.80), // Vanor Silenos Grunt
                                    Prey.of(20683, 0.95), // Vanor Silenos Scout
                                    Prey.of(20684, 1.00))) // Vanor Silenos Warrior
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3759)
                    .rank(Rank.C)
                    .page("30745-13l.html")
                    .line("C: 30 Totems of Talk Bugbears")
                    .adena(7_350)
                    .hunt(Hunt.builder()
                            .trophy(3801) // Talk Bugbear Totem
                            .needed(30)
                            .prey(List.of(Prey.of(20571, 0.73))) // Tarlk Bugbear Warrior
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3760)
                    .rank(Rank.B)
                    .page("30745-14a.html")
                    .line("B: Situation Preparation - Overlord Okun of Timak")
                    .adena(8_760)
                    .hunt(Hunt.builder()
                            .trophy(3802) // Okun's Head
                            .needed(1)
                            .leader(Leader.builder()
                                    .monster(27159) // Timak Overlord Okun
                                    .trophies(1)
                                    .percent(10)
                                    .followers(Set.of(20588)) // Timak Orc Overlord
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3761)
                    .rank(Rank.B)
                    .page("30745-14b.html")
                    .line("B: Situation Preparation - Overlord Kakran of Taik")
                    .adena(9_380)
                    .hunt(Hunt.builder()
                            .trophy(3803) // Kakran's Head
                            .needed(1)
                            .leader(Leader.builder()
                                    .monster(27161) // Taik Overlord Kakran
                                    .trophies(1)
                                    .percent(20)
                                    .followers(Set.of(20634)) // Taik Orc Captain
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3762)
                    .rank(Rank.B)
                    .page("30745-14c.html")
                    .line("B: 40 Narcissus Soulstones")
                    .adena(17_820)
                    .hunt(Hunt.builder()
                            .trophy(3804) // Narcissus's Soulstone
                            .needed(40)
                            .prey(List.of(Prey.of(20639, 0.96))) // Mirror
                            .leader(Leader.builder()
                                    .monster(27149) // Gremlin Filcher
                                    .trophies(5)
                                    .percent(10)
                                    .followers(Set.of(20639)) // Mirror
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3763)
                    .rank(Rank.B)
                    .page("30745-14d.html")
                    .line("B: 20 Eyes of Deprived")
                    .adena(17_540)
                    .hunt(Hunt.builder()
                            .trophy(3805) // Deprive Eye
                            .needed(20)
                            .prey(List.of(Prey.of(20664, 0.87))) // Deprive
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3764)
                    .rank(Rank.B)
                    .page("30745-14e.html")
                    .line("B: 20 Unicorn Horns")
                    .adena(14_160)
                    .hunt(Hunt.builder()
                            .trophy(3806) // Unicorn's Horn
                            .needed(20)
                            .prey(List.of(
                                    Prey.of(20593, 0.78), // Unicorn
                                    Prey.of(20599, 0.96))) // Unicorn Elder
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3765)
                    .rank(Rank.B)
                    .page("30745-14f.html")
                    .line("B: Kerunos's Gold Mane")
                    .adena(15_960)
                    .hunt(Hunt.builder()
                            .trophy(3807) // Kerunos's Gold Mane
                            .needed(1)
                            .leader(Leader.builder()
                                    .monster(27163) // Vanor Elder Kerunos
                                    .trophies(1)
                                    .percent(20)
                                    .followers(Set.of(20686)) // Vanor Silenos Chieftain
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3766)
                    .rank(Rank.A)
                    .page("30745-15a.html")
                    .line("A: 20 Skulls of the Executed")
                    .adena(39_100)
                    .hunt(Hunt.builder()
                            .trophy(3808) // Skull of Executed
                            .needed(20)
                            .prey(List.of(Prey.of(20659, 0.83))) // Grave Wanderer
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3767)
                    .rank(Rank.A)
                    .page("30745-15b.html")
                    .line("A: Bust of Travis")
                    .adena(39_550)
                    .hunt(Hunt.builder()
                            .trophy(3809) // Bust of Travis
                            .needed(1)
                            .leader(Leader.builder()
                                    .monster(27162) // Hatar Chieftain Kubel
                                    .trophies(1)
                                    .percent(20)
                                    .followers(Set.of(20662)) // Hatar Ratman Boss
                                    .build())
                            .build())
                    .build(),
            HunterRequest.builder()
                    .paper(3768)
                    .rank(Rank.A)
                    .page("30745-15c.html")
                    .line("A: 10 Swords of Cadmus")
                    .adena(41_200)
                    .hunt(Hunt.builder()
                            .trophy(3810) // Sword of Cadmus
                            .needed(10)
                            .prey(List.of(Prey.of(20676, 0.74))) // Judge of Marsh
                            .build())
                    .build());

    static Stream<HunterRequest> all() {
        return Stream.of(FIRST_CIRCLE, SECOND_CIRCLE).flatMap(List::stream);
    }

    static List<HunterRequest> ofRank(List<HunterRequest> circle, Rank rank) {
        return circle.stream().filter(request -> request.rank() == rank).toList();
    }
}
