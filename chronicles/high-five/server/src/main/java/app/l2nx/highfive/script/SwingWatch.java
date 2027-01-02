/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.partition.WorldPartition;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Tells a script of the swings at one player while it waits for them: a hook for all players would cost each swing of a siege. */
@Component
@RequiredArgsConstructor
public class SwingWatch {
    private final ScriptGuard guard;

    /**
     * Until {@link #end}, or until the player leaves the game. A second watch of the same script takes the place of the first.
     *
     * @param handler runs when somebody begins a swing of a weapon at the player, before it is known whether it hits; not for a skill
     */
    public void begin(Script script, Player player, Runnable handler) {
        WorldPartition.assertOwner();
        end(script, player);
        player.addListener(new ConsumerEventListener(
                player,
                EventType.ON_CREATURE_ATTACKED,
                _ -> guard.run(script.name(), "swing at a player", handler),
                script));
    }

    public void end(Script script, Player player) {
        WorldPartition.assertOwner();
        player.removeListenerIf(EventType.ON_CREATURE_ATTACKED, listener -> listener.getOwner() == script);
    }
}
