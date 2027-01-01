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
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.SeedOfDestruction;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenLineShown.Position;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.GraciaSettings;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Pack;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/**
 * While the Seed of Destruction is under attack, a command channel fights its way through the fortress: the square with the Obelisk, the
 * corridors and the fortress behind the devices that hold their doors, and Tiat on her throne. While the seed is open, its soldier leads
 * everybody into the open one.
 */
public final class SeedOfDestruction implements Script {
    private static final int TEMPLATE_ID = 110;
    private static final int OPEN_WORLD = 0;
    /** The stage of the seed in which Tiat can be killed. */
    private static final int UNDER_ATTACK = 1;

    private static final int ALENOS = 32526;
    private static final int MOVING_DEVICE = 32601;
    private static final int OBELISK = 18776;
    private static final int GREAT_DEVICE = 18777;
    private static final int DEVICE_OF_THE_THRONE = 18778;
    private static final int PORTAL = 18696;
    private static final int TIAT = 29163;
    private static final int BODYGUARD = 29162;
    /** They stand in the whole dungeon and come through the portals. */
    private static final int[] WARRIORS = {
        22536, 22537, 22538, 22539, 22540, 22541, 22542, 22543, 22544, 22547, 22550, 22551, 22552, 22596
    };

    private static final int GREAT_DEVICES = 3;
    private static final int DEVICES_OF_THE_THRONE = 2;
    private static final int MOST_WARRIORS_OF_THE_PORTALS = 100;
    private static final int NEAR_THE_LEADER = 1_000;

    private static final Location PLACE_AT_THE_ENTRANCE = new Location(-242759, 219981, -9986);
    private static final Location IN_THE_OPEN_SEED = new Location(-245800, 220488, -12112);
    private static final Location PLACE_ON_THE_SQUARE = new Location(-245802, 220528, -12104);
    private static final Location PLACE_OF_TIAT = new Location(-250400, 207271, -11961, 16285);
    private static final Location BEFORE_THE_THRONE = new Location(-250403, 207273, -11952, 16384);
    private static final int ROOM_OF_THE_THRONE = 25253;

    /** Players break them on their way through the corridors. */
    private static final int[] SHIELDS_OF_THE_CORRIDORS = {
        12240005, 12240006, 12240007, 12240008, 12240009, 12240010, 12240013, 12240014, 12240015, 12240016, 12240017,
        12240018, 12240021, 12240022, 12240023, 12240024, 12240025, 12240026
    };
    /** And these on the way to the throne. */
    private static final int[] GATES_OF_THE_FORTRESS = {12240028, 12240029, 12240030};

    private static final int[] DOORS_TO_THE_SQUARE = {12240001, 12240002};
    private static final int[] DOORS_TO_THE_CORRIDORS = {12240003, 12240004, 12240011, 12240012, 12240019, 12240020};
    private static final int DOOR_TO_THE_FORTRESS = 12240027;
    private static final int DOOR_TO_THE_THRONE = 12240031;

    private static final SkillHolder REPENTANCE = new SkillHolder(5818, 1);
    private static final SkillHolder REVIVAL = new SkillHolder(181, 1);

    private static final Duration A_LINE_STAYS = Duration.ofSeconds(5);
    private static final Duration UNTIL_TIAT_APPEARS = Duration.ofSeconds(55);
    private static final Duration BETWEEN_TWO_WARRIORS = Duration.ofSeconds(30);
    private static final Duration UNTIL_THE_ENDING = Duration.ofMillis(250);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);

    /** One on the floor of the corridors. */
    private record LaidTrap(int npcId, Location place) {}

    private static final List<LaidTrap> TRAPS = List.of(
            new LaidTrap(18720, new Location(-245888, 213056, -12376)),
            new LaidTrap(18737, new Location(-245696, 212608, -12384)),
            new LaidTrap(18721, new Location(-245920, 212256, -12384)),
            new LaidTrap(18739, new Location(-245888, 211296, -12384)),
            new LaidTrap(18722, new Location(-245888, 211008, -12384)),
            new LaidTrap(18740, new Location(-245888, 209984, -12464)),
            new LaidTrap(18729, new Location(-245664, 209376, -12512)),
            new LaidTrap(18723, new Location(-246048, 209376, -12512)),
            new LaidTrap(18724, new Location(-246080, 208960, -12512)),
            new LaidTrap(18730, new Location(-246080, 208608, -12512)),
            new LaidTrap(18742, new Location(-245632, 208608, -12512)),
            new LaidTrap(18741, new Location(-245632, 208960, -12512)),
            new LaidTrap(18731, new Location(-246048, 207744, -12512)),
            new LaidTrap(18744, new Location(-246048, 207424, -12512)),
            new LaidTrap(18725, new Location(-245664, 207424, -12512)),
            new LaidTrap(18743, new Location(-245664, 207776, -12512)),
            new LaidTrap(18745, new Location(-245888, 206816, -12512)),
            new LaidTrap(18732, new Location(-243872, 206464, -12768)),
            new LaidTrap(18771, new Location(-243808, 206112, -12768)),
            new LaidTrap(18749, new Location(-243520, 206464, -12768)),
            new LaidTrap(18748, new Location(-243520, 206112, -12768)),
            new LaidTrap(18753, new Location(-242528, 206336, -12768)),
            new LaidTrap(18754, new Location(-242144, 206336, -12760)),
            new LaidTrap(18755, new Location(-242496, 206592, -12768)),
            new LaidTrap(18756, new Location(-242176, 206656, -12768)),
            new LaidTrap(18758, new Location(-242176, 206976, -12768)));

    /** How far the channel has come. */
    private enum Stage {
        ENTRANCE,
        SQUARE,
        SQUARE_CLEARED,
        OBELISK,
        CORRIDORS,
        FORTRESS,
        THRONE,
        WON
    }

    private static final class Run {
        private Stage stage = Stage.ENTRANCE;
        /** Who has to fall before the next stage begins. */
        private final Pack pack = new Pack();

        /** Of the kind this stage asks for. */
        private int destroyedDevices;

        private int warriorsOfThePortals;
        private boolean hasEnteredTheThrone;
        private boolean hasCalledTheWarriors;
    }

    private final app.l2nx.highfive.gracia.SeedOfDestruction seed;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Scenes scenes;
    private final Parties parties;
    private final ReflectionScope<Run> dungeon;

    SeedOfDestruction(
            app.l2nx.highfive.gracia.SeedOfDestruction seed,
            Reflections reflections,
            Timers timers,
            Spawns spawns,
            Movements movements,
            NpcAi ai,
            Casting casting,
            Scenes scenes,
            Parties parties) {
        this.seed = seed;
        this.timers = timers;
        this.spawns = spawns;
        this.movements = movements;
        this.ai = ai;
        this.casting = casting;
        this.scenes = scenes;
        this.parties = parties;
        dungeon = reflections.of(TEMPLATE_ID, Run.class, Run::new);
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ALENOS).talk(this::leadIn);
        dungeon.npc(on, MOVING_DEVICE).firstTalk(this::greet).talk(this::move);

        dungeon.npc(on, WARRIORS).kill(kill -> countInTurn(kill.npc()));
        dungeon.npc(on, OBELISK, GREAT_DEVICE, DEVICE_OF_THE_THRONE).spawn(ai::pause);
        dungeon.npc(on, OBELISK)
                .attack(blow -> defendTheObelisk(blow.npc()))
                .kill(kill -> openTheCorridors(kill.npc()));
        dungeon.npc(on, GREAT_DEVICE)
                .kill(kill -> countTheDevice(kill.npc(), Stage.CORRIDORS, GREAT_DEVICES, this::openTheFortress));
        dungeon.npc(on, DEVICE_OF_THE_THRONE)
                .kill(kill -> countTheDevice(kill.npc(), Stage.FORTRESS, DEVICES_OF_THE_THRONE, this::openTheThrone));

        on.zone(ROOM_OF_THE_THRONE).enter(visit -> approachTheThrone(visit.creature()));
        dungeon.npc(on, TIAT)
                .attack(this::callTheWarriors)
                .died(this::countTiat)
                .kill(kill -> win(kill.npc()));
        dungeon.npc(on, BODYGUARD).kill(kill -> bringBack(kill.npc()));
    }

    private void leadIn(Talk talk) {
        if (seed.isOpen()) {
            movements.teleport(talk.player(), IN_THE_OPEN_SEED, OPEN_WORLD);
        } else if (seed.stage() == UNDER_ATTACK) {
            attack(talk.player());
        }
    }

    private void attack(Player leader) {
        final GraciaSettings.Destruction settings = GameSettings.GRACIA.get().destruction();
        final List<Player> raid = parties.raidOf(leader);
        final EntryOutcome outcome = dungeon.enterTogether(
                leader,
                raid,
                PLACE_AT_THE_ENTRANCE,
                _ -> mayBegin(leader, settings),
                EntryRule.fromLevel(settings.minLevel()),
                EntryRule.near(NEAR_THE_LEADER));
        if (outcome != EntryOutcome.NEW) {
            return;
        }

        raid.forEach(member -> member.tell(ScriptText.WELCOME_TO_SEED_OF_DESTRUCTION));
        // The data leave all of these open.
        for (int door : DOORS_TO_THE_CORRIDORS) {
            dungeon.closeDoor(leader, door);
        }
        dungeon.closeDoor(leader, DOOR_TO_THE_FORTRESS);
        dungeon.closeDoor(leader, DOOR_TO_THE_THRONE);
        final int reflection = leader.getInstanceId();
        bringPack(reflection, "entranceHall", dungeon.of(leader).pack);
        bring(reflection, "entranceRoom");
        bringFixed(reflection, "entranceWalls");
    }

    private boolean mayBegin(Player leader, GraciaSettings.Destruction settings) {
        final MessageKey refusal = leader.isGM() ? null : refusalOf(leader, settings);
        if (refusal != null) {
            leader.tell(refusal);
        }
        return refusal == null;
    }

    /** @return {@code null} when the leader may begin */
    private MessageKey refusalOf(Player leader, GraciaSettings.Destruction settings) {
        if (leader.getParty() == null) {
            return MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER;
        }
        if (!leader.getParty().isInCommandChannel()) {
            return MessageKey.YOU_CANNOT_ENTER_BECAUSE_YOU_ARE_NOT_ASSOCIATED_WITH_THE_CURRENT_COMMAND_CHANNEL;
        }
        if (!parties.leadsRaid(leader)) {
            return MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER;
        }
        final int players = parties.raidOf(leader).size();
        return (players < settings.minPlayers()) || (players > settings.maxPlayers())
                ? MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT
                : null;
    }

    /** One by one: the large groups are too many for one pass of the world. */
    private void bring(int reflection, String group) {
        bring(reflection, group, _ -> {});
    }

    /** They do not leave their places. */
    private void bringFixed(int reflection, String group) {
        bring(reflection, group, movements::immobilize);
    }

    private void bringPack(int reflection, String group, Pack pack) {
        bring(reflection, group, npc -> pack.add(List.of(npc)));
    }

    /** Whoever can strike notices silent movement here. */
    private void bring(int reflection, String group, Consumer<Npc> each) {
        dungeon.spawnGroupInTurn(reflection, group, npc -> {
            if (npc.isAttackable()) {
                spawns.noticeSilentMove(npc);
            }
            each.accept(npc);
        });
    }

    private void greet(Talk talk) {
        switch (dungeon.of(talk.npc()).stage) {
            case ENTRANCE -> talk.openNothingToSay();
            case SQUARE -> talk.open("32601-1.htm");
            case WON -> talk.open("32601-3.htm");
            default -> talk.open("32601-2.htm");
        }
    }

    /** Its page has a link at these two stages only. */
    private void move(Talk talk) {
        switch (dungeon.of(talk.npc()).stage) {
            case SQUARE -> movements.teleport(talk.player(), PLACE_ON_THE_SQUARE);
            case WON ->
                movements.teleportNear(talk.player(), app.l2nx.highfive.gracia.SeedOfDestruction.BEFORE_THE_GATE);
            default -> greet(talk);
        }
    }

    /** Behind those of its pack who are still to come: none of them may be missed when the last who stands there falls. */
    private void countInTurn(Npc fallen) {
        dungeon.timers(fallen).inTurn(() -> countTheFallen(fallen));
    }

    private void countTheFallen(Npc fallen) {
        final Run run = dungeon.of(fallen);
        if (!run.pack.fell(fallen)) {
            return;
        }
        if (run.stage == Stage.ENTRANCE) {
            openTheSquare(fallen, run);
        } else if (run.stage == Stage.SQUARE) {
            run.stage = Stage.SQUARE_CLEARED;
        }
    }

    private void openTheSquare(Npc inside, Run run) {
        run.stage = Stage.SQUARE;
        show(inside, NpcStringId.THE_ENEMIES_HAVE_ATTACKED_EVERYONE_COME_OUT_AND_FIGHT_URGH);
        open(inside, DOORS_TO_THE_SQUARE);
        bringFixed(inside.getInstanceId(), "square");
        bringPack(inside.getInstanceId(), "squareMonsters", run.pack);
    }

    private void show(WorldObject inside, NpcStringId line) {
        Replication.tell(
                dungeon.playersInside(inside),
                ScreenLineShown.of(line, A_LINE_STAYS).at(Position.MIDDLE_CENTER));
    }

    private void open(Npc inside, int... doors) {
        for (int door : doors) {
            dungeon.openDoor(inside, door);
        }
    }

    /** With the first blow; fewer come when the square has been cleared. */
    private void defendTheObelisk(Npc obelisk) {
        final Run run = dungeon.of(obelisk);
        if ((run.stage == Stage.SQUARE) || (run.stage == Stage.SQUARE_CLEARED)) {
            bring(obelisk.getInstanceId(), run.stage == Stage.SQUARE ? "squareMonsters" : "squareHalf");
            run.stage = Stage.OBELISK;
        }
    }

    private void openTheCorridors(Npc obelisk) {
        final Run run = dungeon.of(obelisk);
        if (run.stage != Stage.OBELISK) {
            return;
        }

        run.stage = Stage.CORRIDORS;
        final int reflection = obelisk.getInstanceId();
        bringFixed(reflection, "corridorWalls");
        bring(reflection, "corridors");
        final TimerScope turns = dungeon.timers(obelisk);
        TRAPS.forEach(trap -> turns.inTurn(() -> spawns.layTrap(trap.npcId(), trap.place(), reflection)));
        turns.inTurn(() -> {
            open(obelisk, DOORS_TO_THE_CORRIDORS);
            dungeon.makeBreakable(obelisk, SHIELDS_OF_THE_CORRIDORS);
            show(obelisk, NpcStringId.OBELISK_HAS_COLLAPSED_DON_T_LET_THE_ENEMIES_JUMP_AROUND_WILDLY_ANYMORE);
        });
    }

    private void countTheDevice(Npc device, Stage stage, int needed, Consumer<Npc> goOn) {
        final Run run = dungeon.of(device);
        if (run.stage != stage) {
            return;
        }
        run.destroyedDevices++;
        if (run.destroyedDevices == needed) {
            run.destroyedDevices = 0;
            goOn.accept(device);
        }
    }

    private void openTheFortress(Npc device) {
        dungeon.of(device).stage = Stage.FORTRESS;
        final int reflection = device.getInstanceId();
        bring(reflection, "squareHalf");
        bringFixed(reflection, "scoutWalls");
        bring(reflection, "scoutPass");
        bring(reflection, "beforeTheFortress");
        bringFixed(reflection, "fortressWalls");
        bring(reflection, "fortress");
        dungeon.timers(device).inTurn(() -> {
            open(device, DOOR_TO_THE_FORTRESS);
            dungeon.makeBreakable(device, GATES_OF_THE_FORTRESS);
            show(device, NpcStringId.ENEMIES_ARE_TRYING_TO_DESTROY_THE_FORTRESS_EVERYONE_DEFEND_THE_FORTRESS);
        });
    }

    private void openTheThrone(Npc device) {
        dungeon.of(device).stage = Stage.THRONE;
        open(device, DOOR_TO_THE_THRONE);
    }

    /** The timer belongs to the run: whoever came first may have left. */
    private void approachTheThrone(Creature creature) {
        if (!creature.isPlayer() || !dungeon.isInside(creature)) {
            return;
        }
        final Run run = dungeon.of(creature);
        if ((run.stage != Stage.THRONE) || run.hasEnteredTheThrone) {
            return;
        }

        run.hasEnteredTheThrone = true;
        play(Movie.SC_BOSS_TIAT_OPENING, creature);
        final int reflection = creature.getInstanceId();
        dungeon.timers(creature).after(UNTIL_TIAT_APPEARS, () -> {
            bring(reflection, "throne");
            openPortals(reflection, "portals");
        });
    }

    private void play(Movie film, WorldObject inside) {
        scenes.forPlayers(dungeon.playersInside(inside)).movie(film);
    }

    private void openPortals(int reflection, String group) {
        bring(reflection, group, portal -> {
            movements.immobilize(portal);
            ai.pause(portal);
            timers.with(portal).every(BETWEEN_TWO_WARRIORS, () -> bringAWarrior(portal));
        });
    }

    private void bringAWarrior(Npc portal) {
        final Run run = dungeon.of(portal);
        if (portal.isDead()
                || (run.stage == Stage.WON)
                || (run.warriorsOfThePortals >= MOST_WARRIORS_OF_THE_PORTALS)
                || !isSomebodyThere(portal)) {
            return;
        }

        run.warriorsOfThePortals++;
        final int warriorId = WARRIORS[ClockBridge.random().nextInt(WARRIORS.length)];
        final Npc warrior = spawns.spawn(warriorId, portal.getSpawn(), portal.getInstanceId());
        spawns.noticeSilentMove(warrior);
        movements.runTo(warrior, BEFORE_THE_THRONE);
    }

    private boolean isSomebodyThere(Npc portal) {
        return dungeon.members(portal).stream()
                .anyMatch(member -> (member.getInstanceId() == portal.getInstanceId()) && !member.isDead());
    }

    /** Once, when Tiat has lost half of her health. */
    private void callTheWarriors(Attack blow) {
        final Npc tiat = blow.npc();
        final Run run = dungeon.of(tiat);
        if (run.hasCalledTheWarriors || tiat.isDead() || (tiat.getCurrentHp() >= (tiat.getMaxHp() / 2))) {
            return;
        }

        run.hasCalledTheWarriors = true;
        run.warriorsOfThePortals = 0;
        show(tiat, NpcStringId.COME_OUT_WARRIORS_PROTECT_SEED_OF_DESTRUCTION);
        casting.cast(tiat, REPENTANCE);
        casting.cast(tiat, REVIVAL);
        openPortals(tiat.getInstanceId(), "morePortals");
    }

    private boolean isTheThroneOpen(Npc inside) {
        return dungeon.of(inside).stage.compareTo(Stage.THRONE) >= 0;
    }

    private void bringBack(Npc guard) {
        if (dungeon.of(guard).stage != Stage.THRONE) {
            return;
        }
        final Npc next = spawns.spawn(BODYGUARD, guard.getSpawn(), guard.getInstanceId());
        ai.letWander(next, false);
        spawns.noticeSilentMove(next);
        spawns.joinRaid(next);
    }

    /** With the death itself: the run may be closed when the script hears of the kill. */
    private void countTiat(Npc tiat) {
        if (isTheThroneOpen(tiat)) {
            Reentries.lockRunOf(tiat);
            seed.countTiat();
        }
    }

    private void win(Npc tiat) {
        if (!isTheThroneOpen(tiat)) {
            return;
        }

        dungeon.of(tiat).stage = Stage.WON;
        final int reflection = tiat.getInstanceId();
        dungeon.clear(reflection);
        dungeon.endIn(tiat, TIME_TO_LEAVE);
        dungeon.closeOnceEmpty(tiat);
        dungeon.timers(tiat).after(UNTIL_THE_ENDING, () -> {
            play(Movie.SC_BOSS_TIAT_ENDING_SUCCES, tiat);
            dungeon.clear(reflection);
            spawns.spawn(MOVING_DEVICE, PLACE_OF_TIAT, reflection);
        });
    }
}
