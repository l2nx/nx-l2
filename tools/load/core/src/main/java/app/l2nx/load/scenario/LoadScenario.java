/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.scenario;

import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.model.LoadBotIdentity;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.scenario.model.MeasuredPhase;
import java.time.Duration;
import java.util.Set;

/** Ids carry the {@code load-} prefix. */
public interface LoadScenario {
    String id();

    Set<IntentKind> requires();

    /** What the scenario consists of: a run in which the server never did it is invalid, also when no load bot tried. */
    default Set<IntentKind> mustSucceed() {
        return Set.of();
    }

    /**
     * Of the walks it is sent the server has to let this share begin, or the run is invalid: the crowd stood more than the
     * report says. A scenario in which it refuses walks for a good reason names its own share.
     */
    default double minWalkShare() {
        return 0.8;
    }

    /**
     * The steady window begins with an event of the scenario instead of the end of the warm-up, and at the latest so long after
     * it: how fast a machine is decides nothing then. {@code null} when it does not wait.
     */
    default Duration opensWithin() {
        return null;
    }

    /**
     * Whether this is the event {@link #opensWithin} waits for: the server has answered {@code bot}.
     *
     * @param target whom the load bot attacked when it sent the intent
     */
    default boolean opensWindow(LoadBotView bot, IntentKind answered, int target) {
        return false;
    }

    default MeasuredPhase measuredPhase() {
        return MeasuredPhase.STEADY;
    }

    /**
     * The state at which a load bot is done: before {@code IN_GAME} it closes the session there without an error;
     * {@code IN_GAME} plays until the ramp-down, then logs out. Never {@code CLOSING} or {@code STOPPED}.
     */
    default LoadBotState finalState() {
        return LoadBotState.IN_GAME;
    }

    /**
     * The load bots log in over the ramp, wait on the server list like a player who has not chosen yet, and choose
     * their server within this time once the ramp is over. {@code null} when each chooses at once.
     */
    default Duration entersWithin() {
        return null;
    }

    default int characterSlot() {
        return 0;
    }

    /** @return the character a load bot creates before selecting one; {@code null} when it already exists */
    default CreateCharacter characterToCreate(LoadBotIdentity identity) {
        return null;
    }

    /** The behaviour of one load bot, created when it first reaches {@code IN_GAME}. */
    LoadBehaviour behaviour(LoadBotView bot);
}
