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
package app.l2nx.highfive.scripts.ai.bosses.Beleth;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.character.CharacterSaves;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.raidboss.BossFight;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.GrandBosses;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ai.bosses.Beleth.BelethFilm.Actor;
import app.l2nx.highfive.scripts.ai.bosses.Beleth.BelethFilm.Picture;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * Beleth hides behind waves of false ones. In each wave one is marked, and with its death the others vanish; after five waves he
 * comes himself. Who has led the raid that slays him finds a ring in a coffin of his chamber.
 *
 * @author Treat, Sahar, GKR
 */
@RequiredArgsConstructor
public final class Beleth implements Script, BossFight {
    private static final int BELETH = 29118;
    private static final int FALSE_BELETH = 29119;
    private static final int CUBE_OF_NAIA = 32376;
    private static final int STONE_COFFIN = 32470;
    private static final int ELF = 29128;
    private static final int WHIRLPOOL = 29125;

    private static final int RING = 10314;
    /** The date of the return of the Beleth whom this one has slain: the ring is for the time until then. */
    private static final CharacterValue RING_OF = CharacterValue.named("Beleth", "ringOf");

    private static final int CHAMBER = 12018;
    private static final int ENTRANCE = 20240001;
    private static final int[] WAY_TO_THE_COFFIN = {20240002, 20240003};

    private static final int HEIGHT = -9357;
    private static final int SOUTH = 49152;
    private static final int MIDDLE_X = 16323;
    private static final int MIDDLE_Y = 213170;
    private static final Location MIDDLE = new Location(MIDDLE_X, MIDDLE_Y, HEIGHT, SOUTH);
    private static final Location GATE = new Location(16342, 209557, -9352);
    private static final Location WHERE_HE_RISES = new Location(MIDDLE_X, 214917, -9356);
    private static final Location WHERE_HE_STANDS_UP = new Location(16321, 214211, -9352, 49369);
    private static final Location BEFORE_HIS_FALSE_ONES = new Location(MIDDLE_X, 213059, HEIGHT, SOUTH);
    private static final Location COFFIN_PLACE = new Location(12470, 215607, -9381, SOUTH);

    private record Doll(Actor actor, int npcId, Location place) {}

    private static final List<Doll> DOLLS_OF_THE_OPENING = List.of(
            new Doll(Actor.DOLL_IN_THE_MIDDLE, 29120, new Location(MIDDLE_X, 213142, HEIGHT)),
            new Doll(Actor.DOLL_AT_THE_ENTRANCE, 29121, new Location(MIDDLE_X, 210741, HEIGHT)),
            new Doll(Actor.DOLL_BEFORE_BELETH, 29122, new Location(MIDDLE_X, MIDDLE_Y, HEIGHT)),
            new Doll(Actor.DOLL_WHERE_HE_RISES, 29123, WHERE_HE_RISES));
    private static final List<Doll> DOLLS_OF_THE_END = List.of(
            new Doll(Actor.DOLL_BEFORE_BELETH, 29122, new Location(MIDDLE_X, MIDDLE_Y, HEIGHT)),
            new Doll(Actor.DOLL_ON_THE_WAY_TO_THE_COFFIN, 29121, new Location(14056, MIDDLE_Y, HEIGHT)));

    /** @param stays whether the one that stands there never leaves the place */
    private record Place(Location where, boolean stays) {}

    private static final List<Place> PLACES_OF_A_WAVE = placesOfAWave();

    private static final int NEAR_THE_CUBE = 3_000;
    private static final int SECONDS_TO_ENTER = 30;
    private static final int WAVES = 5;
    private static final int FALSE_ONES_OF_THE_OPENING = 6;

    private static final Duration GATHERING = Duration.ofMinutes(5);
    private static final Duration UNTIL_THE_NEXT = Duration.ofMinutes(1);
    private static final Duration LOOKS_WHETHER_ANYBODY_FIGHTS = Duration.ofMinutes(1);
    private static final Duration PATIENCE = Duration.ofMinutes(15);
    /** After the death of the true one: whoever has slain him is told of it, and paid, before the scene. */
    private static final Duration UNTIL_THE_LAST_SCENE = Duration.ofSeconds(3);

    private static final Duration LENGTH_OF_THE_OPENING = Duration.ofMillis(69_600);
    private static final Duration LENGTH_OF_THE_END = Duration.ofMillis(24_000);

    private static final int GREETS = 1;
    private static final int THREATENS = 3;
    private static final int FALLS = 5;
    private static final int LOOK_OF_THE_SUMMONING = 5532;
    private static final int LOOK_OF_THE_DESTRUCTION = 5533;
    private static final int LOOK_MILLIS = 2_000;

    private final GrandBosses bosses;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Death death;
    private final Items items;
    private final Parties parties;
    private final CharacterSaves saves;
    private final BelethSkills skills;

    private final Life world = Lives.begin();
    private final ScriptState<Chamber> chambers = ScriptState.of(Chamber.class, Chamber::new);

    private static final class Chamber {
        /** {@code null} while nobody has been let in since the last one was over. */
        private Raid raid;
    }

    /** All that is true of one raid; the next one is a new object. Its NPCs are kept by handle. */
    private static final class Raid {
        private final Life life = Lives.begin();
        private final Map<Actor, Integer> actors = new EnumMap<>(Actor.class);
        private final List<Integer> falseOnes = new ArrayList<>();
        /** Until the opening scene. */
        private TimerScope gathering;
        /** With the death of this one the wave is over. */
        private int marked;

        private int wavesCleared;
        /** The true one, 0 until he comes. */
        private int beleth;

        private boolean isWon;
        private long lastBlow;

        private Npc actor(Actor actor) {
            return find(actors.get(actor));
        }

        private Stream<Npc> allBeleths() {
            return Stream.concat(falseOnes.stream(), Stream.of(beleth))
                    .map(Raid::find)
                    .filter(Objects::nonNull);
        }

        /** @return {@code null} when it has left the world */
        private static Npc find(int handle) {
            return (Npc) World.findObject(handle);
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        on.requirePage("32376-02.htm");
        on.requirePage("32376-02a.htm");
        on.requirePage("32376-03.htm");
        on.requirePage("32470a.htm");
        on.requirePage("32470b.htm");
        on.npc(CUBE_OF_NAIA).talk(this::enter);
        on.npc(STONE_COFFIN).talk(this::openTheCoffin);
        on.npc(ELF).firstTalk(this::openTheCoffin);
        on.npc(BELETH, FALSE_BELETH)
                .spawn(skills::appear)
                .attack(this::struck)
                .aggroRange(skills::meet)
                .castFinished(skills::goOn);
        on.npc(BELETH).skillSeen(skills::punishAHeal).died(this::slain).kill(this::promiseTheRing);
        on.npc(FALSE_BELETH).died(this::falseOneFell);
        on.whenLoaded(this::restore);
        bosses.operate(BELETH, this);
    }

    private void restore() {
        if (bosses.status(BELETH) == BossStatus.DEAD) {
            bosses.returnAt(BELETH, bosses.storedReturn(BELETH), this::comeBack);
            spawns.spawn(STONE_COFFIN, COFFIN_PLACE);
            openTheWayToTheCoffin();
        } else {
            bosses.setStatus(BELETH, BossStatus.ALIVE);
        }
        Doors.open(Doors.get(ENTRANCE));
    }

    private void comeBack() {
        bosses.setStatus(BELETH, BossStatus.ALIVE);
        Doors.open(Doors.get(ENTRANCE));
    }

    private void enter(Talk talk) {
        final Player leader = talk.player();
        final BossStatus status = bosses.status(BELETH);
        final List<Player> raid = parties.raidOf(leader);
        if (status == BossStatus.DEAD) {
            talk.open("32376-02.htm");
        } else if (status != BossStatus.ALIVE) {
            talk.open("32376-03.htm");
        } else if (!isInAChannel(leader)
                || !parties.leadsRaid(leader)
                || (raid.size() < GameSettings.RAID_BOSS.get().beleth().minPlayers())) {
            talk.open("32376-02a.htm");
        } else {
            gather();
            raid.stream()
                    .filter(member -> member.isInsideRadius3D(talk.npc(), NEAR_THE_CUBE))
                    .forEach(member -> {
                        chamber().allowPlayerEntry(member, SECONDS_TO_ENTER);
                        movements.teleportNear(member, GATE);
                    });
        }
    }

    private static boolean isInAChannel(Player player) {
        return player.isInParty() && player.getParty().isInCommandChannel();
    }

    private void gather() {
        final Chamber here = chambers.of(world);
        if (here.raid != null) {
            Lives.end(here.raid.life);
        }
        // The coffin and the elf of the last raid.
        clearOfNpcs();
        final Raid raid = new Raid();
        here.raid = raid;
        bosses.setStatus(BELETH, BossStatus.WAITING);
        raid.gathering = time(raid);
        raid.gathering.after(GATHERING, () -> playTheOpening(raid));
    }

    private TimerScope time(Raid raid) {
        return timers.with(raid.life);
    }

    private void at(Raid raid, int millis, Runnable what) {
        time(raid).after(Duration.ofMillis(millis), what);
    }

    private void playTheOpening(Raid raid) {
        bosses.setStatus(BELETH, BossStatus.IN_FIGHT);
        holdTheRaid(LENGTH_OF_THE_OPENING);
        bring(raid, DOLLS_OF_THE_OPENING);
        tell(SoundPlayedAt.musicFrom(raid.actor(Actor.DOLL_IN_THE_MIDDLE), "BS07_A"));
        show(raid, BelethFilm.OPENING);
        at(raid, 14_000, () -> Doors.close(Doors.get(ENTRANCE)));
        at(raid, 21_700, () -> spawns.spawn(WHIRLPOOL, WHERE_HE_RISES));
        at(raid, 25_700, () -> playBeleth(raid, WHERE_HE_STANDS_UP));
        at(raid, 25_900, () -> tell(GestureShown.of(raid.actor(Actor.BELETH), GREETS)));
        at(raid, 42_700, () -> movements.teleport(raid.actor(Actor.BELETH), BEFORE_HIS_FALSE_ONES));
        at(raid, 42_900, () -> look(raid, LOOK_OF_THE_SUMMONING));
        at(raid, 51_800, () -> surroundHim(raid));
        at(raid, 58_800, () -> tell(GestureShown.of(raid.actor(Actor.BELETH), THREATENS)));
        at(raid, 62_800, () -> look(raid, LOOK_OF_THE_DESTRUCTION));
        time(raid).after(LENGTH_OF_THE_OPENING, () -> beginTheFight(raid));
    }

    private void bring(Raid raid, List<Doll> dolls) {
        for (Doll doll : dolls) {
            raid.actors.put(
                    doll.actor(), spawns.spawn(doll.npcId(), doll.place()).getObjectId());
        }
    }

    private void show(Raid raid, List<Picture> film) {
        for (Picture picture : film) {
            at(
                    raid,
                    picture.atMillis(),
                    () -> tell(CameraMoved.of(
                                    raid.actor(picture.actor()),
                                    picture.distance(),
                                    picture.yaw(),
                                    picture.pitch(),
                                    picture.travelMillis(),
                                    picture.stayMillis())
                            .turning(picture.turn(), picture.rise())
                            .inWidescreen()));
        }
    }

    private static void tell(ViewEvent event) {
        Replication.tell(chamber().getPlayersInside(), event);
    }

    private void look(Raid raid, int skillId) {
        tell(SkillAnimationPlayed.of(raid.actor(Actor.BELETH), skillId, 1, LOOK_MILLIS));
    }

    private void playBeleth(Raid raid, Location place) {
        final Npc beleth = spawns.spawn(BELETH, place);
        hold(beleth);
        raid.actors.put(Actor.BELETH, beleth.getObjectId());
    }

    private void surroundHim(Raid raid) {
        for (int i = 0; i < FALSE_ONES_OF_THE_OPENING; i++) {
            final Location place = around(BEFORE_HIS_FALSE_ONES.getY(), 150, i * 1.046666667);
            final Npc falseOne = spawns.spawn(FALSE_BELETH, place, 0, false, true);
            hold(falseOne);
            raid.falseOnes.add(falseOne.getObjectId());
        }
    }

    private void hold(Npc npc) {
        ai.pause(npc);
        movements.immobilize(npc);
        death.prevent(npc);
    }

    /** Each has a time of their own: wherever they are by then, whoever was held is let go, and nobody else. */
    private void holdTheRaid(Duration length) {
        for (Player player : chamber().getPlayersInside()) {
            movements.hold(player);
            death.protect(player);
            timers.with(player).after(length, () -> {
                movements.release(player);
                death.unprotect(player);
            });
        }
    }

    private void beginTheFight(Raid raid) {
        dismissTheActors(raid);
        dismissTheFalseOnes(raid);
        raid.lastBlow = ClockBridge.gameMillis();
        time(raid).every(LOOKS_WHETHER_ANYBODY_FIGHTS, () -> checkActivity(raid));
        time(raid).after(UNTIL_THE_NEXT, () -> sendAWave(raid));
    }

    private void dismissTheActors(Raid raid) {
        raid.actors.values().stream().map(Raid::find).filter(Objects::nonNull).forEach(spawns::despawn);
        raid.actors.clear();
    }

    /** Those that have fallen lie there until they decay. */
    private void dismissTheFalseOnes(Raid raid) {
        raid.falseOnes.stream()
                .map(Raid::find)
                .filter(one -> (one != null) && !one.isDead())
                .forEach(spawns::despawn);
        raid.falseOnes.clear();
        raid.marked = 0;
    }

    private void sendAWave(Raid raid) {
        for (Place place : PLACES_OF_A_WAVE) {
            final Npc falseOne = spawns.spawn(FALSE_BELETH, place.where());
            if (place.stays()) {
                movements.immobilize(falseOne);
            }
            raid.falseOnes.add(falseOne.getObjectId());
        }
        raid.marked = raid.falseOnes.get(random().nextInt(raid.falseOnes.size()));
    }

    /** Two rings, and between those of the outer one two more circles of the same square. */
    private static List<Place> placesOfAWave() {
        final List<Place> places = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            places.add(new Place(around(MIDDLE_Y, 650, i * 0.39), (i % 2) == 1));
        }
        final List<Location> corners = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            corners.add(around(MIDDLE_Y, 1_700, (i * 1.57) + 0.78));
        }
        for (int i = 0; i < 4; i++) {
            final Location corner = corners.get(i);
            final Location next = corners.get((i + 1) % 4);
            final Location between = between(corner, next);
            places.add(new Place(corner, true));
            places.add(new Place(between, true));
            places.add(new Place(between(corner, between), false));
            places.add(new Place(between(between, next), false));
        }
        return List.copyOf(places);
    }

    private static Location around(int middleY, int radius, double angle) {
        return new Location(
                (int) ((radius * Math.cos(angle)) + MIDDLE_X),
                (int) ((radius * Math.sin(angle)) + middleY),
                HEIGHT,
                SOUTH);
    }

    private static Location between(Location one, Location other) {
        return new Location((one.getX() + other.getX()) / 2, (one.getY() + other.getY()) / 2, HEIGHT, SOUTH);
    }

    private void struck(Attack hit) {
        final Raid raid = chambers.of(world).raid;
        if (raid != null) {
            raid.lastBlow = ClockBridge.gameMillis();
            skills.answer(hit, raid.allBeleths().toList());
        }
    }

    private void falseOneFell(Npc fallen) {
        final Raid raid = chambers.of(world).raid;
        if ((raid != null) && (raid.marked == fallen.getObjectId())) {
            clearTheWave(raid);
        }
    }

    private void clearTheWave(Raid raid) {
        dismissTheFalseOnes(raid);
        raid.wavesCleared++;
        time(raid).after(UNTIL_THE_NEXT, () -> {
            if (raid.wavesCleared < WAVES) {
                sendAWave(raid);
            } else {
                raid.beleth = bosses.spawn(BELETH, MIDDLE).getObjectId();
            }
        });
    }

    private void checkActivity(Raid raid) {
        if (!raid.isWon && ((ClockBridge.gameMillis() - raid.lastBlow) > PATIENCE.toMillis())) {
            giveUp(raid);
        }
    }

    private void giveUp(Raid raid) {
        Lives.end(raid.life);
        chambers.of(world).raid = null;
        clearOfNpcs();
        // Who has left the game in here does not come back into the next raid.
        chamber().oustAllPlayers();
        comeBack();
    }

    private void clearOfNpcs() {
        for (Creature inside : chamber().getCharactersInside()) {
            if (inside instanceof Npc npc) {
                spawns.despawn(npc);
            }
        }
    }

    /** Whoever has killed him. During a raid only its own Beleth counts, and so not the body that the last scene shows. */
    private void slain(Npc beleth) {
        final Raid raid = chambers.of(world).raid;
        if (raid == null) {
            if (bosses.status(BELETH) != BossStatus.DEAD) {
                bosses.died(BELETH, nextReturn(), this::comeBack);
            }
        } else if (raid.beleth == beleth.getObjectId()) {
            raid.isWon = true;
            bosses.died(BELETH, nextReturn(), this::comeBack);
            time(raid).after(UNTIL_THE_LAST_SCENE, () -> playTheEnd(raid, beleth));
        }
    }

    private static Instant nextReturn() {
        final RaidBossSettings.Beleth settings = GameSettings.RAID_BOSS.get().beleth();
        final long spread = settings.respawnSpread().toMillis();
        final long millis = settings.respawn().toMillis() + random().nextLong(-spread, spread + 1);
        return Instant.ofEpochMilli(ClockBridge.wallMillis() + millis);
    }

    private void promiseTheRing(Kill kill) {
        final Raid raid = chambers.of(world).raid;
        if ((raid != null) && raid.isWon && (raid.beleth == kill.npc().getObjectId())) {
            final Player leader = parties.leaderOfTheRaid(kill.player());
            RING_OF.set(leader, bosses.storedReturn(BELETH).toEpochMilli());
            saves.saveNow(leader);
        }
    }

    private void playTheEnd(Raid raid, Npc corpse) {
        spawns.despawn(corpse);
        holdTheRaid(LENGTH_OF_THE_END);
        playBeleth(raid, MIDDLE);
        spawns.spawn(STONE_COFFIN, COFFIN_PLACE);
        bring(raid, DOLLS_OF_THE_END);
        show(raid, BelethFilm.END);
        at(raid, 1_000, () -> {
            final Npc beleth = raid.actor(Actor.BELETH);
            death.kill(beleth, null);
            tell(SoundPlayedAt.musicFrom(raid.actor(Actor.DOLL_BEFORE_BELETH), "BS07_D"));
            tell(GestureShown.of(beleth, FALLS));
        });
        at(raid, 20_500, () -> {
            spawns.spawn(ELF, MIDDLE, 0, false, true);
            spawns.despawn(raid.actor(Actor.BELETH));
        });
        time(raid).after(LENGTH_OF_THE_END, () -> {
            openTheWayToTheCoffin();
            raid.actors.remove(Actor.BELETH);
            dismissTheActors(raid);
            spawns.findAll(WHIRLPOOL).forEach(spawns::despawn);
            chambers.of(world).raid = null;
        });
    }

    private static void openTheWayToTheCoffin() {
        for (int door : WAY_TO_THE_COFFIN) {
            Doors.open(Doors.get(door));
        }
    }

    /** The mark and the ring are saved together, so nobody gets a second one. */
    private void openTheCoffin(Talk talk) {
        final Player player = talk.player();
        final long promised = RING_OF.of(player);
        if ((promised != 0)
                && (promised == bosses.storedReturn(BELETH).toEpochMilli())
                && (items.give(player, RING, 1) != null)) {
            RING_OF.set(player, 0);
            talk.open("32470a.htm");
        } else {
            talk.open("32470b.htm");
        }
    }

    @Override
    public boolean skipWaiting() {
        final Raid raid = chambers.of(world).raid;
        if ((raid == null) || (bosses.status(BELETH) != BossStatus.WAITING)) {
            return false;
        }
        raid.gathering.cancelAll();
        playTheOpening(raid);
        return true;
    }

    @Override
    public boolean respawn() {
        if (bosses.status(BELETH) != BossStatus.DEAD) {
            return false;
        }
        bosses.returnNow(BELETH);
        return true;
    }

    @Override
    public boolean removeMinions() {
        final Raid raid = chambers.of(world).raid;
        if ((raid == null) || (raid.marked == 0)) {
            return false;
        }
        clearTheWave(raid);
        return true;
    }

    @Override
    public boolean abort() {
        final Raid raid = chambers.of(world).raid;
        if ((raid == null) || raid.isWon) {
            return false;
        }
        giveUp(raid);
        return true;
    }

    private static BossZone chamber() {
        return ZoneManager.getInstance().getZoneById(CHAMBER, BossZone.class);
    }

    private static RandomGenerator random() {
        return ClockBridge.random();
    }
}
