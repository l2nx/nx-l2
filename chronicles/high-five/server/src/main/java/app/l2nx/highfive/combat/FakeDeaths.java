/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.combat;

import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.combat.view.Revived;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.movement.Posture;
import app.l2nx.highfive.movement.view.PostureChanged;
import app.l2nx.highfive.replication.Replication;

/** Players who play dead: a monster finds nobody to attack, and for a while after they got up it does not attack on sight. */
public final class FakeDeaths {
    private static final ComponentKey<Spared> SPARED = ComponentKey.of(Spared.class);

    private FakeDeaths() {}

    /** @param until in game ticks */
    private record Spared(int until) {}

    public static boolean isLying(Player player) {
        return player.vitals().isPlayingDead();
    }

    /** Whether it got up a moment ago and monsters do not attack it on sight yet. */
    public static boolean isSpared(Player player) {
        // Monsters ask it of everybody they see, so a server without the protection does not look for it.
        if (!GameSettings.FAKE_DEATH.get().sparedAfter().isPositive()) {
            return false;
        }
        final Spared spared = SPARED.get(player);
        return (spared != null) && (spared.until() > GameTime.ticks());
    }

    /** With the effect that has just begun. */
    public static void lieDown(Player player) {
        player.vitals().setPlayingDead(true);
        player.abortAttack();
        player.abortCast();
        player.stopMove(null);
        player.getAI().notifyActionFakeDeath();
        Replication.emit(player, PostureChanged.of(player, Posture.FEIGNS_DEATH));

        if (GameSettings.FAKE_DEATH.get().losesAttackers()) {
            World.forEachVisibleObject(player, Creature.class, creature -> {
                if (creature.getTarget() == player) {
                    creature.setTarget(null);
                }
            });
        }
    }

    /** With the effect that has just ended. */
    public static void rise(Player player) {
        player.vitals().setPlayingDead(false);
        SPARED.attach(
                player,
                new Spared(GameTime.ticks()
                        + (int) (GameSettings.FAKE_DEATH.get().sparedAfter().toSeconds() * GameTime.TICKS_PER_SECOND)));
        Replication.emit(player, PostureChanged.of(player, Posture.GETS_UP));
        // TODO: drop this Revived when remote clients stop showing a moving fake-death player fall again after getting
        // up.
        Replication.emit(player, new Revived(player.getObjectId()));
    }

    /** Ends the effect, and with it the player gets up. */
    public static void getUp(Player player) {
        player.stopEffects(EffectType.FAKE_DEATH);
    }

    /** Before the damage is done, where the server is set so that a blow gives the player away. */
    public static void getUpWhenHurt(Damageable hurt) {
        if (GameSettings.FAKE_DEATH.get().endsWhenHurt() && (hurt instanceof Player player) && isLying(player)) {
            getUp(player);
        }
    }

    /** Who attacks is spared no longer. */
    public static void endSparing(Player player) {
        if (isSpared(player)) {
            SPARED.detach(player);
        }
    }
}
