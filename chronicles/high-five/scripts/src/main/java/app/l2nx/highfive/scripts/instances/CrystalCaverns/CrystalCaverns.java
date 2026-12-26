/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceReenterType;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.InstanceScript;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.reflection.EntryRefusals;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Crystal Caverns instance zone.<br>
 * Original sources: theone, L2JEmu, L2JOfficial, L2JFree Contributing authors: TGS, Lantoc, Janiii, Gigiikun, RosT Please maintain consistency between the Crystal Caverns scripts.
 */
public class CrystalCaverns extends InstanceScript {
    @SingleWriter
    static class CCWorld extends InstanceWorld {
        private List<Npc> oracle = new ArrayList<>();

        public List<Npc> getOracle() {
            WorldPartition.assertOwner();
            return Collections.unmodifiableList(new ArrayList<>(oracle));
        }

        public void addOracle(Npc element) {
            WorldPartition.assertOwner();
            oracle.add(element);
        }

        public boolean containsOracle(Npc element) {
            WorldPartition.assertOwner();
            return oracle.contains(element);
        }
    }

    // Items
    private static final int CONTAMINATED_CRYSTAL = 9690;

    // NPCs
    private static final int ORACLE_GUIDE_1 = 32281;
    private static final int GATEKEEPER_LOHAN = 22275;
    private static final int GATEKEEPER_PROVO = 22277;

    // Locations
    private static final Location START_LOC = new Location(143348, 148707, -11972);

    // Misc
    static final int TEMPLATE_ID = 10;
    private static final int MIN_LEVEL = 78;
    private static final int DOOR1 = 24220021;
    // @formatter:off
    // first spawns
    private static int[][] FIRST_SPAWNS = {
        {22279, 144063, 150238, -12132, 29654},
        {22279, 144300, 149118, -12135, 5520},
        {22279, 144397, 149337, -12132, 644},
        {22279, 144426, 150639, -12132, 50655},
        {22282, 145841, 151097, -12132, 31810},
        {22282, 144387, 149958, -12132, 61173},
        {22282, 145821, 149498, -12132, 31490},
        {22282, 146619, 149694, -12132, 33374},
        {22282, 146669, 149244, -12132, 31360},
        {22284, 144147, 151375, -12132, 58395},
        {22284, 144485, 151067, -12132, 64786},
        {22284, 144356, 149571, -12132, 63516},
        {22285, 144151, 150962, -12132, 664},
        {22285, 146657, 151365, -12132, 33154},
        {22285, 146623, 150857, -12132, 28034},
        {22285, 147046, 151089, -12132, 32941},
        {22285, 145704, 151255, -12132, 32523},
        {22285, 145359, 151101, -12132, 32767},
        {22285, 147785, 150817, -12132, 27423},
        {22285, 147727, 151375, -12132, 37117},
        {22285, 145428, 149494, -12132, 890},
        {22285, 145601, 149682, -12132, 32442},
        {22285, 147003, 149476, -12132, 31554},
        {22285, 147738, 149210, -12132, 20971},
        {22285, 147769, 149757, -12132, 34980}
    };
    // @formatter:on

    private CrystalCaverns() {
        addStartNpc(ORACLE_GUIDE_1);
        addTalkId(ORACLE_GUIDE_1);
        addFirstTalkId(ORACLE_GUIDE_1);
    }

    @Override
    protected boolean checkConditions(Player player) {
        if (player.isGM()) {
            return true;
        }

        final Party party = player.getParty();
        if (party == null) {
            player.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            return false;
        }

        if (party.getLeader() != player) {
            player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return false;
        }

        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player partyMember : members) {
                if (partyMember.getLevel() < MIN_LEVEL) {
                    final MessageShownBuilder sm = MessageShown.builder(
                            MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
                    sm.player(partyMember.getAppearance().getVisibleName());
                    EntryRefusals.tell(player, party, sm.build());
                    return false;
                }

                final Item item = partyMember.getInventory().getItemByItemId(CONTAMINATED_CRYSTAL);
                if (item == null) {
                    final MessageShownBuilder sm = MessageShown.builder(
                            MessageKey.C1_S_ITEM_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED);
                    sm.player(partyMember.getAppearance().getVisibleName());
                    EntryRefusals.tell(player, party, sm.build());
                    return false;
                }

                if (!LocationUtil.checkIfInRange(1000, player, partyMember, true)) {
                    final MessageShownBuilder sm = MessageShown.builder(
                            MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED);
                    sm.player(partyMember.getAppearance().getVisibleName());
                    EntryRefusals.tell(player, party, sm.build());
                    return false;
                }

                if (ClockBridge.wallMillis()
                        < InstanceManager.getInstance().getInstanceTime(partyMember, TEMPLATE_ID)) {
                    final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_MAY_NOT_RE_ENTER_YET);
                    sm.player(partyMember.getAppearance().getVisibleName());
                    EntryRefusals.tell(player, party, sm.build());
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
                // This can happen only if GM enters solo.
                player.tell(ScriptText.WELCOME_TO_CRYSTAL_CAVERNS);
                teleportPlayer(player, START_LOC, world.getInstanceId());
                world.addAllowed(player);
            } else {
                party.tell(ServerTextShown.of(ScriptText.WELCOME_TO_CRYSTAL_CAVERNS));
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    for (Player partyMember : members) {
                        teleportPlayer(partyMember, START_LOC, world.getInstanceId());
                        world.addAllowed(partyMember);
                    }
                }
            }

            runOracle((CCWorld) world);
        } else {
            teleportPlayer(player, START_LOC, world.getInstanceId());
        }
    }

    protected void runOracle(CCWorld world) {
        world.setStatus(0);

        world.addOracle(addSpawn(ORACLE_GUIDE_1, 143172, 148894, -11975, 0, false, 0, false, world.getInstanceId()));
    }

    protected void runEmerald(CCWorld world) {
        world.setStatus(1);
        runFirst(world);
        world.openDoor(DOOR1);
    }

    protected void runFirst(CCWorld world) {
        world.setStatus(2);

        addSpawn(GATEKEEPER_LOHAN, 148206, 149486, -12140, 32308, false, 0, false, world.getInstanceId());
        addSpawn(GATEKEEPER_PROVO, 148203, 151093, -12140, 31100, false, 0, false, world.getInstanceId());
        for (int[] spawn : FIRST_SPAWNS) {
            addSpawn(spawn[0], spawn[1], spawn[2], spawn[3], spawn[4], false, 0, false, world.getInstanceId());
        }
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof CCWorld) {
            final CCWorld world = (CCWorld) tmpworld;
            if ((world.getStatus() == 0) && world.containsOracle(npc)) {
                return "32281.htm"; // TODO: Missing HTML.
            }
        }

        npc.showChatWindow(player);
        return null;
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof CCWorld) {
            final CCWorld world = (CCWorld) tmpworld;
            if (event.equalsIgnoreCase("EmeraldSteam")
                    && (world.getStatus() == 0)
                    && world.containsOracle(npc)
                    && npc.isSpawned()) {
                runEmerald(world);
                for (Npc oracle : world.getOracle()) {
                    oracle.decayMe();
                }
            }
        }

        return null;
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        QuestState qs = getQuestState(player, false);
        if (qs == null) {
            qs = newQuestState(player);
        }

        final InstanceWorld world = InstanceManager.getInstance().getPlayerWorld(player);
        if (world != null) {
            if (world.getTemplateId() == TEMPLATE_ID) {
                onEnterInstance(player, world, false);
                return null;
            }

            player.tell(MessageKey.IN_ANOTHER_INSTANCE_ZONE);
            return null;
        }

        if (checkConditions(player)) {
            final InstanceWorld instance = new CCWorld();
            instance.setInstance(InstanceManager.getInstance().createDynamicInstance(TEMPLATE_ID));
            InstanceManager.getInstance().addWorld(instance);
            onEnterInstance(player, instance, true);

            final Instance inst = InstanceManager.getInstance().getInstance(instance.getInstanceId());
            if (inst.getReenterType() == InstanceReenterType.ON_ENTER) {
                handleReenterTime(instance);
            }

            if (inst.isRemoveBuffEnabled()) {
                handleRemoveBuffs(instance);
            }
        }

        return null;
    }

    public static void main(String[] args) {
        new CrystalCaverns();
    }
}
