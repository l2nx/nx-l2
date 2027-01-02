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

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.event.EventStarts;
import app.l2nx.highfive.event.StartableEvent;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.script.ZoneVisit;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.CreatureDied;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * The course the games in the Coliseum have in common, from the sign-up at a manager in Giran to the way home. Each of them says in
 * {@link ArenaRules} what is different, and does in {@link ArenaGame} what only it has.
 *
 * @author Mobius, NasSeKa
 */
@Component
@RequiredArgsConstructor
public class ArenaEvents implements PlayerLifecycle {
    private static final int BASE_OF_BLUE = 200141;
    private static final int BASE_OF_RED = 200142;

    private final Casting casting;
    private final Death death;
    private final EventStarts starts;
    private final Movements movements;
    private final Reflections reflections;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    /** @return {@code false} when the server runs without the custom NPCs, and then the script registers nothing else */
    public boolean define(ScriptRegistration on, ArenaRules rules, ArenaGame game) {
        final Arena arena = new Arena(rules, game);
        final boolean isPlayed = starts.define(on, arena);
        if (isPlayed) {
            arena.register(on);
        }
        return isPlayed;
    }

    /** @return the match the player is in the arena for, {@code null} for none and for who has only signed up */
    public ArenaMatch matchOf(Player player) {
        final ArenaMatch match = ArenaMatch.of(player);
        return (match != null) && match.isInTheArena() ? match : null;
    }

    @EventListener
    void on(CreatureDied death) {
        if (death.creature() instanceof Player dead) {
            final ArenaMatch match = matchOf(dead);
            if (match != null) {
                match.died(dead, death.killer());
            }
        }
    }

    @Override
    public void leaving(Player player) {
        final ArenaMatch match = ArenaMatch.of(player);
        if (match != null) {
            match.leavesTheGame(player);
        }
    }

    private static int mostFromOneAddress() {
        return GameSettings.PLAYERS_PER_ADDRESS.get().event();
    }

    /** Of one game. */
    @RequiredArgsConstructor
    private final class Arena implements StartableEvent {
        private final ArenaRules rules;
        private final ArenaGame game;
        /** {@code null} while none is played. */
        private ArenaMatch match;

        private void register(ScriptRegistration on) {
            // The managers in the bases stay a while after the match.
            on.npcWhen(_ -> match != null, rules.manager())
                    .firstTalk(this::welcome)
                    .link("Participate", this::participate)
                    .link("CancelParticipation", this::cancelParticipation)
                    .link("BuffHeal", this::buffAndHeal);
            if (rules.hasSides()) {
                on.zone(BASE_OF_BLUE, BASE_OF_RED).enter(this::entersABase).exit(this::leavesABase);
            }
        }

        @Override
        public boolean isRunning() {
            return match != null;
        }

        @Override
        public void begin() {
            if (mostFromOneAddress() > 0) {
                AntiFeedManager.getInstance().registerEvent(rules.manager());
                AntiFeedManager.getInstance().clear(rules.manager());
            }
            match = new ArenaMatch(
                    rules, casting, game, death, movements, reflections, spawns, speech, timers, () -> match = null);
            match.openTheSignUp();
        }

        @Override
        public void cancel() {
            match.cancel();
        }

        private void welcome(Talk talk) {
            final boolean isListed = match.players().contains(talk.player());
            if (!talk.npc().isInInstance()) {
                talk.open(
                        isListed ? "manager-cancel.html" : "manager-register.html",
                        Map.of("player_numbers", String.valueOf(match.players().size())));
            } else if (isListed) {
                talk.open("manager-buffheal.html");
            }
        }

        private void participate(Click click) {
            final Player player = click.player();
            if (!EventEntry.canRegister(player, match.players(), rules.lowestLevel())) {
                click.open("registration-failed.html");
            } else if (!takesAPlaceOfTheAddress(player)) {
                click.open("registration-ip.html");
            } else {
                match.putOnTheList(player);
                click.open("registration-success.html");
            }
        }

        /** Each game counts for itself, by the number of its manager. */
        private boolean takesAPlaceOfTheAddress(Player player) {
            final int most = mostFromOneAddress();
            return (most == 0) || AntiFeedManager.getInstance().tryAddPlayer(rules.manager(), player, most);
        }

        /** The page stays open in the client, also for a player who has signed up for another event since. */
        private void cancelParticipation(Click click) {
            final Player player = click.player();
            if (match.isInTheArena() || !match.players().contains(player)) {
                return;
            }
            if (mostFromOneAddress() > 0) {
                AntiFeedManager.getInstance().removePlayer(rules.manager(), player);
            }
            match.strikeOffTheList(player);
            click.open("registration-canceled.html");
        }

        private void buffAndHeal(Click click) {
            if (!EventBuffs.buffHeal(click.npc(), click.player())) {
                click.open("manager-combat.html");
            }
        }

        private void entersABase(ZoneVisit visit) {
            if ((visit.creature() instanceof Playable playable) && isOfThisMatch(playable.controller())) {
                match.entersABase(playable, visit.zoneId() == BASE_OF_BLUE ? Team.BLUE : Team.RED);
            }
        }

        private void leavesABase(ZoneVisit visit) {
            if ((visit.creature() instanceof Player player) && isOfThisMatch(player)) {
                match.leavesABase(player);
            }
        }

        private boolean isOfThisMatch(Player player) {
            final ArenaMatch match = matchOf(player);
            return (match != null) && (match == this.match);
        }
    }
}
