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
package app.l2nx.highfive.scripts.village_master.FirstClassTransferTalk;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.stream.Stream;

/** The head masters of the villages where characters begin tell of the first class transfer, and transfer nobody. */
public final class FirstClassTransferTalk implements Script {
    private static final String FIGHTER = "fighter";
    private static final String MYSTIC = "mystic";

    private static final List<HeadMaster> HEAD_MASTERS = List.of(
            // Blitz, Biotin, Asterios, Thifiell, Kakai, Reed, Bronk
            new HeadMaster(30026, Race.HUMAN, List.of(FIGHTER), parts("warrior", "knight", "rogue")),
            new HeadMaster(30031, Race.HUMAN, List.of(MYSTIC), parts("human_wizard", "cleric")),
            new HeadMaster(
                    30154,
                    Race.ELF,
                    List.of(FIGHTER, MYSTIC),
                    parts("elven_knight", "elven_scout", "elven_wizard", "elven_oracle")),
            new HeadMaster(
                    30358,
                    Race.DARK_ELF,
                    List.of(FIGHTER, MYSTIC),
                    parts("palus_knight", "assassin", "dark_wizard", "shillien_oracle")),
            new HeadMaster(30565, Race.ORC, List.of(FIGHTER, MYSTIC), parts("orc_raider", "monk", "orc_shaman")),
            new HeadMaster(30520, Race.DWARF, List.of(FIGHTER), List.of("artisan", "scavenger_01", "scavenger_02")),
            new HeadMaster(30525, Race.DWARF, List.of(FIGHTER), List.of("scavenger", "artisan_01", "artisan_02")),
            // Kamael Village: Rivian, Took, Prana, Aldenia, Moka, Fisler, Devon, Hoffa
            new HeadMaster(
                    32147,
                    Race.ELF,
                    List.of(FIGHTER, MYSTIC),
                    parts("elven_knight", "elven_scout", "elven_wizard", "oracle")),
            new HeadMaster(32150, Race.ORC, List.of(FIGHTER, MYSTIC), parts("orc_raider", "orc_monk", "orc_shaman")),
            new HeadMaster(32153, Race.HUMAN, List.of(MYSTIC), parts("wizard", "cleric")),
            new HeadMaster(32154, Race.HUMAN, List.of(FIGHTER), parts("warrior", "knight", "rogue")),
            new HeadMaster(32157, Race.DWARF, List.of(FIGHTER), List.of("scavenger", "artisan_01", "artisan_02")),
            new HeadMaster(32158, Race.DWARF, List.of(FIGHTER), List.of("artisan", "scavenger_01", "scavenger_02")),
            new HeadMaster(
                    32160,
                    Race.DARK_ELF,
                    List.of(FIGHTER, MYSTIC),
                    parts("palus_knight", "assassin", "dark_wizard", "shillien_oracle")),
            new HeadMaster(32171, Race.DWARF, List.of(FIGHTER), List.of("artisan", "scavenger_01", "scavenger_02")));

    /**
     * @param beginners whom they tell of the classes to choose from
     * @param classes the pages about those classes
     */
    private record HeadMaster(int npcId, Race race, List<String> beginners, List<String> classes) {
        String greet(PlayerClass played) {
            if (played.getRace() != race) {
                return page("no");
            }
            return page(
                    switch (played.level()) {
                        case 0 -> {
                            final String beginner = played.isMage() ? MYSTIC : FIGHTER;
                            yield beginners.contains(beginner) ? beginner : "no";
                        }
                        case 1 -> "transfer_1";
                        default -> "transfer_2";
                    });
        }

        String page(String name) {
            return npcId + "_" + name + ".html";
        }
    }

    /** Each class has two pages. */
    private static List<String> parts(String... classes) {
        return Stream.of(classes)
                .flatMap(name -> Stream.of(name + "_01", name + "_02"))
                .toList();
    }

    @Override
    public void register(ScriptRegistration on) {
        for (HeadMaster master : HEAD_MASTERS) {
            Stream.of("no", "transfer_1", "transfer_2").map(master::page).forEach(on::requirePage);
            on.npc(master.npcId())
                    .talk(talk -> talk.open(master.greet(talk.player().getPlayerClass())))
                    .pages(Stream.concat(master.beginners().stream(), master.classes().stream())
                            .map(master::page)
                            .toArray(String[]::new));
        }
    }
}
