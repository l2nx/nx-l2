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
package app.l2nx.highfive.scripts.custom.events;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogout;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.mechanics.script.Event;
import java.util.Collection;
import java.util.function.Consumer;

/** What an event listens for on each of its participants. */
public final class EventListeners {
    private EventListeners() {}

    public static void addLogout(Player player, Event event, Consumer<OnPlayerLogout> onLogout) {
        player.addListener(new ConsumerEventListener(player, EventType.ON_PLAYER_LOGOUT, onLogout, event));
    }

    public static void addDeath(Player player, Event event, Consumer<OnCreatureDeath> onDeath) {
        player.addListener(new ConsumerEventListener(player, EventType.ON_CREATURE_DEATH, onDeath, event));
    }

    /** @return {@code null} when none of the participants has caused the death */
    public static Player killerAmong(Collection<Player> participants, OnCreatureDeath death) {
        final Player killer = death.attacker() == null ? null : death.attacker().asPlayer();
        return participants.contains(killer) ? killer : null;
    }

    /** Those of everybody else stay. */
    public static void remove(Player player, Event event) {
        player.removeListenerIf(EventType.ON_PLAYER_LOGOUT, listener -> listener.getOwner() == event);
        player.removeListenerIf(EventType.ON_CREATURE_DEATH, listener -> listener.getOwner() == event);
    }
}
