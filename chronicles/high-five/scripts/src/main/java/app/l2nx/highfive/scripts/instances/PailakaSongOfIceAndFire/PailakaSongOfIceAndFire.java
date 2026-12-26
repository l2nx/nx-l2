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
package app.l2nx.highfive.scripts.instances.PailakaSongOfIceAndFire;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.script.ZoneVisit;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;

/**
 * Pailaka Song of Ice and Fire Instance zone.
 * @author Gnacik, St3eT
 */
public final class PailakaSongOfIceAndFire implements Script {
    // NPCs
    private static final int ADLER = 32497;
    private static final int GARGOS = 18607;
    private static final int BLOOM = 18616;
    private static final int BOTTLE = 32492;
    private static final int BRAZIER = 32493;

    // Items
    private static final int FIRE_ENHANCER = 13040;
    private static final int WATER_ENHANCER = 13041;
    private static final int SHIELD_POTION = 13032;
    private static final int HEAL_POTION = 13033;

    private static final Location ENTRANCE = new Location(-52875, 188232, -4696);

    // Misc
    private static final int TEMPLATE_ID = 43;
    private static final int ZONE = 20108;
    private static final int MOST_ENHANCERS = 6;
    private static final int MOST_POTIONS = 10;
    private static final int MOST_POTIONS_OF_BLOOM = 7;

    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final Speech speech;
    private final Scenes scenes;
    private final Drops drops;

    private final ReflectionScope<Object> temple;
    private final ScriptState<Vessel> vessels = ScriptState.of(Vessel.class, Vessel::new);
    private final ScriptState<Welcome> welcomes = ScriptState.of(Welcome.class, Welcome::new);
    private final ScriptState<Stray> strays = ScriptState.of(Stray.class, Stray::new);

    private static final class Vessel {
        private boolean broken;
    }

    private static final class Welcome {
        private boolean given;
    }

    private static final class Stray {
        private TimerScope wayBack;
    }

    PailakaSongOfIceAndFire(
            Reflections reflections,
            Timers timers,
            Spawns spawns,
            Movements movements,
            Speech speech,
            Scenes scenes,
            Drops drops) {
        temple = reflections.of(TEMPLATE_ID, Object.class, Object::new);
        this.timers = timers;
        this.spawns = spawns;
        this.movements = movements;
        this.speech = speech;
        this.scenes = scenes;
        this.drops = drops;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ADLER).link("enter", click -> temple.enter(click.player(), ENTRANCE));
        temple.npc(on, BOTTLE, BRAZIER).attack(this::breakVessel);
        temple.npc(on, BLOOM).spawn(this::hideBloom).kill(this::bloomDied);
        temple.npc(on, GARGOS).sees(this::laugh);
        on.zone(ZONE).exit(this::awaitTheWayBack);
    }

    private void breakVessel(Attack attack) {
        final Npc npc = attack.npc();
        final Vessel vessel = vessels.of(npc);
        if ((attack.damage() <= 0) || vessel.broken) {
            return;
        }
        vessel.broken = true;
        dropWhatIsDrawn(npc, attack.player());
        timers.with(npc).after(Duration.ofSeconds(3), () -> spawns.despawn(npc));
    }

    private void dropWhatIsDrawn(Npc vessel, Player player) {
        switch (ClockBridge.random().nextInt(6)) {
            case 0 -> {
                if (vessel.getId() == BOTTLE) {
                    dropUpTo(MOST_ENHANCERS, WATER_ENHANCER, vessel, player);
                }
            }
            case 1 -> {
                if (vessel.getId() == BRAZIER) {
                    dropUpTo(MOST_ENHANCERS, FIRE_ENHANCER, vessel, player);
                }
            }
            case 2, 3 -> dropUpTo(MOST_POTIONS, SHIELD_POTION, vessel, player);
            default -> dropUpTo(MOST_POTIONS, HEAL_POTION, vessel, player);
        }
    }

    private void dropUpTo(int most, int itemId, Npc npc, Player player) {
        drops.drop(npc, player, itemId, 1 + ClockBridge.random().nextInt(most));
    }

    private void hideBloom(Npc bloom) {
        scenes.hide(bloom);
        timers.with(bloom).after(Duration.ofSeconds(1), () -> awaitTheNextChange(bloom));
    }

    private void awaitTheNextChange(Npc bloom) {
        final Duration wait = Duration.ofMinutes(2 + ClockBridge.random().nextInt(3));
        timers.with(bloom).after(wait, () -> change(bloom));
    }

    private void change(Npc bloom) {
        if (bloom.isInvisible()) {
            scenes.show(bloom);
        } else {
            scenes.hide(bloom);
        }
        timers.with(bloom).after(Duration.ofSeconds(5), () -> awaitTheNextChange(bloom));
    }

    private void bloomDied(Kill kill) {
        final int potion = ClockBridge.random().nextBoolean() ? SHIELD_POTION : HEAL_POTION;
        dropUpTo(MOST_POTIONS_OF_BLOOM, potion, kill.npc(), kill.player());
    }

    private void laugh(Sight sight) {
        final Npc gargos = sight.npc();
        final Welcome welcome = welcomes.of(gargos);
        if (welcome.given || !sight.seen().isPlayer()) {
            return;
        }
        welcome.given = true;
        timers.with(gargos, sight.seen())
                .after(Duration.ofSeconds(1), () -> speech.shout(gargos, NpcStringId.OHH_OH_OH));
    }

    private void awaitTheWayBack(ZoneVisit visit) {
        if (!(visit.creature() instanceof Player player)
                || player.isDead()
                || player.isTeleporting()
                || !temple.isInside(player)) {
            return;
        }
        final Stray stray = strays.of(player);
        if ((stray.wayBack != null) && stray.wayBack.isRunning()) {
            return;
        }
        stray.wayBack = timers.with(player);
        stray.wayBack.after(Duration.ofSeconds(1), () -> leadBack(player));
    }

    private void leadBack(Player player) {
        if (temple.isInside(player)) {
            movements.teleport(player, ENTRANCE);
        }
    }
}
