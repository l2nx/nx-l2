/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.instances.SSQMonasteryOfSilence;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q10294_SevenSignsToTheMonasteryOfSilence.Q10294_SevenSignsToTheMonasteryOfSilence;
import app.l2nx.highfive.scripts.quests.Q10295_SevenSignsSolinasTomb.Q10295_SevenSignsSolinasTomb;
import app.l2nx.highfive.scripts.quests.Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal.Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import lombok.Builder;

/**
 * @author Adry_85
 */
public final class SSQMonasteryOfSilence implements Script {
    private static final int ELCADIA = 32787;
    private static final int ERIS_EVIL_THOUGHTS = 32792;
    private static final int SOLINAS_EVIL_THOUGHTS = 32793;
    private static final int RELIC_GUARDIAN = 32803;
    private static final int[] RELIC_WATCHERS = {32804, 32805, 32806, 32807};
    private static final int ODD_GLOBE = 32815;
    private static final int DEVICE_TO_THE_EAST = 32817;
    private static final int DEVICE_TO_THE_WEST = 32818;
    private static final int DEVICE_TO_THE_NORTH = 32819;
    private static final int DEVICE_TO_THE_SOUTH = 32820;
    private static final int DEVICE_TO_THE_CASKET_ROOM = 32837;
    private static final int DEVICE_TO_THE_RESTING_PLACE = 32842;
    private static final int TOMB_OF_THE_SAINTESS = 32843;
    private static final int DEVICE_TO_THE_OFFICE = 32844;

    private static final int TRAINEE_OF_REST = 27403;
    private static final int SUPPLICANT_OF_REST = 27404;
    private static final int ETIS_VAN_ETINA = 18949;

    private static final Location ERIS_OFFICE = new Location(120717, -86879, -3424);
    private static final Location BEFORE_ERIS = new Location(120710, -86971, -3392);
    private static final Location EXIT = new Location(115983, -87351, -3397);
    private static final Location CENTRAL_ROOM = new Location(85794, -249788, -8320);
    private static final Location EAST_WATCHERS_ROOM = new Location(88665, -249784, -8320);
    private static final Location WEST_WATCHERS_ROOM = new Location(82531, -249405, -8320);
    private static final Location NORTH_WATCHERS_ROOM = new Location(85792, -252336, -8320);
    private static final Location SOUTH_WATCHERS_ROOM = new Location(85798, -246566, -8320);
    private static final Location SOLINAS_TOMB = new Location(45545, -249423, -6788);
    private static final Location CASKET_ROOM = new Location(56033, -252944, -6792);
    private static final Location SOLINAS_RESTING_PLACE = new Location(55955, -250394, -6792);
    private static final Location SPACE = new Location(76736, -241021, -10780);
    private static final Location ETIS_IN_SPACE = new Location(76625, -240824, -10832);
    private static final Location ELCADIA_WAITS = new Location(115927, -87005, -3392);

    private static final int[] DOORS_OF_THE_ROOMS = {
        21100001, 21100002, 21100003, 21100004, 21100005, 21100006, 21100007, 21100008, 21100009, 21100010, 21100011,
        21100012, 21100013, 21100014, 21100015, 21100016
    };
    private static final int[] DOORS_BEFORE_THE_TOMB = {21100101, 21100102, 21100103, 21100104};
    private static final int DOOR_OF_THE_TOMB = 21100018;

    private static final List<Relic> RELICS = List.of(
            Relic.builder()
                    .link("USE_SCROLL")
                    .device(32838)
                    .item(17228)
                    .guardian(18952)
                    .place(new Location(45399, -253051, -6765, 16584))
                    .build(),
            Relic.builder()
                    .link("USE_SHIELD")
                    .device(32839)
                    .item(17229)
                    .guardian(18953)
                    .place(new Location(48736, -249632, -6768, -32628))
                    .build(),
            Relic.builder()
                    .link("USE_SWORD")
                    .device(32840)
                    .item(17230)
                    .guardian(18954)
                    .place(new Location(45392, -246303, -6768, -16268))
                    .build(),
            Relic.builder()
                    .link("USE_STAFF")
                    .device(32841)
                    .item(17231)
                    .guardian(18955)
                    .place(new Location(42016, -249648, -6764, 0))
                    .build());

    private static final List<TombGuard> TOMB_GUARDS = List.of(
            TombGuard.builder()
                    .guardian(18956)
                    .place(new Location(55498, -252781, -6752, 0))
                    .slave(TRAINEE_OF_REST)
                    .slavePlaces(List.of(
                            new Location(55680, -252832, -6752),
                            new Location(55825, -252792, -6752),
                            new Location(55687, -252718, -6752),
                            new Location(55824, -252679, -6752)))
                    .build(),
            TombGuard.builder()
                    .guardian(18957)
                    .place(new Location(55520, -252160, -6752, 0))
                    .slave(TRAINEE_OF_REST)
                    .slavePlaces(List.of(
                            new Location(55672, -252099, -6751),
                            new Location(55810, -252262, -6752),
                            new Location(55824, -252112, -6752),
                            new Location(55669, -252227, -6752)))
                    .build(),
            TombGuard.builder()
                    .guardian(18958)
                    .place(new Location(56635, -252776, -6752, -32180))
                    .slave(SUPPLICANT_OF_REST)
                    .slavePlaces(List.of(
                            new Location(56480, -252833, -6751),
                            new Location(56481, -252725, -6752),
                            new Location(56368, -252787, -6752),
                            new Location(56368, -252669, -6752)))
                    .build(),
            TombGuard.builder()
                    .guardian(18959)
                    .place(new Location(56672, -252156, -6754, 32252))
                    .slave(SUPPLICANT_OF_REST)
                    .slavePlaces(List.of(
                            new Location(56463, -252225, -6751),
                            new Location(56469, -252108, -6752),
                            new Location(56336, -252168, -6752),
                            new Location(56336, -252288, -6752)))
                    .build());

    private static final List<NpcStringId> OF_THE_BOOKS = List.of(
            NpcStringId.WE_MUST_SEARCH_HIGH_AND_LOW_IN_EVERY_ROOM_FOR_THE_READING_DESK_THAT_CONTAINS_THE_BOOK_WE_SEEK,
            NpcStringId.REMEMBER_THE_CONTENT_OF_THE_BOOKS_THAT_YOU_FOUND_YOU_CAN_T_TAKE_THEM_OUT_WITH_YOU,
            NpcStringId.IT_SEEMS_THAT_YOU_CANNOT_REMEMBER_TO_THE_ROOM_OF_THE_WATCHER_WHO_FOUND_THE_BOOK);
    private static final List<NpcStringId> OF_THE_BARRIER = List.of(
            NpcStringId.THE_GUARDIAN_OF_THE_SEAL_DOESN_T_SEEM_TO_GET_INJURED_AT_ALL_UNTIL_THE_BARRIER_IS_DESTROYED,
            NpcStringId
                    .THE_DEVICE_LOCATED_IN_THE_ROOM_IN_FRONT_OF_THE_GUARDIAN_OF_THE_SEAL_IS_DEFINITELY_THE_BARRIER_THAT_CONTROLS_THE_GUARDIAN_S_POWER,
            NpcStringId.TO_REMOVE_THE_BARRIER_YOU_MUST_FIND_THE_RELICS_THAT_FIT_THE_BARRIER_AND_ACTIVATE_THE_DEVICE);

    private static final int TEMPLATE_ID = 151;
    private static final int GUARDIANS_OF_EACH_KIND = 4;
    private static final Duration UNTIL_THE_DOORS_MOVE = Duration.ofSeconds(1);
    private static final Duration UNTIL_THE_MOVIE = Duration.ofSeconds(2);
    private static final Duration MOVIE_BEFORE_ETIS = Duration.ofSeconds(60);
    private static final Duration MOVIE_AFTER_ETIS = Duration.ofSeconds(63);

    private final Quests quests;
    private final Items items;
    private final Timers timers;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Movements movements;
    private final Speech speech;
    private final Scenes scenes;

    private final ReflectionScope<Run> monastery;

    @Builder(toBuilder = true)
    private record Relic(String link, int device, int item, int guardian, Location place) {}

    @Builder(toBuilder = true)
    private record TombGuard(int guardian, Location place, int slave, List<Location> slavePlaces) {}

    private static final class Run {
        private int deadGuardiansOfTheSeal;
        private boolean guardsOfTheTombCalled;
        private int deadGuardiansOfTheTomb;
        /** {@code null} until the movie before Etis is shown. */
        private TimerScope movieBeforeEtis;
    }

    SSQMonasteryOfSilence(
            Reflections reflections,
            Quests quests,
            Items items,
            Timers timers,
            Spawns spawns,
            NpcAi ai,
            Movements movements,
            Speech speech,
            Scenes scenes) {
        monastery = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        this.quests = quests;
        this.items = items;
        this.timers = timers;
        this.spawns = spawns;
        this.ai = ai;
        this.movements = movements;
        this.speech = speech;
        this.scenes = scenes;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ODD_GLOBE).talk(this::enter);
        registerRooms(on);
        registerWaysToTheTomb(on);
        registerSeal(on);
        registerTomb(on);
        monastery
                .npc(on, ERIS_EVIL_THOUGHTS)
                .link("START_MOVIE_Q10296", this::showTheMovieBeforeEtis)
                .link("TELEPORT_SPACE", click -> goToEtis(click.npc(), click.player()));
        monastery.npc(on, ETIS_VAN_ETINA).kill(this::etisDied);
        monastery.npc(on, ERIS_EVIL_THOUGHTS, ELCADIA).link("EXIT", this::leave);
    }

    private void registerRooms(ScriptRegistration on) {
        monastery
                .npc(on, ERIS_EVIL_THOUGHTS)
                .spawn(eris -> timers.with(eris).after(UNTIL_THE_DOORS_MOVE, () -> openAll(eris, DOORS_OF_THE_ROOMS)))
                .link("TELE2", click -> takeBothToTheMovie(click, CENTRAL_ROOM, Movie.SSQ2_HOLY_BURIAL_GROUND_OPENING));
        registerDevice(on, DEVICE_TO_THE_EAST, "EAST", EAST_WATCHERS_ROOM);
        registerDevice(on, DEVICE_TO_THE_WEST, "WEST", WEST_WATCHERS_ROOM);
        registerDevice(on, DEVICE_TO_THE_NORTH, "NORTH", NORTH_WATCHERS_ROOM);
        registerDevice(on, DEVICE_TO_THE_SOUTH, "SOUTH", SOUTH_WATCHERS_ROOM);
        registerWay(on, "CENTER", CENTRAL_ROOM, RELIC_WATCHERS);
        registerWay(on, "BACK", BEFORE_ERIS, RELIC_GUARDIAN);
    }

    private void registerDevice(ScriptRegistration on, int device, String link, Location room) {
        monastery.npc(on, device).firstTalk(device + ".html");
        registerWay(on, link, room, device);
    }

    private void registerWay(ScriptRegistration on, String link, Location place, int... npcIds) {
        monastery.npc(on, npcIds).link(link, click -> takeBothTo(click.npc(), click.player(), place));
    }

    private void registerWaysToTheTomb(ScriptRegistration on) {
        monastery
                .npc(on, ERIS_EVIL_THOUGHTS)
                .link("ENTER_Q10295", click -> takeBothToTheMovie(click, SOLINAS_TOMB, Movie.SSQ2_SOLINA_TOMB_OPENING));
        registerWay(on, "CASKET_ROOM", CASKET_ROOM, ERIS_EVIL_THOUGHTS, DEVICE_TO_THE_CASKET_ROOM);
        registerWay(
                on,
                "SOLINAS_RESTING_PLACE",
                SOLINAS_RESTING_PLACE,
                ERIS_EVIL_THOUGHTS,
                ELCADIA,
                DEVICE_TO_THE_RESTING_PLACE);
        registerWay(on, "ERIS_OFFICE", ERIS_OFFICE, SOLINAS_EVIL_THOUGHTS, DEVICE_TO_THE_OFFICE);
        registerWay(on, "DIRECTORS_ROOM", ERIS_OFFICE, DEVICE_TO_THE_CASKET_ROOM);
    }

    private void registerSeal(ScriptRegistration on) {
        for (Relic relic : RELICS) {
            monastery.npc(on, relic.device()).link(relic.link(), click -> use(relic, click));
            monastery.npc(on, relic.guardian()).kill(this::guardianOfTheSealDied);
        }
    }

    private void registerTomb(ScriptRegistration on) {
        monastery
                .npc(on, TOMB_OF_THE_SAINTESS)
                .spawn(tomb ->
                        timers.with(tomb).after(UNTIL_THE_DOORS_MOVE, () -> closeAll(tomb, DOORS_BEFORE_THE_TOMB)))
                .link("TOMB_GUARDIAN_SPAWN", this::callTheGuardsOfTheTomb);
        for (TombGuard guard : TOMB_GUARDS) {
            monastery.npc(on, guard.guardian()).kill(this::guardianOfTheTombDied);
        }
    }

    private void enter(Talk talk) {
        final Player player = talk.player();
        monastery.enter(player, ERIS_OFFICE);
        if (monastery.isInside(player)) {
            withElcadia(player, spawns::despawn);
            bringElcadia(player);
        }
    }

    private void bringElcadia(Player player) {
        final Npc elcadia = spawns.spawn(ELCADIA, placeOf(player), player.getInstanceId());
        final TimerScope company = timers.with(elcadia, player);
        company.every(Duration.ofSeconds(5), () -> runAfter(elcadia, player));
        company.every(Duration.ofSeconds(10), () -> speakOfTheQuests(elcadia, player));
    }

    private void runAfter(Npc elcadia, Player player) {
        movements.run(elcadia);
        movements.follow(elcadia, player);
    }

    private void speakOfTheQuests(Npc elcadia, Player player) {
        if (quests.of(player, Q10294_SevenSignsToTheMonasteryOfSilence.class).isStarted()) {
            sayOneOf(OF_THE_BOOKS, elcadia);
        }
        if (Q10295_SevenSignsSolinasTomb.isAtTheSeal(quests, player)) {
            sayOneOf(OF_THE_BARRIER, elcadia);
        }
    }

    private void sayOneOf(List<NpcStringId> lines, Npc elcadia) {
        speech.say(elcadia, lines.get(ClockBridge.random().nextInt(lines.size())));
    }

    private void takeBothToTheMovie(Click click, Location place, Movie movie) {
        final Player player = click.player();
        takeBothTo(click.npc(), player, place);
        timers.with(click.npc(), player).after(UNTIL_THE_MOVIE, () -> show(player, movie));
    }

    private void takeBothTo(Npc inside, Player player, Location place) {
        movements.teleport(player, place, inside.getInstanceId());
        takeElcadiaTo(inside, place);
    }

    private void takeElcadiaTo(Npc inside, Location place) {
        withElcadia(inside, elcadia -> movements.teleport(elcadia, place, inside.getInstanceId()));
    }

    /** The player may come back until the monastery closes. */
    private void leave(Click click) {
        movements.teleport(click.player(), EXIT, 0);
        withElcadia(click.npc(), spawns::despawn);
    }

    private void use(Relic relic, Click click) {
        // TODO: add the area debuff of the relics when its skill is identified (Adry_85)
        if (items.take(click.player(), relic.item(), 1)) {
            spawns.spawn(relic.guardian(), relic.place(), click.npc().getInstanceId());
        }
    }

    private void guardianOfTheSealDied(Kill kill) {
        final Run run = monastery.of(kill.npc());
        run.deadGuardiansOfTheSeal++;
        if (run.deadGuardiansOfTheSeal == GUARDIANS_OF_EACH_KIND) {
            show(kill.player(), Movie.SSQ2_SOLINA_TOMB_CLOSING);
            Q10295_SevenSignsSolinasTomb.breakTheSeal(quests, kill.player());
        }
    }

    private void callTheGuardsOfTheTomb(Click click) {
        openAll(click.npc(), DOORS_BEFORE_THE_TOMB);
        click.open("32843-01.html");
        final Run run = monastery.of(click.npc());
        if (run.guardsOfTheTombCalled) {
            return;
        }

        run.guardsOfTheTombCalled = true;
        final int reflection = click.npc().getInstanceId();
        for (TombGuard guard : TOMB_GUARDS) {
            spawns.spawn(guard.guardian(), guard.place(), reflection);
            for (Location place : guard.slavePlaces()) {
                ai.attack(spawns.spawn(guard.slave(), place, reflection), click.player());
            }
        }
    }

    private void guardianOfTheTombDied(Kill kill) {
        final Run run = monastery.of(kill.npc());
        run.deadGuardiansOfTheTomb++;
        if (run.deadGuardiansOfTheTomb == GUARDIANS_OF_EACH_KIND) {
            monastery.openDoor(kill.npc(), DOOR_OF_THE_TOMB);
            Q10295_SevenSignsSolinasTomb.openTheTomb(quests, kill.player());
        }
    }

    private void showTheMovieBeforeEtis(Click click) {
        final Npc eris = click.npc();
        final Player player = click.player();
        final Run run = monastery.of(eris);
        show(player, Movie.SSQ2_BOSS_OPENING);
        takeElcadiaTo(eris, ELCADIA_WAITS);
        if ((run.movieBeforeEtis == null) || !run.movieBeforeEtis.isRunning()) {
            run.movieBeforeEtis = timers.with(eris, player);
            run.movieBeforeEtis.after(MOVIE_BEFORE_ETIS, () -> {
                // Who has skipped the movie may have left by now.
                if (monastery.isInside(player)) {
                    goToEtis(eris, player);
                }
            });
        }
    }

    private void goToEtis(Npc eris, Player player) {
        final Run run = monastery.of(eris);
        if (run.movieBeforeEtis != null) {
            run.movieBeforeEtis.cancelAll();
        }
        takeBothTo(eris, player, SPACE);
        if (monastery.countAlive(eris, ETIS_VAN_ETINA) == 0) {
            spawns.spawn(ETIS_VAN_ETINA, ETIS_IN_SPACE, eris.getInstanceId());
        }
    }

    private void etisDied(Kill kill) {
        final Player player = kill.player();
        show(player, Movie.SSQ2_BOSS_CLOSING);
        withElcadia(kill.npc(), elcadia -> {
            final int reflection = elcadia.getInstanceId();
            movements.teleport(elcadia, ELCADIA_WAITS, reflection);
            timers.with(elcadia, player)
                    .after(MOVIE_AFTER_ETIS, () -> movements.teleport(elcadia, placeOf(player), reflection));
        });
        Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal.defeatEtis(quests, player);
    }

    private void show(Player player, Movie movie) {
        scenes.forPlayer(player).movie(movie);
    }

    private void openAll(Npc inside, int... doorIds) {
        for (int doorId : doorIds) {
            monastery.openDoor(inside, doorId);
        }
    }

    private void closeAll(Npc inside, int... doorIds) {
        for (int doorId : doorIds) {
            monastery.closeDoor(inside, doorId);
        }
    }

    private void withElcadia(WorldObject inside, Consumer<Npc> action) {
        final Npc elcadia = monastery.find(inside, ELCADIA);
        if (elcadia != null) {
            action.accept(elcadia);
        }
    }

    private static Location placeOf(Player player) {
        return new Location(player.getX(), player.getY(), player.getZ());
    }
}
