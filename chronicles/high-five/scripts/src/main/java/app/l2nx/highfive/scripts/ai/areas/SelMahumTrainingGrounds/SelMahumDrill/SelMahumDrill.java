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
package app.l2nx.highfive.scripts.ai.areas.SelMahumTrainingGrounds.SelMahumDrill;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.world.combat.Hostility;
import lombok.AccessLevel;
import lombok.Getter;
import org.apache.commons.lang3.ArrayUtils;

/**
 * Sel Mahum Training Ground AI for drill groups.
 * @author GKR
 */
public class SelMahumDrill extends Script {
    private static final int[] MAHUM_CHIEFS = {
        22775, // Sel Mahum Drill Sergeant
        22776, // Sel Mahum Training Officer
        22778, // Sel Mahum Drill Sergeant
    };
    private static final int[] MAHUM_SOLDIERS = {
        22780, // Sel Mahum Recruit
        22782, // Sel Mahum Recruit
        22783, // Sel Mahum Soldier
        22784, // Sel Mahum Recruit
        22785, // Sel Mahum Soldier
    };
    private static final int[] CHIEF_SOCIAL_ACTIONS = {1, 4, 5, 7};
    private static final Actions[] SOLDIER_SOCIAL_ACTIONS = {
        Actions.SCE_TRAINING_ACTION_A,
        Actions.SCE_TRAINING_ACTION_B,
        Actions.SCE_TRAINING_ACTION_C,
        Actions.SCE_TRAINING_ACTION_D
    };
    private static final NpcStringId[] CHIEF_FSTRINGS = {
        NpcStringId.HOW_DARE_YOU_ATTACK_MY_RECRUITS, NpcStringId.WHO_IS_DISRUPTING_THE_ORDER
    };
    private static final NpcStringId[] SOLDIER_FSTRINGS = {
        NpcStringId.THE_DRILLMASTER_IS_DEAD, NpcStringId.LINE_UP_THE_RANKS
    };

    // Chiefs event broadcast range
    private static final int TRAINING_RANGE = 1500;

    private enum Actions {
        SCE_TRAINING_ACTION_A(4, -1, 2, 2333),
        SCE_TRAINING_ACTION_B(1, -1, 2, 4333),
        SCE_TRAINING_ACTION_C(6, 5, 4, 1000),
        SCE_TRAINING_ACTION_D(7, -1, 2, 1000);

        @Getter(AccessLevel.PROTECTED)
        private final int socialActionId;

        @Getter(AccessLevel.PROTECTED)
        private final int altSocialActionId;

        @Getter(AccessLevel.PROTECTED)
        private final int repeatCount;

        @Getter(AccessLevel.PROTECTED)
        private final int repeatInterval;

        private Actions(int socialActionId, int altSocialActionId, int repeatCount, int repeatInterval) {
            this.socialActionId = socialActionId;
            this.altSocialActionId = altSocialActionId;
            this.repeatCount = repeatCount;
            this.repeatInterval = repeatInterval;
        }
    }

    private SelMahumDrill() {
        addAttackId(MAHUM_CHIEFS);
        addAttackId(MAHUM_SOLDIERS);
        addKillId(MAHUM_CHIEFS);
        addEventReceivedId(MAHUM_CHIEFS);
        addEventReceivedId(MAHUM_SOLDIERS);
        addSpawnId(MAHUM_CHIEFS);
        addSpawnId(MAHUM_SOLDIERS);

        // Start global return home timer
        startQuestTimer("return_home", 120000, null, null, true);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        switch (event) {
            case "do_social_action": {
                if ((npc != null) && !npc.isDead()) {
                    if (ArrayUtils.contains(MAHUM_CHIEFS, npc.getId())) {
                        if ((npc.getVariables().getInt("BUSY_STATE") == 0)
                                && (npc.getAI().getIntention() == Intention.ACTIVE)
                                && npc.staysInSpawnLoc()) {
                            final int idx = getRandom(6);
                            if (idx <= (CHIEF_SOCIAL_ACTIONS.length - 1)) {
                                npc.broadcastSocialAction(CHIEF_SOCIAL_ACTIONS[idx]);
                                npc.getVariables()
                                        .set(
                                                "SOCIAL_ACTION_NEXT_INDEX",
                                                idx); // Pass social action index to soldiers via script value
                                npc.broadcastEvent("do_social_action", TRAINING_RANGE, null);
                            }
                        }

                        startQuestTimer("do_social_action", 15000, npc, null);
                    } else if (ArrayUtils.contains(MAHUM_SOLDIERS, npc.getId())) {
                        handleSocialAction(
                                npc,
                                SOLDIER_SOCIAL_ACTIONS[npc.getVariables().getInt("SOCIAL_ACTION_NEXT_INDEX")],
                                false);
                    }
                }
                break;
            }
            case "reset_busy_state": {
                if (npc != null) {
                    npc.getVariables().remove("BUSY_STATE");
                    npc.disableCoreAI(false);
                }
                break;
            }
            case "return_home": {
                for (int npcId : MAHUM_SOLDIERS) {
                    for (Spawn npcSpawn : SpawnTable.getInstance().getSpawns(npcId)) {
                        final Npc soldier = npcSpawn.getLastSpawn();
                        if ((soldier != null)
                                && !soldier.isDead()
                                && (npcSpawn.getName() != null)
                                && npcSpawn.getName().startsWith("smtg_drill_group")
                                && !soldier.staysInSpawnLoc()
                                && ((soldier.getAI().getIntention() == Intention.ACTIVE)
                                        || (soldier.getAI().getIntention() == Intention.IDLE))) {
                            soldier.setHeading(npcSpawn.getHeading());
                            soldier.teleToLocation(npcSpawn.getLocation(), false);
                        }
                    }
                }
                break;
            }
        }

        return super.onEvent(event, npc, player);
    }

    @Override
    public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon) {
        if ((getRandom(10) < 1) && (ArrayUtils.contains(MAHUM_SOLDIERS, npc.getId()))) {
            npc.broadcastEvent("ATTACKED", 1000, null);
        }
    }

    @Override
    public String onEventReceived(String eventName, Npc sender, Npc receiver, WorldObject reference) {
        if ((receiver != null) && !receiver.isDead() && receiver.isInMySpawnGroup(sender)) {
            switch (eventName) {
                case "do_social_action": {
                    if (ArrayUtils.contains(MAHUM_SOLDIERS, receiver.getId())) {
                        final int actionIndex = sender.getVariables().getInt("SOCIAL_ACTION_NEXT_INDEX");
                        receiver.getVariables().set("SOCIAL_ACTION_NEXT_INDEX", actionIndex);
                        handleSocialAction(receiver, SOLDIER_SOCIAL_ACTIONS[actionIndex], true);
                    }
                    break;
                }
                case "CHIEF_DIED": {
                    if (!receiver.isAttackable()) {
                        return null;
                    }

                    if (ArrayUtils.contains(MAHUM_SOLDIERS, receiver.getId())) {
                        if (getRandom(4) < 1) {
                            receiver.say(ChatType.NPC_GENERAL, SOLDIER_FSTRINGS[getRandom(2)]);
                        }

                        if (Hostility.mayAttack(receiver)) {
                            receiver.asAttackable().clearAggroList();
                        }

                        receiver.disableCoreAI(true);
                        receiver.getVariables().set("BUSY_STATE", 1);
                        receiver.setRunning();
                        receiver.getAI()
                                .setIntentionMoveTo(new Location(
                                        (receiver.getX() + getRandom(-800, 800)),
                                        (receiver.getY() + getRandom(-800, 800)),
                                        receiver.getZ(),
                                        receiver.getHeading()));
                        startQuestTimer("reset_busy_state", 5000, receiver, null);
                    }
                    break;
                }
                case "ATTACKED": {
                    if (ArrayUtils.contains(MAHUM_CHIEFS, receiver.getId())) {
                        receiver.say(ChatType.NPC_GENERAL, CHIEF_FSTRINGS[getRandom(2)]);
                    }
                    break;
                }
            }
        }

        return super.onEventReceived(eventName, sender, receiver, reference);
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        npc.broadcastEvent("CHIEF_DIED", TRAINING_RANGE, null);
    }

    @Override
    public void onSpawn(Npc npc) {
        if (ArrayUtils.contains(MAHUM_CHIEFS, npc.getId())) {
            cancelQuestTimer("do_social_action", npc, null);
            startQuestTimer("do_social_action", 15000, npc, null);
        } else if ((getRandom(18) < 1) && ArrayUtils.contains(MAHUM_SOLDIERS, npc.getId())) {
            npc.getVariables().set("SOCIAL_ACTION_ALT_BEHAVIOR", 1);
        }

        // Restore AI handling by core
        npc.disableCoreAI(false);
    }

    private void handleSocialAction(Npc npc, Actions action, boolean firstCall) {
        if ((npc.getVariables().getInt("BUSY_STATE") != 0)
                || (npc.getAI().getIntention() != Intention.ACTIVE)
                || !npc.staysInSpawnLoc()) {
            return;
        }

        final int socialActionId = (npc.getVariables().getInt("SOCIAL_ACTION_ALT_BEHAVIOR") == 0)
                ? action.getSocialActionId()
                : action.getAltSocialActionId();
        if (socialActionId < 0) {
            return;
        }

        if (firstCall) {
            npc.getVariables().set("SOCIAL_ACTION_REMAINED_COUNT", action.getRepeatCount());
        }

        npc.broadcastSocialAction(socialActionId);

        final int remainedCount = npc.getVariables().getInt("SOCIAL_ACTION_REMAINED_COUNT");
        if (remainedCount > 0) {
            npc.getVariables().set("SOCIAL_ACTION_REMAINED_COUNT", (remainedCount - 1));
            startQuestTimer("do_social_action", action.getRepeatInterval(), npc, null);
        }
    }

    public static void main(String[] args) {
        new SelMahumDrill();
    }
}
