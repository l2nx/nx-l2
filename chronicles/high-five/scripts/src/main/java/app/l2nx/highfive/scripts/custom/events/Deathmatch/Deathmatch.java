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
package app.l2nx.highfive.scripts.custom.events.Deathmatch;

import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.custom.DualboxCheckConfig;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.zone.ZoneForm;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.annotations.RegisterEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogout;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.script.Event;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.minigame.BlockChecker;
import app.l2nx.highfive.minigame.view.MatchPhase;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.util.MapUtil;
import app.l2nx.highfive.util.StatSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Deathmatch event.
 * @author NasSeKa
 */
public class Deathmatch extends Event {
    private static final String EVENT_NAME = "Deathmatch";

    // NPC
    private static final int MANAGER = 70011;

    // Skills
    private static final SkillHolder[] FIGHTER_BUFFS = {
        new SkillHolder(4322, 1), // Wind Walk
        new SkillHolder(4323, 1), // Shield
        new SkillHolder(5637, 1), // Magic Barrier
        new SkillHolder(4324, 1), // Bless the Body
        new SkillHolder(4325, 1), // Vampiric Rage
        new SkillHolder(4326, 1), // Regeneration
        new SkillHolder(5632, 1), // Haste
    };
    private static final SkillHolder[] MAGE_BUFFS = {
        new SkillHolder(4322, 1), // Wind Walk
        new SkillHolder(4323, 1), // Shield
        new SkillHolder(5637, 1), // Magic Barrier
        new SkillHolder(4328, 1), // Bless the Soul
        new SkillHolder(4329, 1), // Acumen
        new SkillHolder(4330, 1), // Concentration
        new SkillHolder(4331, 1), // Empower
    };
    private static final SkillHolder GHOST_WALKING = new SkillHolder(100000, 1); // Custom Ghost Walking
    // Others
    private static final int INSTANCE_ID = 3049;
    private static final int BLUE_DOOR_ID = 24190002;
    private static final int RED_DOOR_ID = 24190003;
    private static final Location MANAGER_SPAWN_LOC = new Location(83425, 148585, -3406, 32938);
    private static final ZoneForm SPAWN_1 =
            ZoneManager.getInstance().getZoneByName("colosseum_battle1").getZone();
    private static final ZoneForm SPAWN_2 =
            ZoneManager.getInstance().getZoneByName("colosseum_battle2").getZone();
    private static final ZoneForm SPAWN_3 =
            ZoneManager.getInstance().getZoneByName("colosseum_battle3").getZone();

    // Settings
    private static final int REGISTRATION_TIME = 1; // Minutes
    private static final int WAIT_TIME = 20; // Seconds
    private static final int FIGHT_TIME = 3; // Minutes
    private static final int INACTIVITY_TIME = 2; // Minutes
    private static final int MINIMUM_PARTICIPANT_LEVEL = 85;
    private static final int MAXIMUM_PARTICIPANT_LEVEL = 200;
    private static final int MINIMUM_PARTICIPANT_COUNT = 4;
    private static final int MAXIMUM_PARTICIPANT_COUNT = 24; // Scoreboard has 25 slots
    private static final ItemHolder REWARD = new ItemHolder(57, 1000000); // Adena

    // Misc
    private static final Map<Player, Integer> PLAYER_SCORES = new LinkedHashMap<>();
    private static final Set<Player> PLAYER_LIST = new LinkedHashSet<>();
    private static InstanceWorld PVP_WORLD = null;
    private static Npc MANAGER_NPC_INSTANCE = null;
    private static boolean EVENT_ACTIVE = false;

    private Deathmatch() {
        addTalkId(MANAGER);
        addFirstTalkId(MANAGER);
    }

    @Override
    public void onActivate() {
        loadSchedules("data/scripts/custom/events/Deathmatch/config.xml");
    }

    @Override
    public void onTimerEvent(String event, StatSet params, Npc npc, Player player) {
        if (event.startsWith(SCHEDULE_TIMER)) {
            eventStart(null);
            scheduleStart(event, params);
        }
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (!EVENT_ACTIVE) {
            return null;
        }

        String htmltext = null;
        switch (event) {
            case "Participate": {
                if (canRegister(player)) {
                    if ((DualboxCheckConfig.DUALBOX_CHECK_MAX_L2EVENT_PARTICIPANTS_PER_IP == 0)
                            || AntiFeedManager.getInstance()
                                    .tryAddPlayer(
                                            AntiFeedManager.L2EVENT_ID,
                                            player,
                                            DualboxCheckConfig.DUALBOX_CHECK_MAX_L2EVENT_PARTICIPANTS_PER_IP)) {
                        PLAYER_LIST.add(player);
                        PLAYER_SCORES.put(player, 0);
                        player.setRegisteredOnEvent(true);
                        addLogoutListener(player);
                        htmltext = "registration-success.html";
                    } else {
                        htmltext = "registration-ip.html";
                    }
                } else {
                    htmltext = "registration-failed.html";
                }
                break;
            }
            case "CancelParticipation": {
                if (player.isOnEvent()) {
                    return null;
                }

                // Remove the player from the IP count.
                if (DualboxCheckConfig.DUALBOX_CHECK_MAX_L2EVENT_PARTICIPANTS_PER_IP > 0) {
                    AntiFeedManager.getInstance().removePlayer(AntiFeedManager.L2EVENT_ID, player);
                }

                PLAYER_LIST.remove(player);
                PLAYER_SCORES.remove(player);
                removeListeners(player);
                player.setRegisteredOnEvent(false);
                htmltext = "registration-canceled.html";
                break;
            }
            case "BuffHeal": {
                if (player.isOnEvent() || player.isGM()) {
                    if (player.isInCombat()) {
                        htmltext = "manager-combat.html";
                    } else {
                        if (player.isMageClass()) {
                            for (SkillHolder skill : MAGE_BUFFS) {
                                npc.setTarget(player);
                                npc.doCast(skill.getSkill());

                                // No animation.
                                // skill.getSkill().applyEffects(npc, player);
                            }
                        } else {
                            for (SkillHolder skill : FIGHTER_BUFFS) {
                                npc.setTarget(player);
                                npc.doCast(skill.getSkill());

                                // No animation.
                                // skill.getSkill().applyEffects(npc, player);
                            }
                        }

                        Health.fill(player);
                    }
                }
                break;
            }
            case "TeleportToArena": {
                // Remove offline players.
                for (Player participant : List.copyOf(PLAYER_LIST)) {
                    if ((participant == null) || (participant.isOnlineInt() != 1)) {
                        PLAYER_LIST.remove(participant);
                        PLAYER_SCORES.remove(participant);
                    }
                }

                // Check if there are enough players to start the event.
                if (PLAYER_LIST.size() < MINIMUM_PARTICIPANT_COUNT) {
                    World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.EVENT_LACKS_PARTICIPANTS)
                            .text(EVENT_NAME)
                            .build());
                    for (Player participant : PLAYER_LIST) {
                        removeListeners(participant);
                        participant.setRegisteredOnEvent(false);
                    }

                    EVENT_ACTIVE = false;
                    return null;
                }

                // Create the instance.
                final InstanceWorld world = new InstanceWorld();
                world.setInstance(InstanceManager.getInstance().createDynamicInstance(INSTANCE_ID));
                InstanceManager.getInstance().addWorld(world);
                PVP_WORLD = world;

                // Make sure doors are closed.
                PVP_WORLD.getDoors().forEach(Doors::close);

                // Randomize player list.
                final List<Player> playerList = new ArrayList<>(PLAYER_LIST.size());
                playerList.addAll(PLAYER_LIST);
                Collections.shuffle(playerList, ClockBridge.random());
                PLAYER_LIST.clear();
                PLAYER_LIST.addAll(playerList);

                for (Player participant : PLAYER_LIST) {
                    participant.setOnEvent(true);
                    participant.setOnSoloEvent(true);
                    participant.setRegisteredOnEvent(false);
                    PVP_WORLD.addAllowed(participant);
                    participant.leaveParty();
                    RANDOM:
                    switch (getRandom(1, 3)) {
                        case 1: {
                            participant.teleToLocation(SPAWN_1.getRandomPoint(), PVP_WORLD.getInstanceId(), 50);
                            break RANDOM;
                        }
                        case 2: {
                            participant.teleToLocation(SPAWN_2.getRandomPoint(), PVP_WORLD.getInstanceId(), 50);
                            break RANDOM;
                        }
                        case 3: {
                            participant.teleToLocation(SPAWN_3.getRandomPoint(), PVP_WORLD.getInstanceId(), 50);
                            break RANDOM;
                        }
                    }

                    participant.setInvul(true);
                    participant.setImmobilized(true);
                    Cooldowns.turnSkillsOff(participant);
                    final Summon summon = participant.getSummon();
                    if (summon != null) {
                        summon.setInvul(true);
                        summon.setImmobilized(true);
                        Cooldowns.turnSkillsOff(summon);
                    }

                    addDeathListener(participant);
                }

                // Spawn managers.
                // addSpawn(MANAGER, BLUE_BUFFER_SPAWN_LOC, false, (WAIT_TIME + FIGHT_TIME) * 60000, false,
                // PVP_WORLD.getId());
                // addSpawn(MANAGER, RED_BUFFER_SPAWN_LOC, false, (WAIT_TIME + FIGHT_TIME) * 60000, false,
                // PVP_WORLD.getId());
                // Initialize scores.
                // BLUE_SCORE = 0;
                // RED_SCORE = 0;
                // Initialize scoreboard.
                PVP_WORLD.tell(MatchScoresShown.of(MatchPhase.BEGINS, MapUtil.sortByValue(PLAYER_SCORES, true)));

                // Schedule start.
                startQuestTimer("5", (WAIT_TIME * 1000) - 5000, null, null);
                startQuestTimer("4", (WAIT_TIME * 1000) - 4000, null, null);
                startQuestTimer("3", (WAIT_TIME * 1000) - 3000, null, null);
                startQuestTimer("2", (WAIT_TIME * 1000) - 2000, null, null);
                startQuestTimer("1", (WAIT_TIME * 1000) - 1000, null, null);
                startQuestTimer("StartFight", WAIT_TIME * 1000, null, null);
                break;
            }
            case "StartFight": {
                // Open doors.
                // PVP_WORLD.openDoor(BLUE_DOOR_ID);
                // PVP_WORLD.openDoor(RED_DOOR_ID);
                // Send message.
                PVP_WORLD.tell(
                        onScreen(ScriptText.EVENT_FIGHT_BEGINS, 5).effect(true).build());
                for (Player participant : PLAYER_LIST) {
                    participant.setInvul(false);
                    participant.setImmobilized(false);
                    Cooldowns.turnSkillsOn(participant);
                    final Summon summon = participant.getSummon();
                    if (summon != null) {
                        summon.setInvul(false);
                        summon.setImmobilized(false);
                        Cooldowns.turnSkillsOn(summon);
                    }
                }

                // Schedule finish.
                startQuestTimer("10", (FIGHT_TIME * 60000) - 10000, null, null);
                startQuestTimer("9", (FIGHT_TIME * 60000) - 9000, null, null);
                startQuestTimer("8", (FIGHT_TIME * 60000) - 8000, null, null);
                startQuestTimer("7", (FIGHT_TIME * 60000) - 7000, null, null);
                startQuestTimer("6", (FIGHT_TIME * 60000) - 6000, null, null);
                startQuestTimer("5", (FIGHT_TIME * 60000) - 5000, null, null);
                startQuestTimer("4", (FIGHT_TIME * 60000) - 4000, null, null);
                startQuestTimer("3", (FIGHT_TIME * 60000) - 3000, null, null);
                startQuestTimer("2", (FIGHT_TIME * 60000) - 2000, null, null);
                startQuestTimer("1", (FIGHT_TIME * 60000) - 1000, null, null);
                startQuestTimer("EndFight", FIGHT_TIME * 60000, null, null);
                break;
            }
            case "EndFight": {
                // Close doors.
                PVP_WORLD.closeDoor(BLUE_DOOR_ID);
                PVP_WORLD.closeDoor(RED_DOOR_ID);

                // Disable players.
                for (Player participant : PLAYER_LIST) {
                    participant.setInvul(true);
                    participant.setImmobilized(true);
                    Cooldowns.turnSkillsOff(participant);
                    final Summon summon = participant.getSummon();
                    if (summon != null) {
                        summon.setInvul(true);
                        summon.setImmobilized(true);
                        Cooldowns.turnSkillsOff(summon);
                    }
                }

                // Make sure noone is dead.
                for (Player participant : PLAYER_LIST) {
                    if (participant.isDead()) {
                        participant.doRevive();
                    }
                }

                // Every participant may have left before the end: then nobody wins.
                if (!PLAYER_SCORES.isEmpty()) {
                    final Player winner = Collections.max(PLAYER_SCORES.entrySet(), Map.Entry.comparingByValue())
                            .getKey();
                    Items.grant(ItemProcessType.REWARD, winner, REWARD.getId(), REWARD.getCount(), player);
                }

                startQuestTimer("ScoreBoard", 3500, null, null);
                startQuestTimer("TeleportOut", 7000, null, null);
                break;
            }
            case "ScoreBoard": {
                PVP_WORLD.tell(MatchScoresShown.of(MatchPhase.OVER, MapUtil.sortByValue(PLAYER_SCORES, true)));
                break;
            }
            case "TeleportOut": {
                // Remove event listeners.
                for (Player participant : PLAYER_LIST) {
                    removeListeners(participant);
                    participant.setOnEvent(false);
                    participant.setOnSoloEvent(false);
                    participant.leaveParty();
                    PVP_WORLD.ejectPlayer(participant);
                }

                // Destroy world.
                if (PVP_WORLD != null) {
                    final Instance instance = InstanceManager.getInstance().getInstance(PVP_WORLD.getInstanceId());
                    if (instance != null) {
                        instance.setDuration(60000);
                        instance.setEmptyDestroyTime(0);
                    }

                    PVP_WORLD = null;
                }

                // Enable players.
                for (Player participant : PLAYER_LIST) {
                    participant.setInvul(false);
                    participant.setImmobilized(false);
                    Cooldowns.turnSkillsOn(participant);
                    final Summon summon = participant.getSummon();
                    if (summon != null) {
                        summon.setInvul(false);
                        summon.setImmobilized(false);
                        Cooldowns.turnSkillsOn(summon);
                    }
                }

                EVENT_ACTIVE = false;
                break;
            }
            case "ResurrectPlayer": {
                if (player.isDead() && player.isOnEvent()) {
                    player.setIsPendingRevive(true);
                    RANDOM:
                    switch (getRandom(1, 3)) {
                        case 1: {
                            player.teleToLocation(SPAWN_1.getRandomPoint(), PVP_WORLD.getInstanceId(), 50);
                            break RANDOM;
                        }
                        case 2: {
                            player.teleToLocation(SPAWN_2.getRandomPoint(), PVP_WORLD.getInstanceId(), 50);
                            break RANDOM;
                        }
                        case 3: {
                            player.teleToLocation(SPAWN_3.getRandomPoint(), PVP_WORLD.getInstanceId(), 50);
                            break RANDOM;
                        }
                    }

                    resetActivityTimers(player);
                }
                break;
            }
            case "10":
            case "9":
            case "8":
            case "7":
            case "6":
            case "5":
            case "4":
            case "3":
            case "2":
            case "1": {
                broadcastScreenMessage(event, 4);
                break;
            }
            case "manager-cancel": {
                final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                html.setFile(player, "data/scripts/custom/events/Deathmatch/manager-cancel.html");
                html.replace("%player_numbers%", String.valueOf(PLAYER_LIST.size()));
                player.showHtml(html);
                break;
            }
            case "manager-register": {
                final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                html.setFile(player, "data/scripts/custom/events/Deathmatch/manager-register.html");
                html.replace("%player_numbers%", String.valueOf(PLAYER_LIST.size()));
                player.showHtml(html);
                break;
            }
        }

        // Activity timer.
        if (event.startsWith("KickPlayer")
                && (player != null)
                && (player.getInstanceId() == PVP_WORLD.getInstanceId())) {
            if (event.contains("Warning")) {
                player.tell(onScreen(ScriptText.EVENT_YOU_ARE_INACTIVE, 10).build());
            } else {
                PVP_WORLD.ejectPlayer(player);
                PLAYER_LIST.remove(player);
                PLAYER_SCORES.remove(player);
                player.setOnEvent(false);
                player.setOnSoloEvent(false);
                removeListeners(player);
                player.tell(ScriptText.EVENT_KICKED_INACTIVE);
                if (PVP_WORLD != null) {
                    PVP_WORLD.tell(onScreen(ScriptText.EVENT_INACTIVE_PLAYER_OUT, 7)
                            .player(player.getName())
                            .effect(true)
                            .build());
                }
            }
        }

        if (event.startsWith("RegistrationWarn:")) {
            final int minutesLeft = Integer.parseInt(event.split(":")[1]);
            World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.EVENT_REGISTRATION_OPEN)
                    .text(EVENT_NAME)
                    .number(minutesLeft)
                    .build());
        }

        return htmltext;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        // Event not active.
        if (!EVENT_ACTIVE) {
            return null;
        }

        // Player has already registered.
        if (PLAYER_LIST.contains(player)) {
            // Npc is in instance.
            if (npc.isInInstance()) {
                return "manager-buffheal.html";
            }

            startQuestTimer("manager-cancel", 5, npc, player);
            return "manager-cancel.html";
        }

        // Player is not registered.
        startQuestTimer("manager-register", 5, npc, player);
        return "manager-register.html";
    }

    @Override
    public void onExitZone(Creature creature, ZoneType zone) {
        if (creature.isPlayer()) {
            final Player player = creature.asPlayer();
            if (player.isOnEvent()) {
                cancelQuestTimer("KickPlayer" + player.getObjectId(), null, player);
                cancelQuestTimer("KickPlayerWarning" + player.getObjectId(), null, player);

                // Removed invulnerability shield.
                if (player.isAffectedBySkill(GHOST_WALKING.getSkillId())) {
                    player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, GHOST_WALKING.getSkill());
                }
            }
        }
    }

    private boolean canRegister(Player player) {
        if (PLAYER_LIST.contains(player)) {
            player.tell(ScriptText.EVENT_REGISTERED);
            return false;
        }

        if (player.getLevel() < MINIMUM_PARTICIPANT_LEVEL) {
            player.tell(ScriptText.EVENT_LEVEL_TOO_LOW);
            return false;
        }

        if (player.getLevel() > MAXIMUM_PARTICIPANT_LEVEL) {
            player.tell(ScriptText.EVENT_LEVEL_TOO_HIGH);
            return false;
        }

        if (player.isRegisteredOnEvent() || BlockChecker.isPlaying(player)) {
            player.tell(ScriptText.EVENT_OTHER_REGISTERED);
            return false;
        }

        if (PLAYER_LIST.size() >= MAXIMUM_PARTICIPANT_COUNT) {
            player.tell(ScriptText.EVENT_FULL);
            return false;
        }

        if (player.isFlyingMounted()) {
            player.tell(ScriptText.EVENT_FLYING);
            return false;
        }

        if (player.isTransformed()) {
            player.tell(ScriptText.EVENT_TRANSFORMED);
            return false;
        }

        if (!player.isInventoryUnder80(false)) {
            player.tell(ScriptText.EVENT_INVENTORY_SLOTS);
            player.tell(ScriptText.EVENT_REMOVE_ITEMS);
            return false;
        }

        if ((player.getWeightPenalty() != 0)) {
            player.tell(ScriptText.EVENT_INVENTORY_WEIGHT);
            player.tell(ScriptText.EVENT_REMOVE_ITEMS);
            return false;
        }

        if (player.isCursedWeaponEquipped() || (player.getKarma() > 0)) {
            player.tell(ScriptText.EVENT_CHAOTIC);
            return false;
        }

        if (Duels.isInDuel(player)) {
            player.tell(ScriptText.EVENT_IN_DUEL);
            return false;
        }

        if (player.isInOlympiadMode() || OlympiadManager.getInstance().isRegistered(player)) {
            player.tell(ScriptText.EVENT_IN_OLYMPIAD);
            return false;
        }

        if (player.isInInstance()) {
            player.tell(ScriptText.EVENT_IN_REFLECTION);
            return false;
        }

        if (player.isInsideZone(ZoneId.SIEGE)) {
            player.tell(ScriptText.EVENT_IN_SIEGE);
            return false;
        }

        if (Angling.isFishing(player)) {
            player.tell(ScriptText.EVENT_FISHING);
            return false;
        }

        return true;
    }

    private static ScreenTextShown.ScreenTextShownBuilder onScreen(TextKey key, int seconds) {
        return ScreenTextShown.builder(key, Duration.ofSeconds(seconds)).fade(true);
    }

    private void broadcastScreenMessage(String message, int duration) {
        PVP_WORLD.tell(ScreenLineShown.of(message, Duration.ofSeconds(duration)).fading());
    }

    private void addLogoutListener(Player player) {
        player.addListener(new ConsumerEventListener(
                player, EventType.ON_PLAYER_LOGOUT, (OnPlayerLogout event) -> onPlayerLogout(event), this));
    }

    private void addDeathListener(Player player) {
        player.addListener(new ConsumerEventListener(
                player, EventType.ON_CREATURE_DEATH, (OnCreatureDeath event) -> onPlayerDeath(event), this));
    }

    private void removeListeners(Player player) {
        for (AbstractEventListener listener : player.getListeners(EventType.ON_PLAYER_LOGOUT)) {
            if (listener.getOwner() == this) {
                listener.unregisterMe();
            }
        }

        for (AbstractEventListener listener : player.getListeners(EventType.ON_CREATURE_DEATH)) {
            if (listener.getOwner() == this) {
                listener.unregisterMe();
            }
        }
    }

    private void resetActivityTimers(Player player) {
        cancelQuestTimer("KickPlayer" + player.getObjectId(), null, player);
        cancelQuestTimer("KickPlayerWarning" + player.getObjectId(), null, player);
        startQuestTimer(
                "KickPlayer" + player.getObjectId(),
                PVP_WORLD.getDoor(BLUE_DOOR_ID).isOpen()
                        ? INACTIVITY_TIME * 60000
                        : (INACTIVITY_TIME * 60000) + (WAIT_TIME * 1000),
                null,
                player);
        startQuestTimer(
                "KickPlayerWarning" + player.getObjectId(),
                PVP_WORLD.getDoor(BLUE_DOOR_ID).isOpen()
                        ? (INACTIVITY_TIME / 2) * 60000
                        : ((INACTIVITY_TIME / 2) * 60000) + (WAIT_TIME * 1000),
                null,
                player);
    }

    @RegisterEvent(EventType.ON_PLAYER_LOGOUT)
    private void onPlayerLogout(OnPlayerLogout event) {
        final Player player = event.player();

        // Remove player from lists.
        PLAYER_LIST.remove(player);
        PLAYER_SCORES.remove(player);
    }

    @RegisterEvent(EventType.ON_CREATURE_DEATH)
    public void onPlayerDeath(OnCreatureDeath event) {
        if (event.target().isPlayer()) {
            final Player killedPlayer = event.target().asPlayer();
            final Player killer = event.attacker().asPlayer();

            // Confirm player kill.
            PLAYER_SCORES.put(killer, PLAYER_SCORES.get(killer) + 1);
            PVP_WORLD.tell(MatchScoresShown.of(MatchPhase.GOES_ON, MapUtil.sortByValue(PLAYER_SCORES, true)));

            // Auto release after 10 seconds.
            startQuestTimer("ResurrectPlayer", 10000, null, killedPlayer);
        }
    }

    @Override
    public boolean eventStart(Player eventMaker) {
        if (EVENT_ACTIVE) {
            return false;
        }

        EVENT_ACTIVE = true;

        // Cancel timers. (In case event started immediately after another event was canceled.).
        cancelAllQuestTimers();

        // Register the event at AntiFeedManager and clean it for just in case if the event is already registered.
        if (DualboxCheckConfig.DUALBOX_CHECK_MAX_L2EVENT_PARTICIPANTS_PER_IP > 0) {
            AntiFeedManager.getInstance().registerEvent(AntiFeedManager.L2EVENT_ID);
            AntiFeedManager.getInstance().clear(AntiFeedManager.L2EVENT_ID);
        }

        // Clear player lists.
        PLAYER_LIST.clear();
        PLAYER_SCORES.clear();

        // Spawn event manager.
        MANAGER_NPC_INSTANCE = addSpawn(MANAGER, MANAGER_SPAWN_LOC, false, REGISTRATION_TIME * 60000);
        MANAGER_NPC_INSTANCE.setTitle("Deathmatch Event");
        MANAGER_NPC_INSTANCE.broadcastStatusUpdate();
        startQuestTimer("TeleportToArena", REGISTRATION_TIME * 60000, null, null);

        // Send message to players.
        World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.EVENT_REGISTRATION_OPEN)
                .text(EVENT_NAME)
                .number(REGISTRATION_TIME)
                .build());
        World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.EVENT_REGISTER_IN_GIRAN)
                .text(EVENT_NAME)
                .build());

        // @formatter:off
        final int[] warnings = {10, 5, 4, 3, 2, 1};
        // @formatter:on
        for (int warn : warnings) {
            if (REGISTRATION_TIME > warn) {
                final long delay = (REGISTRATION_TIME - warn) * 60000L;
                startQuestTimer("RegistrationWarn:" + warn, delay, null, null);
            }
        }

        return true;
    }

    @Override
    public boolean eventStop() {
        if (!EVENT_ACTIVE) {
            return false;
        }

        EVENT_ACTIVE = false;

        // Despawn event manager.
        MANAGER_NPC_INSTANCE.deleteMe();

        // Cancel timers.
        cancelAllQuestTimers();

        // Remove participants.
        for (Player participant : PLAYER_LIST) {
            removeListeners(participant);
            participant.setRegisteredOnEvent(false);
            participant.setOnEvent(false);
            participant.setOnSoloEvent(false);
            participant.setInvul(false);
            participant.setImmobilized(false);
            Cooldowns.turnSkillsOn(participant);
            final Summon summon = participant.getSummon();
            if (summon != null) {
                summon.setInvul(false);
                summon.setImmobilized(false);
                Cooldowns.turnSkillsOn(summon);
            }
        }

        if (PVP_WORLD != null) {
            final Instance instance = InstanceManager.getInstance().getInstance(PVP_WORLD.getInstanceId());
            if (instance != null) {
                instance.setDuration(60000);
                instance.setEmptyDestroyTime(0);
            }

            PVP_WORLD = null;
        }

        // Send message to players.
        World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.EVENT_CANCELED)
                .text(EVENT_NAME)
                .build());
        return true;
    }

    @Override
    public boolean eventBypass(Player player, String bypass) {
        return false;
    }

    public static void main(String[] args) {
        new Deathmatch();
    }
}
