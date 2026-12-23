/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.combat.view.Revived;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.movement.Posture;
import app.l2nx.highfive.movement.view.PostureChanged;
import app.l2nx.highfive.replication.Replication;

/** Players who play dead: a monster finds nobody to attack, and for a while after they got up it does not attack on sight. */
public final class FakeDeaths {
    private static final ComponentKey<State> STATE = ComponentKey.of(State.class);

    private FakeDeaths() {}

    /** @param sparedUntil in game ticks */
    private record State(boolean lying, int sparedUntil) {}

    public static boolean isLying(Player player) {
        final State state = STATE.get(player);
        return (state != null) && state.lying();
    }

    /** Whether it got up a moment ago and monsters do not attack it on sight yet. */
    public static boolean isSpared(Player player) {
        final State state = STATE.get(player);
        return (state != null) && (state.sparedUntil() > GameTime.ticks());
    }

    /** With the effect that has just begun. */
    public static void lieDown(Player player) {
        STATE.attach(player, new State(true, 0));
        player.abortAttack();
        player.abortCast();
        player.stopMove(null);
        player.getAI().notifyActionFakeDeath();
        Replication.emit(player, PostureChanged.of(player, Posture.FEIGNS_DEATH));

        if (PlayerConfig.FAKE_DEATH_UNTARGET) {
            World.forEachVisibleObject(player, Creature.class, creature -> {
                if (creature.getTarget() == player) {
                    creature.setTarget(null);
                }
            });
        }
    }

    /** With the effect that has just ended. */
    public static void rise(Player player) {
        STATE.attach(
                player,
                new State(
                        false,
                        GameTime.ticks() + (PlayerConfig.PLAYER_FAKEDEATH_UP_PROTECTION * GameTime.TICKS_PER_SECOND)));
        Replication.emit(player, PostureChanged.of(player, Posture.GETS_UP));
        // TODO: drop this Revived when remote clients stop showing a moving fake-death player fall again after getting
        // up.
        Replication.emit(player, new Revived(player.getObjectId()));
    }

    /** Ends the effect, and with it the player gets up. */
    public static void getUp(Player player) {
        player.stopEffects(EffectType.FAKE_DEATH);
        rise(player);
    }

    /** Before the damage is done, where the server is set so that a blow gives the player away. */
    public static void getUpWhenHurt(Creature hurt) {
        if (PlayerConfig.FAKE_DEATH_DAMAGE_STAND && (hurt instanceof Player player) && isLying(player)) {
            getUp(player);
        }
    }

    /** Who attacks is spared no longer. */
    public static void endSparing(Player player) {
        if (isSpared(player)) {
            STATE.detach(player);
        }
    }
}
