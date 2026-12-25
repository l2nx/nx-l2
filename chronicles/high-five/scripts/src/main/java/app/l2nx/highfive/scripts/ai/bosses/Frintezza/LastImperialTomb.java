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
package app.l2nx.highfive.scripts.ai.bosses.Frintezza;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ai.bosses.Frintezza.TombFilm.Actor;
import app.l2nx.highfive.scripts.ai.bosses.Frintezza.TombFilm.Picture;
import app.l2nx.highfive.skill.view.CastCancelled;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The Last Imperial Tomb: a command channel fights its way through two halls to the prince Frintezza. He plays, Scarlet van Halisha
 * fights for him, and with her second shape he falls too.
 *
 * @author Mobius, Trevor The Third
 */
public final class LastImperialTomb implements Script {
    private static final int TEMPLATE_ID = 136;

    private static final int GUIDE = 32011;
    private static final int CUBE = 29061;
    private static final int HALL_ALARM = 18328;
    private static final int DARK_CHOIR_CAPTAIN = 18334;
    private static final int[] HALL_KEEPERS = {18329, 18330, 18331, 18332, 18333};
    private static final int[] DARK_CHOIR_PLAYERS = {18339};
    private static final int[] DARK_CHOIR = {DARK_CHOIR_CAPTAIN, 18335, 18336, 18337, 18338};
    private static final int FRINTEZZA = 29045;
    private static final int FIRST_SHAPE = 29046;
    private static final int SECOND_SHAPE = 29047;
    private static final int DOLL = 29052;
    private static final int DOLL_THAT_CASTS = 29053;

    private static final int FORCE_FIELD_SCROLL = 8073;
    private static final int DEWDROP_OF_DESTRUCTION = 8556;
    private static final int SOUL_BREAKING_ARROW = 8192;
    private static final int DEWDROP_SKILL = 2276;
    private static final int ARROW_SKILL = 2234;

    private static final int MIN_LEVEL = 80;
    private static final int MIN_PLAYERS = 9;
    private static final int MAX_PLAYERS = 27;
    private static final int NEAR_THE_LEADER = 1_000;
    private static final EntryRule[] RULES = {EntryRule.fromLevel(MIN_LEVEL), EntryRule.near(NEAR_THE_LEADER)};

    private static final int[] DOORS_OF_THE_FIRST_HALL = {
        17130051, 17130052, 17130053, 17130054, 17130055, 17130056, 17130057, 17130058
    };
    private static final int[] DOORS_OF_THE_WAY_ON = {17130042, 17130043};
    private static final int[] DOORS_OF_THE_SECOND_HALL = {
        17130061, 17130062, 17130063, 17130064, 17130065, 17130066, 17130067, 17130068, 17130069, 17130070
    };
    private static final int[] DOORS_OF_THE_WAY_TO_FRINTEZZA = {17130045, 17130046};
    private static final List<int[]> ALL_DOORS = List.of(
            DOORS_OF_THE_FIRST_HALL, DOORS_OF_THE_WAY_ON, DOORS_OF_THE_SECOND_HALL, DOORS_OF_THE_WAY_TO_FRINTEZZA);

    private static final Location ENTRANCE = new Location(-88015, -141153, -9168);
    private static final Location HALL_OF_FRINTEZZA = new Location(-87773, -151624, -9168);
    private static final Location FIRST_HALL = new Location(-87904, -141296, -9168);
    private static final Location SECOND_HALL = new Location(-87919, -147013, -9214);
    private static final Location PLACE_OF_FRINTEZZA = new Location(-87780, -155086, -9080, 16384);
    private static final Location PLACE_OF_SCARLET = new Location(-87789, -153295, -9176, 16384);
    private static final Location BEFORE_FRINTEZZA = new Location(-87784, -155083, -9087, 16048);
    private static final Location MIDDLE_OF_HIS_HALL = new Location(-87784, -153298, -9175, 16384);
    private static final Location WESTERN_PORTRAITS = new Location(-89566, -153168, -9165, 16048);
    private static final Location EASTERN_PORTRAITS = new Location(-86004, -153168, -9165, 16048);
    /** So tall that a camera on the doll looks from above. */
    private static final int HEIGHT_OF_THE_CAMERA = 600;

    /** A portrait on the wall and where the demon steps out of it. */
    private record Portrait(int npcId, Location place, int demonId, Location before) {}

    private static final List<Portrait> PORTRAITS = List.of(
            new Portrait(
                    29048,
                    new Location(-89381, -153981, -9168, 3368),
                    29050,
                    new Location(-89378, -153968, -9168, 3368)),
            new Portrait(
                    29048,
                    new Location(-86234, -152467, -9168, 37656),
                    29050,
                    new Location(-86261, -152492, -9168, 37656)),
            new Portrait(
                    29049,
                    new Location(-89342, -152479, -9168, -5152),
                    29051,
                    new Location(-89311, -152491, -9168, -5152)),
            new Portrait(
                    29049,
                    new Location(-86189, -153968, -9168, 29456),
                    29051,
                    new Location(-86217, -153956, -9168, 29456)));

    private static final int DEWDROP_CHANCE = 5;
    /**
     * A fight of 25 minutes has seventeen songs, and an arrow silences two. Twice the nine hits it takes, for those that come too late,
     * make eighteen, and there are ten captains.
     */
    private static final int ARROWS_OF_A_CAPTAIN = 2;

    private static final int HATE_AT_SIGHT = 500;
    private static final int MOST_DEMONS = 24;
    private static final double FIRST_CHANGE_BELOW = 0.8;
    private static final double SECOND_CHANGE_BELOW = 0.2;

    private static final Duration FRINTEZZA_WAITS = Duration.ofMinutes(10);
    private static final Duration A_MOMENT = Duration.ofSeconds(1);
    private static final Duration BETWEEN_TWO_SONGS = Duration.ofSeconds(90);
    /** Its name stands on the screen as long. */
    private static final Duration UNTIL_A_SONG_IS_FELT = Duration.ofSeconds(4);

    private static final Duration BETWEEN_TWO_WAVES = Duration.ofSeconds(20);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);
    private static final Duration PLAYERS_WATCH_THE_OPENING = Duration.ofMillis(62_250);
    private static final Duration PLAYERS_WATCH_THE_CHANGE = Duration.ofMillis(39_800);

    private static final SkillHolder STUN_OF_THE_BEGINNING = new SkillHolder(5004, 1);
    private static final SkillHolder CHANGE_OF_THE_FIRST_SHAPE = new SkillHolder(5017, 1);
    private static final int PRELUDE = 5006;
    private static final int PERFORMANCE = 5007;
    private static final int MELODY = 5008;
    /** By the level of the skills. */
    private static final List<NpcStringId> SONGS = List.of(
            NpcStringId.REQUIEM_OF_HATRED,
            NpcStringId.RONDO_OF_SOLITUDE,
            NpcStringId.FRENETIC_TOCCATA,
            NpcStringId.FUGUE_OF_JUBILATION,
            NpcStringId.HYPNOTIC_MAZURKA);
    /** The first three help Scarlet, the others harm the raid. */
    private static final int SONGS_FOR_SCARLET = 3;

    /** What the raid has to do next. */
    private enum Stage {
        ALARM,
        HALL_KEEPERS,
        CHOIR_PLAYERS,
        CHOIR,
        FRINTEZZA
    }

    /** How far one raid has come. Its NPCs are kept by handle. */
    private static final class Run {
        private Stage stage = Stage.ALARM;
        private final Map<Actor, Integer> actors = new EnumMap<>(Actor.class);
        private final Map<Integer, Portrait> portraits = new LinkedHashMap<>();
        private final List<Integer> demons = new ArrayList<>();
        /** Until its end nobody moves in the hall. */
        private boolean isSceneOn;

        private TimerScope songs;
        /** Changes with each song that begins or breaks off, so that one broken off is felt by nobody. */
        private int performance;
        /** How many of the next songs an arrow has taken from him. */
        private int silentSongs;

        private boolean hasBegunTheFirstChange;
        private boolean hasBegunTheSecondChange;
        /** Where a camera stands that looks into the face of Scarlet, in degrees. */
        private int herFace;
        /** The handle of the player who has slain her; 0 for nobody. */
        private int victor;

        private Npc actor(Actor actor) {
            return find(actors.get(actor));
        }

        private void keep(Actor actor, Npc npc) {
            actors.put(actor, npc.getObjectId());
        }

        /** Those that are still in the world. */
        private static List<Npc> findAll(Collection<Integer> handles) {
            return handles.stream().map(Run::find).filter(Objects::nonNull).toList();
        }

        private void forgetTheFallen() {
            portraits.keySet().removeIf(Run::isGone);
            demons.removeIf(Run::isGone);
        }

        private static boolean isGone(int handle) {
            final Npc npc = find(handle);
            return (npc == null) || npc.isDead();
        }

        /** @return {@code null} when it has left the world */
        private static Npc find(int handle) {
            return (Npc) World.findObject(handle);
        }
    }

    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final Scenes scenes;
    private final Items items;
    private final Drops drops;
    private final Parties parties;
    private final ScarletVanHalisha scarlet;
    private final ReflectionScope<Run> tomb;

    LastImperialTomb(
            Reflections reflections,
            Timers timers,
            Spawns spawns,
            Movements movements,
            NpcAi ai,
            Casting casting,
            Death death,
            Scenes scenes,
            Items items,
            Drops drops,
            Parties parties,
            ScarletVanHalisha scarlet) {
        tomb = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        this.timers = timers;
        this.spawns = spawns;
        this.movements = movements;
        this.ai = ai;
        this.casting = casting;
        this.death = death;
        this.scenes = scenes;
        this.items = items;
        this.drops = drops;
        this.parties = parties;
        this.scarlet = scarlet;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(GUIDE).talk(this::enter);
        tomb.npc(on, CUBE).talk(talk -> movements.teleport(talk.player(), outside(), 0));

        tomb.npc(on, HALL_ALARM).spawn(this::standStill).died(this::openTheFirstHall);
        tomb.npc(on, HALL_KEEPERS).died(this::countTheFallen).kill(this::leaveADewdrop);
        tomb.npc(on, DARK_CHOIR_PLAYERS).died(this::countTheFallen).kill(this::leaveADewdrop);
        tomb.npc(on, DARK_CHOIR).died(this::countTheFallen).kill(this::leaveADewdrop);
        tomb.npc(on, DARK_CHOIR_CAPTAIN)
                .kill(kill -> drops.drop(kill.npc(), kill.player(), SOUL_BREAKING_ARROW, ARROWS_OF_A_CAPTAIN));

        tomb.npc(on, FRINTEZZA).skillSeen(this::breakTheSong);
        tomb.npc(on, 29048, 29049).skillSeen(this::dissolve);
        tomb.npc(on, FIRST_SHAPE).attack(this::changeWhenWounded);
        tomb.npc(on, FIRST_SHAPE, SECOND_SHAPE)
                .attack(hit -> scarlet.fight(hit.npc(), tomb::playersInside))
                .castFinished(cast -> scarlet.act(cast.npc(), tomb::playersInside));
        tomb.npc(on, SECOND_SHAPE)
                .died(this::win)
                .kill(kill -> tomb.of(kill.npc()).victor = kill.player().getObjectId());
    }

    private static Location outside() {
        return new Location(181380 + random().nextInt(50), -80903 + random().nextInt(50), -2731);
    }

    private void enter(Talk talk) {
        final Player leader = talk.player();
        final List<Player> raid = parties.raidOf(leader);
        final EntryOutcome outcome = tomb.enterTogether(
                leader,
                raid,
                run -> run.stage == Stage.FRINTEZZA ? HALL_OF_FRINTEZZA : ENTRANCE,
                this::mayBegin,
                RULES);
        if (outcome == EntryOutcome.NEW) {
            raid.forEach(member -> items.takeAll(member, DEWDROP_OF_DESTRUCTION, SOUL_BREAKING_ARROW));
            tomb.spawnGroup(leader, "alarm");
        }
    }

    private boolean mayBegin(Player leader) {
        if (leader.isGM()) {
            return true;
        }
        final ViewEvent refusal = refusalOf(leader);
        if (refusal != null) {
            leader.tell(refusal);
        }
        return refusal == null;
    }

    /** @return {@code null} when the leader may begin */
    private ViewEvent refusalOf(Player leader) {
        if (!leader.isInParty()) {
            return MessageShown.of(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
        }
        if (!leader.getParty().isInCommandChannel()) {
            return MessageShown.of(
                    MessageKey.YOU_CANNOT_ENTER_BECAUSE_YOU_ARE_NOT_ASSOCIATED_WITH_THE_CURRENT_COMMAND_CHANNEL);
        }
        if (!parties.leadsRaid(leader)) {
            return MessageShown.of(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
        }
        if (!items.has(leader, FORCE_FIELD_SCROLL)) {
            return MessageShown.builder(MessageKey.C1_S_ITEM_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED)
                    .player(leader.getAppearance().getVisibleName())
                    .build();
        }
        final int players = parties.raidOf(leader).size();
        return (players < MIN_PLAYERS) || (players > MAX_PLAYERS)
                ? MessageShown.of(MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT)
                : null;
    }

    private void standStill(Npc alarm) {
        ai.letWander(alarm, false);
        hold(alarm);
    }

    private void openTheFirstHall(Npc alarm) {
        final Run run = tomb.of(alarm);
        if (run.stage == Stage.ALARM) {
            run.stage = Stage.HALL_KEEPERS;
            open(alarm, DOORS_OF_THE_FIRST_HALL);
            sendAgainstTheRaid(tomb.spawnGroup(alarm, "room1"), FIRST_HALL);
        }
    }

    /** Whoever has slain them, also one that has blown itself up. */
    private void countTheFallen(Npc fallen) {
        final Run run = tomb.of(fallen);
        switch (run.stage) {
            case HALL_KEEPERS -> {
                if (tomb.countAlive(fallen, HALL_KEEPERS) == 0) {
                    run.stage = Stage.CHOIR_PLAYERS;
                    tomb.spawnGroup(fallen, "room2_part1");
                    open(fallen, DOORS_OF_THE_WAY_ON);
                }
            }
            case CHOIR_PLAYERS -> {
                if (tomb.countAlive(fallen, DARK_CHOIR_PLAYERS) == 0) {
                    run.stage = Stage.CHOIR;
                    open(fallen, DOORS_OF_THE_SECOND_HALL);
                    sendAgainstTheRaid(tomb.spawnGroup(fallen, "room2_part2"), SECOND_HALL);
                }
            }
            case CHOIR -> {
                if (tomb.countAlive(fallen, DARK_CHOIR) == 0) {
                    run.stage = Stage.FRINTEZZA;
                    open(fallen, DOORS_OF_THE_WAY_TO_FRINTEZZA);
                    tomb.timers(fallen).after(FRINTEZZA_WAITS, () -> playTheOpening(fallen));
                }
            }
            case ALARM, FRINTEZZA -> {}
        }
    }

    private void sendAgainstTheRaid(List<Npc> monsters, Location middle) {
        if (monsters.isEmpty()) {
            return;
        }
        final List<Player> seen = tomb.playersInside(monsters.getFirst()).stream()
                .filter(player -> !player.isDead() && !player.isInvisible())
                .toList();
        for (Npc monster : monsters) {
            if (seen.isEmpty()) {
                movements.moveTo(monster, middle);
            } else {
                ai.attack(monster, seen.get(random().nextInt(seen.size())), HATE_AT_SIGHT);
            }
        }
    }

    private void leaveADewdrop(Kill kill) {
        if (random().nextInt(100) < DEWDROP_CHANCE) {
            drops.drop(kill.npc(), kill.player(), DEWDROP_OF_DESTRUCTION, 1);
        }
    }

    private void open(Npc inside, int... doors) {
        for (int door : doors) {
            tomb.openDoor(inside, door);
        }
    }

    /** @param inside any NPC of the run, also one that is gone */
    private void playTheOpening(Npc inside) {
        tell(
                inside,
                EarthquakeFelt.builder()
                        .x(BEFORE_FRINTEZZA.getX())
                        .y(BEFORE_FRINTEZZA.getY())
                        .z(BEFORE_FRINTEZZA.getZ())
                        .intensity(45)
                        .duration(Duration.ofSeconds(27))
                        .build());
        final Run run = tomb.of(inside);
        at(inside, 17_000, () -> {
            ALL_DOORS.forEach(doors -> IntStream.of(doors).forEach(door -> tomb.closeDoor(inside, door)));
            spawns.spawn(CUBE, FIRST_HALL, inside.getInstanceId());
        });
        at(inside, 19_900, () -> setTheStage(inside));
        show(inside, TombFilm.OPENING);
        at(inside, 20_000, () -> holdTheRaid(inside, PLAYERS_WATCH_THE_OPENING));
        at(inside, 32_750, () -> {
            tell(inside, GestureShown.of(run.actor(Actor.FRINTEZZA), 2));
            spawns.despawn(run.actor(Actor.DOLL_BEFORE_FRINTEZZA));
        });
        at(inside, 40_750, () -> greet(inside, 1, 2));
        at(inside, 41_150, () -> {
            greet(inside, 0, 3);
            showThePortraits(inside);
        });
        at(inside, 43_150, () -> tell(inside, GestureShown.of(run.actor(Actor.FRINTEZZA), 3)));
        at(inside, 49_650, () -> playThePrelude(inside));
        at(
                inside,
                68_150,
                () -> tell(
                        inside,
                        SkillAnimationPlayed.of(
                                run.actor(Actor.DOLL_WHERE_SCARLET_COMES),
                                run.actor(Actor.DOLL_ABOVE_THE_HALL),
                                STUN_OF_THE_BEGINNING.getSkillId(),
                                STUN_OF_THE_BEGINNING.getSkillLevel(),
                                5_800)));
        at(inside, 73_100, () -> tell(inside, GestureShown.of(bringScarlet(inside, FIRST_SHAPE, PLACE_OF_SCARLET), 3)));
        at(inside, 77_250, () -> playASong(run.actor(Actor.FRINTEZZA)));
        at(inside, 80_250, () -> {
            for (Portrait portrait : PORTRAITS) {
                final Npc hung = spawns.spawn(portrait.npcId(), portrait.place(), inside.getInstanceId());
                run.portraits.put(hung.getObjectId(), portrait);
            }
            spawns.despawn(run.actor(Actor.DOLL_ABOVE_THE_HALL));
            spawns.despawn(run.actor(Actor.DOLL_WHERE_SCARLET_COMES));
        });
        at(inside, 82_250, () -> beginTheFight(inside));
    }

    private void at(Npc inside, int millis, Runnable what) {
        tomb.timers(inside).after(Duration.ofMillis(millis), what);
    }

    private void show(Npc inside, List<Picture> film) {
        final Run run = tomb.of(inside);
        for (Picture picture : film) {
            at(
                    inside,
                    picture.atMillis(),
                    () -> tell(
                            inside,
                            CameraMoved.of(
                                            run.actor(picture.actor()),
                                            picture.distance(),
                                            picture.yaw() + (picture.fromHerFace() ? run.herFace : 0),
                                            picture.pitch(),
                                            picture.travelMillis(),
                                            picture.stayMillis())
                                    .inWidescreen()));
        }
    }

    private void tell(Npc inside, ViewEvent event) {
        Replication.tell(tomb.playersInside(inside), event);
    }

    private void setTheStage(Npc inside) {
        final Run run = tomb.of(inside);
        run.isSceneOn = true;
        run.keep(Actor.DOLL_BEFORE_FRINTEZZA, bringADoll(inside, DOLL, BEFORE_FRINTEZZA));
        final Npc above = bringADoll(inside, DOLL, MIDDLE_OF_HIS_HALL);
        scenes.changeHeight(above, HEIGHT_OF_THE_CAMERA);
        run.keep(Actor.DOLL_ABOVE_THE_HALL, above);
        run.keep(Actor.DOLL_WHERE_SCARLET_COMES, bringADoll(inside, DOLL_THAT_CASTS, MIDDLE_OF_HIS_HALL));

        final Npc frintezza = spawns.spawn(FRINTEZZA, PLACE_OF_FRINTEZZA, inside.getInstanceId());
        death.prevent(frintezza);
        hold(frintezza);
        run.keep(Actor.FRINTEZZA, frintezza);
        PORTRAITS.forEach(portrait -> bringADemon(inside, portrait));
    }

    private Npc bringADoll(Npc inside, int npcId, Location place) {
        final Npc doll = spawns.spawn(npcId, place, inside.getInstanceId());
        ai.letWander(doll, false);
        movements.immobilize(doll);
        death.prevent(doll);
        return doll;
    }

    private void bringADemon(Npc inside, Portrait portrait) {
        final Run run = tomb.of(inside);
        final Npc demon = spawns.spawn(portrait.demonId(), portrait.before(), inside.getInstanceId());
        run.demons.add(demon.getObjectId());
        if (run.isSceneOn) {
            hold(demon);
        }
    }

    private void greet(Npc inside, int... demons) {
        final Run run = tomb.of(inside);
        IntStream.of(demons).forEach(demon -> tell(inside, GestureShown.of(Run.find(run.demons.get(demon)), 1)));
    }

    /** Each half of the raid sees those on its own side. */
    private void showThePortraits(Npc inside) {
        final Npc west = bringADoll(inside, DOLL, WESTERN_PORTRAITS);
        final Npc east = bringADoll(inside, DOLL, EASTERN_PORTRAITS);
        final Map<Boolean, List<Player>> isWest = tomb.playersInside(inside).stream()
                .collect(Collectors.partitioningBy(player -> player.getX() < MIDDLE_OF_HIS_HALL.getX()));
        for (int stay : List.of(1_000, 10_000)) {
            Replication.tell(
                    isWest.get(true),
                    CameraMoved.of(west, 1_000, 118, 0, 0, stay).inWidescreen());
            Replication.tell(
                    isWest.get(false),
                    CameraMoved.of(east, 1_000, 62, 0, 0, stay).inWidescreen());
        }
        at(inside, 2_000, () -> {
            spawns.despawn(west);
            spawns.despawn(east);
        });
    }

    private void playThePrelude(Npc inside) {
        tell(inside, ScreenLineShown.of(NpcStringId.MOURNFUL_CHORALE_PRELUDE, Duration.ofSeconds(5)));
        tell(inside, SkillAnimationPlayed.of(tomb.of(inside).actor(Actor.FRINTEZZA), PRELUDE, 1, 34_000));
    }

    private Npc bringScarlet(Npc inside, int shape, Location place) {
        final Npc her = spawns.spawn(shape, place, inside.getInstanceId());
        death.prevent(her);
        hold(her);
        tomb.of(inside).keep(Actor.SCARLET, her);
        return her;
    }

    private void beginTheFight(Npc inside) {
        final Run run = tomb.of(inside);
        final Npc her = run.actor(Actor.SCARLET);
        endTheScene(run);
        movements.run(her);
        casting.cast(her, STUN_OF_THE_BEGINNING);
        beginTheSongs(run);
        callTheNextWave(inside);
    }

    /** The players need no word: each is held for the length of the scene, wherever they are by then. */
    private void endTheScene(Run run) {
        run.isSceneOn = false;
        Run.findAll(run.demons).forEach(this::release);
        final Npc her = run.actor(Actor.SCARLET);
        death.allow(her);
        release(her);
    }

    private void holdTheRaid(Npc inside, Duration time) {
        for (Player player : tomb.playersInside(inside)) {
            movements.hold(player);
            timers.with(player).after(time, () -> movements.release(player));
        }
    }

    private void hold(Npc npc) {
        ai.pause(npc);
        movements.immobilize(npc);
    }

    private void release(Npc npc) {
        ai.resume(npc);
        movements.letGo(npc);
    }

    private void callTheNextWave(Npc inside) {
        at(inside, (int) BETWEEN_TWO_WAVES.toMillis(), () -> {
            final Run run = tomb.of(inside);
            run.forgetTheFallen();
            for (Portrait portrait : List.copyOf(run.portraits.values())) {
                if (run.demons.size() <= MOST_DEMONS) {
                    bringADemon(inside, portrait);
                }
            }
            if (!run.portraits.isEmpty()) {
                callTheNextWave(inside);
            }
        });
    }

    private void dissolve(SkillSeen seen) {
        if ((seen.skill().getId() == DEWDROP_SKILL) && seen.targets().contains(seen.npc())) {
            death.kill(seen.npc(), seen.caster());
        }
    }

    private void beginTheSongs(Run run) {
        final Npc frintezza = run.actor(Actor.FRINTEZZA);
        run.songs = timers.with(frintezza);
        run.songs.every(BETWEEN_TWO_SONGS, () -> playASong(frintezza));
    }

    private void endTheSongs(Run run) {
        run.songs.cancelAll();
        breakOff(run.actor(Actor.FRINTEZZA));
    }

    private void breakOff(Npc frintezza) {
        tomb.of(frintezza).performance++;
        tell(frintezza, new CastCancelled(frintezza.getObjectId()));
    }

    private void playASong(Npc frintezza) {
        final Run run = tomb.of(frintezza);
        if (run.silentSongs > 0) {
            run.silentSongs--;
            return;
        }
        final int song = random().nextInt(SONGS.size()) + 1;
        final SkillHolder performance = new SkillHolder(PERFORMANCE, song);
        final SkillHolder melody = new SkillHolder(MELODY, song);
        tell(
                frintezza,
                ScreenLineShown.of(SONGS.get(song - 1), Duration.ofSeconds(4)).withEffect());
        tell(
                frintezza,
                SkillAnimationPlayed.of(
                        frintezza, PERFORMANCE, song, performance.getSkill().getHitTime()));
        final int begun = ++run.performance;
        tomb.timers(frintezza).after(UNTIL_A_SONG_IS_FELT, () -> {
            if (run.performance == begun) {
                feel(frintezza, melody);
            }
        });
    }

    private void feel(Npc frintezza, SkillHolder melody) {
        final List<? extends Creature> listeners = melody.getSkillLevel() <= SONGS_FOR_SCARLET
                ? List.of(tomb.of(frintezza).actor(Actor.SCARLET))
                : tomb.playersInside(frintezza);
        for (Creature listener : listeners) {
            if (!listener.isDead()) {
                casting.strike(frintezza, listener, melody);
            }
        }
    }

    /** This one, and he needs until after the next one to begin again. */
    private void breakTheSong(SkillSeen seen) {
        final Npc frintezza = seen.npc();
        if ((seen.skill().getId() == ARROW_SKILL) && seen.targets().contains(frintezza)) {
            breakOff(frintezza);
            tomb.of(frintezza).silentSongs = 1;
        }
    }

    private void changeWhenWounded(Attack hit) {
        final Npc her = hit.npc();
        final Run run = tomb.of(her);
        final double health = her.getCurrentHp() / her.getMaxHp();
        if (!run.hasBegunTheFirstChange && (health < FIRST_CHANGE_BELOW)) {
            run.hasBegunTheFirstChange = true;
            timers.with(her).after(A_MOMENT, () -> {
                casting.cast(her, CHANGE_OF_THE_FIRST_SHAPE);
                playASong(run.actor(Actor.FRINTEZZA));
            });
        }
        if (!run.hasBegunTheSecondChange && (health < SECOND_CHANGE_BELOW)) {
            run.hasBegunTheSecondChange = true;
            at(her, (int) A_MOMENT.toMillis(), () -> playTheChange(run.actor(Actor.FRINTEZZA)));
        }
    }

    /** She falls and rises again in her second shape, also when the raid has slain her meanwhile. */
    private void playTheChange(Npc frintezza) {
        final Run run = tomb.of(frintezza);
        final Npc her = run.actor(Actor.SCARLET);
        run.isSceneOn = true;
        holdTheRaid(frintezza, PLAYERS_WATCH_THE_CHANGE);
        Run.findAll(run.demons).forEach(this::hold);
        ai.breakOff(her);
        death.prevent(her);
        hold(her);
        endTheSongs(run);
        beginTheSongs(run);

        show(frintezza, TombFilm.CHANGE);
        at(frintezza, 2_000, () -> tell(frintezza, GestureShown.of(frintezza, 4)));
        at(frintezza, 9_000, () -> playThePrelude(frintezza));
        final Location place = her.getLocation();
        run.herFace = faceOf(place.getHeading());
        at(frintezza, 15_500, () -> death.kill(her, her));
        at(frintezza, 21_750, () -> spawns.despawn(her));
        at(frintezza, 22_650, () -> bringScarlet(frintezza, SECOND_SHAPE, place));
        at(frintezza, 30_800, () -> tell(frintezza, GestureShown.of(run.actor(Actor.SCARLET), 2)));
        at(frintezza, 39_800, () -> {
            endTheScene(run);
            playASong(frintezza);
        });
    }

    /** @param heading of 65536 to a full turn */
    private static int faceOf(int heading) {
        final int degrees = (int) (heading / 182.044444444);
        return Math.abs((heading < 32_768 ? 180 : 540) - degrees);
    }

    private void win(Npc her) {
        Reentries.lockRunOf(her);
        final Run run = tomb.of(her);
        final Npc frintezza = run.actor(Actor.FRINTEZZA);
        endTheSongs(run);
        death.killEach(Run.findAll(run.demons));
        death.killEach(Run.findAll(run.portraits.keySet()));
        tomb.endIn(her, TIME_TO_LEAVE);
        show(frintezza, TombFilm.END);
        at(frintezza, 10_400, () -> death.kill(frintezza, World.getPlayer(run.victor)));
        at(frintezza, 26_500, () -> ALL_DOORS.forEach(doors -> open(frintezza, doors)));
    }

    private static RandomGenerator random() {
        return ClockBridge.random();
    }
}
