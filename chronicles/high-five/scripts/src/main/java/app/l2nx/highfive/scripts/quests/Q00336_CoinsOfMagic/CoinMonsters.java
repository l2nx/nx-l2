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
package app.l2nx.highfive.scripts.quests.Q00336_CoinsOfMagic;

import java.util.Map;

/** The monsters that have coins. */
final class CoinMonsters {
    /** How often a monster has one, by the coin and by the id of the monster. */
    static final Map<Coin, Map<Integer, Double>> CHANCES = Map.of(
            Coin.GOLD_WYVERN,
            Map.ofEntries(
                    Map.entry(20235, 0.07), // Shackle
                    Map.entry(20279, 0.07), // Shackle
                    Map.entry(20146, 0.08), // Headless Knight
                    Map.entry(20583, 0.08), // Timak Orc
                    Map.entry(20280, 0.085), // Headless Knight
                    Map.entry(20240, 0.10), // Royal Cave Servant
                    Map.entry(20245, 0.10), // Maluk Succubus Turen
                    Map.entry(20276, 0.10), // Royal Cave Servant
                    Map.entry(20284, 0.10), // Maluk Succubus Turen
                    Map.entry(21276, 0.10), // Kookaburra
                    Map.entry(21278, 0.10), // Antelope
                    Map.entry(21279, 0.10), // Antelope
                    Map.entry(21280, 0.10), // Antelope
                    Map.entry(21274, 0.11), // Kookaburra
                    Map.entry(21275, 0.11), // Kookaburra
                    Map.entry(21286, 0.11), // Buffalo
                    Map.entry(21287, 0.11), // Buffalo
                    Map.entry(21288, 0.11), // Buffalo
                    Map.entry(21006, 0.14), // Doom Servant
                    Map.entry(20674, 0.21)), // Doom Knight
            Coin.SILVER_UNICORN,
            Map.ofEntries(
                    Map.entry(20685, 0.07), // Vanor Silenos Shaman
                    Map.entry(20161, 0.08), // Oel Mahum
                    Map.entry(20572, 0.08), // Tarlk Bugbear High Warrior
                    Map.entry(20960, 0.08), // Bloody Ghost
                    Map.entry(20575, 0.09), // Oel Mahum Warrior
                    Map.entry(20954, 0.10), // Hungered Corpse
                    Map.entry(20568, 0.11), // Formor
                    Map.entry(20569, 0.12), // Formor Elder
                    Map.entry(20959, 0.15), // Dark Guard
                    Map.entry(21521, 0.15), // Claws of Splendor
                    Map.entry(21522, 0.15), // Claws of Splendor
                    Map.entry(20576, 0.20), // Oel Mahum Witch Doctor
                    Map.entry(21539, 0.21), // Wailing of Splendor
                    Map.entry(21540, 0.21)), // Wailing of Splendor
            Coin.BLOOD_MEDUSA,
            Map.ofEntries(
                    Map.entry(20604, 0.06), // Lakin
                    Map.entry(20663, 0.07), // Hatar Hanishee
                    Map.entry(20678, 0.08), // Tortured Undead
                    Map.entry(21003, 0.09), // Grave Lich
                    Map.entry(21283, 0.09), // Bandersnatch
                    Map.entry(21284, 0.09), // Bandersnatch
                    Map.entry(21282, 0.10), // Bandersnatch
                    Map.entry(20957, 0.11), // Nihil Invader
                    Map.entry(20587, 0.13), // Timak Orc Shaman
                    Map.entry(20584, 0.14), // Timak Orc Archer
                    Map.entry(20585, 0.14), // Timak Orc Soldier
                    Map.entry(21008, 0.16), // Doom Archer
                    Map.entry(21526, 0.16), // Wisdom of Splendor
                    Map.entry(21531, 0.16), // Punishment of Splendor
                    Map.entry(21658, 0.16))); // Punishment of Splendor

    private CoinMonsters() {}
}
