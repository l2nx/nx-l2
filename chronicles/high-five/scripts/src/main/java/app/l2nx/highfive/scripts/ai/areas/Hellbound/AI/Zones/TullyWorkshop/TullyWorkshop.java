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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TullyWorkshop;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.npc.RaidBossStatus;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The ways through Tully's Workshop in the Steel Citadel, the rooms of its 6th and its 8th floor whose wardens call the servants of Darion,
 * and the 7th floor, where his three challengers wait.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class TullyWorkshop implements Script {
    private static final int DORIAN = 32373;
    private static final int AGENT = 32372;
    private static final int CUBIC = 32467;
    private static final int DARION = 25603;
    private static final int[] WARDENS = {22423, 22431};
    private static final int FIRST_SERVANT = 22405;
    private static final int SERVANTS_OF_A_FLOOR = 3;
    private static final int FLOORS_WITH_ROOMS = 2;
    private static final int TEMENIR = 25600;
    private static final int DRAXIUS = 25601;
    private static final int KIRETCENAH = 25602;
    private static final List<Integer> CHALLENGERS = List.of(KIRETCENAH, TEMENIR, DRAXIUS);
    private static final int OCULAR_SERVITOR = 25596;
    /** Whoever strikes them from another level is brought to them. */
    private static final int[] MONSTERS_THAT_FETCH = {22377, 22378, 22379, 22383};

    private static final int ANOTHER_LEVEL = 150;

    private static final Map<Integer, List<Integer>> DOORS_OF_A_GATEKEEPER = Map.ofEntries(
            Map.entry(18445, List.of(19260001, 19260002)),
            Map.entry(18446, List.of(19260003)),
            Map.entry(18447, List.of(19260003, 19260004, 19260005)),
            Map.entry(18448, List.of(19260006, 19260007)),
            Map.entry(18449, List.of(19260007, 19260008)),
            Map.entry(18450, List.of(19260010)),
            Map.entry(18451, List.of(19260011, 19260012)),
            Map.entry(18452, List.of(19260009, 19260011)),
            Map.entry(18453, List.of(19260014, 19260023, 19260013)),
            Map.entry(18454, List.of(19260015, 19260023)),
            Map.entry(18455, List.of(19260016)),
            Map.entry(18456, List.of(19260017, 19260018)),
            Map.entry(18457, List.of(19260021, 19260020)),
            Map.entry(18458, List.of(19260022)),
            Map.entry(18459, List.of(19260018)),
            Map.entry(18460, List.of(19260051)),
            Map.entry(18461, List.of(19260052)));
    private static final int GATEKEEPER_WHO_STANDS_TWICE = 18455;
    private static final int PLACE_OF_THE_SECOND = -14610;
    private static final List<Integer> DOORS_OF_THE_SECOND = List.of(19260019);

    private static final Location BEHIND_DORIAN = new Location(-13400, 272827, -15300);
    private static final int NEAR_DORIAN = 300;
    private static final Map<Integer, Location> WAYS_UP = Map.of(
            32753, new Location(-12700, 273340, -13600),
            32754, new Location(-13246, 275740, -11936),
            32755, new Location(-12798, 273458, -10496),
            32756, new Location(-13500, 275912, -9032));
    private static final Map<Integer, Location> WAYS_DOWN = Map.of(
            32754, new Location(-12894, 273900, -15296),
            32755, new Location(-12718, 273490, -13600),
            32756, new Location(-13246, 275740, -11936));
    private static final int NEAR_A_DEVICE = 4_000;

    private static final Location SIXTH_FLOOR = new Location(-12176, 279696, -13596);
    private static final Location SEVENTH_FLOOR = new Location(-12501, 281397, -11936);
    private static final Location EIGHTH_FLOOR = new Location(-12176, 279696, -10492);
    private static final Location ROOF = new Location(21935, 243923, 11088);
    private static final Location CUBIC_OF_THE_SIXTH_FLOOR = new Location(-12752, 279696, -13596);
    private static final Location CUBIC_OF_THE_EIGHTH_FLOOR = new Location(-12752, 279696, -10492);
    private static final int AT_ITS_PLACE = 100;
    private static final int NEAR_A_CUBIC = 3_000;
    /** Whoever of the party is no farther than that is taken along. */
    private static final int TAKEN_ALONG = 6_000;

    private static final List<Room> ROOMS = List.of(
            Room.builder()
                    .floor(0)
                    .number(0)
                    .zone(200012)
                    .servant(new Location(-13214, 278493, -13601))
                    .agent(new Location(-13312, 279172, -13599))
                    .build(),
            Room.builder()
                    .floor(0)
                    .number(1)
                    .zone(200013)
                    .servant(new Location(-11727, 280711, -13601))
                    .agent(new Location(-11696, 280208, -13599))
                    .build(),
            Room.builder()
                    .floor(0)
                    .number(2)
                    .zone(200014)
                    .servant(new Location(-13562, 280175, -13601))
                    .agent(new Location(-13008, 280496, -13599))
                    .build(),
            Room.builder()
                    .floor(0)
                    .number(3)
                    .zone(200015)
                    .servant(new Location(-11514, 278592, -13601))
                    .agent(new Location(-11984, 278880, -13599))
                    .build(),
            Room.builder()
                    .floor(1)
                    .number(0)
                    .zone(200016)
                    .servant(new Location(-13370, 278459, -10497))
                    .agent(new Location(-13312, 279172, -10492))
                    .build(),
            Room.builder()
                    .floor(1)
                    .number(1)
                    .zone(200017)
                    .servant(new Location(-11984, 280894, -10497))
                    .agent(new Location(-11696, 280208, -10492))
                    .build(),
            Room.builder()
                    .floor(1)
                    .number(2)
                    .zone(200018)
                    .servant(new Location(-14050, 280312, -10497))
                    .agent(new Location(-13008, 280496, -10492))
                    .build(),
            Room.builder()
                    .floor(1)
                    .number(3)
                    .zone(200019)
                    .servant(new Location(-11559, 278725, -10495))
                    .agent(new Location(-11984, 278880, -10492))
                    .build());
    private static final int ROOMS_OF_A_FLOOR = ROOMS.size() / FLOORS_WITH_ROOMS;
    /** By the floor: so many wardens of a room have to fall before it calls a servant. */
    private static final int[] WARDENS_FOR_A_SERVANT = {7, 10};

    private static final Duration SERVANT_WAITS = Duration.ofMinutes(3);
    private static final Duration AGENT_WAITS = Duration.ofMinutes(3);
    private static final int LIFE_DRAIN_OF_A_SERVANT = 5392;
    private static final int LIFE_DRAIN_OF_TEMENIR = 5331;

    private static final Location PLACE_OF_THE_AGENT = new Location(-12527, 279714, -11622, 16384);
    private static final SkillHolder BLESSING = new SkillHolder(5526, 1);
    private static final int NEAR_THE_AGENT = 400;
    private static final Duration UNTIL_THE_AGENT_GOES = Duration.ofMinutes(1);
    private static final int TAKEN_BY_THE_AGENT = 300;
    private static final int HATE_FOR_A_REFUSAL = 999;
    private static final Duration FIGHT_LASTS = Duration.ofMinutes(20);
    private static final Duration UNTIL_THE_CUBIC_COMES = Duration.ofMinutes(1);
    private static final Duration CUBIC_STAYS = Duration.ofMinutes(10);
    private static final int TAKEN_BY_THE_CUBIC = 500;
    private static final Duration UNTIL_THE_FLOOR_FILLS = Duration.ofMinutes(2);

    /** Of all his health, with each blow at a friend. */
    private static final double SHARE_OF_DRAXIUS = 0.0001;

    private static final SkillHolder HEAL = new SkillHolder(4065, 11);
    private static final int REACH_OF_THE_HEAL = 1_100;

    private static final List<Stand> MONSTERS_OF_THE_SEVENTH_FLOOR = List.of(
            new Stand(KIRETCENAH, new Location(-12528, 279488, -11622, 16384)),
            new Stand(TEMENIR, new Location(-12736, 279681, -11622, 0)),
            new Stand(DRAXIUS, new Location(-12324, 279681, -11622, 32768)),
            new Stand(25599, new Location(-12281, 281497, -11935, 49151)),
            new Stand(25599, new Location(-11903, 281488, -11934, 49151)),
            new Stand(25599, new Location(-11966, 277935, -11936, 16384)),
            new Stand(25599, new Location(-12334, 277935, -11936, 16384)),
            new Stand(25599, new Location(-12739, 277935, -11936, 16384)),
            new Stand(25599, new Location(-13063, 277934, -11936, 16384)),
            new Stand(25599, new Location(-13077, 281506, -11935, 49151)),
            new Stand(25599, new Location(-12738, 281503, -11935, 49151)),
            new Stand(25597, new Location(-11599, 281323, -11933, -23808)),
            new Stand(25597, new Location(-11381, 281114, -11934, -23808)),
            new Stand(25597, new Location(-11089, 280819, -11934, -23808)),
            new Stand(25597, new Location(-10818, 280556, -11934, -23808)),
            new Stand(25597, new Location(-10903, 278798, -11934, 25680)),
            new Stand(25597, new Location(-11134, 278558, -11934, 25680)),
            new Stand(25597, new Location(-11413, 278265, -11934, 25680)),
            new Stand(25597, new Location(-11588, 278072, -11935, 25680)),
            new Stand(25597, new Location(-13357, 278058, -11935, 9068)),
            new Stand(25597, new Location(-13617, 278289, -11935, 9068)),
            new Stand(25597, new Location(-13920, 278567, -11935, 9068)),
            new Stand(25597, new Location(-14131, 278778, -11936, 9068)),
            new Stand(25597, new Location(-14184, 280545, -11936, -7548)),
            new Stand(25597, new Location(-13946, 280792, -11936, -7548)),
            new Stand(25597, new Location(-13626, 281105, -11936, -7548)),
            new Stand(25597, new Location(-13386, 281360, -11935, -7548)),
            new Stand(25598, new Location(-10697, 280244, -11936, 32768)),
            new Stand(25598, new Location(-10702, 279926, -11936, 32768)),
            new Stand(25598, new Location(-10722, 279470, -11936, 32768)),
            new Stand(25598, new Location(-10731, 279126, -11936, 32768)),
            new Stand(25598, new Location(-14284, 279140, -11936, 0)),
            new Stand(25598, new Location(-14286, 279464, -11936, 0)),
            new Stand(25598, new Location(-14290, 279909, -11935, 0)),
            new Stand(25598, new Location(-14281, 280229, -11936, 0)));
    private static final Set<Integer> KINDS_OF_THE_SEVENTH_FLOOR =
            MONSTERS_OF_THE_SEVENTH_FLOOR.stream().map(Stand::npcId).collect(Collectors.toUnmodifiableSet());

    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final Speech speech;
    private final Neighbours neighbours;
    private final Parties parties;

    private final Life world = Lives.begin();
    private final ScriptState<Rooms> rooms = ScriptState.of(Rooms.class, Rooms::new);
    private final ScriptState<SeventhFloor> seventhFloors = ScriptState.of(SeventhFloor.class, SeventhFloor::new);
    private final ScriptState<Servant> servants = ScriptState.of(Servant.class, Servant::new);

    private record Stand(int npcId, Location place) {}

    /**
     * @param floor 0 for the 6th, 1 for the 8th
     * @param number on its floor, from 0 on
     * @param servant where a servant appears that the room has called
     */
    @Builder(toBuilder = true)
    private record Room(int floor, int number, int zone, Location servant, Location agent) {}

    /** Both floors with rooms: they share the turn of the servants and have one servant or agent at a time. */
    private static final class Rooms {
        /** By floor and room. */
        private final int[][] slainWardens = {drawWardens(0), drawWardens(1)};

        private int turn;
        private boolean servantMayCome = true;
        private boolean agentIsThere;
    }

    private static final class SeventhFloor {
        /** The handles of its monsters; some may be gone. */
        private final List<Integer> monsters = new ArrayList<>();

        private int slainChallengers;
        /** {@code null} until the fight begins. */
        private TimerScope fight;

        /** The handle of the one that waits there, 0 for none. It stays while the floor fills again. */
        private int agent;
    }

    private static final class Servant {
        /** The one that has called it: its own place may lie outside of the zone. {@code null} for a servant nobody has called. */
        private Room room;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(this::fillTheSeventhFloor);
        registerTheWays(on);

        on.npc(WARDENS).kill(kill -> countTheWarden(kill.npc()));
        on.npc(servantIds()).kill(this::servantSlain).castFinished(this::drain);
        on.npc(AGENT)
                .firstTalk(this::meetTheAgent)
                .pages("32372-02a.htm", "32372-02b.htm", "32372-02c.htm")
                .link("despawn_agent", click -> sendTheAgentAway(click.npc()))
                .link("tele_to_7th_floor", this::leadToTheSeventhFloor)
                .link("buff", this::bless)
                .link("refuse", this::refuse)
                .castFinished(this::blessed);
        on.npc(CHALLENGERS.stream().mapToInt(Integer::intValue).toArray())
                .attack(blow -> helpTheStruck(blow.npc()))
                .calledForHelp(call -> defend(call.npc()))
                .kill(kill -> countTheChallenger(kill.npc()));
        on.npc(TEMENIR).castFinished(this::recover);
    }

    private void registerTheWays(ScriptRegistration on) {
        on.npc(DORIAN).link("enter", this::leadIn);
        on.npc(DOORS_OF_A_GATEKEEPER.keySet().stream()
                        .mapToInt(Integer::intValue)
                        .toArray())
                .firstTalk(talk -> talk.open(
                        talk.player().getPlayerClass().equalsOrChildOf(PlayerClass.MAESTRO)
                                ? "doorman-01c.htm"
                                : "doorman-01.htm"))
                .link("open", click -> openTheDoors(click.npc()));
        WAYS_UP.forEach((device, place) -> on.npc(device).link("up", click -> lift(click, place)));
        WAYS_DOWN.forEach((device, place) -> on.npc(device).link("down", click -> lift(click, place)));
        on.npc(CUBIC)
                .firstTalk(this::showTheCubic)
                .link("cube68_tp_0", click -> travel(click, SIXTH_FLOOR))
                .link("cube68_tp_1", click -> travel(click, EIGHTH_FLOOR))
                .link("cube68_tp_2", click -> travel(click, ROOF));
        on.npc(MONSTERS_THAT_FETCH).attack(this::fetch);
    }

    private static int[] servantIds() {
        return IntStream.range(FIRST_SERVANT, FIRST_SERVANT + (FLOORS_WITH_ROOMS * SERVANTS_OF_A_FLOOR))
                .toArray();
    }

    private static boolean isNear(int reach, Player player, Npc npc) {
        return LocationUtil.checkIfInRange(reach, player, npc, true);
    }

    private boolean leadsNoParty(Player player) {
        return (player.getParty() == null) || !parties.leadsParty(player);
    }

    /** For a player who is in a party. */
    private boolean refusesWhoDoesNotLead(Player player) {
        if (parties.leadsParty(player)) {
            return false;
        }
        player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
        return true;
    }

    private void takeAlong(Player leader, Npc npc, int reach, Location place) {
        // All of them before the first one goes.
        parties.partyOf(leader).stream()
                .filter(member -> isNear(reach, member, npc))
                .toList()
                .forEach(member -> movements.teleportNear(member, place));
    }

    private void leadIn(Click click) {
        final Player player = click.player();
        if (leadsNoParty(player)) {
            click.open("32373-02a.htm");
        } else if (parties.partyOf(player).stream().allMatch(member -> isNear(NEAR_DORIAN, member, click.npc()))) {
            takeAlong(player, click.npc(), NEAR_DORIAN, BEHIND_DORIAN);
        } else {
            click.open("32373-02.htm");
        }
    }

    /** They close by themselves, two minutes after the last time by their data. */
    private static void openTheDoors(Npc npc) {
        final List<Integer> doors = (npc.getId() == GATEKEEPER_WHO_STANDS_TWICE) && (npc.getX() == PLACE_OF_THE_SECOND)
                ? DOORS_OF_THE_SECOND
                : DOORS_OF_A_GATEKEEPER.get(npc.getId());
        doors.forEach(door -> Doors.open(Doors.get(door)));
    }

    private void lift(Click click, Location place) {
        final Player player = click.player();
        if (player.getParty() == null) {
            player.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
        } else if (!refusesWhoDoesNotLead(player)) {
            if (isNear(NEAR_A_DEVICE, player, click.npc())) {
                takeAlong(player, click.npc(), NEAR_A_DEVICE, place);
            } else {
                player.tell(MessageKey.YOU_ARE_TOO_FAR_FROM_THE_NPC_FOR_THAT_TO_WORK);
            }
        }
    }

    private void showTheCubic(Talk talk) {
        if (talk.npc().isInsideRadius3D(CUBIC_OF_THE_SIXTH_FLOOR, AT_ITS_PLACE)) {
            talk.open("32467-01.htm");
        } else if (talk.npc().isInsideRadius3D(CUBIC_OF_THE_EIGHTH_FLOOR, AT_ITS_PLACE)) {
            talk.open("32467-02.htm");
        } else {
            talk.open("32467-03.htm");
        }
    }

    private void travel(Click click, Location place) {
        final Player player = click.player();
        if (player.getParty() == null) {
            movements.teleport(player, place);
        } else if (!refusesWhoDoesNotLead(player)) {
            if (isNear(NEAR_A_CUBIC, player, click.npc())) {
                takeAlong(player, click.npc(), TAKEN_ALONG, place);
            } else {
                click.open("32467-04.htm");
            }
        }
    }

    private void fetch(Attack blow) {
        final Npc monster = blow.npc();
        if (Math.abs(monster.getZ() - blow.player().getZ()) > ANOTHER_LEVEL) {
            ai.forgetHate(monster);
            movements.teleport(blow.player(), new Location(monster.getX() + 50, monster.getY() - 50, monster.getZ()));
        }
    }

    private static int[] drawWardens(int floor) {
        final RandomGenerator random = ClockBridge.random();
        return IntStream.range(0, ROOMS_OF_A_FLOOR)
                .map(_ -> random.nextInt(WARDENS_FOR_A_SERVANT[floor]))
                .toArray();
    }

    /** @return {@code null} for one that does not belong into a room */
    private static Room roomOf(Npc npc) {
        return ROOMS.stream()
                .filter(room ->
                        ZoneManager.getInstance().getZoneById(room.zone()).isInsideZone(npc.getSpawn()))
                .findFirst()
                .orElse(null);
    }

    private void countTheWarden(Npc warden) {
        final Room room = roomOf(warden);
        if (room == null) {
            return;
        }
        final Rooms state = rooms.of(world);
        final int[] slain = state.slainWardens[room.floor()];
        slain[room.number()]++;
        if (state.servantMayCome) {
            final int fullest = fullest(slain);
            if (slain[fullest] >= WARDENS_FOR_A_SERVANT[room.floor()]) {
                callAServant(state, ROOMS.get((room.floor() * ROOMS_OF_A_FLOOR) + fullest));
            }
        }
    }

    /** @return the first of equals */
    private static int fullest(int[] slain) {
        int fullest = 0;
        for (int i = 1; i < slain.length; i++) {
            if (slain[i] > slain[fullest]) {
                fullest = i;
            }
        }
        return fullest;
    }

    private void callAServant(Rooms state, Room room) {
        state.servantMayCome = false;
        final int servantId = FIRST_SERVANT + (room.floor() * SERVANTS_OF_A_FLOOR) + state.turn;
        final Npc servant = spawns.spawn(servantId, room.servant());
        servants.of(servant).room = room;
        sendTheServantAwayLater(state, servant);
    }

    private void sendTheServantAwayLater(Rooms state, Npc servant) {
        timers.with(servant).after(SERVANT_WAITS, () -> {
            if (servant.isDead()) {
                return;
            }
            final Intention intention = ai.intentionOf(servant);
            if ((intention == Intention.ATTACK)
                    || (intention == Intention.CAST)
                    || (servant.getCurrentHp() != servant.getMaxHp())) {
                sendTheServantAwayLater(state, servant);
            } else {
                state.servantMayCome = true;
                spawns.despawn(servant);
            }
        });
    }

    private void servantSlain(Kill kill) {
        final Npc servant = kill.npc();
        final Rooms state = rooms.of(world);
        final Room room = servants.of(servant).room;
        if ((room != null) && !state.agentIsThere) {
            state.servantMayCome = true;
            if (state.turn == (SERVANTS_OF_A_FLOOR - 1)) {
                state.turn = 0;
                state.slainWardens[room.floor()] = drawWardens(room.floor());
                bringTheAgent(state, room);
            } else {
                goOn(state, room);
            }
        }
        if ((numberOf(servant) % SERVANTS_OF_A_FLOOR) == 0) {
            speech.shout(servant, NpcStringId.I_FAILED_PLEASE_FORGIVE_ME_DARION);
        } else {
            speech.shout(
                    servant,
                    NpcStringId.S1_I_LL_BE_BACK_DON_T_GET_COMFORTABLE,
                    kill.player().getName());
        }
    }

    private static void goOn(Rooms state, Room room) {
        final RandomGenerator random = ClockBridge.random();
        final int[] slain = state.slainWardens[room.floor()];
        for (int i = 0; i < slain.length; i++) {
            slain[i] = i == room.number() ? 0 : (slain[i] + 1) * random.nextInt(3);
        }
        if (random.nextInt(1_000) > 500) {
            state.turn++;
        }
    }

    /** From 1 on, those of the 6th floor first. */
    private static int numberOf(Npc servant) {
        return (servant.getId() - FIRST_SERVANT) + 1;
    }

    private void drain(Cast cast) {
        if (cast.skill().getId() != LIFE_DRAIN_OF_A_SERVANT) {
            return;
        }
        final Npc servant = cast.npc();
        final Player player = cast.target();
        speech.say(servant, NpcStringId.S1_THANK_YOU_FOR_GIVING_ME_YOUR_LIFE, player.getName());
        death.wound(player, (int) (player.getCurrentHp() / numberOf(servant)), null);
        Health.setHp(servant, (servant.getCurrentHp() + 10) - numberOf(servant));
    }

    private void bringTheAgent(Rooms state, Room room) {
        if (RaidBossSpawnManager.getInstance().getRaidBossStatusId(DARION) != RaidBossStatus.ALIVE) {
            return;
        }
        state.agentIsThere = true;
        state.servantMayCome = false;
        final Npc agent = spawns.spawn(AGENT, room.agent());
        timers.with(agent).after(AGENT_WAITS, () -> sendTheAgentAway(agent));
    }

    private void sendTheAgentAway(Npc agent) {
        final Rooms state = rooms.of(world);
        state.agentIsThere = false;
        state.servantMayCome = true;
        spawns.despawn(agent);
    }

    private void meetTheAgent(Talk talk) {
        final Player player = talk.player();
        if (leadsNoParty(player)) {
            talk.open("32372-01a.htm");
        } else {
            talk.open(roomOf(talk.npc()) == null ? "32372-02.htm" : "32372-01.htm");
        }
    }

    private void leadToTheSeventhFloor(Click click) {
        final Player player = click.player();
        if (!rooms.of(world).agentIsThere) {
            return;
        }
        if (player.getParty() == null) {
            movements.teleport(player, SEVENTH_FLOOR);
        } else if (refusesWhoDoesNotLead(player)) {
            return;
        } else {
            takeAlong(player, click.npc(), TAKEN_ALONG, SEVENTH_FLOOR);
        }
        final SeventhFloor floor = seventhFloors.of(world);
        if (floor.agent == 0) {
            floor.agent = spawns.spawn(AGENT, PLACE_OF_THE_AGENT).getObjectId();
        }
    }

    private void fillTheSeventhFloor() {
        final SeventhFloor floor = seventhFloors.of(world);
        floor.slainChallengers = 0;
        floor.fight = null;
        final TimerScope turns = timers.with(world);
        for (Stand stand : MONSTERS_OF_THE_SEVENTH_FLOOR) {
            turns.inTurn(() -> floor.monsters.add(
                    spawns.spawn(stand.npcId(), stand.place()).getObjectId()));
        }
    }

    /** The handle may belong to something else once its monster is gone. */
    private static void forEachStanding(SeventhFloor floor, Consumer<Npc> action) {
        for (int handle : floor.monsters) {
            if ((World.findObject(handle) instanceof Npc npc)
                    && KINDS_OF_THE_SEVENTH_FLOOR.contains(npc.getId())
                    && !npc.isDead()) {
                action.accept(npc);
            }
        }
    }

    private void bless(Click click) {
        final Npc agent = click.npc();
        final Player player = click.player();
        if (agent.getObjectId() != seventhFloors.of(world).agent) {
            return;
        }
        if (leadsNoParty(player)) {
            click.open("32372-01a.htm");
            return;
        }
        final List<Player> party = parties.partyOf(player);
        if (!party.stream().allMatch(member -> isNear(NEAR_THE_AGENT, member, agent))) {
            click.open("32372-01b.htm");
            return;
        }
        party.forEach(member -> casting.cast(agent, member, BLESSING));
        leaveAfterTheBlessing(agent);
    }

    private void leaveAfterTheBlessing(Npc agent) {
        timers.with(agent).after(UNTIL_THE_AGENT_GOES, () -> {
            sendToTheEighthFloor(agent, TAKEN_BY_THE_AGENT);
            seventhFloors.of(world).agent = 0;
            spawns.despawn(agent);
        });
    }

    private void sendToTheEighthFloor(Npc npc, int reach) {
        final Location place = npc.getLocation();
        final List<Player> near = new ArrayList<>();
        neighbours.forEach(npc, reach, Player.class, near::add);
        Parting.sendAway(
                near,
                player -> player.isInsideRadius3D(place, reach),
                player -> movements.teleportNear(player, EIGHTH_FLOOR));
    }

    private void blessed(Cast cast) {
        if (cast.skill().getId() == BLESSING.getSkillId()) {
            movements.teleportNear(cast.target(), ROOF);
        }
    }

    private void refuse(Click click) {
        final Npc agent = click.npc();
        final SeventhFloor floor = seventhFloors.of(world);
        if (agent.getObjectId() != floor.agent) {
            return;
        }
        final Player player = click.player();
        forEachStanding(floor, npc -> {
            if (CHALLENGERS.contains(npc.getId())) {
                giveServitors(npc);
                final Player victim =
                        player.getParty() == null ? player : player.getParty().getRandomPlayer();
                if (!victim.isDead()) {
                    ai.attack(npc, victim, HATE_FOR_A_REFUSAL);
                }
            }
        });
        floor.agent = 0;
        spawns.despawn(agent);
        beginTheFight(floor);
    }

    private void defend(Npc challenger) {
        giveServitors(challenger);
        final SeventhFloor floor = seventhFloors.of(world);
        if (floor.fight != null) {
            return;
        }
        beginTheFight(floor);
        if (World.findObject(floor.agent) instanceof Npc agent && (agent.getId() == AGENT)) {
            spawns.despawn(agent);
        }
        floor.agent = 0;
    }

    private void helpTheStruck(Npc struck) {
        final SeventhFloor floor = seventhFloors.of(world);
        if (struck.isDead() || !floor.monsters.contains(struck.getObjectId())) {
            return;
        }
        forEachStanding(floor, helper -> {
            if (helper == struck) {
                return;
            }
            if (helper.getId() == DRAXIUS) {
                shareHealth(helper, struck);
            } else if ((helper.getId() == KIRETCENAH)
                    && !helper.isCastingNow()
                    && helper.isInsideRadius3D(struck, REACH_OF_THE_HEAL)) {
                casting.cast(helper, struck, HEAL);
            }
        });
    }

    private static void shareHealth(Npc draxius, Npc friend) {
        final double share = draxius.getMaxHp() * SHARE_OF_DRAXIUS;
        if (draxius.getCurrentHp() > (share + 1)) {
            Health.giveHp(draxius, -share);
            Health.giveHp(friend, share);
        }
    }

    private void giveServitors(Npc challenger) {
        if ((challenger instanceof Monster monster) && !monster.hasMinions()) {
            spawns.spawnMinion(challenger, OCULAR_SERVITOR);
            spawns.spawnMinion(challenger, OCULAR_SERVITOR);
        }
    }

    private void beginTheFight(SeventhFloor floor) {
        if (floor.fight == null) {
            floor.fight = timers.with(world);
            floor.fight.after(FIGHT_LASTS, () -> endTheFight(floor));
        }
    }

    private void countTheChallenger(Npc challenger) {
        final SeventhFloor floor = seventhFloors.of(world);
        if (floor.monsters.contains(challenger.getObjectId()) && (++floor.slainChallengers == CHALLENGERS.size())) {
            endTheFight(floor);
        }
    }

    private void recover(Cast cast) {
        final Npc temenir = cast.npc();
        if ((cast.skill().getId() == LIFE_DRAIN_OF_TEMENIR) && !temenir.isDead()) {
            Health.giveHp(temenir, temenir.getMaxHp() * 0.005);
        }
    }

    private void endTheFight(SeventhFloor floor) {
        if (floor.fight != null) {
            floor.fight.cancelAll();
        }
        final TimerScope turns = timers.with(world);
        forEachStanding(floor, npc -> turns.inTurn(() -> spawns.despawn(npc)));
        floor.monsters.clear();
        timers.with(world).after(UNTIL_THE_CUBIC_COMES, this::bringTheCubic);
    }

    private void bringTheCubic() {
        final Npc cubic = spawns.spawn(CUBIC, PLACE_OF_THE_AGENT);
        timers.with(cubic).after(CUBIC_STAYS, () -> {
            sendToTheEighthFloor(cubic, TAKEN_BY_THE_CUBIC);
            spawns.despawn(cubic);
            timers.with(world).after(UNTIL_THE_FLOOR_FILLS, this::fillTheSeventhFloor);
        });
    }
}
