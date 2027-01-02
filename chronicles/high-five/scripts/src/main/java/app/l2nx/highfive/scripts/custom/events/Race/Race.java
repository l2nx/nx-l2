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
package app.l2nx.highfive.scripts.custom.events.Race;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.event.EventStarts;
import app.l2nx.highfive.event.StartableEvent;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.movement.TeleportStarted;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.math.NumberUtils;

/**
 * On foot and in the shape of a frog from Floran to a place nobody knows before. The first one wins.
 * @author Gnacik
 */
@RequiredArgsConstructor
public final class Race implements Script, StartableEvent {
    private static final int START = 900103;
    private static final int FINISH = 900104;
    private static final Duration SIGN_UP = Duration.ofMinutes(5);
    private static final Duration LONGEST_RACE = Duration.ofMinutes(10);
    private static final Location PLACE_OF_START = new Location(18429, 145861, -3090, 35000);
    private static final int NEAR_START = 500;

    private static final int FROG = 6201;
    /** What makes faster and is of no kind by which it could be found. */
    private static final List<SkillHolder> SONG_OF_WIND_AND_TOTEM =
            List.of(new SkillHolder(268, 1), new SkillHolder(298, 1));

    // Item and how many of it.
    // @formatter:off
    private static final int[][] PRIZES = {
        {6622, 2}, // Giant's Codex
        {9625, 2}, // Giant's Codex - Oblivion
        {9626, 2}, // Giant's Codex - Discipline
        {9627, 2}, // Giant's Codex - Mastery
        {9546, 5}, // Stones of the six attributes
        {9547, 5},
        {9548, 5},
        {9549, 5},
        {9550, 5},
        {9551, 5},
        {9574, 3}, // Mid-Grade Life Stone: level 80
        {9575, 2}, // High-Grade Life Stone: level 80
        {9576, 1} // Top-Grade Life Stone: level 80
    };
    // @formatter:on

    private static final String CHOOSE_THE_SHAPE = "skill";
    private static final String TO_THE_START = "tele0";
    private static final String TO_THE_FINISH = "tele";

    private final Casting casting;
    private final EventStarts starts;
    private final Movements movements;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final Life world = Lives.begin();
    private final ScriptState<Course> courses = ScriptState.of(Course.class, this::noRace);
    private final ScriptState<Entry> entries = ScriptState.of(Entry.class, Entry::new);

    /** The shape and the finish outlive a race, all others begin anew with the next one. */
    @RequiredArgsConstructor
    private static final class Course {
        private final TimerScope timers;
        private final List<Integer> npcs = new ArrayList<>();
        private final Set<Integer> list = new LinkedHashSet<>();
        /** Sent off, and not yet back at the start. Who leaves the game and comes back during the race goes on. */
        private final Set<Integer> onTheWay = new LinkedHashSet<>();

        private int shape = FROG;
        /** {@code null} before the first race. */
        private Finish finish;

        private int number;
        private boolean underway;
    }

    /** What a player has signed up for. It ends with their stay in the game: who leaves before the start is on no list. */
    private static final class Entry {
        /** The number of the race, 0 for none. */
        private int race;
    }

    @RequiredArgsConstructor
    private enum Finish {
        CATACOMB(ScriptText.RACE_FINISH_AT_CATACOMB, new Location(39177, 144345, -3650)),
        BRIDGE(ScriptText.RACE_FINISH_AT_BRIDGE, new Location(22294, 155892, -2950)),
        VILLAGE(ScriptText.RACE_FINISH_AT_VILLAGE, new Location(16537, 169937, -3500)),
        FORT(ScriptText.RACE_FINISH_AT_FORT, new Location(7644, 150898, -2890));

        private final ScriptText line;
        private final Location place;

        private void mark(Player player) {
            Radar.mark(player, place.getX(), place.getY(), place.getZ());
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        if (!starts.define(on, this)) {
            return;
        }
        on.npc(START)
                .firstTalk(this::welcome)
                .link("signup", this::signUp)
                .link("quit", this::quit)
                .link("transform", this::transformAgain)
                .link("untransform", click -> casting.endTransformation(click.player()))
                .link("showfinish", click -> course().finish.mark(click.player()));
        on.npc(FINISH)
                .firstTalk(talk -> talk.open(isOnTheList(talk.player()) ? "900104-1.htm" : "900104-0.htm"))
                .link("finish", this::arrive);
        on.happened(TeleportStarted.class, this::carriedOff);
    }

    private Course noRace() {
        return new Course(timers.with(world));
    }

    private Course course() {
        return courses.of(world);
    }

    private boolean isOnTheList(Player player) {
        final Course course = course();
        return (entries.of(player).race == course.number)
                || (course.underway && course.onTheWay.contains(player.getObjectId()));
    }

    /** @return {@code null} for who is not on the list any more, also when they have come back into the game */
    private Player racer(int handle) {
        final Player player = World.getPlayer(handle);
        return (player != null) && isOnTheList(player) ? player : null;
    }

    private List<Player> racers() {
        return course().list.stream().map(this::racer).filter(Objects::nonNull).toList();
    }

    @Override
    public boolean isRunning() {
        return course().timers.isRunning();
    }

    @Override
    public void begin() {
        final Course course = course();
        course.number++;
        course.underway = false;
        course.list.clear();
        course.npcs.add(spawns.spawn(START, PLACE_OF_START).getObjectId());
        speech.announce(ServerLineShown.announcing(ScriptText.RACE_REGISTRATION)
                .number((int) SIGN_UP.toMinutes())
                .build());
        course.timers.after(SIGN_UP, this::startTheRace);
    }

    private void startTheRace() {
        final Course course = course();
        if (racers().isEmpty()) {
            announce(ScriptText.EVENT_LACKS_PARTICIPANTS);
            cancel();
            return;
        }
        course.underway = true;
        speech.announce(ServerLineShown.announcement(ScriptText.RACE_STARTED));
        course.finish = Finish.values()[ClockBridge.random().nextInt(Finish.values().length)];
        course.npcs.add(spawns.spawn(FINISH, course.finish.place).getObjectId());
        for (int handle : List.copyOf(course.list)) {
            course.timers.inTurn(() -> sendOff(handle));
        }
        course.timers.after(LONGEST_RACE, this::nobodyWins);
    }

    private void sendOff(int handle) {
        final Player player = racer(handle);
        if (player == null) {
            return;
        }
        final Finish finish = course().finish;
        if (player.isInsideRadius2D(PLACE_OF_START, NEAR_START)) {
            tell(player, finish.line);
            transform(player);
            finish.mark(player);
            course().onTheWay.add(handle);
        } else {
            tell(player, ScriptText.RACE_TOO_FAR);
            leaveTheList(player);
        }
    }

    private void tell(Player player, ScriptText line) {
        final Npc manager = spawns.find(START);
        if (manager != null) {
            player.tell(ServerLineShown.saying(ChatType.BATTLEFIELD, manager.getName(), line)
                    .build());
        }
    }

    private void welcome(Talk talk) {
        final boolean listed = isOnTheList(talk.player());
        if (course().underway) {
            talk.open(listed ? "900103-started-1.htm" : "900103-started-0.htm");
        } else {
            talk.open(listed ? "900103-1.htm" : "900103-0.htm");
        }
    }

    private void signUp(Click click) {
        final Player player = click.player();
        if (isOnTheList(player)) {
            click.open("900103-onlist.htm");
            return;
        }
        final Course course = course();
        if (course.underway) {
            click.open("900103-started-0.htm");
            return;
        }
        entries.of(player).race = course.number;
        course.list.add(player.getObjectId());
        click.open("900103-signup.htm");
    }

    private void quit(Click click) {
        casting.endTransformation(click.player());
        leaveTheList(click.player());
        click.open("900103-quit.htm");
    }

    /** A racer runs the way: who is taken elsewhere is out of the race. */
    private void carriedOff(TeleportStarted teleport) {
        if ((teleport.creature() instanceof Player player) && course().onTheWay.contains(player.getObjectId())) {
            casting.endTransformation(player);
            leaveTheList(player);
            // The race may have ended while they still wait to be brought back.
            if (course().underway) {
                tell(player, ScriptText.RACE_LEFT_THE_WAY);
            }
        }
    }

    private void leaveTheList(Player player) {
        entries.of(player).race = 0;
        course().list.remove(player.getObjectId());
        course().onTheWay.remove(player.getObjectId());
    }

    private void transformAgain(Click click) {
        if (course().underway && isOnTheList(click.player())) {
            transform(click.player());
        } else {
            click.open("900103-started-0.htm");
        }
    }

    private void transform(Player player) {
        if (Shapes.isTransformed(player) || Shapes.isInStance(player)) {
            casting.endTransformation(player);
        }
        if (Seats.isSitting(player)) {
            Postures.standUp(player);
        }
        casting.endKind(player, AbnormalType.SPEED_UP);
        SONG_OF_WIND_AND_TOTEM.forEach(skill -> casting.end(player, skill));
        casting.strike(player, player, new SkillHolder(course().shape, 1), LONGEST_RACE);
    }

    private void arrive(Click click) {
        final Player player = click.player();
        if (!isOnTheList(player)) {
            click.open("900104-0.htm");
            return;
        }
        if (casting.levelOn(player, course().shape) == 0) {
            click.open("900104-notrans.htm");
            return;
        }
        final int[] prize = PRIZES[ClockBridge.random().nextInt(PRIZES.length)];
        Items.grant(ItemProcessType.REWARD, player, prize[0], prize[1], click.npc());
        speech.announce(ServerLineShown.announcing(ScriptText.RACE_WINNER)
                .player(player.getName())
                .build());
        cancel();
        click.open("900104-winner.htm");
    }

    private void nobodyWins() {
        speech.announce(ServerLineShown.announcement(ScriptText.RACE_NOBODY_WINS));
        cancel();
    }

    @Override
    public void cancel() {
        final Course course = course();
        course.timers.cancelAll();
        course.underway = false;
        final TimerScope way = timers.with(world);
        for (int handle : List.copyOf(course.onTheWay)) {
            way.inTurn(() -> bringBack(handle));
        }
        course.npcs.forEach(this::takeAway);
        course.npcs.clear();
        announce(ScriptText.EVENT_OVER);
    }

    /** Who is still on the way. Nobody is taken out of a fight. */
    private void bringBack(int handle) {
        final Player player = course().onTheWay.remove(handle) ? World.getPlayer(handle) : null;
        if (player == null) {
            return;
        }
        casting.endTransformation(player);
        if (!player.isInCombat()) {
            movements.teleportNear(player, inTheReflectionOf(player, PLACE_OF_START));
        }
    }

    private static Location inTheReflectionOf(Player player, Location place) {
        return new Location(place.getX(), place.getY(), place.getZ(), 0, player.getInstanceId());
    }

    /** The handle may belong to somebody else once its NPC is gone. */
    private void takeAway(int handle) {
        if ((World.findObject(handle) instanceof Npc npc) && ((npc.getId() == START) || (npc.getId() == FINISH))) {
            spawns.despawn(npc);
        }
    }

    private void announce(ScriptText line) {
        speech.announce(
                ServerLineShown.announcing(line).text(ScriptText.NAME_OF_RACE).build());
    }

    @Override
    public String obey(Player gameMaster, String order) {
        if (order != null) {
            follow(gameMaster, order);
        }
        return "admin_menu.htm";
    }

    private void follow(Player gameMaster, String order) {
        if (order.startsWith(CHOOSE_THE_SHAPE)) {
            chooseTheShape(gameMaster, NumberUtils.toInt(order.substring(CHOOSE_THE_SHAPE.length())));
        } else if (order.startsWith(TO_THE_FINISH)) {
            final Finish finish = course().finish;
            final boolean toTheStart = order.equals(TO_THE_START) || (finish == null);
            movements.teleport(gameMaster, inTheReflectionOf(gameMaster, toTheStart ? PLACE_OF_START : finish.place));
        }
    }

    private void chooseTheShape(Player gameMaster, int number) {
        if (course().underway) {
            gameMaster.tell(ScriptText.RACE_ALREADY_STARTED);
            return;
        }
        final Skill skill = new SkillHolder(number, 1).getSkill();
        if (skill == null) {
            gameMaster.tell(ScriptText.RACE_SKILL_ERROR);
            return;
        }
        course().shape = number;
        gameMaster.tell(ServerTextShown.builder(ScriptText.RACE_SKILL_CHOSEN)
                .skill(skill.getId(), skill.getLevel())
                .build());
    }
}
