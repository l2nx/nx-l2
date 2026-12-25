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
package app.l2nx.highfive.scripts.custom.events.CaptureTheFlag;

import static java.util.concurrent.TimeUnit.MINUTES;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenLineShown.Position;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.chat.view.TimerShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.PendingRevivals;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Inventory;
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
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.minigame.BlockChecker;
import app.l2nx.highfive.minigame.view.MatchPhase;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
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
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * Capture The Flag event.
 * @author BraveHeart
 * @inspired by Mobius Team vs Team
 */
@Slf4j
public class CtF extends Event {
    enum EventState {
        INACTIVE,
        PARTICIPATING,
        STARTING,
        STARTED
    }

    private static final String HTML_PATH = "data/scripts/custom/events/CaptureTheFlag/";

    // NPC
    private static final int MANAGER = 70012;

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
    /** The state of the Ctf. */
    private static EventState state = EventState.INACTIVE;

    // Others
    private static final int INSTANCE_ID = 3050;
    private static final int BLUE_DOOR_ID = 24190002;
    private static final int RED_DOOR_ID = 24190003;
    /** Blue Flag NPC ID */
    private static final int BLUE_TEAM_HEADQUARTERS = 82016;
    /** Blue Flag x,y,z[,heading] Location. */
    private static final Location BLUE_TEAM_HEADQUARTERS_LOC = new Location(148487, 46703, -3414, 297);
    /** Blue Flag Item id */
    private static final int BLUE_TEAM_FLAG_ITEM_ID = 13531;
    /** Red Flag NPC ID */
    private static final int RED_TEAM_HEADQUARTERS = 82017;
    /** Red Flag x,y,z[,heading] location. */
    private static final Location RED_TEAM_HEADQUARTERS_LOC = new Location(150452, 46714, -3414, 34490);
    /** red Flag Item ID */
    private static final int RED_TEAM_FLAG_ITEM_ID = 13534;
    /** The NPC instance of Blue Flag. */
    private static Npc FLAG_BLUE_SPAWN = null;
    /** The Blue Team flag carrier Player. */
    private static Player BLUE_TEAM_CARRIER = null;
    /** The Blue Team flag carrier right hand item. */
    private static Item BLUE_TEAM_CARRIER_R_HAND = null;
    /** The Blue Team flag carrier left hand item. */
    private static Item BLUE_TEAM_CARRIER_L_HAND = null;
    /** The NPC instance of Red Flag */
    private static Npc FLAG_RED_SPAWN = null;
    /** The Red Team flag carrier Player. */
    private static Player RED_TEAM_CARRIER = null;
    /** The Red Team flag carrier right hand item. */
    private static Item RED_TEAM_CARRIER_R_HAND = null;
    /** The Red Team flag carrier left hand item. */
    private static Item RED_TEAM_CARRIER_L_HAND = null;

    private static final Location MANAGER_SPAWN_LOC = new Location(83425, 148585, -3406, 32938);
    private static final Location BLUE_BUFFER_SPAWN_LOC = new Location(147450, 46913, -3400, 49000);
    private static final Location RED_BUFFER_SPAWN_LOC = new Location(151545, 46528, -3400, 16000);

    // Settings
    private static final int REGISTRATION_TIME = 10; // Minutes
    private static final int WAIT_TIME = 1; // Minutes
    private static final int FIGHT_TIME = 20; // Minutes
    private static final int INACTIVITY_TIME = 2; // Minutes
    private static final int MINIMUM_PARTICIPANT_LEVEL = 76;
    private static final int MAXIMUM_PARTICIPANT_LEVEL = 200;
    private static final int MINIMUM_PARTICIPANT_COUNT = 4;
    private static final int MAXIMUM_PARTICIPANT_COUNT = 24; // Scoreboard has 25 slots
    private static final int PARTY_MEMBER_COUNT = 7;
    private static final ItemHolder REWARD = new ItemHolder(57, 100000); // Adena

    // Misc
    private static final Map<Player, Integer> PLAYER_SCORES = new LinkedHashMap<>();
    private static final Set<Player> PLAYER_LIST = new LinkedHashSet<>();
    private static final String BLUE_TEAM_NAME = "Blue";
    private static final Set<Player> BLUE_TEAM = new LinkedHashSet<>();
    private static final String RED_TEAM_NAME = "Red";
    private static final Set<Player> RED_TEAM = new LinkedHashSet<>();
    private static int BLUE_SCORE;
    private static int RED_SCORE;
    private static InstanceWorld PVP_WORLD = null;
    private static Npc MANAGER_NPC_INSTANCE = null;
    private static boolean TEAM_FORFEIT = false;

    private static final String BLUE_PEACE_ZONE = "colosseum_peace1";
    private static final String RED_PEACE_ZONE = "colosseum_peace2";
    private static final String BLUE_TEAM_SPAWN = "blue_team_spawn";
    private static final String RED_TEAM_SPAWN = "red_team_spawn";

    private static ZoneType zone(String name) {
        return ZoneManager.getInstance().getZoneByName(name);
    }

    private CtF() {
        addTalkId(MANAGER, BLUE_TEAM_HEADQUARTERS, RED_TEAM_HEADQUARTERS);
        addFirstTalkId(MANAGER, BLUE_TEAM_HEADQUARTERS, RED_TEAM_HEADQUARTERS);
        addExitZoneId(zone(BLUE_PEACE_ZONE).getId(), zone(RED_PEACE_ZONE).getId());
        addEnterZoneId(zone(BLUE_PEACE_ZONE).getId(), zone(RED_PEACE_ZONE).getId());
    }

    @Override
    public void onActivate() {
        loadSchedules(HTML_PATH + "config.xml");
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
        // Event not participating, no starting or started return null.
        if (!IS_PARTICIPATING() && !IS_STARTING() && !IS_STARTED()) {
            return null;
        }

        String htmltext = null;
        switch (event) {
            case "Participate": {
                if (canRegister(player)) {
                    if ((GameSettings.PLAYERS_PER_ADDRESS.get().event() == 0)
                            || AntiFeedManager.getInstance()
                                    .tryAddPlayer(
                                            AntiFeedManager.L2EVENT_ID,
                                            player,
                                            GameSettings.PLAYERS_PER_ADDRESS
                                                    .get()
                                                    .event())) {
                        PLAYER_LIST.add(player);
                        PLAYER_SCORES.put(player, 0);
                        EventPlayers.register(player);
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
                if (EventPlayers.isOn(player) || !PLAYER_LIST.contains(player)) {
                    return null;
                }

                // Remove the player from the IP count.
                if (GameSettings.PLAYERS_PER_ADDRESS.get().event() > 0) {
                    AntiFeedManager.getInstance().removePlayer(AntiFeedManager.L2EVENT_ID, player);
                }

                PLAYER_LIST.remove(player);
                PLAYER_SCORES.remove(player);
                removeListeners(player);
                EventPlayers.unregister(player);
                htmltext = "registration-canceled.html";
                break;
            }
            case "BuffHeal": {
                if (EventPlayers.isOn(player) || player.isGM()) {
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
                // Set state to STARTING.
                setState(EventState.STARTING);

                // Remove offline players.
                for (Player participant : List.copyOf(PLAYER_LIST)) {
                    if ((participant == null) || (participant.isOnlineInt() != 1)) {
                        PLAYER_LIST.remove(participant);
                        PLAYER_SCORES.remove(participant);
                    }
                }

                // Check if there are enough players to start the event.
                if (PLAYER_LIST.size() < MINIMUM_PARTICIPANT_COUNT) {
                    announce(ScriptText.EVENT_LACKS_PARTICIPANTS, ScriptText.NAME_OF_CTF);
                    for (Player participant : PLAYER_LIST) {
                        removeListeners(participant);
                        EventPlayers.unregister(participant);
                    }

                    // Set state INACTIVE
                    setState(EventState.INACTIVE);
                    return null;
                }

                // Create the instance.
                final InstanceWorld world = new InstanceWorld();
                world.setInstance(InstanceManager.getInstance().createDynamicInstance(INSTANCE_ID));
                InstanceManager.getInstance().addWorld(world);
                PVP_WORLD = world;

                // Make sure doors are closed.
                PVP_WORLD.getDoors().forEach(Doors::close);

                // Randomize player list and separate teams.
                final List<Player> playerList = new ArrayList<>(PLAYER_LIST.size());
                playerList.addAll(PLAYER_LIST);
                Collections.shuffle(playerList, ClockBridge.random());
                PLAYER_LIST.clear();
                PLAYER_LIST.addAll(playerList);
                boolean team = getRandomBoolean(); // If teams are not even, randomize where extra player goes.
                for (Player participant : PLAYER_LIST) {
                    EventPlayers.enter(participant);
                    if (team) {
                        BLUE_TEAM.add(participant);
                        PVP_WORLD.addAllowed(participant);
                        participant.leaveParty();
                        participant.teleToLocation(
                                zone(BLUE_TEAM_SPAWN).getZone().getRandomPoint(), PVP_WORLD.getInstanceId(), 50);
                        Teams.set(participant, Team.BLUE);
                        team = false;
                    } else {
                        RED_TEAM.add(participant);
                        PVP_WORLD.addAllowed(participant);
                        participant.leaveParty();
                        participant.teleToLocation(
                                zone(RED_TEAM_SPAWN).getZone().getRandomPoint(), PVP_WORLD.getInstanceId(), 50);
                        Teams.set(participant, Team.RED);
                        team = true;
                    }

                    addDeathListener(participant);
                }

                // Make Blue CC.
                if (BLUE_TEAM.size() > 1) {
                    CommandChannel blueCC = null;
                    Party lastBlueParty = null;
                    int blueParticipantCounter = 0;
                    for (Player participant : BLUE_TEAM) {
                        blueParticipantCounter++;
                        if (blueParticipantCounter == 1) {
                            lastBlueParty = new Party(participant, PartyDistributionType.FINDERS_KEEPERS);
                            participant.joinParty(lastBlueParty);
                            if (BLUE_TEAM.size() > PARTY_MEMBER_COUNT) {
                                if (blueCC == null) {
                                    blueCC = new CommandChannel(participant);
                                } else {
                                    blueCC.addParty(lastBlueParty);
                                }
                            }
                        } else {
                            participant.joinParty(lastBlueParty);
                        }

                        if (blueParticipantCounter == PARTY_MEMBER_COUNT) {
                            blueParticipantCounter = 0;
                        }
                    }
                }

                // Make Red CC.
                if (RED_TEAM.size() > 1) {
                    CommandChannel redCC = null;
                    Party lastRedParty = null;
                    int redParticipantCounter = 0;
                    for (Player participant : RED_TEAM) {
                        redParticipantCounter++;
                        if (redParticipantCounter == 1) {
                            lastRedParty = new Party(participant, PartyDistributionType.FINDERS_KEEPERS);
                            participant.joinParty(lastRedParty);
                            if (RED_TEAM.size() > PARTY_MEMBER_COUNT) {
                                if (redCC == null) {
                                    redCC = new CommandChannel(participant);
                                } else {
                                    redCC.addParty(lastRedParty);
                                }
                            }
                        } else {
                            participant.joinParty(lastRedParty);
                        }

                        if (redParticipantCounter == PARTY_MEMBER_COUNT) {
                            redParticipantCounter = 0;
                        }
                    }
                }

                // Spawn managers.
                addSpawn(
                        MANAGER,
                        BLUE_BUFFER_SPAWN_LOC,
                        false,
                        (WAIT_TIME + FIGHT_TIME) * 60000,
                        false,
                        PVP_WORLD.getInstanceId());
                addSpawn(
                        MANAGER,
                        RED_BUFFER_SPAWN_LOC,
                        false,
                        (WAIT_TIME + FIGHT_TIME) * 60000,
                        false,
                        PVP_WORLD.getInstanceId());

                // Initialize scores.
                BLUE_SCORE = 0;
                RED_SCORE = 0;

                // Initialize scoreboard.
                PVP_WORLD.tell(MatchScoresShown.of(MatchPhase.BEGINS, MapUtil.sortByValue(PLAYER_SCORES, true)));

                // Schedule start.
                startQuestTimer("5", (WAIT_TIME * 60000) - 5000, null, null);
                startQuestTimer("4", (WAIT_TIME * 60000) - 4000, null, null);
                startQuestTimer("3", (WAIT_TIME * 60000) - 3000, null, null);
                startQuestTimer("2", (WAIT_TIME * 60000) - 2000, null, null);
                startQuestTimer("1", (WAIT_TIME * 60000) - 1000, null, null);
                startQuestTimer("StartFight", WAIT_TIME * 60000, null, null);
                break;
            }
            case "StartFight": {
                // Set state STARTED
                setState(EventState.STARTED);

                // Open doors.
                PVP_WORLD.openDoor(BLUE_DOOR_ID);
                PVP_WORLD.openDoor(RED_DOOR_ID);

                // Spawn the flags
                FLAG_BLUE_SPAWN = addSpawn(
                        BLUE_TEAM_HEADQUARTERS,
                        BLUE_TEAM_HEADQUARTERS_LOC,
                        false,
                        (WAIT_TIME + FIGHT_TIME) * 60000,
                        false,
                        PVP_WORLD.getInstanceId());
                FLAG_RED_SPAWN = addSpawn(
                        RED_TEAM_HEADQUARTERS,
                        RED_TEAM_HEADQUARTERS_LOC,
                        false,
                        (WAIT_TIME + FIGHT_TIME) * 60000,
                        false,
                        PVP_WORLD.getInstanceId());

                // add event FIGHT_TIME
                for (Player participant : PLAYER_LIST) {
                    participant.tell(TimerShown.down(
                            participant, (int) MINUTES.toSeconds(FIGHT_TIME), 10, NpcStringId.TIME_REMAINING));
                }

                // Send message.
                PVP_WORLD.tell(onScreen(ScriptText.CTF_STARTED, 5).effect(true).build());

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

                // Reset flag carriers
                if (BLUE_TEAM_CARRIER != null) {
                    removeFlagCarrier(BLUE_TEAM_CARRIER);
                }

                if (RED_TEAM_CARRIER != null) {
                    removeFlagCarrier(RED_TEAM_CARRIER);
                }

                // Remove Headquarters team Blue.
                if (FLAG_BLUE_SPAWN != null) {
                    FLAG_BLUE_SPAWN.deleteMe();
                    FLAG_BLUE_SPAWN = null;
                }

                // Remove Headquarters team Red.
                if (FLAG_RED_SPAWN != null) {
                    FLAG_RED_SPAWN.deleteMe();
                    FLAG_RED_SPAWN = null;
                }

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

                // Team wins by Forfeit.
                if (TEAM_FORFEIT) {
                    Set<Player> teamWinner = (BLUE_TEAM.isEmpty() && !RED_TEAM.isEmpty() ? RED_TEAM : BLUE_TEAM);

                    final Skill skill = CommonSkill.FIREWORK.getSkill();
                    PVP_WORLD.tell(onScreen(
                                    teamWinner == BLUE_TEAM
                                            ? ScriptText.EVENT_BLUE_WINS_BY_FORFEIT
                                            : ScriptText.EVENT_RED_WINS_BY_FORFEIT,
                                    7)
                            .effect(true)
                            .build());
                    for (Player participant : teamWinner) {
                        if ((participant != null) && (participant.getInstanceId() == PVP_WORLD.getInstanceId())) {
                            Replication.emit(
                                    participant,
                                    SkillAnimationPlayed.of(
                                            participant, skill.getId(), skill.getLevel(), skill.getHitTime()));
                            participant.broadcastSocialAction(3);
                            giveItems(participant, REWARD);
                        }
                    }
                }
                // Team Blue wins.
                else if ((BLUE_SCORE > RED_SCORE) && (!TEAM_FORFEIT)) {
                    final Skill skill = CommonSkill.FIREWORK.getSkill();
                    PVP_WORLD.tell(
                            onScreen(ScriptText.EVENT_BLUE_WINS, 7).effect(true).build());
                    for (Player participant : BLUE_TEAM) {
                        if ((participant != null) && (participant.getInstanceId() == PVP_WORLD.getInstanceId())) {
                            Replication.emit(
                                    participant,
                                    SkillAnimationPlayed.of(
                                            participant, skill.getId(), skill.getLevel(), skill.getHitTime()));
                            participant.broadcastSocialAction(3);
                            giveItems(participant, REWARD);
                        }
                    }
                }
                // Team Red wins.
                else if ((RED_SCORE > BLUE_SCORE) && (!TEAM_FORFEIT)) {
                    final Skill skill = CommonSkill.FIREWORK.getSkill();
                    PVP_WORLD.tell(
                            onScreen(ScriptText.EVENT_RED_WINS, 7).effect(true).build());
                    for (Player participant : RED_TEAM) {
                        if ((participant != null) && (participant.getInstanceId() == PVP_WORLD.getInstanceId())) {
                            Replication.emit(
                                    participant,
                                    SkillAnimationPlayed.of(
                                            participant, skill.getId(), skill.getLevel(), skill.getHitTime()));
                            participant.broadcastSocialAction(3);
                            giveItems(participant, REWARD);
                        }
                    }
                }
                // Tie.
                else {
                    PVP_WORLD.tell(
                            onScreen(ScriptText.EVENT_TIE, 7).effect(true).build());
                    for (Player participant : PLAYER_LIST) {
                        participant.broadcastSocialAction(13);
                    }
                }

                startQuestTimer("ScoreBoard", 3500, null, null);
                startQuestTimer("TeleportOut", 7000, null, null);
                break;
            }
            case "ScoreBoard": {
                PVP_WORLD.tell(MatchScoresShown.of(MatchPhase.OVER, MapUtil.sortByValue(PLAYER_SCORES, true)));

                // remove event FIGHT_TIME
                for (Player participant : PLAYER_LIST) {
                    participant.tell(TimerShown.down(participant, 0, 0, NpcStringId.TIME_REMAINING));
                }
                break;
            }
            case "TeleportOut": {
                TEAM_FORFEIT = false;

                // Remove event listeners.
                for (Player participant : PLAYER_LIST) {
                    removeListeners(participant);
                    Teams.set(participant, Team.NONE);
                    EventPlayers.leave(participant);
                    participant.leaveParty();
                }

                // Destroy world.
                if (PVP_WORLD != null) {
                    PVP_WORLD.destroy();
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

                // Set state INACTIVE
                setState(EventState.INACTIVE);
                break;
            }
            case "ResurrectPlayer": {
                if (player.isDead() && EventPlayers.isOn(player)) {
                    if (BLUE_TEAM.contains(player)) {
                        PendingRevivals.begin(player);
                        player.teleToLocation(
                                zone(BLUE_TEAM_SPAWN).getZone().getRandomPoint(), PVP_WORLD.getInstanceId(), 50);

                        // Make player invulnerable for 30 seconds.
                        GHOST_WALKING.getSkill().applyEffects(player, player);

                        // Reset existing activity timers.
                        resetActivityTimers(player); // In case player died in peace zone.
                    } else if (RED_TEAM.contains(player)) {
                        PendingRevivals.begin(player);
                        player.teleToLocation(
                                zone(RED_TEAM_SPAWN).getZone().getRandomPoint(), PVP_WORLD.getInstanceId(), 50);

                        // Make player invulnerable for 30 seconds.
                        GHOST_WALKING.getSkill().applyEffects(player, player);

                        // Reset existing activity timers.
                        resetActivityTimers(player); // In case player died in peace zone.
                    }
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
                html.setFile(player, HTML_PATH + "manager-cancel.html");
                html.replace("%player_numbers%", String.valueOf(PLAYER_LIST.size()));
                player.showHtml(html);
                break;
            }
            case "manager-register": {
                final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                html.setFile(player, HTML_PATH + "manager-register.html");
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
                // Before it leaves its team, which tells whose flag it carries.
                returnTheFlagOf(player);
                Teams.set(player, Team.NONE);
                PVP_WORLD.ejectPlayer(player);
                PLAYER_LIST.remove(player);
                PLAYER_SCORES.remove(player);
                BLUE_TEAM.remove(player);
                RED_TEAM.remove(player);
                EventPlayers.leave(player);
                removeListeners(player);
                player.tell(ScriptText.EVENT_KICKED_INACTIVE);
                if (PVP_WORLD != null) {
                    // Manage forfeit.
                    if ((BLUE_TEAM.isEmpty() && !RED_TEAM.isEmpty())
                            || //
                            (RED_TEAM.isEmpty() && !BLUE_TEAM.isEmpty())) {
                        manageForfeit();
                    } else {
                        PVP_WORLD.tell(onScreen(ScriptText.EVENT_INACTIVE_PLAYER_OUT, 7)
                                .player(player.getName())
                                .effect(true)
                                .build());
                    }
                }

                player.tell(TimerShown.down(player, 0, 0, NpcStringId.TIME_REMAINING));
                player.tell(MatchScoresShown.of(MatchPhase.OVER, MapUtil.sortByValue(PLAYER_SCORES, true)));
            }
        }

        if (event.startsWith("RegistrationWarn:")) {
            int minutesLeft = Integer.parseInt(event.split(":")[1]);
            World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.EVENT_REGISTRATION_OPEN)
                    .text(ScriptText.NAME_OF_CTF)
                    .number(minutesLeft)
                    .build());
        }

        return htmltext;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        // Event not participating, no starting or started return null.
        if (!IS_PARTICIPATING() && !IS_STARTING() && !IS_STARTED()) {
            return null;
        }

        // Player has already registered.
        if (PLAYER_LIST.contains(player)) {
            // Npc is in instance.
            if (npc.isInInstance() && (npc.getId() == MANAGER)) {
                return "manager-buffheal.html";
            }

            if ((npc.isInInstance() && (npc.getId() == BLUE_TEAM_HEADQUARTERS))
                    || (npc.getId() == RED_TEAM_HEADQUARTERS)) {
                final String flag = npc.getTemplate().getName();
                final String team = getParticipantTeamName(player);
                final String enemyteam = getParticipantEnemyTeamName(player);
                final int distance = (int) player.calculateDistance2D(npc);

                if (flag.equals(team)) {
                    if (player.equals(getTeamCarrier(player))) {
                        if (distance > 70) {
                            player.tell(ServerTextShown.builder(ScriptText.NPC_REQUEST_REFUSED)
                                    .text(npc.getName())
                                    .build());
                            player.tell(ServerTextShown.builder(ScriptText.NPC_TOO_FAR)
                                    .text(npc.getName())
                                    .build());
                        } else {
                            // Player has returned with enemy flag.
                            Replication.emit(player, SkillAnimationPlayed.of(player, npc, 1034, 1, 1));
                            removeFlagCarrier(player);
                            enemyTeamFlag(player);
                            PVP_WORLD.tell(ScreenTextShown.builder(ScriptText.FLAG_CAPTURED, Duration.ofSeconds(5))
                                    .text(player.getName())
                                    .text(enemyteam)
                                    .build());

                            increasePoints(player);
                        }
                    } else if (getEnemyCarrier(player) == null) {
                        // Team flag is missing.
                        final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                        html.setFile(player, HTML_PATH + "flag_friendly.html");
                        html.replace("%enemyteam%", enemyteam);
                        html.replace("%team%", team);
                        html.replace("%player%", player.getName());
                        player.showHtml(html);
                    } else {
                        // Go get the flag.
                        final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                        html.setFile(player, HTML_PATH + "flag_friendly_missing.html");
                        html.replace("%enemyteam%", enemyteam);
                        html.replace("%team%", team);
                        html.replace("%player%", player.getName());
                        player.showHtml(html);
                    }
                } else {
                    if (getTeamCarrier(player) != null) {
                        // enemy flag enemy is missing
                        final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                        html.setFile(player, HTML_PATH + "flag_enemy_missing.html");
                        html.replace("%enemyteam%", enemyteam);
                        html.replace("%player%", CtF.getTeamCarrier(player).getName());
                        player.showHtml(html);
                    } else {
                        if (distance > 70) {
                            player.tell(ServerTextShown.builder(ScriptText.NPC_REQUEST_REFUSED)
                                    .text(npc.getName())
                                    .build());
                            player.tell(ServerTextShown.builder(ScriptText.NPC_TOO_FAR)
                                    .text(npc.getName())
                                    .build());
                        } else {
                            try {
                                final Item right = player.getInventory().getPaperdollItem(Inventory.PAPERDOLL_RHAND);
                                final Item left = player.getInventory().getPaperdollItem(Inventory.PAPERDOLL_LHAND);
                                if (!FlagInHand.take(player, getEnemyTeamFlagId(player))) {
                                    player.tell(ScriptText.CTF_HANDS_NOT_FREE);
                                    return null;
                                }

                                // player has flag
                                final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                                html.setFile(player, HTML_PATH + "flag_enemy.html");
                                html.replace("%enemyteam%", enemyteam);
                                html.replace("%team%", team);
                                html.replace("%player%", player.getName());
                                player.showHtml(html);

                                setCarrierUnequippedWeapons(player, right, left);
                                player.getInventory().blockAllItems();
                                player.broadcastUserInfo();
                                setTeamCarrier(player);
                                deleteTeamFlag(player);
                                PVP_WORLD.tell(ScreenTextShown.builder(ScriptText.FLAG_TAKEN, Duration.ofSeconds(7))
                                        .text(player.getName())
                                        .text(enemyteam)
                                        .build());
                            } catch (Exception e) {
                                log.warn(e.getMessage());
                            }
                        }
                    }
                }

                return null;
            }

            startQuestTimer("manager-cancel", 5, npc, player);
            return "manager-cancel.html";
        }

        // Player is not registered.
        startQuestTimer("manager-register", 5, npc, player);
        return "manager-register.html";
    }

    @Override
    public void onEnterZone(Creature creature, ZoneType zone) {
        if (creature.isPlayable()) {
            final Player player = creature.asPlayer();
            if (EventPlayers.isOn(player)) {
                // Kick enemy players.
                if ((BLUE_PEACE_ZONE.equals(zone.getName())) && (Teams.of(creature) == Team.RED)) {
                    creature.teleToLocation(
                            zone(RED_TEAM_SPAWN).getZone().getRandomPoint(), PVP_WORLD.getInstanceId(), 50);
                    player.tell(onScreen(ScriptText.EVENT_ENEMY_HEADQUARTERS, 7).build());
                }

                if ((RED_PEACE_ZONE.equals(zone.getName())) && (Teams.of(creature) == Team.BLUE)) {
                    creature.teleToLocation(
                            zone(BLUE_TEAM_SPAWN).getZone().getRandomPoint(), PVP_WORLD.getInstanceId(), 50);
                    player.tell(onScreen(ScriptText.EVENT_ENEMY_HEADQUARTERS, 7).build());
                }

                // Start inactivity check.
                if (creature.isPlayer()
                        && //
                        (((BLUE_PEACE_ZONE.equals(zone.getName())) && (Teams.of(creature) == Team.BLUE))
                                || //
                                ((RED_PEACE_ZONE.equals(zone.getName())) && (Teams.of(creature) == Team.RED)))) {
                    resetActivityTimers(player);
                }

                if (playerIsCarrier(player)
                        && //
                        (((BLUE_PEACE_ZONE.equals(zone.getName())) && (Teams.of(creature) == Team.RED))
                                || //
                                ((RED_PEACE_ZONE.equals(zone.getName())) && (Teams.of(creature) == Team.BLUE)))) {
                    removeFlagCarrier(player);
                    enemyTeamFlag(player);

                    final List<Player> enemies = List.copyOf(getParticipantEnemyTeam(player));
                    WorldPartition.loop()
                            .schedule(
                                    () -> Replication.tell(
                                            enemies,
                                            onScreen(ScriptText.CTF_ENEMY_BRINGS_FLAG, 4)
                                                    .build()),
                                    1000,
                                    TimeUnit.MILLISECONDS);
                    WorldPartition.loop()
                            .schedule(
                                    () -> Replication.tell(
                                            enemies,
                                            onScreen(ScriptText.CTF_FLAG_BACK, 3)
                                                    .build()),
                                    4000,
                                    TimeUnit.MILLISECONDS);
                }
            }
        }
    }

    @Override
    public void onExitZone(Creature creature, ZoneType zone) {
        if (creature.isPlayer()) {
            final Player player = creature.asPlayer();
            if (EventPlayers.isOn(player)) {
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

        if (EventPlayers.isRegistered(player) || BlockChecker.isPlaying(player)) {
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

        if (Shapes.isTransformed(player)) {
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

        if (CursedHolders.isHolder(player) || (Karma.of(player) > 0)) {
            player.tell(ScriptText.EVENT_CHAOTIC);
            return false;
        }

        if (Duels.isInDuel(player)) {
            player.tell(ScriptText.EVENT_IN_DUEL);
            return false;
        }

        if (OlympiadMatches.isInArena(player) || OlympiadManager.getInstance().isRegistered(player)) {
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

    private static String getParticipantTeamName(Player player) {
        return (BLUE_TEAM.contains(player) ? BLUE_TEAM_NAME : (RED_TEAM.contains(player) ? RED_TEAM_NAME : ""));
    }

    private static String getParticipantEnemyTeamName(Player player) {
        return (BLUE_TEAM.contains(player) ? RED_TEAM_NAME : (RED_TEAM.contains(player) ? BLUE_TEAM_NAME : ""));
    }

    private static Set<Player> getParticipantTeam(Player player) {
        return (Teams.of(player) == Team.BLUE ? BLUE_TEAM : RED_TEAM);
    }

    private static Set<Player> getParticipantEnemyTeam(Player player) {
        return (Teams.of(player) == Team.BLUE ? RED_TEAM : BLUE_TEAM);
    }

    private static Player getTeamCarrier(Player player) {
        // Check if team carrier has disconnected.
        if ((BLUE_TEAM.contains(player)
                        && (BLUE_TEAM_CARRIER != null)
                        && (!BLUE_TEAM_CARRIER.isOnline()
                                || (BLUE_TEAM_CARRIER.getInstanceId() != PVP_WORLD.getInstanceId())))
                || (RED_TEAM.contains(player)
                        && (RED_TEAM_CARRIER != null)
                        && (!RED_TEAM_CARRIER.isOnline()
                                || (RED_TEAM_CARRIER.getInstanceId() != PVP_WORLD.getInstanceId())))) {
            return null;
        }

        // Return team carrier.
        return (BLUE_TEAM.contains(player) ? BLUE_TEAM_CARRIER : RED_TEAM_CARRIER);
    }

    private static Player getEnemyCarrier(Player player) {
        // Check if enemy carrier has disconnected.
        if ((BLUE_TEAM.contains(player)
                        && (RED_TEAM_CARRIER != null)
                        && (!RED_TEAM_CARRIER.isOnline()
                                || (RED_TEAM_CARRIER.getInstanceId() != PVP_WORLD.getInstanceId())))
                || (RED_TEAM.contains(player)
                        && (BLUE_TEAM_CARRIER != null)
                        && (!BLUE_TEAM_CARRIER.isOnline()
                                || (BLUE_TEAM_CARRIER.getInstanceId() != PVP_WORLD.getInstanceId())))) {
            return null;
        }

        // Return enemy carrier.
        return (BLUE_TEAM.contains(player) ? RED_TEAM_CARRIER : BLUE_TEAM_CARRIER);
    }

    private static boolean playerIsCarrier(Player player) {
        return (player == BLUE_TEAM_CARRIER) || (player == RED_TEAM_CARRIER);
    }

    private static int getEnemyTeamFlagId(Player player) {
        return (BLUE_TEAM.contains(player) ? RED_TEAM_FLAG_ITEM_ID : BLUE_TEAM_FLAG_ITEM_ID);
    }

    private static void setCarrierUnequippedWeapons(Player player, Item itemRight, Item itemLeft) {
        if (BLUE_TEAM.contains(player)) {
            BLUE_TEAM_CARRIER_R_HAND = itemRight;
            BLUE_TEAM_CARRIER_L_HAND = itemLeft;
        } else {
            RED_TEAM_CARRIER_R_HAND = itemRight;
            RED_TEAM_CARRIER_L_HAND = itemLeft;
        }
    }

    private static void removeFlagCarrier(Player player) {
        FlagInHand.giveBack(player);

        // Unblock inventory.
        player.getInventory().unblock();

        // Re-equip player items.
        final boolean blue = player == BLUE_TEAM_CARRIER;
        final Item carrierRHand = blue ? BLUE_TEAM_CARRIER_R_HAND : RED_TEAM_CARRIER_R_HAND;
        final Item carrierLHand = blue ? BLUE_TEAM_CARRIER_L_HAND : RED_TEAM_CARRIER_L_HAND;
        if ((carrierRHand != null) && (player.getInventory().getItemByItemId(carrierRHand.getId()) != null)) {
            player.getInventory().equipItem(carrierRHand);
        }

        if ((carrierLHand != null) && (player.getInventory().getItemByItemId(carrierLHand.getId()) != null)) {
            player.getInventory().equipItem(carrierLHand);
        }

        if (blue) {
            BLUE_TEAM_CARRIER = null;
            BLUE_TEAM_CARRIER_R_HAND = null;
            BLUE_TEAM_CARRIER_L_HAND = null;
        } else {
            RED_TEAM_CARRIER = null;
            RED_TEAM_CARRIER_R_HAND = null;
            RED_TEAM_CARRIER_L_HAND = null;
        }

        // Show re-equipped weapons.
        player.broadcastUserInfo();
    }

    /** @return whether the player carried a flag, which is at its base again */
    private static boolean returnTheFlagOf(Player player) {
        if (!playerIsCarrier(player)) {
            return false;
        }

        removeFlagCarrier(player);
        enemyTeamFlag(player);
        return true;
    }

    private static void setTeamCarrier(Player player) {
        if (BLUE_TEAM.contains(player)) {
            if (BLUE_TEAM_CARRIER == null) {
                BLUE_TEAM_CARRIER = player;
            } else {
                player.tell(ScriptText.BLUE_FLAG_TAKEN);
            }
        }

        if (RED_TEAM.contains(player)) {
            if (RED_TEAM_CARRIER == null) {
                RED_TEAM_CARRIER = player;
            } else {
                player.tell(ScriptText.RED_FLAG_TAKEN);
            }
        }
    }

    private static ScreenTextShown.ScreenTextShownBuilder onScreen(TextKey key, int seconds) {
        return ScreenTextShown.builder(key, Duration.ofSeconds(seconds)).fade(true);
    }

    private void broadcastScreenMessage(String message, int duration) {
        PVP_WORLD.tell(ScreenLineShown.of(message, Duration.ofSeconds(duration)).fading());
    }

    private static void broadcastScoreMessage() {
        PVP_WORLD.tell(ScreenTextShown.builder(ScriptText.TEAM_SCORE, Duration.ofSeconds(15))
                .number(BLUE_SCORE)
                .number(RED_SCORE)
                .position(Position.BOTTOM_RIGHT)
                .fade(true)
                .build());
    }

    private void addLogoutListener(Player player) {
        player.addListener(new ConsumerEventListener(
                player, EventType.ON_PLAYER_LOGOUT, (OnPlayerLogout event) -> onPlayerLogout(event), this));
    }

    private void addDeathListener(Player player) {
        player.addListener(new ConsumerEventListener(
                player, EventType.ON_CREATURE_DEATH, (OnCreatureDeath event) -> onPlayerDeath(event), this));
    }

    public static void increasePoints(Player player) {
        if (BLUE_TEAM.contains(player)) {
            BLUE_SCORE++;
            broadcastScoreMessage();
        } else if (RED_TEAM.contains(player)) {
            RED_SCORE++;
            broadcastScoreMessage();
        }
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
                IS_STARTED() ? INACTIVITY_TIME * 60000 : (INACTIVITY_TIME * 60000) + (WAIT_TIME * 60000),
                null,
                player);
        startQuestTimer(
                "KickPlayerWarning" + player.getObjectId(),
                IS_STARTED() ? (INACTIVITY_TIME / 2) * 60000 : ((INACTIVITY_TIME / 2) * 60000) + (WAIT_TIME * 60000),
                null,
                player);
    }

    private void manageForfeit() {
        TEAM_FORFEIT = true;
        cancelQuestTimer("10", null, null);
        cancelQuestTimer("9", null, null);
        cancelQuestTimer("8", null, null);
        cancelQuestTimer("7", null, null);
        cancelQuestTimer("6", null, null);
        cancelQuestTimer("5", null, null);
        cancelQuestTimer("4", null, null);
        cancelQuestTimer("3", null, null);
        cancelQuestTimer("2", null, null);
        cancelQuestTimer("1", null, null);
        cancelQuestTimer("EndFight", null, null);
        startQuestTimer("EndFight", 10000, null, null);
        PVP_WORLD.tell(onScreen(ScriptText.EVENT_ENEMY_GIVES_UP, 7).effect(true).build());
    }

    @RegisterEvent(EventType.ON_PLAYER_LOGOUT)
    private void onPlayerLogout(OnPlayerLogout event) {
        final Player player = event.player();

        // Before it leaves its team, which tells whose flag it carries.
        if (returnTheFlagOf(player)) {
            PVP_WORLD.tell(onScreen(ScriptText.CTF_CARRIER_LEFT, 7)
                    .player(player.getName())
                    .build());
        }
        PLAYER_LIST.remove(player);
        PLAYER_SCORES.remove(player);
        BLUE_TEAM.remove(player);
        RED_TEAM.remove(player);

        if (IS_STARTED()) {
            player.tell(TimerShown.down(player, 0, 0, NpcStringId.TIME_REMAINING));
        }

        // Manage forfeit.
        if ((BLUE_TEAM.isEmpty() && !RED_TEAM.isEmpty())
                || //
                (RED_TEAM.isEmpty() && !BLUE_TEAM.isEmpty())) {
            manageForfeit();
        }
    }

    @RegisterEvent(EventType.ON_CREATURE_DEATH)
    public void onPlayerDeath(OnCreatureDeath event) {
        if (event.target().isPlayer()) {
            final Player killedPlayer = event.target().asPlayer();
            final Player killer = event.attacker().asPlayer();

            // Confirm Blue team kill.
            if ((Teams.of(killer) == Team.BLUE) && (Teams.of(killedPlayer) == Team.RED)) {
                PLAYER_SCORES.put(killer, PLAYER_SCORES.get(killer) + 1);
                PVP_WORLD.tell(MatchScoresShown.of(MatchPhase.GOES_ON, MapUtil.sortByValue(PLAYER_SCORES, true)));
            }

            // Confirm Red team kill.
            if ((Teams.of(killer) == Team.RED) && (Teams.of(killedPlayer) == Team.BLUE)) {
                PLAYER_SCORES.put(killer, PLAYER_SCORES.get(killer) + 1);
                PVP_WORLD.tell(MatchScoresShown.of(MatchPhase.GOES_ON, MapUtil.sortByValue(PLAYER_SCORES, true)));

                final ServerLineShown report = ServerLineShown.saying(
                                ChatType.WHISPER, killer.getName(), ScriptText.CTF_KILL_REPORT)
                        .player(killedPlayer.getName())
                        .build();
                Replication.tell(getParticipantTeam(killer), report);
            }

            if (playerIsCarrier(killedPlayer)) {
                removeFlagCarrier(killedPlayer);
                enemyTeamFlag(killedPlayer);
                PVP_WORLD.tell(onScreen(ScriptText.CTF_CARRIER_KILLED, 7)
                        .player(killer.getName())
                        .player(killedPlayer.getName())
                        .build());
            }

            // Auto release after 10 seconds.
            startQuestTimer("ResurrectPlayer", 10000, null, killedPlayer);
        }
    }

    @Override
    public boolean eventStart(Player eventMaker) {
        // A match that runs would lose its players and its flags.
        if (!IS_INACTIVE()) {
            return false;
        }

        // Set state PARTICIPATING
        setState(EventState.PARTICIPATING);

        // Cancel timers. (In case event started immediately after another event was canceled.).
        cancelAllQuestTimers();

        // Register the event at AntiFeedManager and clean it for just in case if the event is already registered.
        if (GameSettings.PLAYERS_PER_ADDRESS.get().event() > 0) {
            AntiFeedManager.getInstance().registerEvent(AntiFeedManager.L2EVENT_ID);
            AntiFeedManager.getInstance().clear(AntiFeedManager.L2EVENT_ID);
        }

        // Clear player lists.
        PLAYER_LIST.clear();
        PLAYER_SCORES.clear();
        BLUE_TEAM.clear();
        RED_TEAM.clear();

        // Spawn event manager.
        MANAGER_NPC_INSTANCE = addSpawn(MANAGER, MANAGER_SPAWN_LOC, false, REGISTRATION_TIME * 60000);
        startQuestTimer("TeleportToArena", REGISTRATION_TIME * 60000, null, null);

        // Send message to players.
        World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.EVENT_REGISTRATION_OPEN)
                .text(ScriptText.NAME_OF_CTF)
                .number(REGISTRATION_TIME)
                .build());
        announce(ScriptText.EVENT_REGISTER_IN_GIRAN, ScriptText.NAME_OF_CTF);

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
        // Despawn event manager.
        MANAGER_NPC_INSTANCE.deleteMe();

        // Cancel timers.
        cancelAllQuestTimers();

        // Reset flag carriers
        if (BLUE_TEAM_CARRIER != null) {
            removeFlagCarrier(BLUE_TEAM_CARRIER);
        }

        if (RED_TEAM_CARRIER != null) {
            removeFlagCarrier(RED_TEAM_CARRIER);
        }

        // Remove Headquarters team Blue.
        if (FLAG_BLUE_SPAWN != null) {
            FLAG_BLUE_SPAWN.deleteMe();
            FLAG_BLUE_SPAWN = null;
        }

        // Remove Headquarters team Red.
        if (FLAG_RED_SPAWN != null) {
            FLAG_RED_SPAWN.deleteMe();
            FLAG_RED_SPAWN = null;
        }

        // Remove participants.
        for (Player participant : PLAYER_LIST) {
            removeListeners(participant);
            Teams.set(participant, Team.NONE);
            EventPlayers.leave(participant);
            participant.setInvul(false);
            participant.setImmobilized(false);
            Cooldowns.turnSkillsOn(participant);
            final Summon summon = participant.getSummon();
            if (summon != null) {
                summon.setInvul(false);
                summon.setImmobilized(false);
                Cooldowns.turnSkillsOn(summon);
            }

            if (IS_STARTED()) {
                participant.tell(TimerShown.down(participant, 0, 0, NpcStringId.TIME_REMAINING));
            }
        }

        if (IS_STARTED()) {
            PVP_WORLD.tell(MatchScoresShown.of(MatchPhase.OVER, MapUtil.sortByValue(PLAYER_SCORES, true)));
        }

        if (PVP_WORLD != null) {
            PVP_WORLD.destroy();
            PVP_WORLD = null;
        }

        // Send message to players.
        announce(ScriptText.EVENT_CANCELED, ScriptText.NAME_OF_CTF);

        // Set state PARTICIPATING
        setState(EventState.INACTIVE);
        return true;
    }

    private static void enemyTeamFlag(Player player) {
        if (BLUE_TEAM.contains(player)) {
            FLAG_RED_SPAWN = addSpawn(
                    RED_TEAM_HEADQUARTERS,
                    RED_TEAM_HEADQUARTERS_LOC,
                    false,
                    (WAIT_TIME + FIGHT_TIME) * 60000,
                    false,
                    PVP_WORLD.getInstanceId());
        }

        if (RED_TEAM.contains(player)) {
            FLAG_BLUE_SPAWN = addSpawn(
                    BLUE_TEAM_HEADQUARTERS,
                    BLUE_TEAM_HEADQUARTERS_LOC,
                    false,
                    (WAIT_TIME + FIGHT_TIME) * 60000,
                    false,
                    PVP_WORLD.getInstanceId());
        }
    }

    private static void deleteTeamFlag(Player player) {
        if (BLUE_TEAM.contains(player) && (FLAG_RED_SPAWN != null)) {
            FLAG_RED_SPAWN.deleteMe();
            FLAG_RED_SPAWN = null;
        }

        if (RED_TEAM.contains(player) && (FLAG_BLUE_SPAWN != null)) {
            FLAG_BLUE_SPAWN.deleteMe();
            FLAG_BLUE_SPAWN = null;
        }
    }

    /**
     * Sets the CtF Event state.
     * @param state as EventState
     */
    public static void setState(EventState state) {
        CtF.state = state;
    }

    /**
     * Is CtF Event inactive
     * @return true if event is inactive(waiting for next event cycle), otherwise false
     */
    public static boolean IS_INACTIVE() {
        return state == EventState.INACTIVE;
    }

    /**
     * Is CtF Event in participation.
     * @return true if event is in participation progress, otherwise false
     */
    public static boolean IS_PARTICIPATING() {
        return state == EventState.PARTICIPATING;
    }

    /**
     * Is CtF Event starting
     * @return true if event is starting up(setting up fighting spot, teleport players etc.), otherwise false
     */
    public static boolean IS_STARTING() {
        return state == EventState.STARTING;
    }

    /**
     * Is CtF Event started?
     * @return true if event is started, otherwise false
     */
    public static boolean IS_STARTED() {
        return state == EventState.STARTED;
    }

    @Override
    public boolean eventBypass(Player player, String bypass) {
        return false;
    }

    public static void main(String[] args) {
        new CtF();
    }
}
