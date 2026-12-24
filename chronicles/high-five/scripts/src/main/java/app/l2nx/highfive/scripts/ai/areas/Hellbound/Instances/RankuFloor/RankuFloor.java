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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.Instances.RankuFloor;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.InstanceScript;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.reflection.EntryRefusals;
import app.l2nx.highfive.util.LocationUtil;

/**
 * Tower of Infinitum (10th Floor) instance zone.
 * @author GKR
 */
public class RankuFloor extends InstanceScript {
    // NPCs
    private static final int GK_9 = 32752;
    private static final int CUBE = 32374;
    private static final int RANKU = 25542;

    // Item
    private static final int SEAL_BREAKER_10 = 15516;

    // Locations
    private static final Location ENTRY_POINT = new Location(-19008, 277024, -15000);
    private static final Location EXIT_POINT = new Location(-19008, 277122, -13376);

    // Misc
    private static final int TEMPLATE_ID = 143;
    private static final int MIN_LV = 78;

    public RankuFloor() {
        addStartNpc(GK_9, CUBE);
        addTalkId(GK_9, CUBE);
        addKillId(RANKU);
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        String htmltext = null;
        if (npc.getId() == GK_9) {
            if (!player.isGM()) {
                final Party party = player.getParty();
                if (party == null) {
                    htmltext = "gk-noparty.htm";
                } else if (!party.isLeader(player)) {
                    htmltext = "gk-noleader.htm";
                }
            }

            if (htmltext == null) {
                enterInstance(player, TEMPLATE_ID);
            }
        } else if (npc.getId() == CUBE) {
            final InstanceWorld world = InstanceManager.getInstance().getWorld(npc);
            if (world != null) {
                teleportPlayer(player, EXIT_POINT, 0);
            }
        }

        return htmltext;
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        final int instanceId = npc.getInstanceId();
        if (instanceId > 0) {
            final Instance inst = InstanceManager.getInstance().getInstance(instanceId);
            final InstanceWorld world = InstanceManager.getInstance().getWorld(npc);
            inst.setExitLoc(EXIT_POINT);
            finishInstance(world);
            addSpawn(CUBE, -19056, 278732, -15000, 0, false, 0, false, instanceId);
        }
    }

    @Override
    protected boolean checkConditions(Player player) {
        if (player.isGM()) {
            return true;
        }

        final Party party = player.getParty();
        if ((party == null) || !party.isLeader(player)) {
            player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return false;
        }

        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player partyMember : members) {
                if (partyMember.getLevel() < MIN_LV) {
                    EntryRefusals.tell(
                            player,
                            party,
                            MessageShown.builder(
                                            MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY)
                                    .player(partyMember.getAppearance().getVisibleName())
                                    .build());
                    return false;
                }

                if (!LocationUtil.checkIfInRange(500, player, partyMember, true)) {
                    EntryRefusals.tell(
                            player,
                            party,
                            MessageShown.builder(
                                            MessageKey
                                                    .C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED)
                                    .player(partyMember.getAppearance().getVisibleName())
                                    .build());
                    return false;
                }

                if (InstanceManager.getInstance().getPlayerWorld(partyMember) != null) {
                    EntryRefusals.tell(
                            player,
                            party,
                            MessageShown.builder(MessageKey.IN_ANOTHER_INSTANCE_ZONE)
                                    .player(partyMember.getAppearance().getVisibleName())
                                    .build());
                    return false;
                }

                final Long reenterTime = InstanceManager.getInstance().getInstanceTime(partyMember, TEMPLATE_ID);
                if (ClockBridge.wallMillis() < reenterTime) {
                    EntryRefusals.tell(
                            player,
                            party,
                            MessageShown.builder(MessageKey.C1_MAY_NOT_RE_ENTER_YET)
                                    .player(partyMember.getAppearance().getVisibleName())
                                    .build());
                    return false;
                }

                if (partyMember.getInventory().getInventoryItemCount(SEAL_BREAKER_10, -1, false) < 1) {
                    EntryRefusals.tell(
                            player,
                            party,
                            MessageShown.builder(
                                            MessageKey.C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED)
                                    .player(partyMember.getAppearance().getVisibleName())
                                    .build());
                    return false;
                }
            }
        }

        return true;
    }

    @Override
    public void onEnterInstance(Player player, InstanceWorld world, boolean firstEntrance) {
        if (firstEntrance) {
            final Party party = player.getParty();
            if (party == null) {
                teleportPlayer(player, ENTRY_POINT, world.getInstanceId());
                Items.charge(ItemProcessType.QUEST, player, SEAL_BREAKER_10, 1, null);
                world.addAllowed(player);
            } else {
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    for (Player partyMember : members) {
                        teleportPlayer(partyMember, ENTRY_POINT, world.getInstanceId());
                        Items.charge(ItemProcessType.QUEST, partyMember, SEAL_BREAKER_10, 1, null);
                        world.addAllowed(partyMember);
                    }
                }
            }
        } else {
            teleportPlayer(player, ENTRY_POINT, world.getInstanceId());
        }
    }
}
