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
package app.l2nx.highfive.scripts.instances.SSQSanctumOfTheLordsOfDawn;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.InstanceScript;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.scripts.quests.Q00195_SevenSignsSecretRitualOfThePriests.Q00195_SevenSignsSecretRitualOfThePriests;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;

/**
 * Sanctum of the Lords of Dawn instance zone.
 * @author Adry_85
 */
public class SSQSanctumOfTheLordsOfDawn extends InstanceScript {
    // NPCs
    private static final int GUARDS_OF_THE_DAWN = 18834;
    private static final int GUARDS_OF_THE_DAWN_2 = 18835;
    private static final int GUARDS_OF_THE_DAWN_3 = 27351;
    private static final int LIGHT_OF_DAWN = 32575;
    private static final int PASSWORD_ENTRY_DEVICE = 32577;
    private static final int IDENTITY_CONFIRM_DEVICE = 32578;
    private static final int DARKNESS_OF_DAWN = 32579;
    private static final int SHELF = 32580;

    // Item
    private static final int IDENTITY_CARD = 13822;

    // Skill
    private static final SkillHolder GUARD_SKILL = new SkillHolder(5978, 1);

    // Locations
    private static final Location ENTER = new Location(-76161, 213401, -7120, 0, 0);
    private static final Location EXIT = new Location(-12585, 122305, -2989, 0, 0);

    // Misc
    private static final int TEMPLATE_ID = 111;
    private static int DOOR_ONE = 17240001;
    private static int DOOR_TWO = 17240003;
    private static int DOOR_THREE = 17240005;
    private static final Location[] SAVE_POINT = {
        new Location(-75775, 213415, -7120),
        new Location(-74959, 209240, -7472),
        new Location(-77699, 208905, -7640),
        new Location(-79939, 205857, -7888),
    };

    private SSQSanctumOfTheLordsOfDawn() {
        addStartNpc(LIGHT_OF_DAWN);
        addTalkId(LIGHT_OF_DAWN, IDENTITY_CONFIRM_DEVICE, PASSWORD_ENTRY_DEVICE, DARKNESS_OF_DAWN, SHELF);
        addAggroRangeEnterId(GUARDS_OF_THE_DAWN, GUARDS_OF_THE_DAWN_2, GUARDS_OF_THE_DAWN_3);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        switch (event) {
            case "spawn": {
                final InstanceWorld world = InstanceManager.getInstance().getPlayerWorld(player);
                if (world != null) {
                    world.spawnGroup("high_priest_of_dawn");
                    player.tell(MessageKey.BY_USING_THE_SKILL_OF_EINHASAD_S_HOLY_SWORD_DEFEAT_THE_EVIL_LILIMS);
                }
                break;
            }
            case "teleportPlayer": {
                switch (npc.getId()) {
                    case GUARDS_OF_THE_DAWN: {
                        npc.say(ChatType.NPC_GENERAL, NpcStringId.INTRUDER_PROTECT_THE_PRIESTS_OF_DAWN);
                        break;
                    }
                    case GUARDS_OF_THE_DAWN_2: {
                        npc.say(
                                ChatType.NPC_GENERAL,
                                NpcStringId.HOW_DARE_YOU_INTRUDE_WITH_THAT_TRANSFORMATION_GET_LOST);
                        break;
                    }
                    case GUARDS_OF_THE_DAWN_3: {
                        npc.say(
                                ChatType.NPC_GENERAL,
                                NpcStringId.WHO_ARE_YOU_A_NEW_FACE_LIKE_YOU_CAN_T_APPROACH_THIS_PLACE);
                        break;
                    }
                }

                final InstanceWorld world = InstanceManager.getInstance().getWorld(npc);
                // The intruder may have left the run since the guard noticed it.
                if ((world != null) && (player.getInstanceId() == npc.getInstanceId())) {
                    boolean teleported = false;
                    for (Npc monster : world.getParameters().getList("save_point1", Npc.class)) {
                        if ((monster != null) && (monster.getObjectId() == npc.getObjectId())) {
                            teleported = true;
                            player.teleToLocation(SAVE_POINT[0], player.getInstanceId(), 0);
                            break;
                        }
                    }

                    if (!teleported) {
                        for (Npc monster : world.getParameters().getList("save_point2", Npc.class)) {
                            if ((monster != null) && (monster.getObjectId() == npc.getObjectId())) {
                                teleported = true;
                                player.teleToLocation(SAVE_POINT[1], player.getInstanceId(), 0);
                                break;
                            }
                        }
                    }

                    if (!teleported) {
                        for (Npc monster : world.getParameters().getList("save_point3", Npc.class)) {
                            if ((monster != null) && (monster.getObjectId() == npc.getObjectId())) {
                                teleported = true;
                                player.teleToLocation(SAVE_POINT[2], player.getInstanceId(), 0);
                                break;
                            }
                        }
                    }

                    if (!teleported) {
                        for (Npc monster : world.getParameters().getList("save_point4", Npc.class)) {
                            if ((monster != null) && (monster.getObjectId() == npc.getObjectId())) {
                                player.teleToLocation(SAVE_POINT[3], player.getInstanceId(), 0);
                                break;
                            }
                        }
                    }
                }

                // It goes its rounds again, and not after the one it has sent away.
                npc.asAttackable().stopHating(player);
                npc.disableCoreAI(false);
                break;
            }
        }

        return super.onEvent(event, npc, player);
    }

    @Override
    public void onEnterInstance(Player player, InstanceWorld world, boolean firstEntrance) {
        if (firstEntrance) {
            world.addAllowed(player);
            world.setParameter("save_point1", world.spawnGroup("save_point1"));
            world.setParameter("save_point2", world.spawnGroup("save_point2"));
            world.setParameter("save_point3", world.spawnGroup("save_point3"));
            world.setParameter("save_point4", world.spawnGroup("save_point4"));
        }

        teleportPlayer(player, ENTER, world.getInstanceId());
    }

    @Override
    public String onTalk(Npc npc, Player talker) {
        switch (npc.getId()) {
            case LIGHT_OF_DAWN: {
                final QuestState qs =
                        talker.getQuestState(Q00195_SevenSignsSecretRitualOfThePriests.class.getSimpleName());
                if ((qs != null)
                        && qs.isCond(3)
                        && hasQuestItems(talker, IDENTITY_CARD)
                        && (Shapes.idOf(talker) == 113)) {
                    enterInstance(talker, TEMPLATE_ID);
                    return "32575-01.html";
                }

                return "32575-02.html";
            }
            case IDENTITY_CONFIRM_DEVICE: {
                final InstanceWorld world = InstanceManager.getInstance().getWorld(npc);
                if (world != null) {
                    if (hasQuestItems(talker, IDENTITY_CARD) && (Shapes.idOf(talker) == 113)) {
                        final int doorst = world.getParameters().getInt("doorst", 0);
                        if (doorst == 0) {
                            world.openDoor(DOOR_ONE);
                            talker.tell(MessageKey.BY_USING_THE_INVISIBLE_SKILL_SNEAK_INTO_THE_DAWN_S_DOCUMENT_STORAGE);
                            talker.tell(MessageKey.MALE_GUARDS_CAN_DETECT_THE_CONCEALMENT_BUT_THE_FEMALE_GUARDS_CANNOT);
                            talker.tell(
                                    MessageKey
                                            .FEMALE_GUARDS_NOTICE_THE_DISGUISES_FROM_FAR_AWAY_BETTER_THAN_THE_MALE_GUARDS_DO_SO_BEWARE);
                            world.setParameter("doorst", doorst + 1);
                            npc.decayMe();
                        } else if (doorst == 1) {
                            world.openDoor(DOOR_TWO);
                            world.setParameter("doorst", doorst + 1);
                            npc.decayMe();
                            for (Player plr : world.getAllowed()) {
                                if (plr != null) {
                                    playMovie(plr, Movie.SSQ_RITUAL_OF_PRIEST);
                                    startQuestTimer("spawn", 35000, null, talker);
                                }
                            }
                        }

                        return "32578-01.html";
                    }

                    return "32578-02.html";
                }
                break;
            }
            case PASSWORD_ENTRY_DEVICE: {
                final InstanceWorld world = InstanceManager.getInstance().getWorld(npc);
                if (world != null) {
                    world.openDoor(DOOR_THREE);
                    return "32577-01.html";
                }
                break;
            }
            case DARKNESS_OF_DAWN: {
                final InstanceWorld world = InstanceManager.getInstance().getPlayerWorld(talker);
                world.removeAllowed(talker);
                talker.teleToLocation(EXIT, 0);
                return "32579-01.html";
            }
            case SHELF: {
                final InstanceWorld world = InstanceManager.getInstance().getWorld(npc);
                InstanceManager.getInstance().getInstance(world.getInstanceId()).setDuration(300000);
                talker.teleToLocation(-75925, 213399, -7128);
                return "32580-01.html";
            }
        }

        return "";
    }

    @Override
    public void onAggroRangeEnter(Npc npc, Player player, boolean isSummon) {
        npc.disableCoreAI(true); // disable core AI
        Replication.emit(npc, SkillAnimationPlayed.of(npc, player, GUARD_SKILL.getSkillId(), 1, 2000));
        startQuestTimer("teleportPlayer", 2000, npc, player);
    }

    public static void main(String[] args) {
        new SSQSanctumOfTheLordsOfDawn();
    }
}
