/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.warden;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceReenterType;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.model.ReentryLocks;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import it.unimi.dsi.fastutil.ints.IntCollection;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.mockito.MockedStatic;

/**
 * Parties before a warden and the dungeons behind them, without the datapack. The members of a party arrive in the pass their leader
 * enters in. Made after the loop of the test is bound.
 */
public final class DungeonStage implements AutoCloseable {
    public static final int RESIDENCE = 7;

    private static final Duration LENGTH_OF_A_RUN = Duration.ofHours(1);
    private static final int FIRST_RUN = 300_001;
    private static final int FIRST_HANDLE = 1_000;

    private final InstanceManager manager = mock(InstanceManager.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Clan clan = mock(Clan.class);
    private final Timers timers = ScriptPlay.timers();
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    private final List<Player> players = new ArrayList<>();
    private final Map<String, Integer> places = new HashMap<>();
    private final List<Attackable> npcs = new ArrayList<>();
    private final Map<Integer, Instance> dungeons = new LinkedHashMap<>();
    private final Map<Integer, InstanceWorld> runs = new LinkedHashMap<>();
    private final Map<Integer, Life> lives = new HashMap<>();
    private final Map<String, int[]> groups = new HashMap<>();
    private final List<String> calledGroups = new ArrayList<>();

    /** By the number of the run, in the time of the game. */
    private final Map<Integer, Long> ends = new HashMap<>();

    private ScriptPlay play;
    private int announced;

    public DungeonStage() {
        ServerValuesFixture.startEmpty();
        when(clan.getName()).thenReturn("Knights");
        when(clan.getFortId()).thenReturn(RESIDENCE);
        when(clan.getCastleId()).thenReturn(RESIDENCE);
        when(spawns.spawn(anyInt(), any(), anyInt()))
                .thenAnswer(call -> bring(call.getArgument(0), call.getArgument(2)));
        stubTheReflections();

        final MockedStatic<World> world = mockStatic(World.class);
        world.when(() -> World.getPlayer(anyInt()))
                .thenAnswer(call -> players.stream()
                        .filter(player -> player.getObjectId() == call.<Integer>getArgument(0))
                        .findFirst()
                        .orElse(null));
        world.when(() -> World.findObject(anyInt()))
                .thenAnswer(call -> npcs.stream()
                        .filter(npc -> npc.getObjectId() == call.<Integer>getArgument(0))
                        .findFirst()
                        .orElse(null));
        statics.add(world);

        final MockedStatic<Parting> partings = mockStatic(Parting.class);
        partings.when(() -> Parting.sendAway(any(), any(), any())).thenAnswer(call -> {
            final Predicate<Player> stillDue = call.getArgument(1);
            final Consumer<Player> piece = call.getArgument(2);
            call.<Iterable<Player>>getArgument(0).forEach(member -> {
                if (stillDue.test(member)) {
                    piece.accept(member);
                }
            });
            return null;
        });
        statics.add(partings);
    }

    private void stubTheReflections() {
        when(manager.createDynamicInstance(anyInt())).thenAnswer(call -> dungeon(call.getArgument(0)));
        when(manager.getInstance(anyInt())).thenAnswer(call -> dungeons.get(call.<Integer>getArgument(0)));
        when(manager.getWorld(anyInt())).thenAnswer(call -> runs.get(call.<Integer>getArgument(0)));
        when(manager.getPlayerWorld(any()))
                .thenAnswer(call -> runs.values().stream()
                        .filter(run -> run.isAllowed(call.getArgument(0)))
                        .findFirst()
                        .orElse(null));
        when(manager.lifeOf(anyInt())).thenAnswer(call -> lifeOf(call.getArgument(0)));
        when(manager.timersOf(anyInt())).thenAnswer(call -> timers.with(lifeOf(call.getArgument(0))));
        doAnswer(call -> {
                    final InstanceWorld run = call.getArgument(0);
                    runs.put(run.getInstanceId(), run);
                    return null;
                })
                .when(manager)
                .addWorld(any());
        final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        statics.add(managers);
    }

    private Life lifeOf(int run) {
        return lives.computeIfAbsent(run, _ -> Lives.begin());
    }

    private Instance dungeon(int template) {
        final int number = FIRST_RUN + dungeons.size();
        final Instance dungeon = mock(Instance.class);
        when(dungeon.getId()).thenReturn(number);
        when(dungeon.getTemplateId()).thenReturn(template);
        when(dungeon.getReenterType()).thenReturn(InstanceReenterType.NONE);
        endIn(number, LENGTH_OF_A_RUN);
        when(dungeon.getInstanceEndTime()).thenAnswer(_ -> ends.get(number));
        doAnswer(call -> {
                    endIn(number, Duration.ofMillis(call.<Integer>getArgument(0)));
                    return null;
                })
                .when(dungeon)
                .setDuration(anyInt());
        when(dungeon.getPlayerCount()).thenAnswer(_ -> (int) players.stream()
                .filter(player -> player.getInstanceId() == number)
                .count());
        doAnswer(call -> {
                    final IntCollection handles = call.getArgument(0);
                    players.stream()
                            .filter(player -> player.getInstanceId() == number)
                            .forEach(player -> handles.add(player.getObjectId()));
                    return null;
                })
                .when(dungeon)
                .collectPlayers(any());
        when(dungeon.getNpc(anyInt()))
                .thenAnswer(call -> npcs(call.<Integer>getArgument(0))
                        .filter(npc -> npc.getInstanceId() == number)
                        .findFirst()
                        .orElse(null));
        doAnswer(call -> {
                    final int[] wanted = call.getArgument(1);
                    final boolean aliveOnly = call.getArgument(2);
                    final List<Object> found = call.getArgument(3);
                    npcs(wanted)
                            .filter(npc -> (npc.getInstanceId() == number) && !(aliveOnly && npc.isDead()))
                            .forEach(found::add);
                    return null;
                })
                .when(dungeon)
                .collectNpcs(any(), any(int[].class), anyBoolean(), any());
        when(dungeon.spawnGroup(anyString()))
                .thenAnswer(call -> call(call.getArgument(0))
                        .mapToObj(npcId -> (Npc) bring(npcId, number))
                        .toList());
        doAnswer(call -> {
                    final TimerScope turns = call.getArgument(1);
                    final Consumer<Npc> each = call.getArgument(2);
                    call(call.getArgument(0))
                            .forEach(npcId -> turns.inTurn(each, () -> each.accept(bring(npcId, number))));
                    return null;
                })
                .when(dungeon)
                .spawnGroupInTurn(anyString(), any(), any());
        dungeons.put(number, dungeon);
        idsOf("general").forEach(npcId -> bring(npcId, number));
        return dungeon;
    }

    private IntStream call(String group) {
        calledGroups.add(group);
        return idsOf(group);
    }

    private IntStream idsOf(String group) {
        return Arrays.stream(groups.getOrDefault(group, new int[0]));
    }

    /** It does not close by itself then, see {@link #close(Instance)}. */
    public void endIn(Instance dungeon, Duration rest) {
        WorldLoopExtension.runInPass(() -> endIn(dungeon.getId(), rest));
    }

    private void endIn(int run, Duration rest) {
        ends.put(run, ClockBridge.gameMillis() + rest.toMillis());
    }

    /** What the templates keep under this name; {@code general} stands there from the beginning. */
    public void group(String name, int... npcIds) {
        groups.put(name, npcIds);
    }

    public ScriptPlay play(Script script) {
        play = new ScriptPlay(script);
        return play;
    }

    public Spawns spawns() {
        return spawns;
    }

    /** Of the clan that holds the residence, of level 80, and before the warden. */
    public Player player(String name) {
        final Player player = play.player();
        final int handle = players.size() + 1;
        final GameClient client = mock(GameClient.class, RETURNS_DEEP_STUBS);
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn(name);
        when(player.getAppearance()).thenReturn(appearance);
        when(player.getClient()).thenReturn(client);
        when(player.getName()).thenReturn(name);
        when(player.getObjectId()).thenReturn(handle);
        when(player.getLevel()).thenReturn(80);
        when(player.getClan()).thenReturn(clan);
        when(player.isInsideRadius3D(any(ILocational.class), anyInt())).thenReturn(true);
        put(player, 0);
        when(player.getInstanceId()).thenAnswer(_ -> places.get(name));
        doAnswer(call -> {
                    places.put(name, call.getArgument(1));
                    return null;
                })
                .when(player)
                .teleToLocation(any(ILocational.class), anyInt(), anyInt());
        WorldLoopExtension.runInPass(() -> {
            ReentryLocks.KEY.attach(player, new ReentryLocks());
            Lives.begin(player);
        });
        players.add(player);
        return player;
    }

    /** @param reflection 0 for the open world */
    public void put(Player player, int reflection) {
        places.put(player.getName(), reflection);
    }

    /** The player is in the game no more. */
    public void logOut(Player player) {
        players.remove(player);
        when(player.isOnline()).thenReturn(false);
        when(player.getParty()).thenReturn(null);
        put(player, 0);
    }

    public Party party(Player leader, Player... others) {
        final List<Player> members =
                Stream.concat(Stream.of(leader), Arrays.stream(others)).toList();
        final Party party = mock(Party.class);
        when(party.getLeader()).thenReturn(leader);
        when(party.isLeader(leader)).thenReturn(true);
        when(party.getMembers()).thenReturn(members);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                .when(party)
                .collectMembers(any());
        members.forEach(member -> when(member.getParty()).thenReturn(party));
        return party;
    }

    /** At a residence of the clan: a castle, and a fortress that is independent. */
    public Npc warden(int npcId) {
        final Fort fortress = mock(Fort.class);
        when(fortress.getResidenceId()).thenReturn(RESIDENCE);
        when(fortress.getFortState()).thenReturn(1);
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(RESIDENCE);
        final Npc warden = play.npc(npcId);
        when(warden.getFort()).thenReturn(fortress);
        when(warden.getCastle()).thenReturn(castle);
        return warden;
    }

    /** One that stands in the dungeon from now on, a raid boss when its number is that of one. */
    public Attackable bring(int npcId, int run) {
        final Attackable known = play.npc(npcId);
        final Attackable npc;
        if ((npcId >= 25_000) && (npcId < 26_000)) {
            final NpcTemplate template = known.getTemplate();
            npc = mock(RaidBoss.class);
            when(npc.getId()).thenReturn(npcId);
            when(npc.getTemplate()).thenReturn(template);
        } else {
            npc = known;
        }
        final int handle = FIRST_HANDLE + npcs.size();
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.getInstanceId()).thenReturn(run);
        when(npc.isSpawned()).thenReturn(true);
        npcs.add(npc);
        return npc;
    }

    /** Lets the time pass; who comes meanwhile appears at the end of it. */
    public void pass(Duration time) {
        play.pass(time);
        while (announced < npcs.size()) {
            play.spawn(npcs.get(announced++));
        }
    }

    /** The death, and a while later the news of it. */
    public void kill(Player killer, Attackable npc) {
        dieUntold(npc);
        play.kill(killer, npc);
    }

    /** As by the blow of another NPC. */
    public void dieUntold(Attackable npc) {
        when(npc.isDead()).thenReturn(true);
        play.die(npc);
    }

    /** Of these kinds, whether alive or not, in the order in which they have come. */
    public Stream<Attackable> npcs(int... npcIds) {
        return npcs.stream().filter(npc -> Arrays.stream(npcIds).anyMatch(id -> id == npc.getId()));
    }

    public Attackable last(int npcId) {
        return npcs(npcId).reduce((_, later) -> later).orElseThrow();
    }

    public List<Integer> idsOfAll() {
        return npcs.stream().map(Npc::getId).toList();
    }

    public List<String> calledGroups() {
        return List.copyOf(calledGroups);
    }

    /** The one of the last run. */
    public Instance dungeon() {
        return dungeons.values().stream().reduce((_, later) -> later).orElseThrow();
    }

    public List<Integer> templatesOfTheRuns() {
        return dungeons.values().stream().map(Instance::getTemplateId).toList();
    }

    /** As the server does when nobody has been in it for long enough, or its time is over. */
    public void close(Instance dungeon) {
        final int number = dungeon.getId();
        players.stream()
                .filter(player -> Objects.equals(places.get(player.getName()), number))
                .forEach(player -> put(player, 0));
        final List<Attackable> gone =
                npcs.stream().filter(npc -> npc.getInstanceId() == number).toList();
        WorldLoopExtension.runInPass(() -> gone.forEach(Lives::end));
        runs.remove(number);
        final Life life = lives.remove(number);
        if (life != null) {
            WorldLoopExtension.runInPass(() -> Lives.end(life));
        }
    }

    @Override
    public void close() {
        play.close();
        statics.forEach(MockedStatic::close);
    }
}
