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
package app.l2nx.highfive.mechanics.events;

import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.OnDailyReset;
import app.l2nx.highfive.mechanics.events.holders.OnDayNightChange;
import app.l2nx.highfive.mechanics.events.holders.OnSeedOfInfinityStage;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureAttackAvoid;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureAttacked;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDamageDealt;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDamageReceived;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSee;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSkillUse;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneExit;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcCanBeSeen;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcEventReceived;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcFirstTalk;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcManorBypass;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcMoveFinished;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcMoveNodeArrived;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcMoveRouteFinished;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillFinished;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillSee;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSpawn;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcTeleport;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAggroRangeEnter;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAttack;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableFactionCall;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableHate;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableKill;
import app.l2nx.highfive.mechanics.events.holders.actor.playable.OnPlayableExpChanged;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerBypass;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLevelChanged;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogin;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogout;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerPressTutorialMark;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionCancel;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionChange;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSit;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSkillLearn;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSummonSpawn;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSummonTalk;
import app.l2nx.highfive.mechanics.events.holders.actor.player.inventory.OnPlayerItemAdd;
import app.l2nx.highfive.mechanics.events.holders.actor.player.inventory.OnPlayerItemPickup;
import app.l2nx.highfive.mechanics.events.holders.actor.trap.OnTrapAction;
import app.l2nx.highfive.mechanics.events.holders.item.OnItemBypassEvent;
import app.l2nx.highfive.mechanics.events.holders.item.OnItemTalk;
import app.l2nx.highfive.mechanics.events.holders.olympiad.OnOlympiadMatchResult;
import app.l2nx.highfive.mechanics.events.holders.sieges.castle.OnCastleSiegeFinish;
import app.l2nx.highfive.mechanics.events.holders.sieges.castle.OnCastleSiegeOwnerChange;
import app.l2nx.highfive.mechanics.events.holders.sieges.castle.OnCastleSiegeStart;
import app.l2nx.highfive.mechanics.events.holders.sieges.fort.OnFortSiegeFinish;
import app.l2nx.highfive.mechanics.events.returns.TerminateReturn;
import lombok.Getter;
import org.apache.commons.lang3.ArrayUtils;

/**
 * @author UnAfraid, Mobius
 */
public enum EventType {
    // Attackable events
    ON_ATTACKABLE_AGGRO_RANGE_ENTER(OnAttackableAggroRangeEnter.class, void.class),
    ON_ATTACKABLE_ATTACK(OnAttackableAttack.class, void.class),
    ON_ATTACKABLE_FACTION_CALL(OnAttackableFactionCall.class, void.class),
    ON_ATTACKABLE_KILL(OnAttackableKill.class, void.class),

    // Castle events
    ON_CASTLE_SIEGE_FINISH(OnCastleSiegeFinish.class, void.class),
    ON_CASTLE_SIEGE_OWNER_CHANGE(OnCastleSiegeOwnerChange.class, void.class),
    ON_CASTLE_SIEGE_START(OnCastleSiegeStart.class, void.class),

    // Creature events
    ON_CREATURE_ATTACK_AVOID(OnCreatureAttackAvoid.class, void.class, void.class),
    ON_CREATURE_ATTACKED(OnCreatureAttacked.class, void.class, TerminateReturn.class),
    ON_CREATURE_DAMAGE_RECEIVED(OnCreatureDamageReceived.class, void.class),
    ON_CREATURE_DAMAGE_DEALT(OnCreatureDamageDealt.class, void.class),
    ON_CREATURE_DEATH(OnCreatureDeath.class, void.class),
    ON_CREATURE_SEE(OnCreatureSee.class, void.class),
    ON_CREATURE_SKILL_USE(OnCreatureSkillUse.class, void.class, TerminateReturn.class),
    ON_CREATURE_ZONE_ENTER(OnCreatureZoneEnter.class, void.class),
    ON_CREATURE_ZONE_EXIT(OnCreatureZoneExit.class, void.class),

    // Fortress events
    ON_FORT_SIEGE_FINISH(OnFortSiegeFinish.class, void.class),

    // Item events
    ON_ITEM_BYPASS_EVENT(OnItemBypassEvent.class, void.class),
    ON_ITEM_TALK(OnItemTalk.class, void.class),

    // NPC events
    ON_NPC_CAN_BE_SEEN(OnNpcCanBeSeen.class, void.class, TerminateReturn.class),
    ON_NPC_EVENT_RECEIVED(OnNpcEventReceived.class, void.class),
    ON_NPC_FIRST_TALK(OnNpcFirstTalk.class, void.class),
    ON_NPC_HATE(OnAttackableHate.class, void.class, TerminateReturn.class),
    ON_NPC_MOVE_FINISHED(OnNpcMoveFinished.class, void.class),
    ON_NPC_MOVE_NODE_ARRIVED(OnNpcMoveNodeArrived.class, void.class),
    ON_NPC_MOVE_ROUTE_FINISHED(OnNpcMoveRouteFinished.class, void.class),
    ON_NPC_QUEST_START(null, void.class),
    ON_NPC_SKILL_FINISHED(OnNpcSkillFinished.class, void.class),
    ON_NPC_SKILL_SEE(OnNpcSkillSee.class, void.class),
    ON_NPC_SPAWN(OnNpcSpawn.class, void.class),
    ON_NPC_TALK(null, void.class),
    ON_NPC_TELEPORT(OnNpcTeleport.class, void.class),
    ON_NPC_MANOR_BYPASS(OnNpcManorBypass.class, void.class),

    // Olympiad events
    ON_OLYMPIAD_MATCH_RESULT(OnOlympiadMatchResult.class, void.class),

    // Playable events
    ON_PLAYABLE_EXP_CHANGED(OnPlayableExpChanged.class, void.class, TerminateReturn.class),

    // Player events
    ON_PLAYER_BYPASS(OnPlayerBypass.class, void.class),

    // Inventory events
    ON_PLAYER_ITEM_ADD(OnPlayerItemAdd.class, void.class),
    ON_PLAYER_ITEM_PICKUP(OnPlayerItemPickup.class, void.class),

    // Other player events
    ON_PLAYER_LEVEL_CHANGED(OnPlayerLevelChanged.class, void.class),
    ON_PLAYER_LOGIN(OnPlayerLogin.class, void.class),
    ON_PLAYER_LOGOUT(OnPlayerLogout.class, void.class),
    ON_PLAYER_PRESS_TUTORIAL_MARK(OnPlayerPressTutorialMark.class, void.class),
    ON_PLAYER_PROFESSION_CHANGE(OnPlayerProfessionChange.class, void.class),
    ON_PLAYER_PROFESSION_CANCEL(OnPlayerProfessionCancel.class, void.class),
    ON_PLAYER_SIT(OnPlayerSit.class, void.class),
    ON_PLAYER_SKILL_LEARN(OnPlayerSkillLearn.class, void.class),
    ON_PLAYER_SUMMON_SPAWN(OnPlayerSummonSpawn.class, void.class),
    ON_PLAYER_SUMMON_TALK(OnPlayerSummonTalk.class, void.class),

    // Trap events
    ON_TRAP_ACTION(OnTrapAction.class, void.class),

    // Server events
    ON_DAY_NIGHT_CHANGE(OnDayNightChange.class, void.class),
    ON_SEED_OF_INFINITY_STAGE(OnSeedOfInfinityStage.class, void.class),
    ON_DAILY_RESET(OnDailyReset.class, void.class);

    @Getter
    private final Class<? extends IBaseEvent> eventClass;

    @Getter
    private final Class<?>[] returnClasses;

    EventType(Class<? extends IBaseEvent> eventClass, Class<?>... returnClasss) {
        this.eventClass = eventClass;
        returnClasses = returnClasss;
    }

    public boolean isEventClass(Class<?> clazz) {
        return eventClass == clazz;
    }

    public boolean isReturnClass(Class<?> clazz) {
        return ArrayUtils.contains(returnClasses, clazz);
    }
}
