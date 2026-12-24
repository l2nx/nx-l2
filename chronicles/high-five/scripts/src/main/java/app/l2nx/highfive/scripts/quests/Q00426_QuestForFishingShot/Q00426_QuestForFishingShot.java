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
package app.l2nx.highfive.scripts.quests.Q00426_QuestForFishingShot;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Quest for Fishing Shot (426)<br>
 * @author Zealar
 */
@RequiredArgsConstructor
public final class Q00426_QuestForFishingShot implements Script {
    // NPCs
    private static final int[] FISHING_GUILD_MEMBERS = {
        31562, // Klufe
        31563, // Perelin
        31564, // Mishini
        31565, // Ogord
        31566, // Ropfi
        31567, // Bleaker
        31568, // Pamfus
        31569, // Cyano
        31570, // Lanosco
        31571, // Hufs
        31572, // O'Fulle
        31573, // Monakan
        31574, // Willie
        31575, // Litulon
        31576, // Berix
        31577, // Linnaeus
        31578, // Hilgendorf
        31579, // Klaus
        31696, // Platis
        31697, // Eindarkner
        31989, // Batidae
        32007, // Galba
        32348, // Burang
    };

    // Monsters
    private static final Map<Integer, Fluid> MONSTERS = Map.ofEntries(
            Map.entry(20005, new Fluid(0.046, 1)), // Imp Elder
            Map.entry(20013, new Fluid(0.101, 1)), // Dryad
            Map.entry(20016, new Fluid(0.101, 1)), // Stone Golem
            Map.entry(20017, new Fluid(0.116, 1)), // Vuku Orc Fighter
            Map.entry(20030, new Fluid(0.106, 1)), // Langk Lizardman
            Map.entry(20132, new Fluid(0.071, 1)), // Werewolf
            Map.entry(20038, new Fluid(0.136, 1)), // Venomous Spider
            Map.entry(20044, new Fluid(0.126, 1)), // Lirein Elder
            Map.entry(20046, new Fluid(0.101, 1)), // Stink Zombie
            Map.entry(20047, new Fluid(0.101, 1)), // Sukar Wererat Leader
            Map.entry(20050, new Fluid(0.141, 1)), // Arachnid Predator
            Map.entry(20058, new Fluid(0.141, 1)), // Ol Mahum Guard
            Map.entry(20063, new Fluid(0.161, 1)), // Ol Mahum Shooter
            Map.entry(20066, new Fluid(0.171, 1)), // Ol Mahum Captain
            Map.entry(20070, new Fluid(0.181, 1)), // Lesser Basilisk
            Map.entry(20074, new Fluid(0.196, 1)), // Androscorpio
            Map.entry(20077, new Fluid(0.206, 1)), // Androscorpio Hunter
            Map.entry(20078, new Fluid(0.206, 1)), // Whispering Wind
            Map.entry(20079, new Fluid(0.206, 1)), // Ant
            Map.entry(20080, new Fluid(0.221, 1)), // Ant Captain
            Map.entry(20081, new Fluid(0.371, 1)), // Ant Overseer
            Map.entry(20083, new Fluid(0.246, 1)), // Granite Golem
            Map.entry(20084, new Fluid(0.256, 1)), // Ant Patrol
            Map.entry(20085, new Fluid(0.266, 1)), // Puncher
            Map.entry(20087, new Fluid(0.566, 1)), // Ant Soldier
            Map.entry(20088, new Fluid(0.606, 1)), // Ant Warrior Captain
            Map.entry(20089, new Fluid(0.251, 1)), // Noble Ant
            Map.entry(20100, new Fluid(0.086, 1)), // Skeleton Archer
            Map.entry(20103, new Fluid(0.111, 1)), // Giant Spider
            Map.entry(20105, new Fluid(0.111, 1)), // Dark Horror
            Map.entry(20115, new Fluid(0.191, 1)), // Undine Noble
            Map.entry(20120, new Fluid(0.021, 1)), // Wolf
            Map.entry(20131, new Fluid(0.046, 1)), // Orc Grunt
            Map.entry(20135, new Fluid(0.361, 1)), // Alligator
            Map.entry(20157, new Fluid(0.236, 1)), // Marsh Stakato
            Map.entry(20162, new Fluid(0.196, 1)), // Ogre
            Map.entry(20176, new Fluid(0.281, 1)), // Wyrm
            Map.entry(20211, new Fluid(0.171, 1)), // Ol Mahum Captain
            Map.entry(20225, new Fluid(0.161, 1)), // Giant Mist Leech
            Map.entry(20227, new Fluid(0.181, 1)), // Horror Mist Ripper
            Map.entry(20230, new Fluid(0.261, 1)), // Marsh Stakato Worker
            Map.entry(20232, new Fluid(0.246, 1)), // Marsh Stakato Soldier
            Map.entry(20234, new Fluid(0.291, 1)), // Marsh Stakato Drone
            Map.entry(20241, new Fluid(0.701, 1)), // Hunter Gargoyle
            Map.entry(20267, new Fluid(0.216, 1)), // Breka Orc
            Map.entry(20268, new Fluid(0.296, 1)), // Breka Orc Archer
            Map.entry(20269, new Fluid(0.256, 1)), // Breka Orc Shaman
            Map.entry(20270, new Fluid(0.366, 1)), // Breka Orc Overlord
            Map.entry(20271, new Fluid(0.296, 1)), // Breka Orc Warrior
            Map.entry(20286, new Fluid(0.701, 1)), // Hunter Gargoyle
            Map.entry(20308, new Fluid(0.111, 1)), // Hook Spider
            Map.entry(20312, new Fluid(0.046, 1)), // Rakeclaw Imp Hunter
            Map.entry(20317, new Fluid(0.021, 1)), // Black Wolf
            Map.entry(20324, new Fluid(0.086, 1)), // Goblin Brigand Lieutenant
            Map.entry(20333, new Fluid(0.101, 1)), // Greystone Golem
            Map.entry(20341, new Fluid(0.101, 1)), // Undead Slave
            Map.entry(20346, new Fluid(0.086, 1)), // Darkstone Golem
            Map.entry(20349, new Fluid(0.851, 1)), // Cave Bat
            Map.entry(20356, new Fluid(0.166, 1)), // Langk Lizardman Leader
            Map.entry(20357, new Fluid(0.141, 1)), // Langk Lizardman Lieutenant
            Map.entry(20363, new Fluid(0.071, 1)), // Maraku Werewolf
            Map.entry(20368, new Fluid(0.086, 1)), // Grave Keeper
            Map.entry(20371, new Fluid(0.101, 1)), // Mist Terror
            Map.entry(20386, new Fluid(0.086, 1)), // Balor Orc Fighter
            Map.entry(20389, new Fluid(0.091, 1)), // Boogle Ratman
            Map.entry(20403, new Fluid(0.111, 1)), // Hunter Tarantula
            Map.entry(20404, new Fluid(0.096, 1)), // Silent Horror
            Map.entry(20433, new Fluid(0.101, 1)), // Festering Bat
            Map.entry(20436, new Fluid(0.141, 1)), // Ol Mahum Supplier
            Map.entry(20448, new Fluid(0.046, 1)), // Utuku Orc Grunt
            Map.entry(20456, new Fluid(0.021, 1)), // Ashen Wolf
            Map.entry(20463, new Fluid(0.086, 1)), // Dungeon Skeleton Archer
            Map.entry(20470, new Fluid(0.046, 1)), // Kaboo Orc Grunt
            Map.entry(20471, new Fluid(0.086, 1)), // Kaboo Orc Fighter
            Map.entry(20475, new Fluid(0.021, 1)), // Kasha Wolf
            Map.entry(20478, new Fluid(0.111, 1)), // Kasha Blade Spider
            Map.entry(20487, new Fluid(0.091, 1)), // Kuruka Ratman
            Map.entry(20511, new Fluid(0.101, 1)), // Pitchstone Golem
            Map.entry(20525, new Fluid(0.021, 1)), // Gray Wolf
            Map.entry(20528, new Fluid(0.101, 1)), // Goblin Lord
            Map.entry(20536, new Fluid(0.016, 1)), // Elder Brown Keltir
            Map.entry(20537, new Fluid(0.016, 1)), // Elder Red Keltir
            Map.entry(20538, new Fluid(0.016, 1)), // Elder Prairie Keltir
            Map.entry(20539, new Fluid(0.016, 1)), // Elder Longtail Keltir
            Map.entry(20544, new Fluid(0.016, 1)), // Elder Keltir
            Map.entry(20550, new Fluid(0.301, 1)), // Guardian Basilisk
            Map.entry(20551, new Fluid(0.301, 1)), // Road Scavenger
            Map.entry(20552, new Fluid(0.651, 1)), // Fettered Soul
            Map.entry(20553, new Fluid(0.336, 1)), // Windsus
            Map.entry(20554, new Fluid(0.391, 1)), // Grandis
            Map.entry(20555, new Fluid(0.351, 1)), // Giant Fungus
            Map.entry(20557, new Fluid(0.391, 1)), // Dire Wyrm
            Map.entry(20559, new Fluid(0.421, 1)), // Rotting Golem
            Map.entry(20560, new Fluid(0.441, 1)), // Trisalim Spider
            Map.entry(20562, new Fluid(0.486, 1)), // Spore Zombie
            Map.entry(20573, new Fluid(0.546, 1)), // Tarlk Basilisk
            Map.entry(20575, new Fluid(0.646, 1)), // Oel Mahum Warrior
            Map.entry(20630, new Fluid(0.351, 1)), // Taik Orc
            Map.entry(20632, new Fluid(0.476, 1)), // Taik Orc Warrior
            Map.entry(20634, new Fluid(0.961, 1)), // Taik Orc Captain
            Map.entry(20636, new Fluid(0.496, 1)), // Forest of Mirrors Ghost
            Map.entry(20638, new Fluid(0.541, 1)), // Forest of Mirrors Ghost
            Map.entry(20641, new Fluid(0.681, 1)), // Harit Lizardman Grunt
            Map.entry(20643, new Fluid(0.661, 1)), // Harit Lizardman Warrior
            Map.entry(20644, new Fluid(0.646, 1)), // Harit Lizardman Shaman
            Map.entry(20659, new Fluid(0.441, 1)), // Grave Wanderer
            Map.entry(20661, new Fluid(0.576, 1)), // Hatar Ratman Thief
            Map.entry(20663, new Fluid(0.526, 1)), // Hatar Hanishee
            Map.entry(20665, new Fluid(0.681, 1)), // Taik Orc Supply
            Map.entry(20667, new Fluid(0.731, 1)), // Farcran
            Map.entry(20766, new Fluid(0.211, 1)), // Scout of the Plains
            Map.entry(20781, new Fluid(0.271, 1)), // Delu Lizardman Shaman
            Map.entry(20783, new Fluid(0.141, 1)), // Dread Wolf
            Map.entry(20784, new Fluid(0.156, 1)), // Tasaba Lizardman
            Map.entry(20786, new Fluid(0.171, 1)), // Lienrik
            Map.entry(20788, new Fluid(0.326, 1)), // Rakul
            Map.entry(20790, new Fluid(0.391, 1)), // Dailaon
            Map.entry(20792, new Fluid(0.621, 1)), // Farhite
            Map.entry(20794, new Fluid(0.636, 1)), // Blade Stakato
            Map.entry(20796, new Fluid(0.641, 1)), // Blade Stakato Warrior
            Map.entry(20798, new Fluid(0.851, 1)), // Water Giant
            Map.entry(20800, new Fluid(0.741, 1)), // Eva's Seeker
            Map.entry(20802, new Fluid(0.901, 1)), // Theeder Mage
            Map.entry(20804, new Fluid(0.776, 1)), // Crokian Lad
            Map.entry(20806, new Fluid(0.806, 1)), // Crokian Lad Warrior
            Map.entry(20833, new Fluid(0.456, 1)), // Zaken's Archer
            Map.entry(20834, new Fluid(0.681, 1)), // Mardian
            Map.entry(20836, new Fluid(0.786, 1)), // Pirate Zombie
            Map.entry(20837, new Fluid(0.836, 1)), // Tainted Ogre
            Map.entry(20839, new Fluid(0.431, 1)), // Unpleasant Humming
            Map.entry(20841, new Fluid(0.461, 1)), // Fiend Archer
            Map.entry(20845, new Fluid(0.606, 1)), // Pirate Zombie Captain
            Map.entry(20847, new Fluid(0.571, 1)), // Veil Master
            Map.entry(20849, new Fluid(0.586, 1)), // Light Worm
            Map.entry(20936, new Fluid(0.291, 1)), // Tanor Silenos
            Map.entry(20937, new Fluid(0.316, 1)), // Tanor Silenos Grunt
            Map.entry(20939, new Fluid(0.386, 1)), // Tanor Silenos Warrior
            Map.entry(20940, new Fluid(0.501, 1)), // Tanor Silenos Shaman
            Map.entry(20941, new Fluid(0.461, 1)), // Tanor Silenos Chieftain
            Map.entry(20943, new Fluid(0.346, 1)), // Nightmare Keeper
            Map.entry(20944, new Fluid(0.336, 1)), // Nightmare Lord
            Map.entry(21100, new Fluid(0.126, 1)), // Langk Lizardman Sentinel
            Map.entry(21101, new Fluid(0.156, 1)), // Langk Lizardman Shaman
            Map.entry(21103, new Fluid(0.216, 1)), // Roughly Hewn Rock Golem
            Map.entry(21105, new Fluid(0.311, 1)), // Delu Lizardman Special Agent
            Map.entry(21107, new Fluid(0.601, 1)), // Delu Lizardman Commander
            Map.entry(21117, new Fluid(0.121, 1)), // Kasha Imp
            Map.entry(21023, new Fluid(0.171, 1)), // Sobbing Wind
            Map.entry(21024, new Fluid(0.176, 1)), // Babbling Wind
            Map.entry(21025, new Fluid(0.186, 1)), // Giggling Wind
            Map.entry(21026, new Fluid(0.201, 1)), // Singing Wind
            Map.entry(21034, new Fluid(0.196, 1)), // Ogre
            Map.entry(21125, new Fluid(0.013, 1)), // Northern Trimden
            Map.entry(21520, new Fluid(0.881, 1)), // Eye of Splendor
            Map.entry(21526, new Fluid(0.971, 1)), // Wisdom of Splendor
            Map.entry(21536, new Fluid(0.986, 1)), // Crown of Splendor
            Map.entry(21602, new Fluid(0.556, 1)), // Zaken's Pikeman
            Map.entry(21603, new Fluid(0.751, 1)), // Zaken's Pikeman
            Map.entry(21605, new Fluid(0.621, 1)), // Zaken's Archer
            Map.entry(21606, new Fluid(0.876, 1)), // Zaken's Archer
            Map.entry(21611, new Fluid(0.591, 1)), // Unpleasant Humming
            Map.entry(21612, new Fluid(0.836, 1)), // Unpleasant Humming
            Map.entry(21617, new Fluid(0.616, 1)), // Fiend Archer
            Map.entry(21618, new Fluid(0.876, 1)), // Fiend Archer
            Map.entry(21635, new Fluid(0.776, 1)), // Veil Master
            Map.entry(21638, new Fluid(0.166, 1)), // Dread Wolf
            Map.entry(21639, new Fluid(0.186, 1)), // Tasaba Lizardman
            Map.entry(21641, new Fluid(0.196, 1)), // Ogre
            Map.entry(21644, new Fluid(0.171, 1)), // Lienrik
            Map.entry(22231, new Fluid(0.011, 1)), // Dominant Grey Keltir
            Map.entry(22233, new Fluid(0.021, 1)), // Dominant Black Wolf
            Map.entry(22234, new Fluid(0.031, 1)), // Green Goblin
            Map.entry(22235, new Fluid(0.036, 1)), // Mountain Werewolf
            Map.entry(22237, new Fluid(0.056, 1)), // Mountain Fungus
            Map.entry(22238, new Fluid(0.071, 1)), // Mountain Werewolf Chief
            Map.entry(22241, new Fluid(0.081, 1)), // Colossus
            Map.entry(22244, new Fluid(0.091, 1)), // Crimson Spider
            Map.entry(22247, new Fluid(0.091, 1)), // Grotto Golem
            Map.entry(22250, new Fluid(0.091, 1)), // Grotto Leopard
            Map.entry(22252, new Fluid(0.096, 1)), // Grotto Grizzly
            Map.entry(20579, new Fluid(0.421, 2)), // Leto Lizardman Soldier
            Map.entry(20639, new Fluid(0.281, 2)), // Mirror
            Map.entry(20646, new Fluid(0.146, 2)), // Halingka
            Map.entry(20648, new Fluid(0.121, 2)), // Paliote
            Map.entry(20650, new Fluid(0.461, 2)), // Kranrot
            Map.entry(20651, new Fluid(0.261, 2)), // Gamlin
            Map.entry(20652, new Fluid(0.336, 2)), // Leogul
            Map.entry(20657, new Fluid(0.631, 2)), // Lesser Giant Mage
            Map.entry(20658, new Fluid(0.571, 2)), // Lesser Giant Elder
            Map.entry(20808, new Fluid(0.051, 2)), // Nos Lad
            Map.entry(20809, new Fluid(0.866, 2)), // Ghost of the Tower
            Map.entry(20832, new Fluid(0.701, 2)), // Zaken's Pikeman
            Map.entry(20979, new Fluid(0.981, 2)), // Elmoradan's Maid
            Map.entry(20991, new Fluid(0.666, 2)), // Swamp Tribe
            Map.entry(20994, new Fluid(0.591, 2)), // Garden Guard Leader
            Map.entry(21261, new Fluid(0.171, 2)), // Ol Mahum Transcender
            Map.entry(21263, new Fluid(0.796, 2)), // Ol Mahum Transcender
            Map.entry(21508, new Fluid(0.101, 2)), // Splinter Stakato
            Map.entry(21510, new Fluid(0.281, 2)), // Splinter Stakato Soldier
            Map.entry(21511, new Fluid(0.996, 2)), // Splinter Stakato Drone
            Map.entry(21512, new Fluid(0.996, 2)), // Splinter Stakato Drone
            Map.entry(21514, new Fluid(0.186, 2)), // Needle Stakato Worker
            Map.entry(21516, new Fluid(0.496, 2)), // Needle Stakato Drone
            Map.entry(21517, new Fluid(0.496, 2)), // Needle Stakato Drone
            Map.entry(21518, new Fluid(0.256, 2)), // Frenzy Stakato Soldier
            Map.entry(21636, new Fluid(0.951, 2)), // Veil Master
            Map.entry(20655, new Fluid(0.111, 3)), // Lesser Giant Shooter
            Map.entry(20656, new Fluid(0.151, 3)), // Lesser Giant Scout
            Map.entry(20772, new Fluid(0.106, 3)), // Barif's Pet
            Map.entry(20810, new Fluid(0.051, 3)), // Hallate's Seer
            Map.entry(20812, new Fluid(0.491, 3)), // Archer of Despair
            Map.entry(20814, new Fluid(0.776, 3)), // Blader of Despair
            Map.entry(20816, new Fluid(0.876, 3)), // Hallate's Royal Guard
            Map.entry(20819, new Fluid(0.281, 3)), // Archer of Abyss
            Map.entry(20955, new Fluid(0.671, 3)), // Ghostly Warrior
            Map.entry(20978, new Fluid(0.556, 3)), // Elmoradan's Archer Escort
            Map.entry(21058, new Fluid(0.356, 3)), // Beast Lord
            Map.entry(21060, new Fluid(0.046, 3)), // Beast Seer
            Map.entry(21075, new Fluid(0.111, 3)), // Slaughter Bathin
            Map.entry(21078, new Fluid(0.611, 3)), // Magus Valac
            Map.entry(21081, new Fluid(0.956, 3)), // Power Angel Amon
            Map.entry(21264, new Fluid(0.921, 3)), // Ol Mahum Transcender
            Map.entry(20815, new Fluid(0.206, 4)), // Hound Dog of Hallate
            Map.entry(20822, new Fluid(0.101, 4)), // Hallate's Maid
            Map.entry(20824, new Fluid(0.666, 4)), // Hallate's Commander
            Map.entry(20825, new Fluid(0.621, 4)), // Hallate's Inspector
            Map.entry(20983, new Fluid(0.206, 4)), // Binder
            Map.entry(21314, new Fluid(0.146, 4)), // Hot Springs Bandersnatchling
            Map.entry(21316, new Fluid(0.236, 4)), // Hot Springs Flava
            Map.entry(21318, new Fluid(0.281, 4)), // Hot Springs Antelope
            Map.entry(21320, new Fluid(0.356, 4)), // Hot Springs Yeti
            Map.entry(21322, new Fluid(0.431, 4)), // Hot Springs Bandersnatch
            Map.entry(21376, new Fluid(0.281, 4)), // Scarlet Stakato Worker
            Map.entry(21378, new Fluid(0.376, 4)), // Scarlet Stakato Noble
            Map.entry(21380, new Fluid(0.376, 4)), // Tepra Scarab
            Map.entry(21387, new Fluid(0.641, 4)), // Arimanes of Destruction
            Map.entry(21393, new Fluid(0.936, 4)), // Magma Drake
            Map.entry(21395, new Fluid(0.856, 4)), // Elder Lavasaurus
            Map.entry(21652, new Fluid(0.376, 4)), // Scarlet Stakato Noble
            Map.entry(21655, new Fluid(0.641, 4)), // Arimanes of Destruction
            Map.entry(21657, new Fluid(0.936, 4)), // Magma Drake
            Map.entry(20828, new Fluid(0.936, 5)), // Platinum Tribe Shaman
            Map.entry(21061, new Fluid(0.531, 5)), // Hallate's Guardian
            Map.entry(21069, new Fluid(0.826, 5)), // Platinum Guardian Prefect
            Map.entry(21382, new Fluid(0.126, 5)), // Mercenary of Destruction
            Map.entry(21384, new Fluid(0.401, 5)), // Necromancer of Destruction
            Map.entry(21390, new Fluid(0.751, 5)), // Ashuras of Destruction
            Map.entry(21654, new Fluid(0.401, 5)), // Necromancer of Destruction
            Map.entry(21656, new Fluid(0.751, 5)), // Ashuras of Destruction
            Map.entry(22634, new Fluid(0.281, 4)), // Scarlet Stakato Worker
            Map.entry(22636, new Fluid(0.376, 4)), // Scarlet Stakato Noble
            Map.entry(22638, new Fluid(0.376, 4)), // Tepra Scarab
            Map.entry(22640, new Fluid(0.126, 5)), // Mercenary of Destruction
            Map.entry(22644, new Fluid(0.641, 4)), // Arimanes of Destruction
            Map.entry(22646, new Fluid(0.751, 5)), // Ashuras of Destruction
            Map.entry(22649, new Fluid(0.936, 4))); // Magma Drake

    /** They always leave the fluid; the chance is for one more. */
    private static final Map<Integer, Fluid> GENEROUS_MONSTERS = Map.ofEntries(
            Map.entry(20829, new Fluid(0.116, 6)), // Platinum Tribe Overlord
            Map.entry(20859, new Fluid(0.891, 8)), // Guardian Angel
            Map.entry(21066, new Fluid(0.006, 5)), // Platinum Guardian Shaman
            Map.entry(21068, new Fluid(0.566, 11)), // Guardian Archangel
            Map.entry(21071, new Fluid(0.401, 12))); // Seal Archangel

    // Item
    private static final int SWEET_FLUID = 7586;

    // Misc
    private static final int LOTS_OF_THE_KILLER = 2;
    private static final int NO_LIMIT = 0;

    /** The regions and what lives there; {@code 06.html} is the list of the regions. */
    private static final String[] MONSTER_LISTS = {
        "06.html",
        "09.html",
        "10.html",
        "11.html",
        "12.html",
        "13.html",
        "13a.html",
        "14.html",
        "15.html",
        "16.html",
        "17.html",
        "18.html",
        "19.html",
        "20.html",
        "21.html",
        "21a.html",
        "22.html",
        "23.html",
        "24.html",
        "25.html",
        "26.html",
        "27.html",
        "28.html",
        "29.html",
        "30.html",
        "31.html",
        "32.html",
        "33.html",
        "34.html",
        "35a.html",
        "36a.html",
        "37.html",
        "38.html",
        "39.html",
        "40.html",
        "41.html",
        "42.html",
        "43.html",
        "44.html",
        "45.html",
        "46.html",
        "47.html",
        "48.html",
        "50.html",
        "53.html",
    };

    /** @param chance as a part of 1 */
    @Builder(toBuilder = true)
    private record Fluid(double chance, int count) {}

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 426).items(SWEET_FLUID);

        for (int npc : FISHING_GUILD_MEMBERS) {
            quest.start(npc).offer("01.htm").accept("QUEST_ACEPT", click -> click.open("03.htm"));
            quest.talk(npc)
                    .atAnyStep()
                    .run(talk -> talk.open(items.has(talk.player(), SWEET_FLUID) ? "05.html" : "04.html"));
            quest.link(npc, "1").atAnyStep().run(click -> click.open("06.html"));
            quest.link(npc, MONSTER_LISTS).atAnyStep().open();
            quest.link(npc, "2").atAnyStep().run(click -> click.open("07.html"));
            quest.link(npc, "3").atAnyStep().run(click -> {
                click.progress().drop();
                click.open("08.html");
            });
        }

        MONSTERS.forEach((monster, fluid) -> quest.kill(monster)
                .atAnyStep()
                .byRandomMemberWithKillerLots(LOTS_OF_THE_KILLER)
                .run(kill -> collect(kill, fluid.count(), fluid.chance())));
        GENEROUS_MONSTERS.forEach((monster, fluid) -> quest.kill(monster)
                .atAnyStep()
                .byRandomMemberWithKillerLots(LOTS_OF_THE_KILLER)
                .run(kill -> collectFromAGenerousMonster(kill, fluid)));
    }

    private void collect(QuestKill kill, int count, double chance) {
        items.collect(kill.player(), kill.npc(), SWEET_FLUID, count, NO_LIMIT, chance);
    }

    private void collectFromAGenerousMonster(QuestKill kill, Fluid fluid) {
        final int oneMore = ClockBridge.random().nextDouble() < fluid.chance() ? 1 : 0;
        collect(kill, fluid.count() + oneMore, 1);
    }
}
