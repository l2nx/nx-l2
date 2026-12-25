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
import lombok.Builder;

/**
 * What Grey asks of whoever wants a hunting license.
 *
 * @param instructions the paper with the list
 * @param tasks a hunter chooses among them; each is done with the trophies of all its hunts
 */
@Builder(toBuilder = true)
record LicenseTrial(int instructions, int license, List<List<Hunt>> tasks) {
    static final LicenseTrial FIRST = LicenseTrial.builder()
            .instructions(3695)
            .license(3692)
            .tasks(List.of(
                    List.of(Hunt.builder()
                            .trophy(3709) // Guardian Basilisk Scale
                            .needed(40)
                            .prey(List.of(Prey.of(20550, 0.90))) // Guardian Basilisk
                            .build()),
                    List.of(Hunt.builder()
                            .trophy(3710) // Karut Weed
                            .needed(20)
                            .prey(List.of(
                                    Prey.of(20581, 0.60), // Leto Lizardman Shaman
                                    Prey.of(20582, 0.60))) // Leto Lizardman Overlord
                            .build()),
                    List.of(
                            Hunt.builder()
                                    .trophy(3711) // Haka's Head
                                    .needed(1)
                                    .leader(Leader.builder()
                                            .monster(27140) // Breka Overlord Haka
                                            .trophies(1)
                                            .percent(20)
                                            .followers(Set.of(20271)) // Breka Orc Warrior
                                            .build())
                                    .build(),
                            Hunt.builder()
                                    .trophy(3712) // Jakas' Head
                                    .needed(1)
                                    .leader(Leader.builder()
                                            .monster(27141) // Breka Overlord Jaka
                                            .trophies(1)
                                            .percent(20)
                                            .followers(Set.of(20271)) // Breka Orc Warrior
                                            .build())
                                    .build(),
                            Hunt.builder()
                                    .trophy(3713) // Marka's Head
                                    .needed(1)
                                    .leader(Leader.builder()
                                            .monster(27142) // Breka Overlord Marka
                                            .trophies(1)
                                            .percent(20)
                                            .followers(Set.of(20271)) // Breka Orc Warrior
                                            .build())
                                    .build()),
                    List.of(Hunt.builder()
                            .trophy(3714) // Windsus Aleph Skin
                            .needed(1)
                            .leader(Leader.builder()
                                    .monster(27143) // Windsus Aleph
                                    .trophies(1)
                                    .percent(20)
                                    .followers(Set.of(20553)) // Windsus
                                    .build())
                            .build()),
                    List.of(Hunt.builder()
                            .trophy(3715) // Indigo Spirit Ore
                            .needed(20)
                            .prey(List.of(
                                    Prey.of(20563, 0.60), // Manashen Gargoyle
                                    Prey.of(20565, 0.62))) // Enchanted Stone Golem
                            .build()),
                    List.of(Hunt.builder()
                            .trophy(3716) // Sporesea Seed
                            .needed(30)
                            .prey(List.of(Prey.of(20555, 0.84))) // Giant Fungus
                            .build())))
            .build();

    static final LicenseTrial SECOND = LicenseTrial.builder()
            .instructions(3696)
            .license(3693)
            .tasks(List.of(
                    List.of(Hunt.builder()
                            .trophy(3717) // Timak Orc Totem
                            .needed(20)
                            .prey(List.of(Prey.of(20586, 0.60))) // Timak Orc Warrior
                            .build()),
                    List.of(Hunt.builder()
                            .trophy(3718) // Trisalim Silk
                            .needed(20)
                            .prey(List.of(
                                    Prey.of(20560, 0.60), // Trisalim Spider
                                    Prey.of(20561, 0.60))) // Trisalim Tarantula
                            .build()),
                    List.of(Hunt.builder()
                            .trophy(3719) // Ambrosius Fruit
                            .needed(30)
                            .prey(List.of(
                                    Prey.of(20591, 0.85), // Valley Treant
                                    Prey.of(20597, 0.85))) // Valley Treant Elder
                            .build()),
                    List.of(Hunt.builder()
                            .trophy(3720) // Balefire Crystal
                            .needed(20)
                            .prey(List.of(Prey.of(20675, 0.60))) // Tairim
                            .build()),
                    List.of(Hunt.builder()
                            .trophy(3721) // Imperial Arrowhead
                            .needed(20)
                            .prey(List.of(Prey.of(20660, 0.60))) // Archer of Greed
                            .build()),
                    List.of(
                            Hunt.builder()
                                    .trophy(3722) // Athu's Head
                                    .needed(1)
                                    .leader(Leader.builder()
                                            .monster(27144) // Tarlk Raider Athu
                                            .trophies(1)
                                            .percent(20)
                                            .followers(Set.of(20571)) // Tarlk Bugbear Warrior
                                            .build())
                                    .build(),
                            Hunt.builder()
                                    .trophy(3723) // Lanka's Head
                                    .needed(1)
                                    .leader(Leader.builder()
                                            .monster(27145) // Tarlk Raider Lanka
                                            .trophies(1)
                                            .percent(20)
                                            .followers(Set.of(20571)) // Tarlk Bugbear Warrior
                                            .build())
                                    .build(),
                            Hunt.builder()
                                    .trophy(3724) // Triska's Head
                                    .needed(1)
                                    .leader(Leader.builder()
                                            .monster(27146) // Tarlk Raider Triska
                                            .trophies(1)
                                            .percent(20)
                                            .followers(Set.of(20571)) // Tarlk Bugbear Warrior
                                            .build())
                                    .build(),
                            Hunt.builder()
                                    .trophy(3725) // Motura's Head
                                    .needed(1)
                                    .leader(Leader.builder()
                                            .monster(27147) // Tarlk Raider Motura
                                            .trophies(1)
                                            .percent(20)
                                            .followers(Set.of(20571)) // Tarlk Bugbear Warrior
                                            .build())
                                    .build(),
                            Hunt.builder()
                                    .trophy(3726) // Kalath's Head
                                    .needed(1)
                                    .leader(Leader.builder()
                                            .monster(27148) // Tarlk Raider Kalath
                                            .trophies(1)
                                            .percent(20)
                                            .followers(Set.of(20571)) // Tarlk Bugbear Warrior
                                            .build())
                                    .build())))
            .build();

    List<Hunt> hunts() {
        return tasks.stream().flatMap(List::stream).toList();
    }
}
