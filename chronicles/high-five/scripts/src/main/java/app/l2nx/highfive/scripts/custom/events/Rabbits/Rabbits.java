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
package app.l2nx.highfive.scripts.custom.events.Rabbits;

import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transformations;
import app.l2nx.highfive.mechanics.script.Event;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;

/**
 * Rabbits event.<br>
 * Chests are hidden at Fantasy Isle and players must use the Rabbit transformation's skills to find and open them.
 * @author Gnacik, Zoey76
 */
@Slf4j
public class Rabbits extends Event {
    // NPCs
    private static final int NPC_MANAGER = 900101;
    private static final int CHEST = 900102;

    // Skills
    private static final SkillHolder RABBIT_MAGIC_EYE = new SkillHolder(629, 1);
    private static final SkillHolder RABBIT_TORNADO = new SkillHolder(630, 1);
    private static final SkillHolder RABBIT_TRANSFORMATION = new SkillHolder(2428, 1);
    private static final SkillHolder RAID_CURSE = new SkillHolder(4515, 1);

    // Misc
    private static final int EVENT_TIME = 10;
    private static final int TOTAL_CHEST_COUNT = 75;
    private static final int TRANSFORMATION_ID = 105;
    private final Set<Npc> npcs = new LinkedHashSet<>(TOTAL_CHEST_COUNT + 1);
    private final InTurns turns = new InTurns();
    private final List<Player> players = new ArrayList<>();
    private boolean active = false;

    /**
     * Drop data:<br>
     * Higher the chance harder the item.<br>
     * ItemId, chance in percent, min amount, max amount
     */
    // @formatter:off
    private static final int[][] DROPLIST = {
        {1540, 80, 10, 15}, // Quick Healing Potion
        {1538, 60, 5, 10}, // Blessed Scroll of Escape
        {3936, 40, 5, 10}, // Blessed Scroll of Ressurection
        {6387, 25, 5, 10}, // Blessed Scroll of Ressurection Pets
        {22025, 15, 5, 10}, // Powerful Healing Potion
        {6622, 10, 1, 1}, // Giant's Codex
        {20034, 5, 1, 1}, // Revita Pop
        {20004, 1, 1, 1}, // Energy Ginseng
        {20004, 0, 1, 1} // Energy Ginseng
    };
    // @formatter:on

    private Rabbits() {
        addFirstTalkId(NPC_MANAGER, CHEST);
        addTalkId(NPC_MANAGER);
        addStartNpc(NPC_MANAGER);
        addSkillSeeId(CHEST);
        addAttackId(CHEST);
    }

    @Override
    public void onActivate() {
        loadSchedules("data/scripts/custom/events/Rabbits/config.xml");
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
        if (active) {
            refuse(eventMaker, "Event " + getName() + " is already started!");
            return false;
        }

        // Check starting conditions
        if (!GameSettings.DATAPACK.get().custom().npcs()) {
            log.info("{}: Event can't be started, because custom NPCs are disabled!", getName());
            refuse(eventMaker, "Event " + getName() + " can't be started because custom NPCs are disabled!");
            return false;
        }

        // Set Event active
        active = true;

        // Spawn Manager
        recordSpawn(npcs, NPC_MANAGER, -59227, -56939, -2039, 64106, false, 0);

        // Spawn Chests
        turns.bring(
                Collections.nCopies(TOTAL_CHEST_COUNT + 1, CHEST),
                chest -> recordSpawn(
                        npcs,
                        chest,
                        getRandom(-60653, -58772),
                        getRandom(-55830, -58146),
                        -2030,
                        0,
                        false,
                        EVENT_TIME * 60000));

        // Announce event start
        World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.RABBITS_CHESTS)
                .number(EVENT_TIME)
                .build());

        // Schedule event end
        startQuestTimer("END_RABBITS_EVENT", EVENT_TIME * 60000, null, eventMaker);
        return true;
    }

    @Override
    public boolean eventStop() {
        // Don't stop inactive event.
        if (!active) {
            return false;
        }

        // Set inactive
        active = false;

        // Cancel timer
        cancelQuestTimers("END_RABBITS_EVENT");

        // Despawn NPCs
        turns.sendAway(npcs, Npc::deleteMe);
        npcs.clear();

        for (Player player : players) {
            if (Shapes.idOf(player) == TRANSFORMATION_ID) {
                Transformations.end(player);
            }
        }

        players.clear();

        // Announce event end
        announce(ScriptText.EVENT_OVER, ScriptText.NAME_OF_RABBITS);
        return true;
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        String htmltext = null;
        switch (event) {
            case "900101-1.htm": {
                htmltext = "900101-1.htm";
                break;
            }
            case "transform": {
                if (Shapes.isTransformed(player) || Shapes.isInStance(player)) {
                    Transformations.end(player);
                }

                RABBIT_TRANSFORMATION.getSkill().applyEffects(npc, player);
                players.add(player);
                break;
            }
            case "END_RABBITS_EVENT": {
                announce(ScriptText.EVENT_TIME_UP, ScriptText.NAME_OF_RABBITS);
                eventStop();
                break;
            }
        }

        return htmltext;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        return npc.getId() + ".htm";
    }

    @Override
    public void onSkillSee(Npc npc, Player caster, Skill skill, List<WorldObject> targets, boolean isSummon) {
        if (skill.getId() == RABBIT_TORNADO.getSkillId()) {
            if (!npc.isInvisible() && targets.contains(npc)) {
                dropItem(npc, caster, DROPLIST);
                npc.deleteMe();
                npcs.remove(npc);

                if (npcs.isEmpty()) {
                    World.broadcastToAllOnlinePlayers(ServerLineShown.announcement(ScriptText.RABBITS_NO_CHESTS));
                    eventStop();
                }
            }
        } else if ((skill.getId() == RABBIT_MAGIC_EYE.getSkillId())
                && npc.isInvisible()
                && npc.isInsideRadius2D(caster, skill.getAffectRange())) {
            npc.setInvisible(false);
        }
    }

    @Override
    public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon, Skill skill) {
        if (active && ((skill == null) || (skill.getId() != RABBIT_TORNADO.getSkillId()))) {
            RAID_CURSE.getSkill().applyEffects(npc, attacker);
        }
    }

    private void dropItem(Npc npc, Player player, int[][] droplist) {
        final int chance = getRandom(100);
        for (int[] drop : droplist) {
            if (chance > drop[1]) {
                npc.dropItem(player, drop[0], getRandom(drop[2], drop[3]));
                return;
            }
        }
    }

    private void recordSpawn(
            Set<Npc> npcs, int npcId, int x, int y, int z, int heading, boolean randomOffSet, long despawnDelay) {
        final Npc npc = addSpawn(npcId, x, y, z, heading, randomOffSet, despawnDelay);
        if (npc.getId() == CHEST) {
            npc.setImmobilized(true);
            npc.disableCoreAI(true);
            npc.setInvisible(true);
        }

        npcs.add(npc);
    }

    @Override
    public boolean eventBypass(Player player, String bypass) {
        return false;
    }

    public static void main(String[] args) {
        new Rabbits();
    }
}
