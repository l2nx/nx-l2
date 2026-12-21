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
package app.l2nx.highfive.scripts.quests.Q00727_HopeWithinTheDarkness;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.QuestGuard;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.network.NpcStringId;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.NpcSay;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.ArrayUtil;
import app.l2nx.highfive.util.LocationUtil;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * Hope within the Darkness (727)
 * @author GKR, Mobius
 */
@Slf4j
public class Q00727_HopeWithinTheDarkness extends Quest {
    @SingleWriter
    protected class CAUWorld extends InstanceWorld {
        private boolean underAttack = false;
        private boolean allMonstersDead = true;

        public boolean isUnderAttack() {
            WorldPartition.assertOwner();
            return underAttack;
        }

        public void setUnderAttack(boolean underAttack) {
            WorldPartition.assertOwner();
            this.underAttack = underAttack;
        }

        public boolean isAllMonstersDead() {
            WorldPartition.assertOwner();
            return allMonstersDead;
        }

        public void setAllMonstersDead(boolean allMonstersDead) {
            WorldPartition.assertOwner();
            this.allMonstersDead = allMonstersDead;
        }
    }

    public static class CastleDungeon {
        private final int INSTANCEID;
        private final int wardenId;

        public CastleDungeon(int iId, int wardenId) {
            INSTANCEID = iId;
            this.wardenId = wardenId;
        }

        public int getInstanceId() {
            return INSTANCEID;
        }

        public long getReEnterTime() {
            long reEnterTime = 0;
            if (GlobalVariablesManager.getInstance().hasVariable("CastlePailaka " + wardenId)) {
                reEnterTime = GlobalVariablesManager.getInstance().getLong("CastlePailaka " + wardenId);
            } else {
                GlobalVariablesManager.getInstance().set("CastlePailaka " + wardenId, 0);
            }

            return reEnterTime;
        }

        public void setReEnterTime(long time) {
            GlobalVariablesManager.getInstance().set("CastlePailaka " + wardenId, time);
        }
    }

    // NPCs
    private static final int NPC_KNIGHT = 36562;
    private static final int NPC_RANGER = 36563;
    private static final int NPC_MAGE = 36564;
    private static final int NPC_WARRIOR = 36565;

    private static final int[] BOSSES = {25653, 25654, 25655};
    private static final int[] MONSTERS = {25656, 25657, 25658};

    // Reward
    private static final int KNIGHT_EPALUETTE = 9912;

    // Skills
    private static Map<Integer, SkillHolder> NPC_BUFFS = new HashMap<>();

    static {
        NPC_BUFFS.put(NPC_KNIGHT, new SkillHolder(5970, 1));
        NPC_BUFFS.put(NPC_RANGER, new SkillHolder(5971, 1));
        NPC_BUFFS.put(NPC_MAGE, new SkillHolder(5972, 1));
        NPC_BUFFS.put(NPC_WARRIOR, new SkillHolder(5973, 1));
    }

    private static final SkillHolder RAID_CURSE = new SkillHolder(5456, 1);

    // Strings
    protected static final NpcStringId STRINGID_WIN = NpcStringId
            .YOU_VE_DONE_IT_WE_BELIEVED_IN_YOU_WARRIOR_WE_WANT_TO_SHOW_OUR_SINCERITY_THOUGH_IT_IS_SMALL_PLEASE_GIVE_ME_SOME_OF_YOUR_TIME;
    private static final NpcStringId STRINGID_WELCOME =
            NpcStringId.WARRIORS_HAVE_YOU_COME_TO_HELP_THOSE_WHO_ARE_IMPRISONED_HERE;
    private static final NpcStringId STRINGID_BOSS_DEATH = NpcStringId.HOW_DARE_YOU;
    private static final NpcStringId[] STRINGID_INJURED = {
        NpcStringId.YOUR_MIND_IS_GOING_BLANK, NpcStringId.UGH_IT_HURTS_DOWN_TO_THE_BONES
    };
    private static final NpcStringId[] STRINGID_DIE = {
        NpcStringId.I_CAN_T_STAND_IT_ANYMORE_AAH, NpcStringId.KYAAAK, NpcStringId.GASP_HOW_CAN_THIS_BE
    };
    private static final NpcStringId[] STRINGID_BOSS_SPAWN = {
        NpcStringId.I_LL_RIP_THE_FLESH_FROM_YOUR_BONES,
        NpcStringId.YOU_LL_FLOUNDER_IN_DELUSION_FOR_THE_REST_OF_YOUR_LIFE,
        NpcStringId.THERE_IS_NO_ESCAPE_FROM_THIS_PLACE
    };

    // Misc
    private static final boolean DEBUG = false;
    private static final int MIN_LEVEL = 80;
    private static final boolean CHECK_FOR_CONTRACT = true;
    private static final long REENTER_INTERVAL = 14400000;
    private static final long INITIAL_SPAWN_DELAY = 120000; // Spawn NPCs and 1st Wave bosses (2 min)
    private static final long WAVE_SPAWN_DELAY = 480000; // Spawn next wave's bosses (8 min)
    private static final long PRIVATE_SPAWN_DELAY = 180000; // Spawn monsters (3 min after boss had been spawned)
    private static final Location PLAYER_SPAWN_POINT = new Location(48163, -12195, -9140);
    private static final Map<Integer, CastleDungeon> CASTLE_DUNGEONS = new HashMap<>();

    static {
        CASTLE_DUNGEONS.put(36403, new CastleDungeon(80, 36403));
        CASTLE_DUNGEONS.put(36404, new CastleDungeon(81, 36404));
        CASTLE_DUNGEONS.put(36405, new CastleDungeon(82, 36405));
        CASTLE_DUNGEONS.put(36406, new CastleDungeon(83, 36406));
        CASTLE_DUNGEONS.put(36407, new CastleDungeon(84, 36407));
        CASTLE_DUNGEONS.put(36408, new CastleDungeon(85, 36408));
        CASTLE_DUNGEONS.put(36409, new CastleDungeon(86, 36409));
        CASTLE_DUNGEONS.put(36410, new CastleDungeon(87, 36410));
        CASTLE_DUNGEONS.put(36411, new CastleDungeon(88, 36411));
    }

    public Q00727_HopeWithinTheDarkness() {
        super(727);

        for (int i : CASTLE_DUNGEONS.keySet()) {
            addStartNpc(i);
            addTalkId(i);
        }

        for (int i = NPC_KNIGHT; i <= NPC_WARRIOR; i++) {
            addSpawnId(i);
            addKillId(i);
            addAttackId(i);
            addTalkId(i);
            addFirstTalkId(i);
        }

        for (int i : BOSSES) {
            addSpawnId(i);
            addKillId(i);
            addAttackId(i);
        }

        for (int i : MONSTERS) {
            addKillId(i);
            addAttackId(i);
        }
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final String htmltext = event;
        if (event.equalsIgnoreCase("enter")) {
            return enterInstance(
                    player,
                    "CastlePailaka.xml",
                    PLAYER_SPAWN_POINT,
                    CASTLE_DUNGEONS.get(npc.getId()),
                    checkEnterConditions(player, npc));
        } else if (event.equalsIgnoreCase("suicide")) {
            final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
            tmpworld.setStatus(5);
            final Instance inst = InstanceManager.getInstance().getInstance(npc.getInstanceId());
            if (inst != null) {
                for (Npc _npc : inst.getNpcs()) {
                    if ((_npc != null) && ((_npc.getId() >= NPC_KNIGHT) && (_npc.getId() <= NPC_WARRIOR))) {
                        cancelQuestTimer("check_for_foes", _npc, null);
                        cancelQuestTimer("buff", _npc, null);
                        if (!_npc.isDead()) {
                            _npc.doDie(null);
                        }
                    }
                }

                // Destroy instance after 5 minutes
                inst.setDuration(5 * 60000);
                inst.setEmptyDestroyTime(0);
            }

            return null;
        } else if (event.equalsIgnoreCase("buff")) {
            World.forEachVisibleObject(npc, Player.class, pl -> {
                if ((pl != null)
                        && LocationUtil.checkIfInRange(75, npc, pl, false)
                        && (NPC_BUFFS.get(npc.getId()) != null)) {
                    npc.setTarget(pl);
                    npc.doCast(NPC_BUFFS.get(npc.getId()).getSkill());
                }
            });

            startQuestTimer("buff", 120000, npc, null);
            return null;
        } else if (event.equalsIgnoreCase("check_for_foes")) {
            if (npc.getAI().getIntention() != Intention.ATTACK) {
                World.forEachVisibleObjectInRange(npc, Creature.class, npc.getAggroRange(), foe -> {
                    if (foe.isAttackable() && !(foe instanceof QuestGuard)) {
                        ((QuestGuard) npc).addDamageHate(foe, 0, 999);
                        npc.getAI().setIntentionAttack(foe);
                    }
                });
            }

            startQuestTimer("check_for_foes", 5000, npc, null);
            return null;
        }

        QuestState qs = player.getQuestState(getName());
        if (qs == null) {
            qs = newQuestState(player);
        }

        final int cond = qs.getCond();
        if (event.equalsIgnoreCase("CastleWarden-05.htm")) {
            if (cond == 0) {
                qs.startQuest();
            }
        } else if (event.equalsIgnoreCase("CastleWarden-15.htm")) {
            qs.exitQuest(true, true);
        }

        return htmltext;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(player);
        if (tmpworld instanceof CAUWorld) {
            final CAUWorld world = (CAUWorld) tmpworld;
            if (world.isUnderAttack()) {
                return "Victim-02.html";
            } else if (world.getStatus() == 4) {
                return "Victim-03.html";
            } else {
                return "Victim-01.html";
            }
        }

        return null;
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        String htmltext = Quest.getNoQuestMsg(player);
        final QuestState qs = getQuestState(player, true);
        if ((npc.getId() >= NPC_KNIGHT) && (npc.getId() <= NPC_WARRIOR)) {
            final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(player);
            if (tmpworld instanceof CAUWorld) {
                final CAUWorld world = (CAUWorld) tmpworld;
                world.removeAllowed(player);
                final Instance inst = InstanceManager.getInstance().getInstance(world.getInstanceId());
                final Location loc = inst.getExitLoc();
                teleportPlayer(player, loc, 0);
                return null;
            }
        }

        if ((player.getClan() == null)
                || (npc.getCastle() == null)
                || (player.getClan().getCastleId() != npc.getCastle().getResidenceId())) {
            return "CastleWarden-03.html";
        } else if (qs != null) {
            final int npcId = npc.getId();
            int cond = 0;
            if (qs.isCreated()) {
                qs.setCond(0);
            } else {
                cond = qs.getCond();
            }

            if (CASTLE_DUNGEONS.containsKey(npcId) && (cond == 0)) {
                if (player.getLevel() >= 80) {
                    htmltext = "CastleWarden-01.htm";
                } else {
                    htmltext = "CastleWarden-04.html";
                    qs.exitQuest(true);
                }
            } else if (CASTLE_DUNGEONS.containsKey(npcId) && (cond > 0) && (qs.isStarted())) {
                if (cond == 1) {
                    htmltext = "CastleWarden-15.htm";
                } else if (cond == 3) {
                    rewardItems(player, KNIGHT_EPALUETTE, 159);
                    qs.exitQuest(true, true);
                    htmltext = "CastleWarden-16.html";
                }
            }
        }

        return htmltext;
    }

    @Override
    public void onAttack(Npc npc, Player player, int damage, boolean isSummon) {
        if ((npc.getId() >= NPC_KNIGHT) && (npc.getId() <= NPC_WARRIOR)) {
            if (npc.getCurrentHp() <= (npc.getMaxHp() * 0.1)) {
                npc.broadcastPacket(
                        new NpcSay(npc.getObjectId(), ChatType.NPC_GENERAL, npc.getId(), STRINGID_INJURED[1]));
            } else if (npc.getCurrentHp() <= (npc.getMaxHp() * 0.4)) {
                npc.broadcastPacket(
                        new NpcSay(npc.getObjectId(), ChatType.NPC_GENERAL, npc.getId(), STRINGID_INJURED[0]));
            }
            return;
        }

        if (player != null) {
            final Playable attacker = (isSummon ? player.getSummon() : player);
            if ((attacker.getLevel() - npc.getLevel()) >= 9) {
                if ((attacker.getBuffCount() > 0) || (attacker.getDanceCount() > 0)) {
                    npc.setTarget(attacker);
                    npc.doSimultaneousCast(RAID_CURSE.getSkill());
                } else if (player.getParty() != null) {
                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        player.getParty().collectMembers(members);
                        for (Player pmember : members) {
                            if ((pmember.getBuffCount() > 0) || (pmember.getDanceCount() > 0)) {
                                npc.setTarget(pmember);
                                npc.doSimultaneousCast(RAID_CURSE.getSkill());
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public void onKill(Npc npc, Player player, boolean isSummon) {
        if ((npc.getId() >= NPC_KNIGHT) && (npc.getId() <= NPC_WARRIOR)) {
            npc.broadcastPacket(new NpcSay(
                    npc.getObjectId(), ChatType.NPC_GENERAL, npc.getId(), STRINGID_DIE[npc.getId() - 36562]));

            // All other friendly NPCs do suicide - start timer
            startQuestTimer("suicide", 1500, npc, null);
            cancelQuestTimer("check_for_foes", npc, null);
            cancelQuestTimer("buff", npc, null);
        }

        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof CAUWorld) {
            final CAUWorld world = (CAUWorld) tmpworld;
            if (ArrayUtil.contains(BOSSES, npc.getId())) {
                npc.broadcastPacket(
                        new NpcSay(npc.getObjectId(), ChatType.NPC_GENERAL, npc.getId(), STRINGID_BOSS_DEATH));
            }

            if ((tmpworld.getStatus() == 3)
                    && (ArrayUtil.contains(BOSSES, npc.getId()) || ArrayUtil.contains(MONSTERS, npc.getId()))) {
                world.setAllMonstersDead(true);
                final Instance inst = InstanceManager.getInstance().getInstance(tmpworld.getInstanceId());
                if (inst != null) {
                    for (Npc _npc : inst.getNpcs()) {
                        if ((_npc != null)
                                && !_npc.isDead()
                                && (ArrayUtil.contains(BOSSES, _npc.getId())
                                        || ArrayUtil.contains(MONSTERS, _npc.getId()))) {
                            world.setAllMonstersDead(false);
                            break;
                        }
                    }

                    if (world.isAllMonstersDead()) {
                        tmpworld.setStatus(4);

                        // Destroy instance after 5 minutes
                        inst.setDuration(5 * 60000);
                        inst.setEmptyDestroyTime(0);
                        WorldPartition.loop().schedule(new completeDungeon(world, player), 1500, TimeUnit.MILLISECONDS);
                    }
                }
            }
        }
    }

    @Override
    public void onSpawn(Npc npc) {
        // Buff players every two minutes, check for foes in aggro range
        if ((npc.getId() >= NPC_KNIGHT) && (npc.getId() <= NPC_WARRIOR)) {
            startQuestTimer("buff", 120000, npc, null);
            startQuestTimer("check_for_foes", 120000, npc, null);
            if (npc.getId() == NPC_KNIGHT) {
                npc.broadcastPacket(new NpcSay(npc.getObjectId(), ChatType.NPC_GENERAL, npc.getId(), STRINGID_WELCOME));
            }
        } else if (Arrays.binarySearch(BOSSES, npc.getId()) >= 0) {
            npc.broadcastPacket(new NpcSay(
                    npc.getObjectId(),
                    ChatType.NPC_GENERAL,
                    npc.getId(),
                    STRINGID_BOSS_SPAWN[Arrays.binarySearch(BOSSES, npc.getId())]));
        }
    }

    private String checkEnterConditions(Player player, Npc npc) {
        if (DEBUG) {
            return null;
        }

        final Castle castle = npc.getCastle();
        final CastleDungeon dungeon = CASTLE_DUNGEONS.get(npc.getId());
        boolean haveContract = false;
        if ((player == null) || (castle == null) || (dungeon == null)) {
            return "CastleWarden-03.html";
        }

        // Check if castle have contract with fortress
        if (CHECK_FOR_CONTRACT) {
            for (Fort fort : FortManager.getInstance().getForts()) {
                if (fort.getContractedCastleId() == castle.getResidenceId()) {
                    haveContract = true;
                    break;
                }
            }

            if (!haveContract) {
                return "CastleWarden-13a.html";
            }
        }

        QuestState qs = player.getQuestState(getName());

        // Check if player has quest
        if ((qs == null) || qs.isCreated()) {
            // Check if player is from clan, that owns castle
            final Clan clan = player.getClan();
            if ((clan == null) || (clan.getCastleId() != castle.getResidenceId())) {
                return "CastleWarden-08.html";
            }

            if (player.getLevel() >= MIN_LEVEL) {
                return "CastleWarden-06.htm";
            }

            return "CastleWarden-07.html";
        }

        final Party party = player.getParty();
        if (party == null) {
            return "CastleWarden-09.html";
        }

        if (party.getLeader() != player) {
            return getHtm(player, "CastleWarden-10.html")
                    .replace("%leader%", party.getLeader().getName());
        }

        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player partyMember : members) {
                qs = partyMember.getQuestState(getName());

                // Check if each party member has quest
                if ((qs == null) || qs.isCreated()) {
                    return getHtm(player, "CastleWarden-12.html").replace("%player%", partyMember.getName());
                }

                final Clan clan = player.getClan();
                if ((clan == null) || (clan.getCastleId() != castle.getResidenceId())) {
                    return getHtm(player, "CastleWarden-11.html").replace("%player%", partyMember.getName());
                }

                // Check if each party member not very far from leader
                if (!LocationUtil.checkIfInRange(1000, player, partyMember, true)) {
                    return getHtm(player, "CastleWarden-17.html").replace("%player%", partyMember.getName());
                }
            }
        }

        if (dungeon.getReEnterTime() > ClockBridge.wallMillis()) {
            return "CastleWarden-18.html";
        }

        return null;
    }

    protected String enterInstance(Player player, String template, Location coords, CastleDungeon dungeon, String ret) {
        // Check for existing instances for this player
        InstanceWorld world = InstanceManager.getInstance().getPlayerWorld(player);

        // Existing instance
        if (world != null) {
            if (!(world instanceof CAUWorld)) {
                player.sendPacket(
                        SystemMessageId
                                .YOU_HAVE_ENTERED_ANOTHER_INSTANCE_ZONE_THEREFORE_YOU_CANNOT_ENTER_CORRESPONDING_DUNGEON);
                return "";
            }

            teleportPlayer(player, coords, world.getInstanceId());
            return "";
        }

        // New instance
        if (ret != null) {
            return ret;
        }

        final Party party = player.getParty();
        world = new CAUWorld();
        final Instance instance = InstanceManager.getInstance().createDynamicInstance(dungeon.getInstanceId());
        world.setInstance(instance);
        instance.setExitLoc(new Location(player));
        final int instanceId = world.getInstanceId();
        dungeon.setReEnterTime(ClockBridge.wallMillis() + REENTER_INTERVAL);
        InstanceManager.getInstance().addWorld(world);
        WorldPartition.loop().schedule(new spawnNpcs((CAUWorld) world), INITIAL_SPAWN_DELAY, TimeUnit.MILLISECONDS);
        if (DEBUG) {
            log.info(
                    "Castle HopeWithinTheDarkness started {} Instance: {} created by player: {}",
                    template,
                    instanceId,
                    player.getName());
        }

        // Teleport players
        if (player.getParty() == null) {
            return "CastleWarden-09.html";
        }

        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player partyMember : members) {
                teleportPlayer(partyMember, coords, instanceId);
                world.addAllowed(partyMember);
                if (partyMember.getQuestState(getName()) == null) {
                    newQuestState(partyMember);
                }

                partyMember.getQuestState(getName()).setCond(2);
            }
        }

        return getHtm(player, "CastleWarden-13.html")
                .replace("%clan%", player.getClan().getName());
    }

    // Spawns npcs and bosses
    private class spawnNpcs implements Runnable {
        private final CAUWorld world;

        public spawnNpcs(CAUWorld world) {
            this.world = world;
        }

        @Override
        public void run() {
            try {
                final Instance instance = InstanceManager.getInstance().getInstance(world.getInstanceId());
                if (world.getStatus() == 0) {
                    instance.spawnGroup("victims");
                    instance.spawnGroup("bosses_1");

                    WorldPartition.loop().schedule(new spawnNpcs(world), WAVE_SPAWN_DELAY, TimeUnit.MILLISECONDS);
                    WorldPartition.loop()
                            .schedule(new spawnPrivates(world), PRIVATE_SPAWN_DELAY, TimeUnit.MILLISECONDS);
                } else if (world.getStatus() == 1) {
                    instance.spawnGroup("bosses_2");

                    WorldPartition.loop().schedule(new spawnNpcs(world), WAVE_SPAWN_DELAY, TimeUnit.MILLISECONDS);
                    WorldPartition.loop()
                            .schedule(new spawnPrivates(world), PRIVATE_SPAWN_DELAY, TimeUnit.MILLISECONDS);
                } else if (world.getStatus() == 2) {
                    instance.spawnGroup("bosses_3");

                    WorldPartition.loop()
                            .schedule(new spawnPrivates(world), PRIVATE_SPAWN_DELAY, TimeUnit.MILLISECONDS);
                }
            } catch (Exception e) {
                log.warn("Castle HopeWithinTheDarkness NPC Spawn error", e);
            }
        }
    }

    // Spawns monsters (minions)
    private class spawnPrivates implements Runnable {
        private final CAUWorld world;

        public spawnPrivates(CAUWorld world) {
            this.world = world;
        }

        @Override
        public void run() {
            try {
                final Instance instance = InstanceManager.getInstance().getInstance(world.getInstanceId());
                if (world.getStatus() == 0) {
                    instance.spawnGroup("monsters_first_wave");

                    world.setUnderAttack(true);
                } else if (world.getStatus() == 1) {
                    instance.spawnGroup("monsters_second_wave");
                } else if (world.getStatus() == 2) {
                    instance.spawnGroup("monsters_third_wave");
                }

                world.setStatus(world.getStatus() + 1);
            } catch (Exception e) {
                log.warn("Castle HopeWithinTheDarkness Monster Spawn error", e);
            }
        }
    }

    // Manages complete dungeon event
    private class completeDungeon implements Runnable {
        private final CAUWorld world;
        private final Player player;

        public completeDungeon(CAUWorld world, Player player) {
            this.world = world;
            this.player = player;
        }

        @Override
        public void run() {
            try {
                if (world.getStatus() == 4) {
                    world.setUnderAttack(false);

                    final Instance inst = InstanceManager.getInstance().getInstance(world.getInstanceId());
                    for (Npc npc : inst.getNpcs()) {
                        if ((npc != null) && ((npc.getId() >= NPC_KNIGHT) && (npc.getId() <= NPC_WARRIOR))) {
                            cancelQuestTimer("check_for_foes", npc, null);
                            cancelQuestTimer("buff", npc, null);
                            if (npc.getId() == NPC_KNIGHT) {
                                npc.broadcastPacket(
                                        new NpcSay(npc.getObjectId(), ChatType.SHOUT, npc.getId(), STRINGID_WIN));
                            }
                        }
                    }

                    if (player != null) {
                        final Party party = player.getParty();
                        if (party == null) {
                            rewardPlayer(player);
                        } else {
                            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                                party.collectMembers(members);
                                for (Player partyMember : members) {
                                    if ((partyMember != null)
                                            && (partyMember.getInstanceId() == player.getInstanceId())) {
                                        rewardPlayer(partyMember);
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("Complete dungeon manage error", e);
            }
        }
    }

    protected void rewardPlayer(Player player) {
        final QuestState qs = player.getQuestState(getName());
        if ((qs != null) && (qs.isCond(2))) {
            qs.setCond(3);
        }
    }
}
