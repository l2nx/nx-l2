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
package app.l2nx.highfive.scripts.ai.bosses.Core;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GrandBossConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.managers.GrandBossManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenerRegisterType;
import app.l2nx.highfive.mechanics.events.annotations.Id;
import app.l2nx.highfive.mechanics.events.annotations.RegisterEvent;
import app.l2nx.highfive.mechanics.events.annotations.RegisterType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.StatSet;
import java.time.Instant;
import lombok.extern.slf4j.Slf4j;

/**
 * Core grand boss AI handler.<br>
 * Manages Core lifecycle, minion spawning and Cruma teleport shortcuts.
 * <ul>
 * <li>Restores Core state from database and schedules respawn.</li>
 * <li>Spawns and respawns minions with per-position tracking.</li>
 * <li>Controls Core voice lines and teleport cubes on death.</li>
 * </ul>
 * @author BazookaRpm
 */
@Slf4j
public class Core extends Script {

    // NPC identifiers.
    private static final int CORE_NPC_ID = 29006;
    private static final int TELEPORT_CUBE_NPC_ID = 899099;

    // Boss status flags.
    private static final byte STATUS_ALIVE = 0;
    private static final byte STATUS_DEAD = 1;

    // Event identifiers.
    private static final String EVENT_CORE_UNLOCK = "core_unlock";
    private static final String EVENT_TELEPORT_PREFIX = "TELEPORT";

    // Timing constants.
    private static final long MILLIS_PER_HOUR = 3600000L;
    private static final int TELEPORT_CUBE_DESPAWN_MS = 900000;

    // Teleport destinations.
    private static final Location LOCATION_CRUMA_ENTRANCE = new Location(17253, 114232, -3440); // Cruma Tower entrance.
    private static final Location LOCATION_CRUMA_CORE_FLOOR3 =
            new Location(17719, 115590, -6584); // Cruma Core (3rd floor).

    // Core spawn position.
    private static final Location CORE_DEFAULT_SPAWN = new Location(17726, 108915, -6480);

    // Attack state.
    private static boolean firstAttacked;

    /**
     * Initializes Core AI, restores boss state and schedules respawn if needed.
     */
    private Core() {
        addAttackId(CORE_NPC_ID);
        addSpawnId(CORE_NPC_ID);
        addStartNpc(TELEPORT_CUBE_NPC_ID);
        addFirstTalkId(TELEPORT_CUBE_NPC_ID);
        addTalkId(TELEPORT_CUBE_NPC_ID);
    }

    @Override
    public void onActivate() {
        firstAttacked = false;

        final GrandBossManager bossManager = GrandBossManager.getInstance();
        final StatSet info = bossManager.getStatSet(CORE_NPC_ID);
        final int status = bossManager.getStatus(CORE_NPC_ID);
        if (status == STATUS_DEAD) {
            final long remaining = info.getLong("respawn_time") - ClockBridge.wallMillis();
            if (remaining > 0) {
                startQuestTimer(EVENT_CORE_UNLOCK, remaining, null, null);
            } else {
                final GrandBoss core = (GrandBoss) addSpawn(CORE_NPC_ID, CORE_DEFAULT_SPAWN, false, 0);
                bossManager.setStatus(CORE_NPC_ID, STATUS_ALIVE);
                spawnBoss(core);
            }
        } else {
            final boolean attacked = GlobalVariablesManager.getInstance().getBoolean("Core_Attacked", false);
            if (attacked) {
                firstAttacked = true;
            }

            final int locX = info.getInt("loc_x");
            final int locY = info.getInt("loc_y");
            final int locZ = info.getInt("loc_z");
            final int heading = info.getInt("heading");
            final double hp = info.getDouble("currentHP");
            final double mp = info.getDouble("currentMP");

            final GrandBoss core = (GrandBoss) addSpawn(CORE_NPC_ID, locX, locY, locZ, heading, false, 0);
            Health.setHp(core, hp);
            Health.setMp(core, mp);
            spawnBoss(core);
        }
    }

    private static void setAttacked(boolean attacked) {
        firstAttacked = attacked;
        GlobalVariablesManager.getInstance().set("Core_Attacked", attacked);
    }

    /**
     * Registers Core in the boss manager; its guards come with it, as its template says.
     * @param npc The Core boss instance.
     */
    public void spawnBoss(GrandBoss npc) {
        if (npc == null) {
            return;
        }

        GrandBossManager.getInstance().addBoss(npc);
        Replication.emit(npc, SoundPlayedAt.musicFrom(npc, "BS01_A"));
    }

    /**
     * Handles timed events such as Core unlock and teleport.
     */
    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (event == null) {
            return super.onEvent(null, npc, player);
        }

        if (EVENT_CORE_UNLOCK.equals(event)) {
            final GrandBoss core = (GrandBoss) addSpawn(CORE_NPC_ID, CORE_DEFAULT_SPAWN, false, 0);
            GrandBossManager.getInstance().setStatus(CORE_NPC_ID, STATUS_ALIVE);
            spawnBoss(core);
        } else if (event.startsWith(EVENT_TELEPORT_PREFIX)) {
            if (player != null) {
                final String[] split = event.split(" ");
                if (split.length >= 2) {
                    final String destination = split[1];
                    switch (destination) {
                        case "floor3": {
                            player.teleToLocation(LOCATION_CRUMA_CORE_FLOOR3);
                            break;
                        }
                        case "ground": {
                            player.teleToLocation(LOCATION_CRUMA_ENTRANCE);
                            break;
                        }
                        default: {
                            log.warn("Unknown teleport destination '{}' in event '{}'.", destination, event);
                            break;
                        }
                    }
                } else {
                    log.warn("TELEPORT event missing destination token: '{}'.", event);
                }
            }
        }

        return super.onEvent(event, npc, player);
    }

    /**
     * Handles Core attack events and broadcasts combat voice lines.
     */
    @Override
    public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon) {
        // The blow that destroys it is told after its death, and is no intrusion for the next Core.
        if (npc.isDead()) {
            return;
        }

        if (firstAttacked) {
            if (getRandom(100) == 0) {
                npc.say(ChatType.NPC_GENERAL, NpcStringId.REMOVING_INTRUDERS);
            }
        } else {
            setAttacked(true);
            npc.say(ChatType.NPC_GENERAL, NpcStringId.A_NON_PERMITTED_TARGET_HAS_BEEN_DISCOVERED);
            npc.say(ChatType.NPC_GENERAL, NpcStringId.INTRUDER_REMOVAL_SYSTEM_INITIATED);
        }
    }

    /** Whoever killed it. */
    @RegisterEvent(EventType.ON_CREATURE_DEATH)
    @RegisterType(ListenerRegisterType.NPC)
    @Id(CORE_NPC_ID)
    public void onDeathOfCore(OnCreatureDeath event) {
        final Npc core = (Npc) event.target();
        Replication.emit(core, SoundPlayedAt.musicFrom(core, "BS02_D"));
        core.say(ChatType.NPC_GENERAL, NpcStringId.A_FATAL_ERROR_HAS_OCCURRED);
        core.say(ChatType.NPC_GENERAL, NpcStringId.SYSTEM_IS_BEING_SHUT_DOWN);
        core.say(ChatType.NPC_GENERAL, NpcStringId.EMPTY);

        setAttacked(false);

        addSpawn(TELEPORT_CUBE_NPC_ID, 16502, 110165, -6394, 0, false, TELEPORT_CUBE_DESPAWN_MS);
        addSpawn(TELEPORT_CUBE_NPC_ID, 18948, 110166, -6397, 0, false, TELEPORT_CUBE_DESPAWN_MS);

        final long baseIntervalMillis = GrandBossConfig.CORE_SPAWN_INTERVAL * MILLIS_PER_HOUR;
        final long randomRangeMillis = GrandBossConfig.CORE_SPAWN_RANDOM * MILLIS_PER_HOUR;
        final long respawnTime = baseIntervalMillis + getRandom(-randomRangeMillis, randomRangeMillis);
        GrandBossManager.getInstance()
                .recordDeath(CORE_NPC_ID, STATUS_DEAD, Instant.ofEpochMilli(ClockBridge.wallMillis() + respawnTime));

        startQuestTimer(EVENT_CORE_UNLOCK, respawnTime, null, null);
    }

    @Override
    public void onSpawn(Npc npc) {
        npc.setImmobilized(true);
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        return npc.getId() + ".html";
    }

    public static void main(String[] args) {
        new Core();
    }
}
