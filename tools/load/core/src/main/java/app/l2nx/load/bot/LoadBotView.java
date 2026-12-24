/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot;

import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.model.LoadBotIdentity;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.model.Union;
import app.l2nx.load.bot.observation.DoorSeen;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.bot.observation.PartyMemberShown;
import java.util.Collection;

/** What a behaviour may read about its load bot: the observations kept so far. Read on the load bot's event loop. */
public interface LoadBotView {
    LoadBotIdentity identity();

    LoadBotState state();

    /** Own object id; 0 until the load bot entered the world. */
    int selfObjectId();

    /** Own position; {@code null} until the load bot entered the world. */
    Position position();

    /** Game units per second from the load bot's own {@code UserInfo}; {@code 0} before it is in the game. */
    double runSpeed();

    int hp();

    int mp();

    boolean dead();

    /** Whether somebody raises the dead load bot and waits for its answer. */
    boolean raiseOffered();

    boolean casting();

    /** @return {@code null} when nobody has asked, or the load bot has accepted */
    Union invitation();

    boolean inClan();

    /** The others of the load bot's party; a live, unmodifiable view, empty without a party. */
    Collection<PartyMemberShown> party();

    /** Visible world objects with their latest position and state; a live, unmodifiable view. */
    Collection<ObjectSeen> visibleObjects();

    /** @return {@code null} when the object is out of view */
    ObjectSeen visibleObject(int objectId);

    /** @return {@code null} for a door the load bot has not seen */
    DoorSeen door(int doorId);

    long failedIntents(IntentKind kind);

    /** Whom the last failed {@code Attack} or {@code UseSkill} was aimed at, which may be long left behind; 0 before one. */
    int lastFailedTarget();

    /** Whether an intent of {@code kind} still waits for its answer; one past its timeout no longer does. */
    boolean waiting(IntentKind kind);
}
