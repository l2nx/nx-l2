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

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.PendingRevivals;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.minigame.view.MatchPhase;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.util.MapUtil;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/** One match of {@link ArenaEvents}, from the sign-up to the way home. A cancelled one leaves nothing behind for the next. */
@RequiredArgsConstructor
public final class ArenaMatch {
    private static final ComponentKey<Listed> LISTED = ComponentKey.of(Listed.class);

    private static final Location IN_GIRAN = new Location(83425, 148585, -3406, 32938);
    private static final int BESIDE_A_PLACE = 50;

    private static final int LEAST_PLAYERS = 4;
    private static final int LAST_CALLS = 5;

    private static final Duration UNTIL_THE_DEAD_GET_UP = Duration.ofSeconds(10);
    private static final Duration IDLE_UNTIL_THE_WARNING = Duration.ofMinutes(1);
    private static final Duration IDLE_UNTIL_THE_END = Duration.ofMinutes(2);
    private static final Duration UNTIL_THE_LAST_SCORES = Duration.ofMillis(3500);
    private static final Duration UNTIL_THE_WAY_HOME = Duration.ofSeconds(7);

    private final ArenaRules rules;
    private final ArenaGame game;
    private final Death death;
    private final Movements movements;
    private final Reflections reflections;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;
    private final Runnable ended;

    private final Life life = Lives.begin();
    /** In the order of the sign-up. */
    private final Map<Player, Entrant> entrants = new LinkedHashMap<>();

    private Phase phase = Phase.SIGN_UP;
    private TimerScope course;
    /** To the beginning or the end of the fight, with its numbers. */
    private TimerScope countdown;

    private Npc manager;
    private InstanceWorld arena;
    private boolean held;

    private enum Phase {
        SIGN_UP,
        WAIT,
        FIGHT,
        OVER
    }

    private record Listed(ArenaMatch match) {}

    @RequiredArgsConstructor
    private static final class Entrant {
        private final TimerScope idle;
        private final TimerScope rising;
        private int kills;
    }

    /** @return the match whose list the player is on, {@code null} for none */
    static ArenaMatch of(Player player) {
        final Listed listed = LISTED.get(player);
        return listed == null ? null : listed.match();
    }

    /** In the order of the sign-up. */
    public Set<Player> players() {
        return Collections.unmodifiableSet(entrants.keySet());
    }

    boolean isInTheArena() {
        return phase != Phase.SIGN_UP;
    }

    public void tell(ViewEvent event) {
        arena.tell(event);
    }

    private static ScreenTextShown.ScreenTextShownBuilder onScreen(TextKey key, int seconds) {
        return ScreenTextShown.builder(key, Duration.ofSeconds(seconds)).fade(true);
    }

    void openTheSignUp() {
        course = timers.with(life);
        countdown = timers.with(life);
        manager = spawns.spawn(rules.manager(), IN_GIRAN);
        callForPlayers(rules.signUp().toMinutes());
        announce(ScriptText.EVENT_REGISTER_IN_GIRAN);
        for (long left = Math.min(LAST_CALLS, rules.signUp().toMinutes() - 1); left > 0; left--) {
            final long minutes = left;
            course.after(rules.signUp().minusMinutes(minutes), () -> callForPlayers(minutes));
        }
        course.after(rules.signUp(), this::enterTheArena);
    }

    private void callForPlayers(long minutesLeft) {
        speech.announce(ServerLineShown.announcing(ScriptText.EVENT_REGISTRATION_OPEN)
                .text(rules.name())
                .number((int) minutesLeft)
                .build());
    }

    private void announce(ScriptText line) {
        speech.announce(ServerLineShown.announcing(line).text(rules.name()).build());
    }

    void putOnTheList(Player player) {
        entrants.put(player, new Entrant(timers.with(life), timers.with(life)));
        LISTED.attach(player, new Listed(this));
        EventPlayers.register(player);
    }

    void strikeOffTheList(Player player) {
        forget(player);
        EventPlayers.unregister(player);
    }

    private void forget(Player player) {
        final Entrant entrant = entrants.remove(player);
        entrant.idle.cancelAll();
        entrant.rising.cancelAll();
        LISTED.detach(player);
    }

    private void enterTheArena() {
        spawns.despawn(manager);
        List.copyOf(entrants.keySet()).stream()
                .filter(player -> player.isOnlineInt() != 1)
                .forEach(this::strikeOffTheList);
        if (entrants.size() < LEAST_PLAYERS) {
            announce(ScriptText.EVENT_LACKS_PARTICIPANTS);
            List.copyOf(entrants.keySet()).forEach(this::strikeOffTheList);
            end();
            return;
        }
        phase = Phase.WAIT;
        countDown(rules.gathering(), 5, this::beginTheFight);
        arena = reflections.open(rules.reflection());
        arena.getDoors().forEach(Doors::close);
        final List<Player> drawn = new ArrayList<>(entrants.keySet());
        Collections.shuffle(drawn, ClockBridge.random());
        drawn.forEach(this::takeOn);
        holdEverybody();
        drawn.forEach(player -> course.inTurn(() -> arrive(player)));
        course.inTurn(() -> tell(scores(MatchPhase.BEGINS)));
    }

    private void takeOn(Player player) {
        EventPlayers.enterSolo(player);
        EventPlayers.raiseBy(player, () -> raise(player));
        arena.addAllowed(player);
        player.leaveParty();
    }

    private void arrive(Player player) {
        if (entrants.containsKey(player)) {
            bring(player);
        }
    }

    private void bring(Player player) {
        final Location place = rules.places().get(Team.NONE).get();
        movements.teleportNear(
                player,
                new Location(place.getX(), place.getY(), place.getZ(), place.getHeading(), arena.getInstanceId()),
                BESIDE_A_PLACE);
    }

    private void countDown(Duration time, int numbers, Runnable then) {
        countdown.after(time, then);
        for (int left = numbers; left > 0; left--) {
            final String number = String.valueOf(left);
            countdown.after(
                    time.minusSeconds(left),
                    () -> tell(ScreenLineShown.of(number, Duration.ofSeconds(4)).fading()));
        }
    }

    private void beginTheFight() {
        phase = Phase.FIGHT;
        countDown(rules.fight(), 10, this::endTheFight);
        releaseEverybody();
        tell(onScreen(rules.beginning(), 5).effect(true).build());
        game.begun(this);
    }

    private MatchScoresShown scores(MatchPhase shown) {
        final Map<Player, Integer> kills = new LinkedHashMap<>();
        entrants.forEach((player, entrant) -> kills.put(player, entrant.kills));
        return MatchScoresShown.of(shown, MapUtil.sortByValue(kills, true));
    }

    private void holdEverybody() {
        held = true;
        forEachWithTheirSummon(playable -> {
            movements.hold(playable);
            death.protect(playable);
        });
    }

    private void releaseEverybody() {
        if (held) {
            held = false;
            forEachWithTheirSummon(playable -> {
                movements.release(playable);
                death.unprotect(playable);
            });
        }
    }

    private void forEachWithTheirSummon(Consumer<Playable> action) {
        for (Player player : entrants.keySet()) {
            action.accept(player);
            final Summon summon = player.getSummon();
            if (summon != null) {
                action.accept(summon);
            }
        }
    }

    /** @param by whoever or whatever has caused the death, {@code null} for nobody */
    void died(Player dead, Creature by) {
        final Player striker = by == null ? null : by.controller();
        final Player killer = entrants.containsKey(striker) ? striker : null;
        if (killer != null) {
            entrants.get(killer).kills++;
            tell(scores(MatchPhase.GOES_ON));
        }
        game.died(this, dead, killer);
        final TimerScope rising = entrants.get(dead).rising;
        // Who dies again within them gets up with the first ones.
        if (!rising.isRunning()) {
            rising.after(UNTIL_THE_DEAD_GET_UP, () -> raise(dead));
        }
    }

    private void raise(Player player) {
        if (!player.isDead()) {
            return;
        }
        PendingRevivals.begin(player);
        bring(player);
        watch(player);
    }

    /** Who does nothing from now on is asked to go on, and put out later. */
    private void watch(Player player) {
        final TimerScope idle = entrants.get(player).idle;
        idle.cancelAll();
        idle.after(IDLE_UNTIL_THE_WARNING.plus(rules.gathering()), () -> {
            if (isInside(player)) {
                player.tell(onScreen(ScriptText.EVENT_YOU_ARE_INACTIVE, 10).build());
            }
        });
        idle.after(IDLE_UNTIL_THE_END.plus(rules.gathering()), () -> {
            if (isInside(player)) {
                putOut(player);
            }
        });
    }

    private boolean isInside(Player player) {
        return player.getInstanceId() == arena.getInstanceId();
    }

    private void putOut(Player player) {
        game.leaving(this, player, true);
        forget(player);
        EventPlayers.leave(player);
        arena.ejectPlayer(player);
        player.tell(ScriptText.EVENT_KICKED_INACTIVE);
        player.tell(scores(MatchPhase.OVER));
        tell(onScreen(ScriptText.EVENT_INACTIVE_PLAYER_OUT, 7)
                .player(player.getName())
                .effect(true)
                .build());
    }

    void leavesTheGame(Player player) {
        if (isInTheArena()) {
            game.leaving(this, player, false);
        }
        forget(player);
    }

    private void endTheFight() {
        phase = Phase.OVER;
        course.after(UNTIL_THE_LAST_SCORES, this::showTheLastScores);
        course.after(UNTIL_THE_WAY_HOME, this::sendEverybodyHome);
        entrants.values().forEach(entrant -> {
            entrant.idle.cancelAll();
            entrant.rising.cancelAll();
        });
        game.over(this);
        holdEverybody();
        entrants.keySet().stream().filter(Player::isDead).forEach(Player::doRevive);
        rewardTheBest();
    }

    /** Of equals who has signed up first. */
    private void rewardTheBest() {
        entrants.entrySet().stream()
                .reduce((first, second) -> second.getValue().kills > first.getValue().kills ? second : first)
                .ifPresent(best ->
                        Items.grant(ItemProcessType.REWARD, best.getKey(), Inventory.ADENA_ID, rules.prize(), null));
    }

    private void showTheLastScores() {
        tell(scores(MatchPhase.OVER));
    }

    private void sendEverybodyHome() {
        final List<Player> home = List.copyOf(entrants.keySet());
        letEverybodyGo();
        home.forEach(Player::leaveParty);
        closeTheArena();
        home.forEach(arena::ejectPlayer);
        end();
    }

    private void letEverybodyGo() {
        releaseEverybody();
        for (Player player : List.copyOf(entrants.keySet())) {
            forget(player);
            EventPlayers.leave(player);
        }
    }

    /** Whoever is still inside is put out with it. */
    private void closeTheArena() {
        arena.closeIn(Duration.ofMinutes(1));
    }

    void cancel() {
        spawns.despawn(manager);
        if (isInTheArena()) {
            game.over(this);
            entrants.keySet().forEach(player -> player.tell(scores(MatchPhase.OVER)));
            closeTheArena();
        }
        letEverybodyGo();
        announce(ScriptText.EVENT_CANCELED);
        end();
    }

    private void end() {
        Lives.end(life);
        ended.run();
    }
}
