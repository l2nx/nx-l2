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
package app.l2nx.highfive.scripts.quests.warden;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.Refusal;
import app.l2nx.highfive.scripts.quests.FortressDungeonPause;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The wardens of the camps under the fortresses serve the clan that holds the fortress, while it is bound to no castle. */
@Component
@RequiredArgsConstructor
public class FortressWardens {
    /** From the Shanty Fortress to the Monastic one, in the order of the fortresses and of the templates. */
    public static final List<Integer> ALL = List.of(
            35666, 35698, 35735, 35767, 35804, 35835, 35867, 35904, 35936, 35974, 36011, 36043, 36081, 36118, 36149,
            36181, 36219, 36257, 36294, 36326, 36364);

    // What Fort says of its relation to the castle.
    private static final int UNDECIDED = 0;
    private static final int BOUND_TO_THE_CASTLE = 2;

    private final Parties parties;

    /**
     * @param stranger for who is not of the clan
     * @param closed while the pause after the last run goes on
     * @param alone for who has no party
     * @param strangerInTheParty names one as {@code %player%}
     */
    @Builder(toBuilder = true)
    public record Pages(
            String stranger, String undecided, String bound, String closed, String alone, String strangerInTheParty) {}

    /** @return {@code null} for a visitor the warden talks to */
    public Refusal refusalOf(Player visitor, Npc warden, Pages pages) {
        final Fort fortress = warden.getFort();
        if ((fortress == null) || !holds(visitor, fortress)) {
            return Refusal.of(pages.stranger());
        }
        return switch (fortress.getFortState()) {
            case UNDECIDED -> Refusal.of(pages.undecided());
            case BOUND_TO_THE_CASTLE -> Refusal.of(pages.bound());
            default -> null;
        };
    }

    /**
     * As {@link #refusalOf}, and what the camp asks beside that.
     *
     * @param template of the dungeon behind this warden
     * @return {@code null} when a party of the clan stands before an open camp
     */
    public Refusal refusalAtTheGate(Player visitor, Npc warden, int template, Pages pages) {
        final Refusal refusal = refusalOf(visitor, warden, pages);
        if (refusal != null) {
            return refusal;
        }
        if (FortressDungeonPause.isOn(template)) {
            return Refusal.of(pages.closed());
        }
        if (visitor.getParty() == null) {
            return Refusal.of(pages.alone());
        }
        return parties.partyOf(visitor).stream()
                .filter(member -> !holds(member, warden.getFort()))
                .findFirst()
                .map(member -> new Refusal(pages.strangerInTheParty(), Map.of("player", member.getName())))
                .orElse(null);
    }

    private static boolean holds(Player player, Fort fortress) {
        return (player.getClan() != null) && (player.getClan().getFortId() == fortress.getResidenceId());
    }
}
