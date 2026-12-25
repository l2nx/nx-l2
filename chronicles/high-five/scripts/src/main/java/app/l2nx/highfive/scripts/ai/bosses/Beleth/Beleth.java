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
package app.l2nx.highfive.scripts.ai.bosses.Beleth;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.SummonAnimation;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenerRegisterType;
import app.l2nx.highfive.mechanics.events.annotations.Id;
import app.l2nx.highfive.mechanics.events.annotations.RegisterEvent;
import app.l2nx.highfive.mechanics.events.annotations.RegisterType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.raidboss.GrandBossManager;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.util.StatSet;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Beleth's AI.
 * @author Treat, Sahar
 */
public class Beleth extends Script {
    // Status
    private static final int ALIVE = 0;
    private static final int INIT = 1;
    private static final int FIGHT = 2;
    private static final int DEAD = 3;

    // NPCs
    private static final int REAL_BELETH = 29118;
    private static final int FAKE_BELETH = 29119;
    private static final int STONE_COFFIN = 32470;
    private static final int ELF = 29128;
    private static final int WHIRPOOL = 29125;

    // Zones
    private static final Location BELETH_SPAWN = new Location(16323, 213059, -9357, 49152);

    // Skills
    private static final SkillHolder BLEED = new SkillHolder(5495, 1);
    private static final SkillHolder FIREBALL = new SkillHolder(5496, 1);
    private static final SkillHolder HORN_OF_RISING = new SkillHolder(5497, 1);
    private static final SkillHolder LIGHTENING = new SkillHolder(5499, 1);

    // Doors
    private static final int DOOR1 = 20240001;
    private static final int DOOR2 = 20240002;
    private static final int DOOR3 = 20240003;

    // Items
    private static final ItemHolder RING = new ItemHolder(10314, 1);

    // Variables
    private Npc camera1;
    private Npc camera2;
    private Npc camera3;
    private Npc camera4;
    private Npc whirpool;
    private Npc beleth;
    private Npc priest;
    private Npc stone;
    private Player killer;
    private int allowedObjId;
    private int killedCount;
    private long lastAttack;
    private final List<Npc> minions = new ArrayList<>();

    private static final int ZONE_ID = 12018;

    private static ZoneType zone() {
        return ZoneManager.getInstance().getZoneById(ZONE_ID);
    }

    private Beleth() {
        addEnterZoneId(ZONE_ID);
        addAttackId(REAL_BELETH, FAKE_BELETH);
        addKillId(REAL_BELETH, FAKE_BELETH);
        addSpawnId(REAL_BELETH, FAKE_BELETH);
        addSpellFinishedId(REAL_BELETH, FAKE_BELETH);
        addSkillSeeId(REAL_BELETH, FAKE_BELETH);
        addAggroRangeEnterId(REAL_BELETH, FAKE_BELETH);
        addStartNpc(STONE_COFFIN);
        addTalkId(STONE_COFFIN);
        addFirstTalkId(ELF);
    }

    @Override
    public void onActivate() {
        final StatSet info = GrandBossManager.getInstance().getStatSet(REAL_BELETH);
        final int status = GrandBossManager.getInstance().getStatus(REAL_BELETH);
        if (status == DEAD) {
            final long time = info.getLong("respawn_time") - ClockBridge.wallMillis();
            if (time > 0) {
                startQuestTimer("BELETH_UNLOCK", time, null, null);
            } else {
                GrandBossManager.getInstance().setStatus(REAL_BELETH, ALIVE);
            }
        } else if (status != ALIVE) {
            GrandBossManager.getInstance().setStatus(REAL_BELETH, ALIVE);
        }

        Doors.open(DoorData.getInstance().getDoor(DOOR1));
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        switch (event) {
            case "BELETH_UNLOCK": {
                GrandBossManager.getInstance().setStatus(REAL_BELETH, ALIVE);
                Doors.open(DoorData.getInstance().getDoor(DOOR1));
                break;
            }
            case "CAST": {
                if (!npc.isDead() && !npc.isCastingNow()) {
                    npc.getAI().setIntentionActive();
                    npc.doCast(FIREBALL.getSkill());
                }
                break;
            }
            case "SPAWN1": {
                zone().getCharactersInside().forEach(c -> {
                    Cooldowns.turnSkillsOff(c);
                    c.setInvul(true);
                    c.setImmobilized(true);
                });

                camera1 = addSpawn(29120, new Location(16323, 213142, -9357));
                camera2 = addSpawn(29121, new Location(16323, 210741, -9357));
                camera3 = addSpawn(29122, new Location(16323, 213170, -9357));
                camera4 = addSpawn(29123, new Location(16323, 214917, -9356));
                zone().tell(SoundPlayedAt.musicFrom(camera1, "BS07_A"));
                zone().tell(CameraMoved.of(camera1, 400, 75, -25, 0, 2500).inWidescreen());
                zone().tell(CameraMoved.of(camera1, 400, 75, -25, 0, 2500).inWidescreen());
                startQuestTimer("SPAWN2", 300, null, null);
                break;
            }
            case "SPAWN2": {
                zone().tell(CameraMoved.of(camera1, 1800, -45, -45, 5000, 5000).inWidescreen());
                startQuestTimer("SPAWN3", 4900, null, null);
                break;
            }
            case "SPAWN3": {
                zone().tell(CameraMoved.of(camera1, 2500, -120, -45, 5000, 5000).inWidescreen());
                startQuestTimer("SPAWN4", 4900, null, null);
                break;
            }
            case "SPAWN4": {
                zone().tell(CameraMoved.of(camera2, 2200, 130, 0, 0, 1500)
                        .turning(-20, 15)
                        .inWidescreen());
                startQuestTimer("SPAWN5", 1400, null, null);
                break;
            }
            case "SPAWN5": {
                zone().tell(CameraMoved.of(camera2, 2300, 100, 0, 2000, 4500)
                        .turning(0, 10)
                        .inWidescreen());
                startQuestTimer("SPAWN6", 2500, null, null);
                break;
            }
            case "SPAWN6": {
                final Door door = DoorData.getInstance().getDoor(DOOR1);
                Doors.close(door);

                startQuestTimer("SPAWN7", 1700, null, null);
                break;
            }
            case "SPAWN7": {
                zone().tell(CameraMoved.of(camera4, 1500, 210, 0, 0, 1500).inWidescreen());
                zone().tell(CameraMoved.of(camera4, 900, 255, 0, 5000, 6500)
                        .turning(0, 10)
                        .inWidescreen());
                startQuestTimer("SPAWN8", 6000, null, null);
                break;
            }
            case "SPAWN8": {
                whirpool = addSpawn(WHIRPOOL, new Location(16323, 214917, -9356));
                zone().tell(CameraMoved.of(camera4, 900, 255, 0, 0, 1500)
                        .turning(0, 10)
                        .inWidescreen());
                startQuestTimer("SPAWN9", 1000, null, null);
                break;
            }
            case "SPAWN9": {
                zone().tell(CameraMoved.of(camera4, 1000, 255, 0, 7000, 17000)
                        .turning(0, 25)
                        .inWidescreen());
                startQuestTimer("SPAWN10", 3000, null, null);
                break;
            }
            case "SPAWN10": {
                beleth = addSpawn(REAL_BELETH, new Location(16321, 214211, -9352, 49369));
                Cooldowns.turnSkillsOff(beleth);
                beleth.setInvul(true);
                beleth.setImmobilized(true);

                startQuestTimer("SPAWN11", 200, null, null);
                break;
            }
            case "SPAWN11": {
                zone().tell(GestureShown.of(beleth, 1));
                for (int i = 0; i < 6; i++) {
                    final int x = (int) ((150 * Math.cos(i * 1.046666667)) + 16323);
                    final int y = (int) ((150 * Math.sin(i * 1.046666667)) + 213059);
                    final Npc minion = addSpawn(FAKE_BELETH, new Location(x, y, -9357, 49152));
                    SummonAnimation.show(minion);
                    minion.decayMe();

                    minions.add(minion);
                }

                startQuestTimer("SPAWN12", 6800, null, null);
                break;
            }
            case "SPAWN12": {
                zone().tell(CameraMoved.of(beleth, 0, 270, -5, 0, 4000).inWidescreen());
                startQuestTimer("SPAWN13", 3500, null, null);
                break;
            }
            case "SPAWN13": {
                zone().tell(CameraMoved.of(beleth, 800, 270, 10, 3000, 6000).inWidescreen());
                startQuestTimer("SPAWN14", 5000, null, null);
                break;
            }
            case "SPAWN14": {
                zone().tell(CameraMoved.of(camera3, 100, 270, 15, 0, 5000).inWidescreen());
                zone().tell(CameraMoved.of(camera3, 100, 270, 15, 0, 5000).inWidescreen());
                startQuestTimer("SPAWN15", 100, null, null);
                break;
            }
            case "SPAWN15": {
                zone().tell(CameraMoved.of(camera3, 100, 270, 15, 3000, 6000)
                        .turning(0, 5)
                        .inWidescreen());
                startQuestTimer("SPAWN16", 1400, null, null);
                break;
            }
            case "SPAWN16": {
                beleth.teleToLocation(BELETH_SPAWN);

                startQuestTimer("SPAWN17", 200, null, null);
                break;
            }
            case "SPAWN17": {
                zone().tell(SkillAnimationPlayed.of(beleth, 5532, 1, 2000));
                startQuestTimer("SPAWN18", 2000, null, null);
                break;
            }
            case "SPAWN18": {
                zone().tell(CameraMoved.of(camera3, 700, 270, 20, 1500, 8000).inWidescreen());
                startQuestTimer("SPAWN19", 6900, null, null);
                break;
            }
            case "SPAWN19": {
                zone().tell(CameraMoved.of(camera3, 40, 260, 0, 0, 4000).inWidescreen());
                for (Npc fakeBeleth : minions) {
                    fakeBeleth.spawnMe();
                    Cooldowns.turnSkillsOff(fakeBeleth);
                    fakeBeleth.setInvul(true);
                    fakeBeleth.setImmobilized(true);
                }

                startQuestTimer("SPAWN20", 3000, null, null);
                break;
            }
            case "SPAWN20": {
                zone().tell(CameraMoved.of(camera3, 40, 280, 0, 0, 4000)
                        .turning(5, 0)
                        .inWidescreen());
                startQuestTimer("SPAWN21", 3000, null, null);
                break;
            }
            case "SPAWN21": {
                zone().tell(CameraMoved.of(camera3, 5, 250, 5, 0, 13000)
                        .turning(20, 15)
                        .inWidescreen());
                startQuestTimer("SPAWN22", 1000, null, null);
                break;
            }
            case "SPAWN22": {
                zone().tell(GestureShown.of(beleth, 3));
                startQuestTimer("SPAWN23", 4000, null, null);
                break;
            }
            case "SPAWN23": {
                zone().tell(SkillAnimationPlayed.of(beleth, 5533, 1, 2000));
                startQuestTimer("SPAWN24", 6800, null, null);
                break;
            }
            case "SPAWN24": {
                beleth.deleteMe();
                beleth = null;
                for (Npc fakeBeleth : minions) {
                    fakeBeleth.deleteMe();
                }

                minions.clear();

                camera1.deleteMe();
                camera2.deleteMe();
                camera3.deleteMe();
                camera4.deleteMe();

                for (Creature c : zone().getCharactersInside()) {
                    Cooldowns.turnSkillsOn(c);
                    c.setInvul(false);
                    c.setImmobilized(false);
                }

                lastAttack = ClockBridge.gameMillis();
                startQuestTimer("CHECK_ATTACK", 60000, null, null);
                startQuestTimer("SPAWN25", 60000, null, null);
                break;
            }
            case "SPAWN25": {
                minions.clear();

                Npc spawn;
                int a = 0;
                for (int i = 0; i < 16; i++) {
                    a++;

                    final int x = (int) ((650 * Math.cos(i * 0.39)) + 16323);
                    final int y = (int) ((650 * Math.sin(i * 0.39)) + 213170);
                    spawn = addSpawn(FAKE_BELETH, new Location(x, y, -9357, 49152));
                    minions.add(spawn);

                    if (a >= 2) {
                        spawn.setOverloaded(true);
                        a = 0;
                    }
                }

                final int[] xm = new int[16];
                final int[] ym = new int[16];
                for (int i = 0; i < 4; i++) {
                    xm[i] = (int) ((1700 * Math.cos((i * 1.57) + 0.78)) + 16323);
                    ym[i] = (int) ((1700 * Math.sin((i * 1.57) + 0.78)) + 213170);
                    spawn = addSpawn(FAKE_BELETH, new Location(xm[i], ym[i], -9357, 49152));
                    spawn.setImmobilized(true);
                    minions.add(spawn);
                }

                xm[4] = (xm[0] + xm[1]) / 2;
                ym[4] = (ym[0] + ym[1]) / 2;
                spawn = addSpawn(FAKE_BELETH, new Location(xm[4], ym[4], -9357, 49152));
                spawn.setImmobilized(true);
                minions.add(spawn);
                xm[5] = (xm[1] + xm[2]) / 2;
                ym[5] = (ym[1] + ym[2]) / 2;
                spawn = addSpawn(FAKE_BELETH, new Location(xm[5], ym[5], -9357, 49152));
                spawn.setImmobilized(true);
                minions.add(spawn);
                xm[6] = (xm[2] + xm[3]) / 2;
                ym[6] = (ym[2] + ym[3]) / 2;
                spawn = addSpawn(FAKE_BELETH, new Location(xm[6], ym[6], -9357, 49152));
                spawn.setImmobilized(true);
                minions.add(spawn);
                xm[7] = (xm[3] + xm[0]) / 2;
                ym[7] = (ym[3] + ym[0]) / 2;
                spawn = addSpawn(FAKE_BELETH, new Location(xm[7], ym[7], -9357, 49152));
                spawn.setImmobilized(true);
                minions.add(spawn);
                xm[8] = (xm[0] + xm[4]) / 2;
                ym[8] = (ym[0] + ym[4]) / 2;
                minions.add(addSpawn(FAKE_BELETH, new Location(xm[8], ym[8], -9357, 49152)));
                xm[9] = (xm[4] + xm[1]) / 2;
                ym[9] = (ym[4] + ym[1]) / 2;
                minions.add(addSpawn(FAKE_BELETH, new Location(xm[9], ym[9], -9357, 49152)));
                xm[10] = (xm[1] + xm[5]) / 2;
                ym[10] = (ym[1] + ym[5]) / 2;
                minions.add(addSpawn(FAKE_BELETH, new Location(xm[10], ym[10], -9357, 49152)));
                xm[11] = (xm[5] + xm[2]) / 2;
                ym[11] = (ym[5] + ym[2]) / 2;
                minions.add(addSpawn(FAKE_BELETH, new Location(xm[11], ym[11], -9357, 49152)));
                xm[12] = (xm[2] + xm[6]) / 2;
                ym[12] = (ym[2] + ym[6]) / 2;
                minions.add(addSpawn(FAKE_BELETH, new Location(xm[12], ym[12], -9357, 49152)));
                xm[13] = (xm[6] + xm[3]) / 2;
                ym[13] = (ym[6] + ym[3]) / 2;
                minions.add(addSpawn(FAKE_BELETH, new Location(xm[13], ym[13], -9357, 49152)));
                xm[14] = (xm[3] + xm[7]) / 2;
                ym[14] = (ym[3] + ym[7]) / 2;
                minions.add(addSpawn(FAKE_BELETH, new Location(xm[14], ym[14], -9357, 49152)));
                xm[15] = (xm[7] + xm[0]) / 2;
                ym[15] = (ym[7] + ym[0]) / 2;
                minions.add(addSpawn(FAKE_BELETH, new Location(xm[15], ym[15], -9357, 49152)));
                allowedObjId = getRandomEntry(minions).getObjectId();
                break;
            }
            case "SPAWN_REAL": {
                beleth = addSpawn(REAL_BELETH, new Location(16323, 213170, -9357, 49152));
                GrandBossManager.getInstance().addBoss((GrandBoss) beleth);
                break;
            }
            case "SPAWN26": {
                beleth.doDie(null);

                camera1 = addSpawn(29122, new Location(16323, 213170, -9357));
                Replication.emit(camera1, SoundPlayedAt.musicFrom(camera1, "BS07_D"));
                zone().tell(CameraMoved.of(camera1, 400, 290, 25, 0, 10000).inWidescreen());
                zone().tell(CameraMoved.of(camera1, 400, 290, 25, 0, 10000).inWidescreen());
                zone().tell(CameraMoved.of(camera1, 400, 110, 25, 4000, 10000).inWidescreen());
                zone().tell(GestureShown.of(beleth, 5));
                startQuestTimer("SPAWN27", 4000, null, null);
                break;
            }
            case "SPAWN27": {
                zone().tell(CameraMoved.of(camera1, 400, 295, 25, 4000, 5000).inWidescreen());
                startQuestTimer("SPAWN28", 4500, null, null);
                break;
            }
            case "SPAWN28": {
                zone().tell(CameraMoved.of(camera1, 400, 295, 10, 4000, 11000)
                        .turning(0, 25)
                        .inWidescreen());
                startQuestTimer("SPAWN29", 9000, null, null);
                break;
            }
            case "SPAWN29": {
                zone().tell(CameraMoved.of(camera1, 250, 90, 25, 0, 1000).inWidescreen());
                zone().tell(CameraMoved.of(camera1, 250, 90, 25, 0, 10000).inWidescreen());
                startQuestTimer("SPAWN30", 2000, null, null);
                break;
            }
            case "SPAWN30": {
                priest.spawnMe();
                beleth.deleteMe();

                camera2 = addSpawn(29121, new Location(14056, 213170, -9357));
                startQuestTimer("SPAWN31", 3500, null, null);
                break;
            }
            case "SPAWN31": {
                zone().tell(CameraMoved.of(camera2, 800, 180, 0, 0, 4000)
                        .turning(0, 10)
                        .inWidescreen());
                zone().tell(CameraMoved.of(camera2, 800, 180, 0, 0, 4000)
                        .turning(0, 10)
                        .inWidescreen());

                final Door door2 = DoorData.getInstance().getDoor(DOOR2);
                Doors.open(door2);

                Doors.open(DoorData.getInstance().getDoor(DOOR3));

                camera1.deleteMe();
                camera2.deleteMe();
                whirpool.deleteMe();

                for (Creature c : zone().getCharactersInside()) {
                    Cooldowns.turnSkillsOn(c);
                    c.setInvul(false);
                    c.setImmobilized(false);
                }
                break;
            }
            case "CHECK_ATTACK": {
                if ((lastAttack + 900000) < ClockBridge.gameMillis()) {
                    GrandBossManager.getInstance().setStatus(REAL_BELETH, ALIVE);
                    for (Creature creature : zone().getCharactersInside()) {
                        if (creature != null) {
                            if (creature.isNpc()) {
                                creature.deleteMe();
                            } else if (creature.isPlayer()) {
                                creature.teleToLocation(MapRegionData.getInstance()
                                        .getTeleToLocation(creature, TeleportWhereType.TOWN));
                            }
                        }
                    }

                    minions.clear();
                    beleth = null;
                    killedCount = 0;
                    cancelQuestTimers("SPAWN25");
                    cancelQuestTimers("SPAWN_REAL");
                    Doors.open(DoorData.getInstance().getDoor(DOOR1));

                    cancelQuestTimer("CHECK_ATTACK", null, null);
                } else {
                    startQuestTimer("CHECK_ATTACK", 60000, null, null);
                }
                break;
            }
        }

        return super.onEvent(event, npc, player);
    }

    @Override
    public void onEnterZone(Creature creature, ZoneType zone) {
        if (creature.isPlayer() && (GrandBossManager.getInstance().getStatus(REAL_BELETH) == INIT)) {
            if (priest != null) {
                priest.deleteMe();
            }

            if (stone != null) {
                stone.deleteMe();
            }

            GrandBossManager.getInstance().setStatus(REAL_BELETH, FIGHT);
            startQuestTimer("SPAWN1", 300000, null, null);
        }
    }

    @Override
    public void onSkillSee(Npc npc, Player player, Skill skill, List<WorldObject> targets, boolean isSummon) {
        if (!npc.isDead()
                && (npc.getId() == REAL_BELETH)
                && !npc.isCastingNow()
                && skill.hasEffectType(EffectType.HEAL)
                && (getRandom(100) < 80)) {
            npc.setTarget(player);
            npc.doCast(HORN_OF_RISING.getSkill());
        }
    }

    @Override
    public void onAggroRangeEnter(Npc npc, Player player, boolean isSummon) {
        if (!npc.isDead() && !npc.isCastingNow()) {
            if ((getRandom(100) < 40) && (World.getFirstVisibleObjectInRange(npc, Player.class, 200) != null)) {
                npc.doCast(BLEED.getSkill());
                return;
            }

            npc.setTarget(player);
            npc.doCast(FIREBALL.getSkill());
        }
    }

    @Override
    public void onSpellFinished(Npc npc, Player player, Skill skill) {
        if (!npc.isDead() && !npc.isCastingNow()) {
            if (!player.isDead()) {
                final double distance2 = npc.calculateDistance2D(player);
                if ((distance2 > 890) && !npc.isMovementDisabled()) {
                    npc.setTarget(player);
                    npc.getAI().setIntentionFollow(player);
                    startQuestTimer(
                            "CAST",
                            (int) (((distance2 - 890) / (npc.isRunning() ? npc.getRunSpeed() : npc.getWalkSpeed()))
                                    * 1000),
                            npc,
                            null);
                } else if (distance2 < 890) {
                    npc.setTarget(player);
                    npc.doCast(FIREBALL.getSkill());
                }
                return;
            }

            if ((getRandom(100) < 40) && (World.getFirstVisibleObjectInRange(npc, Player.class, 200) != null)) {
                npc.doCast(LIGHTENING.getSkill());
                return;
            }

            final Player fireballTarget = World.getFirstVisibleObjectInRange(npc, Player.class, 950);
            if (fireballTarget != null) {
                npc.setTarget(fireballTarget);
                npc.doCast(FIREBALL.getSkill());
                return;
            }

            npc.asAttackable().stopHatingEverybody();
        }
    }

    @Override
    public void onSpawn(Npc npc) {
        npc.setRunning();
        if ((World.getFirstVisibleObjectInRange(npc, Player.class, 300) != null) && (getRandom(100) < 60)) {
            npc.doCast(BLEED.getSkill());
        }

        if (npc.getId() == REAL_BELETH) {
            npc.getSpawn().setRespawnDelay(0);
        }
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        String html;
        if ((killer != null) && (player.getObjectId() == killer.getObjectId())) {
            killer = null;
            giveItems(player, RING);
            html = "data/html/default/32470a.htm";
        } else {
            html = "data/html/default/32470b.htm";
        }

        return HtmCache.getInstance().getHtm(player, html);
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        return onTalk(npc, player);
    }

    @Override
    public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon) {
        lastAttack = ClockBridge.gameMillis();
        if (getRandom(100) < 40) {
            return;
        }

        final double distance = npc.calculateDistance2D(attacker);
        if ((distance > 500) || (getRandom(100) < 80)) {
            for (Npc beleth : minions) {
                if ((beleth != null)
                        && !beleth.isDead()
                        && LocationUtil.checkIfInRange(900, beleth, attacker, false)
                        && !beleth.isCastingNow()) {
                    beleth.setTarget(attacker);
                    beleth.doCast(FIREBALL.getSkill());
                }
            }

            if ((this.beleth != null)
                    && !this.beleth.isDead()
                    && LocationUtil.checkIfInRange(900, this.beleth, attacker, false)
                    && !this.beleth.isCastingNow()) {
                this.beleth.setTarget(attacker);
                this.beleth.doCast(FIREBALL.getSkill());
            }
        } else if (!npc.isDead() && !npc.isCastingNow()) {
            if ((World.getFirstVisibleObjectInRange(npc, Player.class, 200) != null)) {
                npc.doCast(LIGHTENING.getSkill());
                return;
            }

            npc.asAttackable().stopHatingEverybody();
        }
    }

    /** Whoever killed him, but not for the body the scene shows. */
    @RegisterEvent(EventType.ON_CREATURE_DEATH)
    @RegisterType(ListenerRegisterType.NPC)
    @Id(REAL_BELETH)
    public void onDeathOfBeleth(OnCreatureDeath event) {
        final GrandBossManager bosses = GrandBossManager.getInstance();
        if (bosses.getStatus(REAL_BELETH) == DEAD) {
            return;
        }

        cancelQuestTimer("CHECK_ATTACK", null, null);
        final RaidBossSettings.Beleth beleth = GameSettings.RAID_BOSS.get().beleth();
        final long baseIntervalMillis = beleth.respawn().toMillis();
        final long randomRangeMillis = beleth.respawnSpread().toMillis();
        final long respawnTime = baseIntervalMillis + getRandom(-randomRangeMillis, randomRangeMillis);
        bosses.recordDeath(REAL_BELETH, DEAD, Instant.ofEpochMilli(ClockBridge.wallMillis() + respawnTime));
        startQuestTimer("BELETH_UNLOCK", respawnTime, null, null);
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        if (npc.getId() == REAL_BELETH) {
            cancelQuestTimer("CHECK_ATTACK", null, null);
            setBelethKiller(killer);
            deleteAll();
            npc.deleteMe();

            for (Creature c : zone().getCharactersInside()) {
                Cooldowns.turnSkillsOff(c);
                c.setInvul(true);
                c.setImmobilized(true);
            }

            beleth = addSpawn(REAL_BELETH, new Location(16323, 213170, -9357, 49152));
            Cooldowns.turnSkillsOff(beleth);
            beleth.setInvul(true);
            beleth.setImmobilized(true);

            priest = addSpawn(ELF, new Location(beleth));
            SummonAnimation.show(priest);
            priest.decayMe();

            stone = addSpawn(STONE_COFFIN, new Location(12470, 215607, -9381, 49152));

            killedCount = 0;

            startQuestTimer("SPAWN26", 1000, null, null);
        } else if (npc.getObjectId() == allowedObjId) {
            deleteAll();

            killedCount++;
            if (killedCount >= 5) {
                startQuestTimer("SPAWN_REAL", 60000, null, null);
            } else {
                startQuestTimer("SPAWN25", 60000, null, null);
            }
        }
    }

    private void setBelethKiller(Player killer) {
        if (killer.getParty() != null) {
            if (killer.getParty().getCommandChannel() != null) {
                this.killer = killer.getParty().getCommandChannel().getLeader();
            } else {
                this.killer = killer.getParty().getLeader();
            }
        } else {
            this.killer = killer;
        }
    }

    private void deleteAll() {
        for (Npc minion : minions) {
            if (!minion.isDead()) {
                minion.abortCast();
                minion.setTarget(null);
                minion.getAI().setIntentionIdle();
                minion.deleteMe();
            }
        }

        minions.clear();
        allowedObjId = 0;
    }

    public static void main(String[] args) {
        new Beleth();
    }
}
