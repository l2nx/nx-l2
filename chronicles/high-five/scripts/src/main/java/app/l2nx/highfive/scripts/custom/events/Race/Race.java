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
package app.l2nx.highfive.scripts.custom.events.Race;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.transform.Transformations;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.Event;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Gnacik
 */
@Slf4j
public class Race extends Event {
    // Event NPCs list
    private final Set<Npc> npcs = new LinkedHashSet<>();

    // Npc
    private Npc npc;

    // Player list
    // By identity: who signs up, leaves the game and comes back is not on the list any more and can sign up again.
    private final Set<Player> players = new ReferenceLinkedOpenHashSet<>();

    // Event Task
    ScheduledFuture<?> eventTask = null;

    // Event state
    private static boolean isactive = false;

    // Race state
    private static boolean raceStarted = false;

    // 5 min for register
    private static final int REGISTER_TIME = 5;

    // 5 min for race
    private static final int RACE_TIME = 10;

    // NPCs
    private static final int START_NPC = 900103;
    private static final int STOP_NPC = 900104;

    // Skills (Frog by default)
    private static int skill = 6201;

    // We must keep second NPC spawn for radar.
    private static int[] randspawn = null;

    // Locations
    private static final ScriptText[] FINISHES = {
        ScriptText.RACE_FINISH_AT_CATACOMB,
        ScriptText.RACE_FINISH_AT_BRIDGE,
        ScriptText.RACE_FINISH_AT_VILLAGE,
        ScriptText.RACE_FINISH_AT_FORT
    };

    // @formatter:off
    private static final int[][] coords = {
        // x, y, z, heading
        {39177, 144345, -3650, 0},
        {22294, 155892, -2950, 0},
        {16537, 169937, -3500, 0},
        {7644, 150898, -2890, 0}
    };
    private static final int[][] rewards = {
        {6622, 2}, // Giant's Codex
        {9625, 2}, // Giant's Codex -
        {9626, 2}, // Giant's Codex -
        {9627, 2}, // Giant's Codex -
        {9546, 5}, // Attr stones
        {9547, 5},
        {9548, 5},
        {9549, 5},
        {9550, 5},
        {9551, 5},
        {9574, 3}, // Mid-Grade Life Stone: level 80
        {9575, 2}, // High-Grade Life Stone: level 80
        {9576, 1}, // Top-Grade Life Stone: level 80
        {20034, 1} // Revita pop
    };
    // @formatter:on

    private Race() {
        addStartNpc(START_NPC);
        addFirstTalkId(START_NPC);
        addTalkId(START_NPC);
        addStartNpc(STOP_NPC);
        addFirstTalkId(STOP_NPC);
        addTalkId(STOP_NPC);
    }

    @Override
    public void onActivate() {
        loadSchedules("data/scripts/custom/events/Race/config.xml");
    }

    @Override
    public void onTimerEvent(String event, StatSet params, Npc npc, Player player) {
        if (event.startsWith(SCHEDULE_TIMER)) {
            eventStart(null);
            scheduleStart(event, params);
        }
    }

    @Override
    public boolean eventStart(Player eventMaker) {
        // Don't start event if it is active.
        if (isactive) {
            return false;
        }

        // Check Custom Table - we use custom NPCs.
        if (!GameSettings.DATAPACK.get().custom().npcs()) {
            log.info("{}: Event can't be started, because custom npc table is disabled!", getName());
            refuse(eventMaker, "Event " + getName() + " can't be started because custom NPC table is disabled!");
            return false;
        }

        // Set Event active
        isactive = true;

        // Spawn Manager
        npc = recordSpawn(START_NPC, 18429, 145861, -3090, 35000, false, 0);

        // Announce event start
        World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.RACE_REGISTRATION)
                .number(REGISTER_TIME)
                .build());

        // Schedule Event end
        eventTask = WorldPartition.loop().schedule(this::StartRace, REGISTER_TIME * 60 * 1000, TimeUnit.MILLISECONDS);
        return true;
    }

    protected void StartRace() {
        // Abort race if no players signup.
        if (players.isEmpty()) {
            announce(ScriptText.EVENT_LACKS_PARTICIPANTS, ScriptText.NAME_OF_RACE);
            eventStop();
            return;
        }

        // Set state
        raceStarted = true;

        // Announce
        World.broadcastToAllOnlinePlayers(ServerLineShown.announcement(ScriptText.RACE_STARTED));

        // Get random Finish
        final int location = getRandom(0, FINISHES.length - 1);
        randspawn = coords[location];

        // And spawn NPC
        recordSpawn(STOP_NPC, randspawn[0], randspawn[1], randspawn[2], randspawn[3], false, 0);

        // Transform players and send message.
        for (Player player : List.copyOf(players)) {
            if (player.isOnline()) {
                if (player.isInsideRadius2D(npc, 500)) {
                    player.tell(toRacer(FINISHES[location]).build());
                    transformPlayer(player);
                    Radar.mark(player, randspawn[0], randspawn[1], randspawn[2]);
                } else {
                    player.tell(toRacer(ScriptText.RACE_TOO_FAR).build());
                    players.remove(player);
                }
            }
        }

        // Schedule timeup for Race.
        eventTask = WorldPartition.loop().schedule(this::timeUp, RACE_TIME * 60 * 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    public boolean eventStop() {
        // Don't stop inactive event.
        if (!isactive) {
            return false;
        }

        // Set inactive
        isactive = false;
        raceStarted = false;

        // Cancel task if any.
        if (eventTask != null) {
            eventTask.cancel(true);
            eventTask = null;
        }

        // Untransform players
        // Teleport to event start point.
        for (Player player : players) {
            if (player.isOnline()) {
                Transformations.end(player);
                player.teleToLocation(this.npc.getX(), this.npc.getY(), this.npc.getZ(), true);
            }
        }

        players.clear();

        // Despawn NPCs
        for (Npc npc : npcs) {
            npc.deleteMe();
        }

        npcs.clear();

        // Announce event end
        announce(ScriptText.EVENT_OVER, ScriptText.NAME_OF_RACE);
        return true;
    }

    @Override
    public boolean eventBypass(Player player, String bypass) {
        if (bypass.startsWith("skill")) {
            if (raceStarted) {
                player.tell(ScriptText.RACE_ALREADY_STARTED);
            } else {
                final int number = Integer.parseInt(bypass.substring(5));
                final Skill skill = SkillData.getInstance().getSkill(number, 1);
                if (skill != null) {
                    Race.skill = number;
                    player.tell(ServerTextShown.builder(ScriptText.RACE_SKILL_CHOSEN)
                            .skill(skill.getId(), skill.getLevel())
                            .build());
                } else {
                    player.tell(ScriptText.RACE_SKILL_ERROR);
                }
            }
        } else if (bypass.startsWith("tele")) {
            if ((Integer.parseInt(bypass.substring(4)) > 0) && (randspawn != null)) {
                player.teleToLocation(randspawn[0], randspawn[1], randspawn[2]);
            } else {
                player.teleToLocation(18429, 145861, -3090);
            }
        }

        showMenu(player);
        return true;
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final String htmltext = event;
        final QuestState qs = getQuestState(player, false);
        if (qs == null) {
            return null;
        }

        if (event.equalsIgnoreCase("transform")) {
            transformPlayer(player);
            return null;
        } else if (event.equalsIgnoreCase("untransform")) {
            Transformations.end(player);
            return null;
        } else if (event.equalsIgnoreCase("showfinish")) {
            Radar.mark(player, randspawn[0], randspawn[1], randspawn[2]);
            return null;
        } else if (event.equalsIgnoreCase("signup")) {
            if (players.contains(player)) {
                return "900103-onlist.htm";
            }

            players.add(player);
            return "900103-signup.htm";
        } else if (event.equalsIgnoreCase("quit")) {
            Transformations.end(player);
            players.remove(player);
            return "900103-quit.htm";
        } else if (event.equalsIgnoreCase("finish")) {
            if (player.isAffectedBySkill(skill)) {
                winRace(player);
                return "900104-winner.htm";
            }

            return "900104-notrans.htm";
        }

        return htmltext;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        getQuestState(player, true);
        if (npc.getId() == START_NPC) {
            if (raceStarted) {
                return START_NPC + "-started-" + isRacing(player) + ".htm";
            }

            return START_NPC + "-" + isRacing(player) + ".htm";
        } else if ((npc.getId() == STOP_NPC) && raceStarted) {
            return STOP_NPC + "-" + isRacing(player) + ".htm";
        }

        return npc.getId() + ".htm";
    }

    private int isRacing(Player player) {
        return players.contains(player) ? 1 : 0;
    }

    private Npc recordSpawn(int npcId, int x, int y, int z, int heading, boolean randomOffSet, long despawnDelay) {
        final Npc npc = addSpawn(npcId, x, y, z, heading, randomOffSet, despawnDelay);
        npcs.add(npc);
        return npc;
    }

    private void transformPlayer(Player player) {
        if (Shapes.isTransformed(player) || Shapes.isInStance(player)) {
            Transformations.end(player);
        }

        if (Seats.isSitting(player)) {
            Postures.standUp(player);
        }

        player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, AbnormalType.SPEED_UP);
        player.stopSkillEffects(SkillFinishType.REMOVED, 268);
        player.stopSkillEffects(SkillFinishType.REMOVED, 298); // Rabbit Spirit Totem
        SkillData.getInstance().getSkill(skill, 1).applyEffects(player, player);
    }

    private ServerLineShown.ServerLineShownBuilder toRacer(TextKey key) {
        return ServerLineShown.saying(ChatType.BATTLEFIELD, npc.getName(), key);
    }

    private void showMenu(Player player) {
        final HtmlDialog html = new HtmlDialog();
        final String content = getHtm(player, "admin_menu.htm");
        html.setHtml(content);
        player.showHtml(html);
    }

    protected void timeUp() {
        World.broadcastToAllOnlinePlayers(ServerLineShown.announcement(ScriptText.RACE_NOBODY_WINS));
        eventStop();
    }

    private void winRace(Player player) {
        final int[] reward = rewards[getRandom(rewards.length - 1)];
        Items.grant(ItemProcessType.REWARD, player, reward[0], reward[1], npc);
        World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.RACE_WINNER)
                .player(player.getName())
                .build());
        eventStop();
    }

    public static void main(String[] args) {
        new Race();
    }
}
