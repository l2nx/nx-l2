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
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceReenterType;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.InstanceScript;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.FlyType;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.movement.Flights;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.reflection.EntryRefusals;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.quests.Q00131_BirdInACage.Q00131_BirdInACage;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.util.LocationUtil;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Crystal Caverns instance zone.<br>
 * TODO: add the retail spawn of Coral Garden when retail data is available<br>
 * TODO: complete the Baylor raid when retail data is available<br>
 * Original sources: theone, L2JEmu, L2JOfficial, L2JFree Contributing authors: TGS, Lantoc, Janiii, Gigiikun, RosT Please maintain consistency between the Crystal Caverns scripts.
 */
public class CrystalCaverns extends InstanceScript {
    protected static class CrystalGolem {
        protected GroundItem foodItem = null;
        protected boolean atDestination = false;
        protected Location oldLoc = null;
    }

    @SingleWriter
    static class CCWorld extends InstanceWorld {
        private Map<Npc, Boolean> npcList1 = new HashMap<>();
        private Npc tears;
        private boolean usedInvulSkill = false;
        private long dragonScaleStart = 0;
        private int dragonScaleNeed = 0;
        private long endTime = 0;
        private List<Npc> copys = new ArrayList<>();
        private Map<Npc, CrystalGolem> crystalGolems = new HashMap<>();
        private int correctGolems = 0;
        private List<Npc> oracle = new ArrayList<>();

        // baylor variables
        private final IntList raiders = new IntArrayList();
        private int raidStatus = 0;
        private long dragonClawStart = 0;
        private int dragonClawNeed = 0;
        private final List<Npc> animationMobs = new ArrayList<>();
        private Npc camera = null;
        private Npc baylor = null;
        private Npc alarm = null;

        public CCWorld(Long time) {
            endTime = time;
        }

        public Map<Npc, Boolean> getNpcList1() {
            WorldPartition.assertOwner();
            return Collections.unmodifiableMap(new LinkedHashMap<>(npcList1));
        }

        public void putNpcList1(Npc key, Boolean value) {
            WorldPartition.assertOwner();
            npcList1.put(key, value);
        }

        public boolean containsNpcList1(Npc key) {
            WorldPartition.assertOwner();
            return npcList1.containsKey(key);
        }

        public Npc getTears() {
            WorldPartition.assertOwner();
            return tears;
        }

        public void setTears(Npc tears) {
            WorldPartition.assertOwner();
            this.tears = tears;
        }

        public boolean isUsedInvulSkill() {
            WorldPartition.assertOwner();
            return usedInvulSkill;
        }

        public void setUsedInvulSkill(boolean usedInvulSkill) {
            WorldPartition.assertOwner();
            this.usedInvulSkill = usedInvulSkill;
        }

        public long getDragonScaleStart() {
            WorldPartition.assertOwner();
            return dragonScaleStart;
        }

        public void setDragonScaleStart(long dragonScaleStart) {
            WorldPartition.assertOwner();
            this.dragonScaleStart = dragonScaleStart;
        }

        public int getDragonScaleNeed() {
            WorldPartition.assertOwner();
            return dragonScaleNeed;
        }

        public void setDragonScaleNeed(int dragonScaleNeed) {
            WorldPartition.assertOwner();
            this.dragonScaleNeed = dragonScaleNeed;
        }

        public void decrementDragonScaleNeed() {
            WorldPartition.assertOwner();
            dragonScaleNeed--;
        }

        public long getEndTime() {
            WorldPartition.assertOwner();
            return endTime;
        }

        public List<Npc> getCopys() {
            WorldPartition.assertOwner();
            return Collections.unmodifiableList(new ArrayList<>(copys));
        }

        public void addCopys(Npc element) {
            WorldPartition.assertOwner();
            copys.add(element);
        }

        public boolean isCopysEmpty() {
            WorldPartition.assertOwner();
            return copys.isEmpty();
        }

        public void clearCopys() {
            WorldPartition.assertOwner();
            copys.clear();
        }

        public Map<Npc, CrystalGolem> getCrystalGolems() {
            WorldPartition.assertOwner();
            return Collections.unmodifiableMap(new LinkedHashMap<>(crystalGolems));
        }

        public void putCrystalGolems(Npc key, CrystalGolem value) {
            WorldPartition.assertOwner();
            crystalGolems.put(key, value);
        }

        public CrystalGolem getCrystalGolems(Npc key) {
            WorldPartition.assertOwner();
            return crystalGolems.get(key);
        }

        public boolean containsCrystalGolems(Npc key) {
            WorldPartition.assertOwner();
            return crystalGolems.containsKey(key);
        }

        public int getCorrectGolems() {
            WorldPartition.assertOwner();
            return correctGolems;
        }

        public void incrementCorrectGolems() {
            WorldPartition.assertOwner();
            correctGolems++;
        }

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

        /** Those who are still here: one may have left the game or the instance since the fight was asked for. */
        public List<Player> getRaiders() {
            WorldPartition.assertOwner();
            final List<Player> here = new ArrayList<>(raiders.size());
            for (int i = 0; i < raiders.size(); i++) {
                final Player raider = World.getPlayer(raiders.getInt(i));
                if ((raider != null) && (raider.getInstanceId() == getInstanceId())) {
                    here.add(raider);
                }
            }
            return here;
        }

        public void addRaiders(Player element) {
            WorldPartition.assertOwner();
            raiders.add(element.getObjectId());
        }

        public int getRaidersCount() {
            WorldPartition.assertOwner();
            return raiders.size();
        }

        public void clearRaiders() {
            WorldPartition.assertOwner();
            raiders.clear();
        }

        public int getRaidStatus() {
            WorldPartition.assertOwner();
            return raidStatus;
        }

        public void setRaidStatus(int raidStatus) {
            WorldPartition.assertOwner();
            this.raidStatus = raidStatus;
        }

        public void incrementRaidStatus() {
            WorldPartition.assertOwner();
            raidStatus++;
        }

        public long getDragonClawStart() {
            WorldPartition.assertOwner();
            return dragonClawStart;
        }

        public void setDragonClawStart(long dragonClawStart) {
            WorldPartition.assertOwner();
            this.dragonClawStart = dragonClawStart;
        }

        public int getDragonClawNeed() {
            WorldPartition.assertOwner();
            return dragonClawNeed;
        }

        public void setDragonClawNeed(int dragonClawNeed) {
            WorldPartition.assertOwner();
            this.dragonClawNeed = dragonClawNeed;
        }

        public void decrementDragonClawNeed() {
            WorldPartition.assertOwner();
            dragonClawNeed--;
        }

        public List<Npc> getAnimationMobs() {
            WorldPartition.assertOwner();
            return Collections.unmodifiableList(new ArrayList<>(animationMobs));
        }

        public void addAnimationMobs(Npc element) {
            WorldPartition.assertOwner();
            animationMobs.add(element);
        }

        public void clearAnimationMobs() {
            WorldPartition.assertOwner();
            animationMobs.clear();
        }

        public Npc getCamera() {
            WorldPartition.assertOwner();
            return camera;
        }

        public void setCamera(Npc camera) {
            WorldPartition.assertOwner();
            this.camera = camera;
        }

        public Npc getBaylor() {
            WorldPartition.assertOwner();
            return baylor;
        }

        public void setBaylor(Npc baylor) {
            WorldPartition.assertOwner();
            this.baylor = baylor;
        }

        public Npc getAlarm() {
            WorldPartition.assertOwner();
            return alarm;
        }

        public void setAlarm(Npc alarm) {
            WorldPartition.assertOwner();
            this.alarm = alarm;
        }
    }

    // Items
    private static final int WHITE_SEED_OF_EVIL_SHARD = 9597;
    private static final int BLACK_SEED_OF_EVIL_SHARD = 9598;
    private static final int CONTAMINATED_CRYSTAL = 9690;
    private static final int CRYSTAL_FRAGMENT = 9693;
    private static final int BLUE_CRYSTAL = 9695;
    private static final int RED_CRYSTAL = 9696;
    private static final int CLEAR_CRYSTAL = 9697;

    // NPCs
    private static final int ORACLE_GUIDE_1 = 32281;
    private static final int ORACLE_GUIDE_2 = 32278;
    private static final int ORACLE_GUIDE_3 = 32280;
    private static final int ORACLE_GUIDE_4 = 32279;
    private static final int CRYSTALLINE_GOLEM = 32328;
    private static final int GATEKEEPER_LOHAN = 22275;
    private static final int GATEKEEPER_PROVO = 22277;
    private static final int TEARS = 25534;
    private static final int TEARS_COPY = 25535;
    private static final int BAYLOR = 29099;
    private static final int ALARM = 18474;
    private static final int[] CGMOBS = {22311, 22312, 22313, 22314, 22315, 22316, 22317};

    // Locations
    private static final Location START_LOC = new Location(143348, 148707, -11972);

    // Misc
    static final int TEMPLATE_ID = 10;
    private static final int MIN_LEVEL = 78;
    private static final int DOOR1 = 24220021;
    private static final int DOOR2 = 24220024;
    private static final int DOOR5 = 24220025;
    // @formatter:off
    private static final int[][] ALARMSPAWN = {
        {153572, 141277, -12738},
        {153572, 142852, -12738},
        {154358, 142075, -12738},
        {152788, 142075, -12738}
    };

    private static int[][] HALL_SPAWNS = {
        {141842, 152556, -11814, 50449},
        {141503, 153395, -11814, 40738},
        {141070, 153201, -11814, 39292},
        {141371, 152986, -11814, 35575},
        {141602, 154188, -11814, 24575},
        {141382, 154719, -11814, 37640},
        {141376, 154359, -11814, 12054},
        {140895, 154383, -11814, 37508},
        {140972, 154740, -11814, 52690},
        {141045, 154504, -11814, 50674},
        {140757, 152740, -11814, 39463},
        {140406, 152376, -11814, 16599},
        {140268, 152007, -11817, 45316},
        {139996, 151485, -11814, 47403},
        {140378, 151190, -11814, 58116},
        {140521, 150711, -11815, 55997},
        {140816, 150215, -11814, 53682},
        {141528, 149909, -11814, 22020},
        {141644, 150360, -11817, 13283},
        {142048, 150695, -11815, 5929},
        {141852, 151065, -11817, 27071},
        {142408, 151211, -11815, 2402},
        {142481, 151762, -11815, 12876},
        {141929, 152193, -11815, 27511},
        {142083, 151791, -11814, 47176},
        {141435, 150402, -11814, 41798},
        {140390, 151199, -11814, 50069},
        {140557, 151849, -11814, 45293},
        {140964, 153445, -11814, 56672},
        {142851, 154109, -11814, 24920},
        {142379, 154725, -11814, 30342},
        {142816, 154712, -11814, 33193},
        {142276, 154223, -11814, 33922},
        {142459, 154490, -11814, 33184},
        {142819, 154372, -11814, 21318},
        {141157, 154541, -11814, 27090},
        {141095, 150281, -11814, 55186}
    };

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
    private static final int DRAGONSCALETIME = 3000;
    private static final int DRAGONCLAWTIME = 3000;

    private CrystalCaverns() {
        addStartNpc(ORACLE_GUIDE_1, ORACLE_GUIDE_4);
        addTalkId(ORACLE_GUIDE_1, ORACLE_GUIDE_3, ORACLE_GUIDE_4);
        addFirstTalkId(ORACLE_GUIDE_1, ORACLE_GUIDE_2, ORACLE_GUIDE_4, CRYSTALLINE_GOLEM);
        addKillId(TEARS, BAYLOR, ALARM);
        addSkillSeeId(BAYLOR, 25534);
        addSpellFinishedId(BAYLOR);
        addAttackId(TEARS);
        addKillId(CGMOBS);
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

    private boolean checkBaylorConditions(Player player) {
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
                final Item item1 = partyMember.getInventory().getItemByItemId(BLUE_CRYSTAL);
                final Item item2 = partyMember.getInventory().getItemByItemId(RED_CRYSTAL);
                final Item item3 = partyMember.getInventory().getItemByItemId(CLEAR_CRYSTAL);
                if ((item1 == null) || (item2 == null) || (item3 == null)) {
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
            }
        }

        return true;
    }

    // this should be handled from skill effect
    private void Throw(Creature effector, Creature effected) {
        // Get current position of the Creature
        final int curX = effected.getX();
        final int curY = effected.getY();
        final int curZ = effected.getZ();

        // Calculate distance between effector and effected current position
        final double dx = effector.getX() - curX;
        final double dy = effector.getY() - curY;
        final double dz = effector.getZ() - curZ;
        final double distance = Math.sqrt((dx * dx) + (dy * dy));
        int offset = Math.min((int) distance + 300, 1400);
        double cos;
        double sin;

        // approximation for moving futher when z coordinates are different
        // TODO: handle Z axis movement better
        offset += Math.abs(dz);
        if (offset < 5) {
            offset = 5;
        }

        if (distance < 1) {
            return;
        }

        // Calculate movement angles needed
        sin = dy / distance;
        cos = dx / distance;

        // Calculate the new destination with offset included
        final int x = effector.getX() - (int) (offset * cos);
        final int y = effector.getY() - (int) (offset * sin);
        final int z = effected.getZ();
        final Location destination = Geo.reachable(effected, x, y, z);
        Flights.show(effected, destination, FlyType.THROW_UP);

        // maybe is need force set X,Y,Z
        effected.setXYZ(destination);
        Replication.emit(effected, PositionCorrected.of(effected));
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

    protected void stopAttack(Player player) {
        player.setTarget(null);
        player.abortAttack();
        player.abortCast();
        player.breakAttack();
        player.breakCast();
        player.getAI().setIntentionIdle();
        final Summon pet = player.getSummon();
        if (pet != null) {
            pet.setTarget(null);
            pet.abortAttack();
            pet.abortCast();
            pet.breakAttack();
            pet.breakCast();
            pet.getAI().setIntentionIdle();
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

    protected void runCoral(CCWorld world) {
        world.setStatus(1);
        runHall(world);
        world.openDoor(DOOR2);
        world.openDoor(DOOR5);
    }

    protected void runHall(CCWorld world) {
        world.setStatus(2);

        for (int[] spawn : HALL_SPAWNS) {
            final Npc mob = addSpawn(
                    getRandomEntry(CGMOBS),
                    spawn[0],
                    spawn[1],
                    spawn[2],
                    spawn[3],
                    false,
                    0,
                    false,
                    world.getInstanceId());
            world.putNpcList1(mob, false);
        }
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
        if (npc.getId() == ORACLE_GUIDE_1) {
            final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
            if (tmpworld instanceof CCWorld) {
                final CCWorld world = (CCWorld) tmpworld;
                if ((world.getStatus() == 0) && world.containsOracle(npc)) {
                    return "32281.htm"; // TODO: Missing HTML.
                }
            }

            npc.showChatWindow(player);
            return null;
        } else if (npc.getId() == 32279) {
            final QuestState qs = player.getQuestState(Q00131_BirdInACage.class.getSimpleName());
            return (qs != null) && !qs.isCompleted() ? "32279-01.htm" : "32279.htm";
        } else if (npc.getId() == CRYSTALLINE_GOLEM) {
            player.tell(ActionCancelled.INSTANCE);
        }

        return null;
    }

    @Override
    public void onSkillSee(Npc npc, Player caster, Skill skill, List<WorldObject> targets, boolean isSummon) {
        boolean doReturn = true;
        for (WorldObject obj : targets) {
            if (obj == npc) {
                doReturn = false;
            }
        }

        if (doReturn) {
            return;
        }

        switch (skill.getId()) {
            case 2360:
            case 2369: {
                doReturn = false;
                break;
            }
            default: {
                doReturn = true;
            }
        }

        if (doReturn) {
            return;
        }

        if (npc.isInvul() && (npc.getId() == BAYLOR) && (skill.getId() == 2360) && (caster != null)) {
            if (caster.getParty() == null) {
                return;
            }

            final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
            if (tmpworld instanceof CCWorld) {
                final CCWorld world = (CCWorld) tmpworld;
                if (((world.getDragonClawStart() + DRAGONCLAWTIME) <= ClockBridge.gameMillis())
                        || (world.getDragonClawNeed() <= 0)) {
                    world.setDragonClawStart(ClockBridge.gameMillis());
                    world.setDragonClawNeed(caster.getParty().getMemberCount() - 1);
                } else {
                    world.decrementDragonClawNeed();
                }

                if (world.getDragonClawNeed() == 0) {
                    npc.stopSkillEffects(SkillFinishType.SILENT, 5225);
                    Replication.emit(npc, SkillAnimationPlayed.of(npc, 5480, 1, 4000));
                    if (world.getRaidStatus() == 3) {
                        world.incrementRaidStatus();
                    }
                }
            }
        } else if (npc.isInvul() && (npc.getId() == TEARS) && (skill.getId() == 2369) && (caster != null)) {
            final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
            if (tmpworld instanceof CCWorld) {
                final CCWorld world = (CCWorld) tmpworld;
                final Party party = caster.getParty();
                if ((party == null) && !caster.isGM()) {
                    return;
                } else if (((world.getDragonScaleStart() + DRAGONSCALETIME) <= ClockBridge.gameMillis())
                        || (world.getDragonScaleNeed() <= 0)) {
                    world.setDragonScaleStart(ClockBridge.gameMillis());
                    world.setDragonScaleNeed(
                            ((party == null) && caster.isGM())
                                    ? 0
                                    : party != null ? (party.getMemberCount() - 1) : 100);
                } else {
                    world.decrementDragonScaleNeed();
                }

                if ((world.getDragonScaleNeed() == 0) && (getRandom(100) < 80)) {
                    npc.setInvul(false);
                }
            }
        }
    }

    @Override
    public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon, Skill skill) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof CCWorld) {
            final CCWorld world = (CCWorld) tmpworld;
            if (world.getStatus() != 4) {
                // Lucky cheater, the code only kicks his/her ass out of the dungeon
                teleportPlayer(attacker, new Location(149361, 172327, -945), 0);
                world.removeAllowed(attacker);
            } else if (world.getTears() != npc) {
                return;
            } else if (!world.isCopysEmpty()) {
                boolean notAOE = true;
                if ((skill != null)
                        && ((skill.getTargetType() == TargetType.AREA)
                                || (skill.getTargetType() == TargetType.FRONT_AREA)
                                || (skill.getTargetType() == TargetType.BEHIND_AREA)
                                || (skill.getTargetType() == TargetType.AURA)
                                || (skill.getTargetType() == TargetType.FRONT_AURA)
                                || (skill.getTargetType() == TargetType.BEHIND_AURA))) {
                    notAOE = false;
                }

                if (notAOE) {
                    for (Npc copy : world.getCopys()) {
                        copy.onDecay();
                    }

                    world.clearCopys();
                }
                return;
            }

            final int maxHp = npc.getMaxHp();
            final double nowHp = npc.getStatus().getCurrentHp();
            final int rand = getRandom(1000);
            if (!npc.isDead() && (nowHp < (maxHp * 0.4)) && (rand < 5)) {
                final Party party = attacker.getParty();
                if (party != null) {
                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        party.collectMembers(members);
                        for (Player partyMember : members) {
                            stopAttack(partyMember);
                        }
                    }
                } else {
                    stopAttack(attacker);
                }

                final Creature target = npc.getAI().getAttackTarget() instanceof Creature enemy ? enemy : null;
                for (int i = 0; i < 10; i++) {
                    final Npc copy = addSpawn(
                            TEARS_COPY,
                            npc.getX(),
                            npc.getY(),
                            npc.getZ(),
                            0,
                            false,
                            0,
                            false,
                            attacker.getInstanceId());
                    copy.setRunning();
                    copy.asAttackable().addDamageHate(target, 0, 99999);
                    copy.getAI().setIntentionAttack(target);
                    Health.setHp(copy, nowHp);
                    world.addCopys(copy);
                }
            } else if ((nowHp < (maxHp * 0.15))
                    && !world.isUsedInvulSkill()
                    && ((rand > 994) || (nowHp < (maxHp * 0.1)))) {
                world.setUsedInvulSkill(true);
                npc.setInvul(true);
            }
        }
    }

    @Override
    public void onSpellFinished(Npc npc, Player player, Skill skill) {
        if ((npc.getId() == BAYLOR) && (skill.getId() == 5225)) {
            final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
            if (tmpworld instanceof CCWorld) {
                ((CCWorld) tmpworld).incrementRaidStatus();
            }
        }
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof CCWorld) {
            final CCWorld world = (CCWorld) tmpworld;
            if (event.equalsIgnoreCase("TeleportOut")) {
                teleportPlayer(player, new Location(149413, 173078, -5014), 0);
            } else if (event.equalsIgnoreCase("TeleportParme")) {
                teleportPlayer(player, new Location(153689, 142226, -9750), world.getInstanceId());
            } else if (event.equalsIgnoreCase("EmeraldSteam")
                    && (world.getStatus() == 0)
                    && world.containsOracle(npc)) {
                runEmerald(world);
                for (Npc oracle : world.getOracle()) {
                    oracle.decayMe();
                }
            } else if (event.equalsIgnoreCase("CoralGarden") && (world.getStatus() == 0) && world.containsOracle(npc)) {
                runCoral(world);
                for (Npc oracle : world.getOracle()) {
                    oracle.decayMe();
                }
            } else if (event.equalsIgnoreCase("spawn_oracle")) {
                addSpawn(32271, 153572, 142075, -9728, 10800, false, 0, false, world.getInstanceId());
                addSpawn(
                        (getRandom(10) < 5 ? 29116 : 29117),
                        npc.getX(),
                        npc.getY(),
                        npc.getZ(),
                        npc.getHeading(),
                        false,
                        0,
                        false,
                        world.getInstanceId()); // Baylor's Chest
                addSpawn(ORACLE_GUIDE_4, 153572, 142075, -12738, 10800, false, 0, false, world.getInstanceId());
                cancelQuestTimer("baylor_despawn", npc, null);
                cancelQuestTimer("baylor_skill", npc, null);
            } else if (event.equalsIgnoreCase("baylorEffect0")) {
                npc.getAI().setIntentionIdle();
                npc.broadcastSocialAction(1);
                startQuestTimer("baylorCamera0", 11000, npc, null);
                startQuestTimer("baylorEffect1", 19000, npc, null);
            } else if (event.equalsIgnoreCase("baylorCamera0")) {
                Replication.emit(
                        npc, CameraMoved.of(npc, 500, -45, 170, 5000, 9000).inWidescreen());
            } else if (event.equalsIgnoreCase("baylorEffect1")) {
                Replication.emit(
                        npc, CameraMoved.of(npc, 300, 0, 120, 2000, 5000).inWidescreen());
                npc.broadcastSocialAction(3);
                startQuestTimer("baylorEffect2", 4000, npc, null);
            } else if (event.equalsIgnoreCase("baylorEffect2")) {
                Replication.emit(
                        npc, CameraMoved.of(npc, 747, 0, 160, 2000, 3000).inWidescreen());
                Replication.emit(npc, SkillAnimationPlayed.of(npc, 5402, 1, 2000));
                startQuestTimer("RaidStart", 2000, npc, null);
            } else if (event.equalsIgnoreCase("BaylorMinions")) {
                for (int i = 0; i < 10; i++) {
                    final int radius = 300;
                    final int x = (int) (radius * Math.cos(i * 0.618));
                    final int y = (int) (radius * Math.sin(i * 0.618));
                    final Npc mob =
                            addSpawn(29104, 153571 + x, 142075 + y, -12737, 0, false, 0, false, world.getInstanceId());
                    mob.getAI().setIntentionIdle();
                    world.addAnimationMobs(mob);
                }

                startQuestTimer("baylorEffect0", 200, npc, null);
            } else if (event.equalsIgnoreCase("RaidStart")) {
                world.getCamera().decayMe();
                world.setCamera(null);
                npc.setParalyzed(false);
                for (Player p : world.getRaiders()) {
                    p.setParalyzed(false);
                    Throw(npc, p);
                    if (p.getSummon() != null) {
                        Throw(npc, p.getSummon());
                    }
                }

                world.setRaidStatus(0);
                for (Npc mob : world.getAnimationMobs()) {
                    mob.doDie(mob);
                }

                world.clearAnimationMobs();
                startQuestTimer("baylor_despawn", 60000, npc, null, true);
                startQuestTimer("checkBaylorAttack", 1000, npc, null);
            } else if (event.equalsIgnoreCase("checkBaylorAttack")) {
                if (npc.isInCombat()) {
                    cancelQuestTimer("checkBaylorAttack", npc, null);
                    startQuestTimer("baylor_alarm", 40000, npc, null);
                    startQuestTimer("baylor_skill", 5000, npc, null, true);
                    world.incrementRaidStatus();
                } else {
                    startQuestTimer("checkBaylorAttack", 1000, npc, null);
                }
            } else if (event.equalsIgnoreCase("baylor_alarm")) {
                if (world.getAlarm() == null) {
                    final int[] spawnLoc = getRandomEntry(ALARMSPAWN);
                    Skills.grant(
                            npc,
                            SkillSource.SCRIPT,
                            List.of(
                                    SkillData.getInstance().getSkill(5244, 1),
                                    SkillData.getInstance().getSkill(5245, 1)));
                    world.setAlarm(addSpawn(
                            ALARM,
                            spawnLoc[0],
                            spawnLoc[1],
                            spawnLoc[2],
                            10800,
                            false,
                            0,
                            false,
                            world.getInstanceId()));
                    world.getAlarm().disableCoreAI(true);
                    world.getAlarm().setImmobilized(true);
                    world.getAlarm()
                            .say(
                                    ChatType.SHOUT,
                                    NpcStringId
                                            .AN_ALARM_HAS_BEEN_SET_OFF_EVERYBODY_WILL_BE_IN_DANGER_IF_THEY_ARE_NOT_TAKEN_CARE_OF_IMMEDIATELY);
                }
            } else if (event.equalsIgnoreCase("baylor_skill")) {
                if (world.getBaylor() == null) {
                    cancelQuestTimer("baylor_skill", npc, null);
                } else {
                    final int maxHp = npc.getMaxHp();
                    final double nowHp = npc.getStatus().getCurrentHp();
                    final int rand = getRandom(100);
                    if ((nowHp < (maxHp * 0.2))
                            && (world.getRaidStatus() < 3)
                            && !npc.isAffectedBySkill(5224)
                            && !npc.isAffectedBySkill(5225)) {
                        if ((nowHp < (maxHp * 0.15)) && (world.getRaidStatus() == 2)) {
                            npc.doCast(SkillData.getInstance().getSkill(5225, 1));
                            npc.say(ChatType.SHOUT, NpcStringId.DEMON_KING_BELETH_GIVE_ME_THE_POWER_AAAHH);
                        } else if ((rand < 10) || (nowHp < (maxHp * 0.15))) {
                            npc.doCast(SkillData.getInstance().getSkill(5225, 1));
                            npc.say(ChatType.SHOUT, NpcStringId.DEMON_KING_BELETH_GIVE_ME_THE_POWER_AAAHH);
                            startQuestTimer("baylor_remove_invul", 30000, world.getBaylor(), null);
                        }
                    } else if ((nowHp < (maxHp * 0.3))
                            && (rand > 50)
                            && !npc.isAffectedBySkill(5225)
                            && !npc.isAffectedBySkill(5224)) {
                        npc.doCast(SkillData.getInstance().getSkill(5224, 1));
                    } else if (rand < 33) {
                        npc.setTarget(getRandomEntry(world.getRaiders()));
                        npc.doCast(SkillData.getInstance().getSkill(5229, 1));
                    }
                }
            } else if (event.equalsIgnoreCase("baylor_remove_invul")) {
                npc.stopSkillEffects(SkillFinishType.SILENT, 5225);
            } else if (event.equalsIgnoreCase("Baylor")) {
                world.setBaylor(addSpawn(29099, 153572, 142075, -12738, 10800, false, 0, false, world.getInstanceId()));
                world.getBaylor().setParalyzed(true);
                world.setCamera(addSpawn(29120, 153273, 141400, -12738, 10800, false, 0, false, world.getInstanceId()));
                Replication.emit(
                        world.getCamera(),
                        CameraMoved.of(world.getCamera(), 700, -45, 160, 500, 15200)
                                .inWidescreen());
                startQuestTimer("baylorMinions", 2000, world.getBaylor(), null);
            } else if (!event.endsWith("Food")) {
                return null;
            } else if (event.equalsIgnoreCase("autoFood")) {
                if (!world.containsCrystalGolems(npc)) {
                    world.putCrystalGolems(npc, new CrystalGolem());
                }

                if ((world.getStatus() != 3)
                        || !world.containsCrystalGolems(npc)
                        || (world.getCrystalGolems(npc).foodItem != null)
                        || world.getCrystalGolems(npc).atDestination) {
                    return null;
                }

                final CrystalGolem cryGolem = world.getCrystalGolems(npc);
                final GroundItem nearest = World.getNearestVisibleObjectInRange(
                        npc, GroundItem.class, 300, obj -> obj.getId() == CRYSTAL_FRAGMENT);
                if (nearest != null) {
                    cryGolem.foodItem = nearest;
                    startQuestTimer("getFood", 2000, npc, null);
                } else {
                    if (getRandom(100) < 5) {
                        npc.say(ChatType.SHOUT, NpcStringId.AH_I_M_HUNGRY);
                    }

                    startQuestTimer("autoFood", 2000, npc, null);
                }

                return null;
            } else if (!world.containsCrystalGolems(npc) || world.getCrystalGolems(npc).atDestination) {
                return null;
            } else if (event.equalsIgnoreCase("backFood")) {
                if (npc.getAI().getIntention() == Intention.ACTIVE) {
                    cancelQuestTimer("backFood", npc, null);
                    npc.getAI().setIntentionIdle();
                    world.getCrystalGolems(npc).foodItem = null;
                    startQuestTimer("autoFood", 2000, npc, null);
                }
            } else if (event.equalsIgnoreCase("reachFood")) {
                final CrystalGolem cryGolem = world.getCrystalGolems(npc);
                int dx;
                int dy;
                if ((cryGolem.foodItem == null) || !cryGolem.foodItem.isSpawned()) {
                    npc.getAI().setIntentionMoveTo(cryGolem.oldLoc);
                    cancelQuestTimer("reachFood", npc, null);
                    startQuestTimer("backFood", 2000, npc, null, true);
                    return null;
                } else if (npc.getAI().getIntention() == Intention.ACTIVE) {
                    cryGolem.foodItem.decayMe();
                    npc.getAI().setIntentionIdle();
                    cryGolem.foodItem = null;
                    dx = npc.getX() - 142999;
                    dy = npc.getY() - 151671;
                    final int d1 = (dx * dx) + (dy * dy);
                    dx = npc.getX() - 139494;
                    dy = npc.getY() - 151668;
                    final int d2 = (dx * dx) + (dy * dy);
                    if ((d1 < 10000) || (d2 < 10000)) {
                        Replication.emit(npc, SkillAnimationPlayed.of(npc, 5441, 1, 1));
                        cryGolem.atDestination = true;
                        world.incrementCorrectGolems();
                        if (world.getCorrectGolems() >= 2) {
                            world.openDoor(24220026);
                            world.setStatus(4);
                        }
                    } else {
                        startQuestTimer("autoFood", 2000, npc, null);
                    }

                    cancelQuestTimer("reachFood", npc, null);
                }

                return null;
            } else if (event.equalsIgnoreCase("getFood")) {
                final CrystalGolem cryGolem = world.getCrystalGolems(npc);
                final Location newLoc =
                        new Location(cryGolem.foodItem.getX(), cryGolem.foodItem.getY(), cryGolem.foodItem.getZ(), 0);
                cryGolem.oldLoc = new Location(npc.getX(), npc.getY(), npc.getZ(), npc.getHeading());
                npc.getAI().setIntentionMoveTo(newLoc);
                startQuestTimer("reachFood", 2000, npc, null, true);
                cancelQuestTimer("getFood", npc, null);
            }
        }

        return null;
    }

    private void giveRewards(Player player, int instanceId, int bossCry, boolean isBaylor) {
        final int num = Math.max((int) GameSettings.RATES.get().drop().chance().monster(), 1);
        final Party party = player.getParty();
        if (party != null) {
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                party.collectMembers(members);
                for (Player partyMember : members) {
                    if (partyMember.getInstanceId() == instanceId) {
                        if (!isBaylor && hasQuestItems(partyMember, CONTAMINATED_CRYSTAL)) {
                            takeItems(partyMember, CONTAMINATED_CRYSTAL, 1);
                            giveItems(partyMember, bossCry, 1);
                        }

                        if (getRandom(10) < 5) {
                            giveItems(partyMember, WHITE_SEED_OF_EVIL_SHARD, num);
                        } else {
                            giveItems(partyMember, BLACK_SEED_OF_EVIL_SHARD, num);
                        }
                    }
                }
            }
        } else if (player.getInstanceId() == instanceId) {
            if (!isBaylor && hasQuestItems(player, CONTAMINATED_CRYSTAL)) {
                takeItems(player, CONTAMINATED_CRYSTAL, 1);
                giveItems(player, bossCry, 1);
            }

            if (getRandom(10) < 5) {
                giveItems(player, WHITE_SEED_OF_EVIL_SHARD, num);
            } else {
                giveItems(player, BLACK_SEED_OF_EVIL_SHARD, num);
            }
        }
    }

    @Override
    public void onKill(Npc npc, Player player, boolean isSummon) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof CCWorld) {
            final CCWorld world = (CCWorld) tmpworld;
            if ((world.getStatus() == 2) && world.containsNpcList1(npc)) {
                world.putNpcList1(npc, true);
                for (boolean isDead : world.getNpcList1().values()) {
                    if (!isDead) {
                        return;
                    }
                }

                world.setStatus(3);
                world.setTears(addSpawn(TEARS, 144298, 154420, -11854, 32767, false, 0, false, world.getInstanceId()));
                final CrystalGolem crygolem1 = new CrystalGolem();
                final CrystalGolem crygolem2 = new CrystalGolem();
                world.putCrystalGolems(
                        addSpawn(
                                CRYSTALLINE_GOLEM,
                                140547,
                                151670,
                                -11813,
                                32767,
                                false,
                                0,
                                false,
                                world.getInstanceId()),
                        crygolem1);
                world.putCrystalGolems(
                        addSpawn(
                                CRYSTALLINE_GOLEM,
                                141941,
                                151684,
                                -11813,
                                63371,
                                false,
                                0,
                                false,
                                world.getInstanceId()),
                        crygolem2);
                for (Npc crygolem : world.getCrystalGolems().keySet()) {
                    startQuestTimer("autoFood", 2000, crygolem, null);
                }
            } else if ((world.getStatus() == 4) && (npc.getId() == TEARS)) {
                InstanceManager.getInstance().getInstance(world.getInstanceId()).setDuration(300000);
                addSpawn(32280, 144312, 154420, -11855, 0, false, 0, false, world.getInstanceId());
                giveRewards(player, npc.getInstanceId(), CLEAR_CRYSTAL, false);
            }

            if (npc.getId() == ALARM) {
                world.setAlarm(null);
                if (world.getBaylor() != null) {
                    Skills.revoke(world.getBaylor(), SkillSource.SCRIPT);

                    if ((world.getBaylor().getMaxHp() * 0.3)
                            < world.getBaylor().getStatus().getCurrentHp()) {
                        startQuestTimer("baylor_alarm", 40000, world.getBaylor(), null);
                    }
                }
            } else if (npc.getId() == BAYLOR) {
                world.setStatus(31);
                world.setBaylor(null);
                Replication.emit(npc, SoundPlayedAt.musicFrom(npc, "BS01_D"));
                final Instance baylorInstance = InstanceManager.getInstance().getInstance(npc.getInstanceId());
                baylorInstance.setDuration(300000);
                startQuestTimer("spawn_oracle", 1000, npc, null);
                giveRewards(player, npc.getInstanceId(), -1, true);
            }
        }
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final int npcId = npc.getId();
        QuestState qs = getQuestState(player, false);
        if (qs == null) {
            qs = newQuestState(player);
        }

        if (npcId == ORACLE_GUIDE_1) {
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
                final InstanceWorld instance = new CCWorld(ClockBridge.gameMillis() + 5400000);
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

        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof CCWorld) {
            final CCWorld world = (CCWorld) tmpworld;
            if (npcId == CRYSTALLINE_GOLEM) {
                return null;
            } else if (npc.getId() == ORACLE_GUIDE_3) {
                if ((world.getStatus() < 30) && checkBaylorConditions(player)) {
                    world.clearRaiders();
                    final Party party = player.getParty();
                    if (party == null) {
                        world.addRaiders(player);
                    } else {
                        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                            party.collectMembers(members);
                            for (Player partyMember : members) {
                                // int rnd = getRandom(100);
                                // partyMember.destroyItemByItemId(ItemProcessType.QUEST, (rnd < 33 ? BLUE_CRYSTAL:(rnd
                                // < 67
                                // ? RED_CRYSTAL:CLEAR_CRYSTAL)), 1, partyMember, true); Crystals are no longer beign
                                // cunsumed while entering to Baylor Lair.
                                world.addRaiders(partyMember);
                            }
                        }
                    }
                } else {
                    return null;
                }

                world.setStatus(30);
                final long time = world.getEndTime() - ClockBridge.gameMillis();
                final Instance baylorInstance = InstanceManager.getInstance().getInstance(world.getInstanceId());
                baylorInstance.setDuration((int) time);

                final int radius = 150;
                int i = 0;
                final int members = world.getRaidersCount();
                for (Player p : world.getRaiders()) {
                    final int x = (int) (radius * Math.cos((i * 2 * Math.PI) / members));
                    final int y = (int) (radius * Math.sin((i++ * 2 * Math.PI) / members));
                    p.teleToLocation(new Location(153571 + x, 142075 + y, -12737));
                    p.setInstanceId(world.getInstanceId());
                    final Summon pet = p.getSummon();
                    if (pet != null) {
                        pet.teleToLocation(new Location(153571 + x, 142075 + y, -12737), true);
                        pet.setInstanceId(world.getInstanceId());
                        Replication.emit(pet, PositionCorrected.of(pet));
                    }

                    p.setParalyzed(true);
                    Replication.emit(p, PositionCorrected.of(p));
                }

                startQuestTimer("Baylor", 30000, npc, null);
            } else if ((npc.getId() == ORACLE_GUIDE_4) && (world.getStatus() == 31)) {
                teleportPlayer(player, new Location(153522, 144212, -9747), npc.getInstanceId());
            }
        }

        return null;
    }

    public static void main(String[] args) {
        new CrystalCaverns();
    }
}
