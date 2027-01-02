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

/**
 * @author UnAfraid, Mobius
 */
public enum EventType {
    // Attackable events
    ON_ATTACKABLE_AGGRO_RANGE_ENTER,
    ON_ATTACKABLE_ATTACK,
    ON_ATTACKABLE_FACTION_CALL,
    ON_ATTACKABLE_KILL,

    // Creature events
    ON_CREATURE_ATTACK_AVOID,
    ON_CREATURE_ATTACKED,
    ON_CREATURE_DAMAGE_RECEIVED,
    ON_CREATURE_DAMAGE_DEALT,
    ON_CREATURE_DEATH,
    ON_CREATURE_SEE,
    ON_CREATURE_SKILL_USE,
    ON_CREATURE_ZONE_ENTER,
    ON_CREATURE_ZONE_EXIT,

    // Item events
    ON_ITEM_TALK,

    // NPC events
    ON_NPC_FIRST_TALK,
    ON_NPC_HATE,
    ON_NPC_MOVE_FINISHED,
    ON_NPC_MOVE_NODE_ARRIVED,
    ON_NPC_MOVE_ROUTE_FINISHED,
    ON_NPC_SKILL_FINISHED,
    ON_NPC_SKILL_SEE,
    ON_NPC_SPAWN,
    ON_NPC_TELEPORT,
    ON_NPC_MANOR_BYPASS,

    // Inventory events
    ON_PLAYER_EXP_EARNED,
    ON_PLAYER_ITEM_ADD,

    // Other player events
    ON_PLAYER_LEVEL_CHANGED,
    ON_PLAYER_LOGIN,
    ON_PLAYER_LOGOUT,
    ON_PLAYER_PRESS_TUTORIAL_MARK,
    ON_PLAYER_PROFESSION_CHANGE,
    ON_PLAYER_SUMMON_SPAWN,
    ON_PLAYER_SUMMON_TALK,

    // Trap events
    ON_TRAP_ACTION,
}
