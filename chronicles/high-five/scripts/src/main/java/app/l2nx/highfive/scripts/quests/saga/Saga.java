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
package app.l2nx.highfive.scripts.quests.saga;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * What makes one quest for a third class differ from the others: the course is the same, {@link SagaCourse}.
 *
 * @param classes the third class of each second class the quest is for
 * @param firstLine the number of the first of the 18 lines the client keeps for the quest
 * @param tablets the six Tablets of Vision, in their order
 * @param amulets one for each tablet, in the same order
 * @param material what the crystal needs besides, {@code null} for nothing
 * @param spectre who comes at the third tablet
 * @param rival whom the ally fights at the sixth tablet
 */
@Builder(toBuilder = true)
public record Saga(
        int questId,
        Map<PlayerClass, PlayerClass> classes,
        int firstLine,
        int master,
        int crystalSmith,
        int informant,
        int stoneReader,
        int hunter,
        int ally,
        List<Integer> tablets,
        int letter,
        int crystal,
        int halishaMark,
        List<Integer> amulets,
        Integer material,
        int spectre,
        int archon,
        int rival,
        Location spectrePlace,
        Location rivalPlace,
        Location allyPlace) {
    boolean isFor(Player player) {
        return classes.containsKey(player.getPlayerClass());
    }

    /** The Kamael hear their master out before they begin and before they change. */
    boolean isOfKamael() {
        return classes.keySet().stream().anyMatch(before -> before.getRace() == Race.KAMAEL);
    }

    NpcStringId line(Line line) {
        return NpcStringId.of(firstLine + line.ordinal());
    }

    /** The lines of a quest, in the order of the client. */
    enum Line {
        SPECTRE_COMES,
        SPECTRE_LEAVES,
        SPECTRE_DIES,
        ARCHON_COMES,
        ARCHON_DIES,
        ARCHON_IS_DISTURBED,
        ARCHON_LEAVES,
        ALLY_COMES,
        ALLY_CALLS_FOR_HELP,
        ALLY_URGES,
        ALLY_URGES_AGAIN,
        ALLY_LEAVES,
        ALLY_GIVES_UP,
        ALLY_SAYS_GOODBYE,
        RIVAL_COMES,
        RIVAL_LEAVES,
        RIVAL_IS_STRUCK,
        RIVAL_IS_DEFEATED
    }
}
