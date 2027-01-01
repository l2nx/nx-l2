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
package app.l2nx.highfive.scripts.ai.others.Minigame;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSkillUse;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.combat.Disposition;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * Monastery Minigame AI.
 * @author nonom
 */
public class Minigame extends Script {
    private static final int SUMIEL = 32758;
    private static final int BURNER = 18913;
    private static final int TREASURE_BOX = 18911;

    private static final int UNLIT_TORCHLIGHT = 15540;
    private static final int TORCHLIGHT = 15485;

    private static final int SKILL_TORCH_LIGHT = 9059;
    private static final SkillHolder TRIGGER_MIRAGE = new SkillHolder(5144, 1);

    private static final Location TELEPORT1 = new Location(113187, -85388, -3424, 0);
    private static final Location TELEPORT2 = new Location(118833, -80589, -2688, 0);

    private static final int TIMER_INTERVAL = 3;
    private static final int MAX_ATTEMPTS = 3;

    private final List<MinigameRoom> rooms = new ArrayList<>(2);

    private Minigame() {
        addStartNpc(SUMIEL);
        addFirstTalkId(SUMIEL);
        addTalkId(SUMIEL);
        addSpawnId(SUMIEL, TREASURE_BOX);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final MinigameRoom room = getRoomByManager(npc);
        switch (event) {
            case "restart": {
                if ((npc.getTarget() != null) && (npc.getTarget() != player)) {
                    return "32758-04.html";
                }

                if (!takeItems(player, UNLIT_TORCHLIGHT, 1)) {
                    return "32758-05.html";
                }

                giveItems(player, TORCHLIGHT, 1);
                npc.say(ChatType.NPC_GENERAL, NpcStringId.THE_FURNACE_WILL_GO_OUT_WATCH_AND_SEE);
                // A whole game begins, also while the one before is still going on.
                cancelTimersOf(room);
                room.clean();
                room.getManager().setTarget(player);
                room.setParticipant(player);
                room.setStarted(true);
                for (int i = 0; i < 9; i++) {
                    room.getOrder()[i] = getRandom(8);
                }

                startQuestTimer("hurry_up", 120000, npc, null);
                startQuestTimer("expire", 190000, npc, null);
                startQuestTimer("start", 1000, npc, null);
                return null;
            }
            case "off": {
                if (npc.getId() == BURNER) {
                    npc.setDisplayEffect(2);
                    npc.setWalking();
                } else {
                    for (Npc burner : room.getBurners()) {
                        burner.setDisplayEffect(2);
                        burner.setWalking();
                    }
                }
                break;
            }
            case "teleport1": {
                player.teleToLocation(TELEPORT1, 0);
                break;
            }
            case "teleport2": {
                player.teleToLocation(TELEPORT2, 0);
                break;
            }
            case "start": {
                room.burnThemAll();
                startQuestTimer("off", 2000, npc, null); // It should be null to stop burnthemAll 2s after
                startQuestTimer("timer", 4000, npc, null);
                break;
            }
            case "timer": {
                if (room.getCurrentPot() < 9) {
                    final Npc b = room.getBurners()[room.getOrder()[room.getCurrentPot()]];
                    b.setDisplayEffect(1);
                    b.setWalking();
                    startQuestTimer("off", 2000, b, null); // Stopping burning each pot 2s after
                    startQuestTimer("timer", TIMER_INTERVAL * 1000, npc, null);
                    room.setCurrentPot(room.getCurrentPot() + 1);
                } else {
                    room.getManager().say(ChatType.NPC_GENERAL, NpcStringId.NOW_LIGHT_THE_FURNACE_S_FIRE);
                    room.burnThemAll();
                    startQuestTimer("off", 2000, npc, null);
                    final ConsumerEventListener listener = new ConsumerEventListener(
                            room.getParticipant(),
                            EventType.ON_CREATURE_SKILL_USE,
                            (OnCreatureSkillUse listenerEvent) -> onSkillUse(listenerEvent),
                            room);
                    room.setListener(listener);
                    room.setCurrentPot(0);
                }
                break;
            }
            case "hurry_up": {
                npc.say(ChatType.NPC_GENERAL, NpcStringId.THERE_S_ABOUT_1_MINUTE_LEFT);
                startQuestTimer("hurry_up2", 60000, npc, null);
                break;
            }
            case "hurry_up2": {
                npc.say(ChatType.NPC_GENERAL, NpcStringId.THERE_S_JUST_10_SECONDS_LEFT);
                startQuestTimer("expire", 10000, npc, null);
                break;
            }
            case "expire": {
                npc.say(ChatType.NPC_GENERAL, NpcStringId.TIME_IS_UP_AND_YOU_HAVE_FAILED_ANY_MORE_WILL_BE_DIFFICULT);
                // The room is free for the next one, also when the player has left it long ago.
                cancelQuestTimer("hurry_up", npc, null);
                cancelQuestTimer("hurry_up2", npc, null);
                room.clean();
                break;
            }
            case "end": {
                cancelQuestTimer("expire", npc, null);
                cancelQuestTimer("hurry_up", npc, null);
                cancelQuestTimer("hurry_up2", npc, null);
                room.clean();
                break;
            }
            case "afterthat": {
                npc.deleteMe();
                break;
            }
        }

        return event;
    }

    @Override
    public String onFirstTalk(Npc npc, Player talker) {
        String htmltext = null;
        final MinigameRoom room = getRoomByManager(npc);
        final boolean miniGameStarted = room.getStarted();
        if (npc.getTarget() == null) {
            htmltext = miniGameStarted ? "32758-08.html" : "32758.html";
        } else if (npc.getTarget() == talker) {
            if (miniGameStarted) {
                htmltext = "32758-07.html";
            } else {
                final int attemptNumber = room.getAttemptNumber();
                if (attemptNumber == 2) {
                    htmltext = "32758-02.html";
                } else if (attemptNumber == 3) {
                    htmltext = "32758-03.html";
                }
            }
        } else {
            htmltext = "32758-04.html";
        }

        return htmltext;
    }

    @Override
    public void onSpawn(Npc npc) {
        switch (npc.getId()) {
            case SUMIEL: {
                rooms.add(initRoom(npc));
                break;
            }
            case TREASURE_BOX: {
                npc.disableCoreAI(true);
                cancelQuestTimer("afterthat", npc, null);
                startQuestTimer("afterthat", 180000, npc, null);
                break;
            }
        }
    }

    public void onSkillUse(OnCreatureSkillUse event) {
        final MinigameRoom room = getRoomByParticipant(event.caster().asPlayer());
        if (room.getStarted() && (event.skill().getId() == SKILL_TORCH_LIGHT)) {
            for (WorldObject obj : event.targets()) {
                if ((obj != null) && obj.isNpc()) {
                    final Npc npc = obj.asNpc();
                    if (npc.getId() == BURNER) {
                        npc.doCast(TRIGGER_MIRAGE.getSkill());
                        final int pos = room.getBurnerPos(npc);
                        if (pos == room.getOrder()[room.getCurrentPot()]) {
                            if (room.getCurrentPot() < 8) {
                                npc.setDisplayEffect(1);
                                npc.setWalking();
                                startQuestTimer("off", 2000, npc, null);
                                room.setCurrentPot(room.getCurrentPot() + 1);
                            } else {
                                addSpawn(TREASURE_BOX, room.getParticipant().getLocation(), true, 0);
                                room.getManager().say(ChatType.NPC_GENERAL, NpcStringId.OH_YOU_VE_SUCCEEDED);
                                room.setCurrentPot(0);
                                room.burnThemAll();
                                startQuestTimer("off", 2000, room.getManager(), null);
                                startQuestTimer("end", 4000, room.getManager(), null);
                            }
                        } else if (room.getAttemptNumber() == MAX_ATTEMPTS) {
                            room.getManager()
                                    .say(
                                            ChatType.NPC_GENERAL,
                                            NpcStringId.AH_I_VE_FAILED_GOING_FURTHER_WILL_BE_DIFFICULT);
                            room.burnThemAll();
                            startQuestTimer("off", 2000, room.getManager(), null);
                            room.getParticipant()
                                    .removeListenerIf(
                                            EventType.ON_CREATURE_SKILL_USE, listener -> listener.getOwner() == room);
                            startQuestTimer("end", 4000, room.getManager(), null);
                        } else if (room.getAttemptNumber() < MAX_ATTEMPTS) {
                            room.getManager()
                                    .say(
                                            ChatType.NPC_GENERAL,
                                            NpcStringId.AH_IS_THIS_FAILURE_BUT_IT_LOOKS_LIKE_I_CAN_KEEP_GOING);
                            room.burnThemAll();
                            startQuestTimer("off", 2000, room.getManager(), null);
                            room.setAttemptNumber(room.getAttemptNumber() + 1);
                        }
                        break;
                    }
                }
            }
        }
    }

    private void cancelTimersOf(MinigameRoom room) {
        for (String timer : List.of("start", "timer", "off", "end", "hurry_up", "hurry_up2", "expire")) {
            cancelQuestTimer(timer, room.getManager(), null);
        }
        for (Npc burner : room.getBurners()) {
            cancelQuestTimer("off", burner, null);
        }
    }

    /**
     * Create and initialize a MinigameRoom<br>
     * It's loading the nearby pots around the game instructor NPC.<br>
     * TODO: Load the pot_number value from npc ai_params.
     * @param manager the NPC instructor
     * @return MinigameRoom
     */
    private MinigameRoom initRoom(Npc manager) {
        final Npc[] burners = new Npc[9];
        Npc lastSpawn;
        int potNumber = 0;
        for (Spawn spawn : SpawnTable.getInstance().getSpawns(BURNER)) {
            lastSpawn = spawn.getLastSpawn();
            if ((potNumber <= 8) && LocationUtil.checkIfInRange(1000, manager, lastSpawn, false)) {
                lastSpawn.setDisposition(Disposition.DUMMY);
                burners[potNumber++] = lastSpawn;
            }
        }

        return new MinigameRoom(burners, manager);
    }

    /**
     * Retrieve a MinigameRoom by game instructor
     * @param manager the NPC instructor
     * @return MinigameRoom
     */
    private MinigameRoom getRoomByManager(Npc manager) {
        for (MinigameRoom room : rooms) {
            if (room.getManager() == manager) {
                return room;
            }
        }

        return null;
    }

    /**
     * Retrieve a MinigameRoom by participant
     * @param participant the Player participating
     * @return MinigameRoom
     */
    private MinigameRoom getRoomByParticipant(Player participant) {
        for (MinigameRoom room : rooms) {
            if (room.getParticipant() == participant) {
                return room;
            }
        }

        return null;
    }

    /**
     * An object that holds the participant, manager, burning order<br>
     * and game status for each secret room into Monastery of Silence.
     */
    private class MinigameRoom {
        @Getter
        private final Npc[] burners;

        @Getter
        private final Npc manager;

        @Getter
        @Setter
        private Player participant;

        @Setter
        private boolean started;

        @Getter
        @Setter
        private int attemptNumber;

        @Getter
        @Setter
        private int currentPot;

        @Getter
        private final int[] order;

        private ConsumerEventListener listener;

        public MinigameRoom(Npc[] burners, Npc manager) {
            this.burners = burners;
            this.manager = manager;
            participant = null;
            started = false;
            attemptNumber = 1;
            currentPot = 0;
            order = new int[9];
        }

        /**
         * Retrieve the burner position into the array
         * @param npc the Npc burner
         * @return the array index
         */
        public int getBurnerPos(Npc npc) {
            for (int i = 0; i < 9; i++) {
                if (npc.equals(burners[i])) {
                    return i;
                }
            }

            return 0;
        }

        /**
         * Burn all the pots into the room
         */
        public void burnThemAll() {
            for (Npc burner : burners) {
                burner.setDisplayEffect(1);
                burner.setWalking();
            }
        }

        /**
         * Retrieves the MinigameRoom status
         * @return {@code true} if the game is started, {@code false} otherwise
         */
        public boolean getStarted() {
            return started;
        }

        /**
         * Set a listener for player inside room
         * @param listener
         */
        public void setListener(ConsumerEventListener listener) {
            this.listener = listener;
            participant.addListener(listener);
        }

        /**
         * Clean the room values
         */
        public void clean() {
            if (listener != null) {
                participant.removeListener(listener);
                listener = null;
            }

            manager.setTarget(null);
            setParticipant(null);
            setStarted(false);
            setAttemptNumber(1);
            setCurrentPot(0);
        }
    }

    public static void main(String[] args) {
        new Minigame();
    }
}
