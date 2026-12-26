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
package app.l2nx.highfive.scripts.instances.PailakaInjuredDragon;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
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
import app.l2nx.highfive.scripts.quests.Q00144_PailakaInjuredDragon.Q00144_PailakaInjuredDragon;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.random.RandomGenerator;
import lombok.Builder;

/**
 * @author Zoey76, Mobius
 */
public final class PailakaInjuredDragon implements Script {
    private static final int TEMPLATE_ID = 45;

    private static final int LATANA = 18660;
    private static final int SUPPORTER = 32512;
    private static final int MARK_OF_THE_FILM = 18605;

    private static final int MARK_OF_THE_STUN = 18661;
    private static final int CAMERA = 18603;
    private static final int CAMERA_OF_HER_DEATH = 18604;

    private static final int[] ANIMALS = {18637, 18643, 18647, 18651};
    private static final int INSTANT_SHIELD = 13032;
    private static final int HEALING_POTION = 13033;

    private static final int SPEAR = 13052;
    private static final int ENHANCED_SPEAR = 13053;
    private static final int FIRST_SCROLL = 13056;
    private static final int SECOND_SCROLL = 13057;
    private static final int SCROLL_PERCENT = 25;

    private static final List<Wall> WALLS = List.of(
            Wall.builder()
                    .mages(Map.of(18635, 18644, 18636, 18644, 18642, 18641))
                    .spear(SPEAR)
                    .scroll(FIRST_SCROLL)
                    .build(),
            Wall.builder()
                    .mages(Map.of(18653, 18640, 18654, 18648, 18646, 18648))
                    .spear(SPEAR)
                    .scroll(FIRST_SCROLL)
                    .build(),
            Wall.builder()
                    .mages(Map.of(18649, 18645, 18650, 18645, 18659, 18658))
                    .spear(ENHANCED_SPEAR)
                    .scroll(SECOND_SCROLL)
                    .build(),
            Wall.builder()
                    .mages(Map.of(18655, 18656, 18657, 18652))
                    .spear(ENHANCED_SPEAR)
                    .scroll(SECOND_SCROLL)
                    .build());
    private static final int WIDTH_OF_A_WALL = 700;
    private static final int BEHIND = 150;

    private static final Map<Integer, Location> BEFORE_THE_WALL = Map.of(
            200001, new Location(123167, -45743, -3023),
            200002, new Location(117783, -46398, -2560),
            200003, new Location(116791, -51556, -2584),
            200004, new Location(117993, -52505, -2480),
            200005, new Location(113226, -44080, -2776),
            200006, new Location(110326, -45016, -2444),
            200007, new Location(118341, -55951, -2280),
            200008, new Location(110127, -41562, -2332));

    private static final SkillHolder ELECTRIC_FLAME = new SkillHolder(5715, 1);
    private static final SkillHolder STUN = new SkillHolder(5716, 1);
    private static final SkillHolder FIRE_BREATH = new SkillHolder(5717, 1);
    private static final SkillHolder ANGER = new SkillHolder(5718, 1);
    private static final SkillHolder RISE_OF_LATANA = new SkillHolder(5759, 1);

    private static final int RETURN_THE_SPEAR = 4;

    private static final Location PLACE_OF_THE_FILM_MARK = new Location(105465, -41817, -1768);
    private static final Location PLACE_OF_THE_LAST_CAMERA = new Location(105974, -41794, -1784, 32768);
    private static final Duration FILM_MARK_STAYS = Duration.ofMinutes(1);

    private static final Duration BETWEEN_POSES = Duration.ofMillis(1500);
    private static final Duration BETWEEN_ROUNDS = Duration.ofSeconds(6);
    private static final Duration AFTER_A_LOGIN = Duration.ofSeconds(3);

    private static final int CLOSE = 100;
    private static final int CLOSE_CAST_PERCENT = 30;
    private static final int STUN_PERCENT = 50;
    private static final int STUN_RANGE = 900;
    private static final double ANGRY_BELOW = 0.3;
    private static final Duration ANGRY_AGAIN_AFTER = Duration.ofMinutes(2);

    private static final Film RISE = Film.builder()
            .pictures(List.of(
                    at(2010, from(600, 200, 5, 0, 10000).turning(-10, 8).angled(1, 1)),
                    at(4010, from(400, 200, 5, 4000, 10000).turning(-10, 8).angled(1, 0)),
                    at(8010, from(300, 195, 4, 1500, 10000).turning(-5, 10).angled(1, 0)),
                    at(9710, from(130, 2, 5, 0, 10000).angled(0, 1)),
                    at(11710, from(220, 0, 4, 800, 10000).turning(5, 10)),
                    at(13710, from(250, 185, 5, 4000, 10000).turning(-5, 10).angled(1, 0)),
                    at(17710, from(200, 0, 5, 2000, 10000).turning(0, 25)),
                    at(22240, from(300, -3, 5, 3500, 6000).turning(0, 6))))
            .cameraStays(Duration.ofSeconds(10))
            .build();
    private static final Film ANSWER_TO_A_BLOW = Film.builder()
            .pictures(List.of(
                    at(4010, from(250, 0, 6, 0, 10000).turning(2, 0).angled(0, 1)),
                    at(6010, from(230, 0, 5, 2000, 10000)),
                    at(8510, from(180, 175, 2, 1500, 10000).turning(0, 10).angled(1, 0)),
                    at(10010, from(300, 180, 5, 1500, 3000).turning(0, 6).angled(1, 0))))
            .cameraStays(Duration.ofSeconds(3))
            .build();
    private static final Film DEATH = Film.builder()
            .pictures(List.of(
                    at(1, from(450, 200, 3, 0, 10000).turning(-15, 20).angled(1, 1)),
                    at(101, from(350, 200, 5, 5600, 10000).turning(-15, 10).angled(1, 0)),
                    at(5701, from(360, 200, 5, 1000, 2000).turning(-15, 10).angled(1, 0))))
            .cameraStays(Duration.ofSeconds(10))
            .build();

    private final ReflectionScope<Object> altar;
    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);
    private final Quests quests;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Neighbours neighbours;
    private final Drops drops;
    private final Items items;
    private final Scenes scenes;

    @Builder(toBuilder = true)
    private record Wall(Map<Integer, Integer> mages, int spear, int scroll) {}

    @Builder(toBuilder = true)
    private record Film(List<Picture> pictures, Duration cameraStays) {
        private Duration length() {
            return pictures.getLast().at();
        }
    }

    @Builder(toBuilder = true)
    private record Picture(Duration at, CameraMoved view) {}

    private static final class Fight {
        private boolean begun;
        private boolean angry;
        private TimerScope timers;
        /** Renews her pose while a film runs: the client lets her lie down again whenever it draws her anew. */
        private TimerScope pose;
    }

    PailakaInjuredDragon(
            Reflections reflections,
            Quests quests,
            Timers timers,
            Spawns spawns,
            Movements movements,
            NpcAi ai,
            Casting casting,
            Neighbours neighbours,
            Drops drops,
            Items items,
            Scenes scenes) {
        altar = reflections.of(TEMPLATE_ID, Object.class, Object::new);
        this.quests = quests;
        this.timers = timers;
        this.spawns = spawns;
        this.movements = movements;
        this.ai = ai;
        this.casting = casting;
        this.neighbours = neighbours;
        this.drops = drops;
        this.items = items;
        this.scenes = scenes;
    }

    private static Picture at(int millis, CameraMoved view) {
        return new Picture(Duration.ofMillis(millis), view);
    }

    private static CameraMoved from(int distance, int yaw, int pitch, int travelMillis, int stayMillis) {
        return CameraMoved.builder()
                .distance(distance)
                .yaw(yaw)
                .pitch(pitch)
                .travel(Duration.ofMillis(travelMillis))
                .stay(Duration.ofMillis(stayMillis))
                .wide(true)
                .build();
    }

    @Override
    public void register(ScriptRegistration on) {
        for (Wall wall : WALLS) {
            altar.npc(on, toArray(wall.mages().keySet())).kill(kill -> avenge(wall, kill));
        }
        on.zone(toArray(BEFORE_THE_WALL.keySet())).enter(this::guardTheWall);
        altar.npc(on, ANIMALS).kill(this::dropAPotion);

        altar.npc(on, LATANA)
                .spawn(this::lieDown)
                .sees(this::notice)
                .attack(this::answerTheBlow)
                .died(this::breakOff)
                .kill(this::endTheFight);
    }

    private static int[] toArray(Collection<Integer> ids) {
        return ids.stream().mapToInt(Integer::intValue).toArray();
    }

    private void avenge(Wall wall, Kill kill) {
        final Npc fallen = kill.npc();
        final Player player = kill.player();
        if (items.has(player, wall.spear())
                && !items.has(player, wall.scroll())
                && (ClockBridge.random().nextInt(100) < SCROLL_PERCENT)) {
            items.giveQuestItem(player, wall.scroll(), 1);
        }

        final Npc mage =
                spawns.spawn(wall.mages().get(fallen.getId()), behind(fallen), fallen.getInstanceId(), false, true);
        ai.attack(mage, player, 1000);

        if (neighbours
                .of(fallen, WIDTH_OF_A_WALL, toArray(wall.mages().keySet()))
                .isEmpty()) {
            neighbours
                    .of(fallen, WIDTH_OF_A_WALL, toArray(wall.mages().values()))
                    .forEach(this::vanish);
        }
    }

    private static Location behind(Npc npc) {
        final int heading = npc.getSpawn().getHeading();
        final double back = Math.toRadians(LocationUtil.convertHeadingToDegree(heading) + 180);
        return new Location(
                (int) (npc.getX() + (BEHIND * Math.cos(back))),
                (int) (npc.getY() + (BEHIND * Math.sin(back))),
                npc.getZ(),
                heading);
    }

    private void vanish(Npc mage) {
        ai.breakOff(mage);
        spawns.despawn(mage);
    }

    private void guardTheWall(ZoneVisit visit) {
        if (!(visit.creature() instanceof Player player)
                || player.isDead()
                || player.isTeleporting()
                || !player.isOnline()
                || !altar.isInside(player)) {
            return;
        }
        World.forFirstVisibleObjectInRange(
                player,
                Npc.class,
                WIDTH_OF_A_WALL,
                npc -> npc.isMonster() && !npc.isDead() && !npc.isInvisible(),
                _ -> movements.teleport(player, BEFORE_THE_WALL.get(visit.zoneId())));
    }

    private void dropAPotion(Kill kill) {
        final RandomGenerator random = ClockBridge.random();
        final int potion = random.nextBoolean() ? INSTANT_SHIELD : HEALING_POTION;
        drops.drop(kill.npc(), kill.player(), potion, random.nextInt(1, 11));
    }

    /** She never follows anybody: from far away she casts instead. */
    private void lieDown(Npc latana) {
        ai.pause(latana);
        movements.immobilize(latana);
    }

    private void notice(Sight sight) {
        final Npc latana = sight.npc();
        // The sight is told later than it is seen: she may have died since.
        if (latana.isDead() || !(sight.seen() instanceof Player player)) {
            return;
        }
        final Fight fight = fights.of(latana);
        if (!fight.begun) {
            begin(latana, player, this::rise);
        } else {
            keepFighting(latana, player);
        }
    }

    private void keepFighting(Npc latana, Player player) {
        final Fight fight = fights.of(latana);
        if (!fight.timers.isRunning()) {
            fight.timers = timers.with(latana, player);
            fight.timers.every(AFTER_A_LOGIN, BETWEEN_ROUNDS, () -> fightOn(latana, player));
        }
    }

    private void answerTheBlow(Attack attack) {
        final Npc latana = attack.npc();
        if (latana.isDead()) {
            return;
        }
        final Player player = attack.player();
        final Fight fight = fights.of(latana);
        if (!fight.begun) {
            begin(latana, player, this::strikeBack);
        } else {
            keepFighting(latana, player);
        }
        if (fight.begun && !fight.angry && (latana.getCurrentHp() < (latana.getMaxHp() * ANGRY_BELOW))) {
            fight.angry = true;
            casting.cast(latana, player, ANGER);
            timers.with(latana).after(ANGRY_AGAIN_AFTER, () -> fight.angry = false);
        }
    }

    private void begin(Npc latana, Player player, BiConsumer<Npc, Player> opening) {
        final Fight fight = fights.of(latana);
        final QuestProgress progress = quests.of(player, Q00144_PailakaInjuredDragon.class);
        if (progress.isAtStep(RETURN_THE_SPEAR)) {
            makeRoomForTheSupporter(latana, player);
        } else if (progress.isStarted() || progress.isCompleted()) {
            fight.begun = true;
            fight.timers = timers.with(latana, player);
            fight.pose = timers.with(latana, player);
            player.tell(new SoundPlayed("BS08_A"));
            opening.accept(latana, player);
        }
    }

    private void makeRoomForTheSupporter(Npc latana, Player player) {
        final Fight fight = fights.of(latana);
        if ((fight.timers == null) || !fight.timers.isRunning()) {
            fight.timers = timers.with(latana, player);
            fight.timers.after(Duration.ofSeconds(1), () -> {
                bringTheSupporter(latana);
                spawns.despawn(latana);
            });
        }
    }

    private void bringTheSupporter(Npc latana) {
        spawns.spawn(
                SUPPORTER,
                new Location(latana.getX() + 100, latana.getY() + 100, latana.getZ()),
                latana.getInstanceId());
    }

    private void rise(Npc latana, Player player) {
        showTheFight(RISE, latana, player);
        final TimerScope fight = fights.of(latana).timers;
        fight.after(Duration.ofSeconds(1), () -> placeTheMark(latana));
        fight.after(Duration.ofSeconds(7), () -> {
            lookAtTheMark(latana, RISE_OF_LATANA);
            ai.resume(latana);
            ai.attack(latana, player, 1);
            keepThePose(latana);
        });
        fight.after(Duration.ofMillis(16700), () -> {
            scenes.takeFightingPose(latana);
            lookAtTheMark(latana, STUN);
        });
        fight.after(Duration.ofMillis(22730), () -> scenes.takeFightingPose(latana));
        fight.after(Duration.ofMillis(26730), () -> scenes.takeFightingPose(latana));
        fight.every(Duration.ofMillis(27730), BETWEEN_ROUNDS, () -> fightOn(latana, player));
    }

    private void strikeBack(Npc latana, Player player) {
        showTheFight(ANSWER_TO_A_BLOW, latana, player);
        final TimerScope fight = fights.of(latana).timers;
        fight.after(Duration.ofSeconds(1), () -> {
            keepThePose(latana);
            placeTheMark(latana);
        });
        fight.after(Duration.ofSeconds(3), () -> casting.cast(latana, latana, ELECTRIC_FLAME));
        fight.after(Duration.ofMillis(5500), () -> lookAtTheMark(latana, STUN));
        fight.every(Duration.ofMillis(17530), BETWEEN_ROUNDS, () -> fightOn(latana, player));
    }

    private void placeTheMark(Npc latana) {
        final Npc mark = spawns.spawn(MARK_OF_THE_FILM, PLACE_OF_THE_FILM_MARK, latana.getInstanceId());
        timers.with(mark).after(FILM_MARK_STAYS, () -> spawns.despawn(mark));
    }

    /** Only the look of the skill: nobody can attack the mark, so a real cast would find no target. */
    private void lookAtTheMark(Npc latana, SkillHolder skill) {
        final Npc mark = altar.find(latana, MARK_OF_THE_FILM);
        ai.aimAt(latana, mark);
        Replication.emit(
                latana,
                SkillAnimationPlayed.of(
                        latana,
                        mark,
                        skill.getSkillId(),
                        skill.getSkillLevel(),
                        skill.getSkill().getHitTime()));
    }

    private void keepThePose(Npc latana) {
        scenes.takeFightingPose(latana);
        fights.of(latana).pose.every(BETWEEN_POSES, () -> scenes.takeFightingPose(latana));
    }

    private void showTheFight(Film film, Npc latana, Player player) {
        final Npc camera = altar.find(latana, CAMERA);
        if (camera == null) {
            return;
        }
        show(film, camera, player);
        fights.of(latana).timers.after(film.length(), () -> {
            fights.of(latana).pose.cancelAll();
            ai.resume(latana);
            scenes.takeFightingPose(latana);
        });
    }

    private void show(Film film, Npc camera, Player player) {
        final TimerScope projector = timers.with(camera, player);
        for (Picture picture : film.pictures()) {
            final CameraMoved view =
                    picture.view().toBuilder().target(camera.getObjectId()).build();
            projector.after(picture.at(), () -> player.tell(view));
        }
        timers.with(camera).after(film.length().plus(film.cameraStays()), () -> spawns.despawn(camera));
    }

    private void fightOn(Npc latana, Player player) {
        if (hasLeft(latana, player)) {
            breakOff(latana);
            return;
        }
        ai.resume(latana);
        scenes.takeFightingPose(latana);
        final RandomGenerator random = ClockBridge.random();
        if (latana.calculateDistance2D(player) < CLOSE) {
            if (random.nextInt(100) < CLOSE_CAST_PERCENT) {
                casting.cast(latana, player, ELECTRIC_FLAME);
            } else {
                ai.attack(latana, player, 1000);
            }
        } else if (random.nextInt(100) < STUN_PERCENT) {
            stun(latana, player);
        } else {
            casting.cast(latana, player, FIRE_BREATH);
        }
    }

    private static boolean hasLeft(Npc latana, Player player) {
        return player.getInstanceId() != latana.getInstanceId();
    }

    private void stun(Npc latana, Player player) {
        final Npc mark = spawns.spawn(MARK_OF_THE_STUN, player.getLocation(), player.getInstanceId());
        if (latana.getTarget() instanceof Creature enemy) {
            ai.attack(latana, enemy, 10_000_000);
        }
        fights.of(latana).timers.after(Duration.ofMillis(2010), () -> {
            if (!hasLeft(latana, player) && (latana.calculateDistance2D(mark) <= STUN_RANGE)) {
                casting.cast(latana, player, STUN);
            }
        });
        timers.with(mark).after(Duration.ofMillis(5010), () -> spawns.despawn(mark));
    }

    private void breakOff(Npc latana) {
        final Fight fight = fights.of(latana);
        if (fight.begun) {
            fight.timers.cancelAll();
            fight.pose.cancelAll();
        }
    }

    private void endTheFight(Kill kill) {
        final Npc latana = kill.npc();
        // Told seconds after her death: by then all of them may have left the game.
        altar.members(latana).stream().findFirst().ifPresent(player -> {
            final Npc camera = spawns.spawn(CAMERA_OF_HER_DEATH, PLACE_OF_THE_LAST_CAMERA, latana.getInstanceId());
            show(DEATH, camera, player);
        });
        bringTheSupporter(latana);
    }
}
