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
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.InstanceScript;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.reflection.EntryRefusals;
import app.l2nx.highfive.util.LocationUtil;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.ArrayUtils;

/**
 * Castle Dungeon instance zone.
 * @author Adry_85
 * @since 2.6.0.0
 */
public class CastleDungeon extends InstanceScript {
    // Locations
    private static final Location[] ENTER_LOC = {
        new Location(12188, -48770, -3008), new Location(12218, -48770, -3008), new Location(12248, -48770, -3008),
    };

    private static final Location RAIDS_LOC = new Location(11793, -49190, -3008, 0);

    // Misc
    private static final Map<Integer, Integer> CASTLE_DUNGEON = new HashMap<>();
    private static final Map<Integer, List<Integer>> FORTRESS = new HashMap<>();

    static {
        CASTLE_DUNGEON.put(36403, 13); // Gludio
        CASTLE_DUNGEON.put(36404, 14); // Dion
        CASTLE_DUNGEON.put(36405, 15); // Giran
        CASTLE_DUNGEON.put(36406, 16); // Oren
        CASTLE_DUNGEON.put(36407, 17); // Aden
        CASTLE_DUNGEON.put(36408, 18); // Innadril
        CASTLE_DUNGEON.put(36409, 19); // Goddard
        CASTLE_DUNGEON.put(36410, 20); // Rune
        CASTLE_DUNGEON.put(36411, 21); // Schuttgart
        FORTRESS.put(1, Arrays.asList(101, 102, 112, 113)); // Gludio Castle
        FORTRESS.put(2, Arrays.asList(103, 112, 114, 115)); // Dion Castle
        FORTRESS.put(3, Arrays.asList(104, 114, 116, 118, 119)); // Giran Castle
        FORTRESS.put(4, Arrays.asList(105, 113, 115, 116, 117)); // Oren Castle
        FORTRESS.put(5, Arrays.asList(106, 107, 117, 118)); // Aden Castle
        FORTRESS.put(6, Arrays.asList(108, 119)); // Innadril Castle
        FORTRESS.put(7, Arrays.asList(109, 117, 120)); // Goddard Castle
        FORTRESS.put(8, Arrays.asList(110, 120, 121)); // Rune Castle
        FORTRESS.put(9, Arrays.asList(111, 121)); // Schuttgart Castle
    }

    // Raid Bosses
    protected static final int[] RAIDS1 = {
        25546, // Rhianna the Traitor
        25549, // Tesla the Deceiver
        25552, // Soul Hunter Chakundel
    };
    protected static final int[] RAIDS2 = {
        25553, // Durango the Crusher
        25554, // Brutus the Obstinate
        25557, // Ranger Karankawa
        25560, // Sargon the Mad
    };
    protected static final int[] RAIDS3 = {
        25563, // Beautiful Atrielle
        25566, // Nagen the Tomboy
        25569, // Jax the Destroyer
    };

    private CastleDungeon() {
        addFirstTalkId(CASTLE_DUNGEON.keySet());
        addStartNpc(CASTLE_DUNGEON.keySet());
        addTalkId(CASTLE_DUNGEON.keySet());
        addKillId(RAIDS1);
        addKillId(RAIDS2);
        addKillId(RAIDS3);
    }

    @Override
    public void onEnterInstance(Player player, InstanceWorld world, boolean firstEntrance) {
        if (firstEntrance) {
            final Party party = player.getParty();
            if (party == null) {
                teleportPlayer(player, getRandomEntry(ENTER_LOC), world.getInstanceId());
                world.addAllowed(player);
            } else {
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    for (Player partyMember : members) {
                        teleportPlayer(partyMember, getRandomEntry(ENTER_LOC), world.getInstanceId());
                        world.addAllowed(partyMember);
                    }
                }
            }

            spawnRaid(world);
        } else {
            teleportPlayer(player, getRandomEntry(ENTER_LOC), world.getInstanceId());
        }
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        return "36403.html";
    }

    @Override
    public void onKill(Npc npc, Player player, boolean isSummon) {
        final InstanceWorld world = InstanceManager.getInstance().getWorld(npc);
        if (world != null) {
            if (ArrayUtils.contains(RAIDS3, npc.getId())) {
                finishInstance(world);
            } else {
                world.incStatus();
                spawnRaid(world);
            }
        }
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final int templateId = CASTLE_DUNGEON.get(npc.getId());
        final InstanceWorld run = InstanceManager.getInstance().getPlayerWorld(player);
        if ((run != null) && (run.getTemplateId() == templateId)) {
            // Who was brought out, dead for too long, may go back.
            enterInstance(player, templateId);
            return super.onTalk(npc, player);
        }

        final Party party = player.getParty();
        if (party == null) {
            return "36403-01.html";
        }
        if (!party.isLeader(player)) {
            player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return null;
        }

        final Castle castle = npc.getCastle();
        if (castle.getSiege().isInProgress()) {
            return "36403-04.html";
        }

        if ((npc.isMyLord(player)
                || ((player.getClan() != null)
                        && (npc.getCastle().getResidenceId() == player.getClan().getCastleId())
                        && (player.getClan().getCastleId() > 0)))) {
            final int numFort = ((castle.getResidenceId() == 1) || (castle.getResidenceId() == 5)) ? 2 : 1;
            final List<Integer> fort = FORTRESS.get(castle.getResidenceId());
            for (int i = 0; i < numFort; i++) {
                final Fort fortress = FortManager.getInstance().getFortById(fort.get(i));
                if (fortress.getFortState() == 0) {
                    return "36403-05.html";
                }
            }
        }

        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player partyMember : members) {
                if ((partyMember.getClan() == null)
                        || (partyMember.getClan().getCastleId() != castle.getResidenceId())) {
                    return "36403-02.html";
                }

                if (ClockBridge.wallMillis()
                        < InstanceManager.getInstance().getInstanceTime(partyMember, CASTLE_DUNGEON.get(npc.getId()))) {
                    return "36403-03.html";
                }

                if (!LocationUtil.checkIfInRange(1000, player, partyMember, true)) {
                    EntryRefusals.tell(
                            player,
                            party,
                            MessageShown.builder(
                                            MessageKey
                                                    .C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED)
                                    .player(partyMember.getAppearance().getVisibleName())
                                    .build());
                    return null;
                }
            }
        }

        enterInstance(player, templateId);
        return super.onTalk(npc, player);
    }

    protected void spawnRaid(InstanceWorld world) {
        int spawnId;
        if (world.getStatus() == 0) {
            spawnId = getRandomEntry(RAIDS1);
        } else if (world.getStatus() == 1) {
            spawnId = getRandomEntry(RAIDS2);
        } else {
            spawnId = getRandomEntry(RAIDS3);
        }

        addSpawn(spawnId, RAIDS_LOC, false, 0, false, world.getInstanceId());
    }

    public static void main(String[] args) {
        new CastleDungeon();
    }
}
