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
package app.l2nx.highfive.scripts.instances.CastleDungeon;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.siege.FortContracts;
import app.l2nx.highfive.siege.FortContracts.Answer;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * @author Adry_85
 * @since 2.6.0.0
 */
@RequiredArgsConstructor
public final class CastleDungeon implements Script {
    /** By warden: Gludio, Dion, Giran, Oren, Aden, Innadril, Goddard, Rune, Schuttgart. */
    private static final Map<Integer, Integer> TEMPLATE_IDS = Map.of(
            36403, 13,
            36404, 14,
            36405, 15,
            36406, 16,
            36407, 17,
            36408, 18,
            36409, 19,
            36410, 20,
            36411, 21);

    private static final Map<Integer, List<Integer>> FORTRESSES = Map.of(
            1, List.of(101, 102),
            2, List.of(103),
            3, List.of(104),
            4, List.of(105),
            5, List.of(106, 107),
            6, List.of(108),
            7, List.of(109),
            8, List.of(110),
            9, List.of(111));

    private static final String WELCOME = "36403.html";
    private static final String NO_PARTY = "36403-01.html";
    private static final String STRANGER_IN_THE_PARTY = "36403-02.html";
    private static final String LOCKED = "36403-03.html";
    private static final String SIEGE = "36403-04.html";
    private static final String NO_ANSWER_OF_THE_FORTRESS = "36403-05.html";

    private static final int NEAR_THE_LEADER = 1_000;

    private static final List<Location> ENTRANCES = List.of(
            new Location(12188, -48770, -3008), new Location(12218, -48770, -3008), new Location(12248, -48770, -3008));
    private static final Location PLACE_OF_THE_BOSSES = new Location(11793, -49190, -3008);

    private static final int[] FIRST_BOSSES = {
        25546, // Rhianna the Traitor
        25549, // Tesla the Deceiver
        25552, // Soul Hunter Chakundel
    };
    private static final int[] SECOND_BOSSES = {
        25553, // Durango the Crusher
        25554, // Brutus the Obstinate
        25557, // Ranger Karankawa
        25560, // Sargon the Mad
    };
    private static final int[] THIRD_BOSSES = {
        25563, // Beautiful Atrielle
        25566, // Nagen the Tomboy
        25569, // Jax the Destroyer
    };

    private final Reflections reflections;
    private final Parties parties;
    private final FortContracts contracts;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        List.of(NO_PARTY, STRANGER_IN_THE_PARTY, LOCKED, SIEGE, NO_ANSWER_OF_THE_FORTRESS)
                .forEach(on::requirePage);
        TEMPLATE_IDS.forEach((warden, template) -> {
            final ReflectionScope<Object> prison = reflections.of(template, Object.class, Object::new);
            on.npc(warden).firstTalk(WELCOME).talk(talk -> enter(talk, template, prison));
            prison.npc(on, FIRST_BOSSES)
                    .kill(kill -> bringOneOf(SECOND_BOSSES, kill.npc().getInstanceId()));
            prison.npc(on, SECOND_BOSSES)
                    .kill(kill -> bringOneOf(THIRD_BOSSES, kill.npc().getInstanceId()));
            prison.npc(on, THIRD_BOSSES).kill(kill -> {
                prison.endIn(kill.npc(), GameSettings.REFLECTION.get().closesAfter());
                prison.closeOnceEmpty(kill.npc());
            });
        });
    }

    private void enter(Talk talk, int template, ReflectionScope<Object> prison) {
        final Player player = talk.player();
        final EntryOutcome outcome = prison.enterTogether(
                player,
                parties.partyOf(player),
                _ -> ENTRANCES.get(ClockBridge.random().nextInt(ENTRANCES.size())),
                _ -> mayBegin(talk, template),
                EntryRule.near(NEAR_THE_LEADER));
        if (outcome == EntryOutcome.NEW) {
            bringOneOf(FIRST_BOSSES, player.getInstanceId());
        }
    }

    private boolean mayBegin(Talk talk, int template) {
        if (!parties.leadsParty(talk.player())) {
            talk.player().tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return false;
        }

        final String refusal = refusalOf(talk.player(), talk.npc(), template);
        if (refusal != null) {
            talk.open(refusal);
        }
        return refusal == null;
    }

    private String refusalOf(Player leader, Npc warden, int template) {
        if (leader.getParty() == null) {
            return NO_PARTY;
        }

        final Castle castle = warden.getCastle();
        if (castle.getSiege().isInProgress()) {
            return SIEGE;
        }
        if ((warden.isMyLord(leader) || holds(leader, castle)) && !haveAnswered(castle)) {
            return NO_ANSWER_OF_THE_FORTRESS;
        }

        final List<Player> party = parties.partyOf(leader);
        if (!party.stream().allMatch(member -> holds(member, castle))) {
            return STRANGER_IN_THE_PARTY;
        }
        return party.stream().anyMatch(member -> Reentries.lockedNow(member).contains(template)) ? LOCKED : null;
    }

    private static boolean holds(Player player, Castle castle) {
        return (player.getClan() != null) && (player.getClan().getCastleId() == castle.getResidenceId());
    }

    private boolean haveAnswered(Castle castle) {
        return FORTRESSES.get(castle.getResidenceId()).stream()
                .noneMatch(fortress -> contracts.answerOf(fortress) == Answer.NONE);
    }

    private void bringOneOf(int[] bosses, int prison) {
        spawns.spawn(bosses[ClockBridge.random().nextInt(bosses.length)], PLACE_OF_THE_BOSSES, prison);
    }
}
