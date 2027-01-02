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
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.chat.view.TimerShown;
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
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.minigame.view.MatchPhase;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.util.MapUtil;
import app.l2nx.highfive.world.casting.Casting;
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
    private static final Location IN_THE_BASE_OF_BLUE = new Location(147450, 46913, -3400, 49000);
    private static final Location IN_THE_BASE_OF_RED = new Location(151545, 46528, -3400, 16000);
    private static final int DOOR_OF_BLUE = 24190002;
    private static final int DOOR_OF_RED = 24190003;
    private static final int BESIDE_A_PLACE = 50;

    private static final int LEAST_PLAYERS = 4;
    private static final int MOST_OF_A_PARTY = 7;
    private static final int LAST_CALLS = 5;

    private static final Duration UNTIL_THE_DEAD_GET_UP = Duration.ofSeconds(10);
    private static final Duration IDLE_UNTIL_THE_WARNING = Duration.ofMinutes(1);
    private static final Duration IDLE_UNTIL_THE_END = Duration.ofMinutes(2);
    /** The fight somebody has died in counts as one for 15 seconds more. */
    private static final Duration UNTIL_THE_FIRST_LOOK = Duration.ofSeconds(20);

    private static final Duration BETWEEN_TWO_LOOKS = Duration.ofSeconds(5);
    private static final Duration AFTER_A_TEAM_GIVES_UP = Duration.ofSeconds(10);
    private static final Duration UNTIL_THE_LAST_SCORES = Duration.ofMillis(3500);
    private static final Duration UNTIL_THE_WAY_HOME = Duration.ofSeconds(7);
    private static final Duration UNTIL_THE_ARENA_CLOSES = Duration.ofMinutes(1);

    private static final SkillHolder GHOST_WALKING = new SkillHolder(100000, 1);
    private static final int GESTURE_OF_VICTORY = 3;
    private static final int GESTURE_OF_A_TIE = 13;

    private final ArenaRules rules;
    private final Casting casting;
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
    private int pointsOfBlue;
    private int pointsOfRed;
    private boolean givenUp;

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
        private Team side = Team.NONE;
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

    /** @return {@link Team#NONE} in a game without sides, and for who is not of this match */
    public Team sideOf(Player player) {
        final Entrant entrant = entrants.get(player);
        return entrant == null ? Team.NONE : entrant.side;
    }

    private List<Player> playersOf(Team side) {
        return entrants.keySet().stream()
                .filter(player -> sideOf(player) == side)
                .toList();
    }

    public static Team enemyOf(Team side) {
        return side == Team.BLUE ? Team.RED : Team.BLUE;
    }

    boolean isInTheArena() {
        return phase != Phase.SIGN_UP;
    }

    public void tell(ViewEvent event) {
        arena.tell(event);
    }

    public void tell(Team side, ViewEvent event) {
        Replication.tell(playersOf(side), event);
    }

    public static ScreenTextShown.ScreenTextShownBuilder onScreen(TextKey key, int seconds) {
        return ScreenTextShown.builder(key, Duration.ofSeconds(seconds)).fade(true);
    }

    /** Runs as long as the match lasts. */
    public void after(Duration delay, Runnable code) {
        course.after(delay, code);
    }

    /** In the arena of this match. */
    public Npc spawn(int npcId, Location place) {
        return spawns.spawn(npcId, place, arena.getInstanceId());
    }

    public void despawn(int... npcIds) {
        arena.getNpcs(npcIds).forEach(spawns::despawn);
    }

    /** One more for the side, and everybody reads how both stand. */
    public void addPoint(Team side) {
        if (side == Team.BLUE) {
            pointsOfBlue++;
        } else {
            pointsOfRed++;
        }
        tell(ScreenTextShown.builder(ScriptText.TEAM_SCORE, Duration.ofSeconds(15))
                .number(pointsOfBlue)
                .number(pointsOfRed)
                .position(ScreenLineShown.Position.BOTTOM_RIGHT)
                .fade(true)
                .build());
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
        if (rules.hasSides()) {
            drawTheSides(drawn);
        }
        drawn.forEach(this::takeOn);
        if (rules.hasSides()) {
            formParties(drawn, Team.BLUE);
            formParties(drawn, Team.RED);
            bringAManager(IN_THE_BASE_OF_BLUE);
            bringAManager(IN_THE_BASE_OF_RED);
        } else {
            holdEverybody();
        }
        drawn.forEach(player -> course.inTurn(() -> arrive(player)));
        course.inTurn(() -> tell(scores(MatchPhase.BEGINS)));
    }

    /** They take turns, and chance decides which side gets one more. */
    private void drawTheSides(List<Player> drawn) {
        Team side = ClockBridge.random().nextBoolean() ? Team.BLUE : Team.RED;
        for (Player player : drawn) {
            entrants.get(player).side = side;
            side = enemyOf(side);
        }
    }

    private void takeOn(Player player) {
        if (rules.hasSides()) {
            EventPlayers.enter(player);
        } else {
            EventPlayers.enterSolo(player);
        }
        EventPlayers.raiseBy(player, () -> raise(player));
        arena.addAllowed(player);
        player.leaveParty();
        if (rules.hasSides()) {
            Teams.set(player, sideOf(player));
        }
    }

    /** Of the whole side when it is not more than a party, else of its command channel. */
    private void formParties(List<Player> drawn, Team side) {
        final List<Player> team =
                drawn.stream().filter(player -> sideOf(player) == side).toList();
        CommandChannel channel = null;
        for (int from = 0; from < team.size(); from += MOST_OF_A_PARTY) {
            final List<Player> members = team.subList(from, Math.min(from + MOST_OF_A_PARTY, team.size()));
            final Player leader = members.getFirst();
            final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
            members.forEach(member -> member.joinParty(party));
            if (channel != null) {
                channel.addParty(party);
            } else if (team.size() > MOST_OF_A_PARTY) {
                channel = new CommandChannel(leader);
            }
        }
    }

    private void bringAManager(Location place) {
        final Npc helper = spawn(rules.manager(), place);
        course.after(rules.gathering().plus(rules.fight()), () -> spawns.despawn(helper));
    }

    private void arrive(Player player) {
        if (entrants.containsKey(player)) {
            bring(player, sideOf(player));
        }
    }

    private void bring(Playable playable, Team side) {
        final Location place = rules.places().get(side).get();
        movements.teleportNear(
                playable,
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
        if (rules.hasSides()) {
            arena.openDoor(DOOR_OF_BLUE);
            arena.openDoor(DOOR_OF_RED);
            entrants.keySet()
                    .forEach(player -> showTheClock(player, (int) rules.fight().toSeconds(), 10));
        } else {
            entrants.keySet().forEach(this::release);
        }
        tell(onScreen(rules.beginning(), 5).effect(true).build());
        game.begun(this);
    }

    private static void showTheClock(Player player, int from, int to) {
        player.tell(TimerShown.down(player, from, to, NpcStringId.TIME_REMAINING));
    }

    private static void takeTheClockAway(Player player) {
        showTheClock(player, 0, 0);
    }

    private MatchScoresShown scores(MatchPhase shown) {
        final Map<Player, Integer> kills = new LinkedHashMap<>();
        entrants.forEach((player, entrant) -> kills.put(player, entrant.kills));
        return MatchScoresShown.of(shown, MapUtil.sortByValue(kills, true));
    }

    private void holdEverybody() {
        entrants.keySet()
                .forEach(player -> withTheirSummon(player, playable -> {
                    movements.hold(playable);
                    death.protect(playable);
                }));
    }

    private void release(Player player) {
        withTheirSummon(player, playable -> {
            movements.release(playable);
            death.unprotect(playable);
        });
    }

    private static void withTheirSummon(Player player, Consumer<Playable> action) {
        action.accept(player);
        final Summon summon = player.getSummon();
        if (summon != null) {
            action.accept(summon);
        }
    }

    /** @param by whoever or whatever has caused the death, {@code null} for nobody */
    void died(Player dead, Creature by) {
        final Player striker = by == null ? null : by.controller();
        final Player killer = (striker != dead) && entrants.containsKey(striker) ? striker : null;
        if ((killer != null) && (!rules.hasSides() || (sideOf(killer) != sideOf(dead)))) {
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
        bring(player, sideOf(player));
        if (rules.hasSides()) {
            casting.strike(player, player, GHOST_WALKING);
        }
        watch(player);
    }

    /** Who does nothing from now on is asked to go on, and put out later. */
    private void watch(Player player) {
        final TimerScope idle = entrants.get(player).idle;
        idle.cancelAll();
        final Duration more = rules.hasSides() && (phase == Phase.FIGHT) ? Duration.ZERO : rules.gathering();
        if (!rules.hasSides()) {
            // No base tells when they go.
            final Location place = player.getLocation();
            idle.every(UNTIL_THE_FIRST_LOOK, BETWEEN_TWO_LOOKS, () -> {
                if (player.isInCombat() || (player.calculateDistance2D(place) > BESIDE_A_PLACE)) {
                    idle.cancelAll();
                }
            });
        }
        idle.after(IDLE_UNTIL_THE_WARNING.plus(more), () -> {
            if (isInside(player)) {
                player.tell(onScreen(ScriptText.EVENT_YOU_ARE_INACTIVE, 10).build());
            }
        });
        idle.after(IDLE_UNTIL_THE_END.plus(more), () -> {
            if (isInside(player)) {
                putOut(player);
            }
        });
    }

    private boolean isInside(Playable playable) {
        return playable.getInstanceId() == arena.getInstanceId();
    }

    private void putOut(Player player) {
        game.leaving(this, player, true);
        player.leaveParty();
        letGo(player);
        arena.ejectPlayer(player);
        player.tell(ScriptText.EVENT_KICKED_INACTIVE);
        clearTheScreen(player);
        if (!givesUp()) {
            tell(onScreen(ScriptText.EVENT_INACTIVE_PLAYER_OUT, 7)
                    .player(player.getName())
                    .effect(true)
                    .build());
        }
    }

    private void clearTheScreen(Player player) {
        if (rules.hasSides()) {
            takeTheClockAway(player);
        }
        player.tell(scores(MatchPhase.OVER));
    }

    void leavesTheGame(Player player) {
        if (!isInTheArena()) {
            forget(player);
            return;
        }
        game.leaving(this, player, false);
        forget(player);
        arena.forgetPlayer(player);
        if (rules.hasSides()) {
            takeTheClockAway(player);
        }
        givesUp();
    }

    /** @return whether a side has nobody left by now: the other one has won in ten seconds, and that is told once */
    private boolean givesUp() {
        final boolean isOneEmpty =
                playersOf(Team.BLUE).isEmpty() != playersOf(Team.RED).isEmpty();
        if (!isOneEmpty || givenUp || (phase == Phase.OVER)) {
            return false;
        }
        givenUp = true;
        countdown.cancelAll();
        countdown.after(AFTER_A_TEAM_GIVES_UP, this::endTheFight);
        tell(onScreen(ScriptText.EVENT_ENEMY_GIVES_UP, 7).effect(true).build());
        return true;
    }

    void entersABase(Playable playable, Team base) {
        final Player player = playable.controller();
        final Team side = sideOf(player);
        if (!isInside(playable)) {
            return;
        }
        if (side != base) {
            bring(playable, side);
            player.tell(ScreenTextShown.builder(ScriptText.EVENT_ENEMY_HEADQUARTERS, rules.lineInTheBaseOfTheEnemy())
                    .fade(true)
                    .build());
        } else if (playable == player) {
            watch(player);
        }
    }

    void leavesABase(Player player) {
        entrants.get(player).idle.cancelAll();
        casting.end(player, GHOST_WALKING);
    }

    private void endTheFight() {
        phase = Phase.OVER;
        course.after(UNTIL_THE_LAST_SCORES, this::showTheLastScores);
        course.after(UNTIL_THE_WAY_HOME, this::goHome);
        entrants.values().forEach(entrant -> {
            entrant.idle.cancelAll();
            entrant.rising.cancelAll();
        });
        arena.closeDoor(DOOR_OF_BLUE);
        arena.closeDoor(DOOR_OF_RED);
        game.over(this);
        holdEverybody();
        entrants.keySet().stream().filter(Player::isDead).forEach(Player::doRevive);
        if (rules.hasSides()) {
            rewardTheWinners();
        } else {
            rewardTheBest();
        }
    }

    /** Of equals who has signed up first. */
    private void rewardTheBest() {
        entrants.entrySet().stream()
                .reduce((first, second) -> second.getValue().kills > first.getValue().kills ? second : first)
                .ifPresent(best -> pay(best.getKey()));
    }

    private void rewardTheWinners() {
        final Team winners = winners();
        if (winners == Team.NONE) {
            tell(onScreen(ScriptText.EVENT_TIE, 7).effect(true).build());
            entrants.keySet().forEach(player -> gesture(player, GESTURE_OF_A_TIE));
            return;
        }
        tell(onScreen(lineOf(winners), 7).effect(true).build());
        final Skill firework = CommonSkill.FIREWORK.getSkill();
        for (Player winner : playersOf(winners)) {
            if (isInside(winner)) {
                Replication.emit(
                        winner,
                        SkillAnimationPlayed.of(winner, firework.getId(), firework.getLevel(), firework.getHitTime()));
                gesture(winner, GESTURE_OF_VICTORY);
                pay(winner);
            }
        }
    }

    /** @return {@link Team#NONE} for a tie */
    private Team winners() {
        if (givenUp) {
            return playersOf(Team.BLUE).isEmpty() ? Team.RED : Team.BLUE;
        }
        if (pointsOfBlue == pointsOfRed) {
            return Team.NONE;
        }
        return pointsOfBlue > pointsOfRed ? Team.BLUE : Team.RED;
    }

    private ScriptText lineOf(Team winners) {
        if (givenUp) {
            return winners == Team.BLUE ? ScriptText.EVENT_BLUE_WINS_BY_FORFEIT : ScriptText.EVENT_RED_WINS_BY_FORFEIT;
        }
        return winners == Team.BLUE ? ScriptText.EVENT_BLUE_WINS : ScriptText.EVENT_RED_WINS;
    }

    private void pay(Player winner) {
        Items.grant(ItemProcessType.REWARD, winner, Inventory.ADENA_ID, rules.prize(), null);
    }

    private static void gesture(Player player, int gesture) {
        Replication.emit(player, GestureShown.of(player, gesture));
    }

    private void showTheLastScores() {
        tell(scores(MatchPhase.OVER));
        if (rules.hasSides()) {
            entrants.keySet().forEach(ArenaMatch::takeTheClockAway);
        }
    }

    private void goHome() {
        sendEverybodyHome();
        end();
    }

    /** Out one by one: whoever still waits for their turn stays held and protected until then. */
    private void sendEverybodyHome() {
        entrants.keySet().forEach(Player::leaveParty);
        for (Player player : List.copyOf(entrants.keySet())) {
            letGo(player);
            // No pieces of the course: it ends here.
            MassWork.run(MassWork.Kind.CROWD, player, () -> {
                release(player);
                arena.ejectPlayer(player);
            });
        }
        arena.closeIn(UNTIL_THE_ARENA_CLOSES);
    }

    private void letGo(Player player) {
        forget(player);
        EventPlayers.leave(player);
        Teams.set(player, Team.NONE);
    }

    void cancel() {
        spawns.despawn(manager);
        if (isInTheArena()) {
            game.over(this);
            entrants.keySet().forEach(this::clearTheScreen);
            holdEverybody();
            sendEverybodyHome();
        } else {
            List.copyOf(entrants.keySet()).forEach(this::letGo);
        }
        announce(ScriptText.EVENT_CANCELED);
        end();
    }

    private void end() {
        Lives.end(life);
        ended.run();
    }
}
