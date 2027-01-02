/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.outbound.Broadcast;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.movement.Movement;
import app.l2nx.highfive.movement.PathSearches;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.StateViews;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ClientPacket;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.SceneLoop;
import app.l2nx.highfive.partition.SceneLoop.Budgets;
import app.l2nx.highfive.pvp.PvpFlagWatch;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.system.ReplicationMetrics;
import app.l2nx.highfive.replication.system.ReplicationProperties;
import app.l2nx.highfive.replication.system.ReplicationWorldSystem;
import app.l2nx.highfive.replication.system.StateReplication;
import app.l2nx.highfive.replication.system.ViewFilling;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.view.CooldownsShown;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.taskmanagers.CreatureFollowTaskManager;
import app.l2nx.highfive.taskmanagers.CreatureSeeTaskManager;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import app.l2nx.highfive.taskmanagers.GameTimeTaskManager;
import app.l2nx.highfive.taskmanagers.ItemLifeTimeTaskManager;
import app.l2nx.highfive.taskmanagers.ItemManaTaskManager;
import app.l2nx.highfive.taskmanagers.ItemsAutoDestroyTaskManager;
import app.l2nx.highfive.taskmanagers.RandomAnimationTaskManager;
import app.l2nx.highfive.taskmanagers.RespawnTaskManager;
import app.l2nx.network.channel.outbound.OutboundHandoff;
import app.l2nx.protocol.codec.Frames;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.context.ApplicationContext;
import org.springframework.core.ResolvableType;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * A fight on the booted server, and every byte its players get, in order. A line is the time since the start in
 * milliseconds, who got it, and the packet without its length; handles are written as names, since they differ from run to
 * run. World loop of the scene only.
 *
 * <p>Nobody arrives anywhere, and only the monsters the scene has placed think: the systems of movement and of thinking run
 * on the loop of the server. Who has to reach somebody starts beside it, or the scene is one of {@link #stageAlive}.
 */
public final class RecordedFight {

    private static final int LEVEL = 40;
    /** Of the same level, with nothing but its claws. */
    private static final int MONSTER = 20_148;

    private static final int STEP_MILLIS = 50;
    private static final String SYSTEM_MESSAGE = "62";
    private static final int SECOND = 1_000;
    // After the attacker: target and damage, then the flags of the first blow.
    private static final String SWING = " gets 33%s[0-9a-f]{16}([0-9a-f]{2})";
    private static final int MISSED = 0x80;
    private static final Field SENT_BYTES = sentBytes();

    private final List<String> lines = new ArrayList<>();
    /** A door is one of them. */
    private final Map<String, Damageable> creatures = new LinkedHashMap<>();

    private final List<Item> items = new ArrayList<>();
    private final Map<Integer, String> names = new LinkedHashMap<>();
    private final Loop loop;
    private final SceneClock clock;
    private final ApplicationContext server;
    private final P267Adapter adapter;
    private final Characters characters;
    private final boolean nightOfTheServer;
    private long playedMillis;
    private boolean recording;
    private final List<Supplier<List<? extends Creature>>> walkers = new ArrayList<>();
    private final Map<Integer, Footing> stood = new HashMap<>();
    /** {@code null} in a scene where only what it has placed thinks. */
    private LivingWorld living;
    /** {@code null} while it is also that of the scene. */
    private Geodata groundOfTheServer;

    /** Inside a task of the server's loop, which waits until the scene is over. Returns the transcript. */
    public static List<String> stage(
            ApplicationContext server, Characters characters, long seed, Consumer<RecordedFight> scene) {
        return stage(server, characters, seed, false, Budgets.ENDLESS, scene);
    }

    /**
     * Work goes in portions, players come into view in turn and thousands around one are a crowd, as on a server: only here the length
     * of a pass can be measured. It does not repeat itself.
     */
    public static List<String> stageForMeasuring(
            ApplicationContext server, Characters characters, long seed, Consumer<RecordedFight> scene) {
        return stage(server, characters, seed, false, Budgets.OF_THE_SERVER, fight -> {
            final ViewFilling viewsOfTheServer = Replication.swapFilling(null);
            try {
                fight.act(() -> server.getBean(ReplicationWorldSystem.class).install(fight.loop));
                scene.accept(fight);
            } finally {
                Replication.swapFilling(viewsOfTheServer);
            }
        });
    }

    /** The same, and everybody walks, follows and thinks, also what a script brings into the world. */
    public static List<String> stageAlive(
            ApplicationContext server, Characters characters, long seed, Consumer<RecordedFight> scene) {
        return stage(server, characters, seed, true, Budgets.ENDLESS, scene);
    }

    private static List<String> stage(
            ApplicationContext server,
            Characters characters,
            long seed,
            boolean alive,
            Budgets budgets,
            Consumer<RecordedFight> scene) {
        // Made by a scene, they would set their timers on its loop, which ends with it.
        AttackStanceTaskManager.getInstance();
        CreatureFollowTaskManager.getInstance();
        DecayTaskManager.getInstance();
        ItemLifeTimeTaskManager.getInstance();
        ItemManaTaskManager.getInstance();
        ItemsAutoDestroyTaskManager.getInstance();
        PvpFlagWatch.getInstance();
        RandomAnimationTaskManager.getInstance();
        RespawnTaskManager.getInstance();
        final StateReplication replication = new StateReplication(
                server.getBean(ReplicationProperties.class),
                new ReplicationMetrics(new SimpleMeterRegistry()),
                budgets.nanoClock(),
                server.getBean(StateViews.class));
        final StateReplication ofTheServer = Replication.swap(replication);
        final MassWork workOfTheServer = MassWork.swap(new MassWork(budgets.nanoClock()));
        final PathSearches searchesOfTheServer = Movement.swapSearches(null);
        final SceneClock clock = new SceneClock();
        final List<String> transcript = new ArrayList<>();
        if (alive) {
            stopEffectsOfMonsters();
        }
        try {
            SceneLoop.run(clock, seed, budgets, loop -> {
                // On the loop of the scene, or an answer would come when a thread has the time, and to the server.
                Movement.swapSearches(new PathSearches(Runnable::run, loop));
                loop.execute(() -> replication.install(loop));
                final RecordedFight fight = new RecordedFight(loop, clock, server, characters);
                if (alive) {
                    fight.act(() -> fight.living = new LivingWorld(loop));
                }
                try {
                    scene.accept(fight);
                    // In portions something may still wait.
                    if (budgets == Budgets.ENDLESS) {
                        fight.requireThatClientsKnowTheirRelations();
                    }
                } catch (RuntimeException | Error e) {
                    fight.endAfter(e);
                    throw e;
                }
                fight.end();
                transcript.addAll(fight.transcript());
            });
        } finally {
            Replication.swap(ofTheServer);
            MassWork.swap(workOfTheServer);
            Movement.swapSearches(searchesOfTheServer);
        }
        return transcript;
    }

    /** Whatever the scene is about: each client knows what the players it sees are to its own one. */
    private void requireThatClientsKnowTheirRelations() {
        recording = false;
        // What still waits for its turn goes out.
        for (int i = 0; i < 4; i++) {
            skip(Duration.ofMillis(STEP_MILLIS));
        }
        final List<String> outdated = new ArrayList<>();
        act(() -> outdated.addAll(KnownRelations.outdated()));
        if (!outdated.isEmpty()) {
            throw new IllegalStateException("An event has changed a relation and told nobody, see RelationUpdates: "
                    + String.join("; ", outdated));
        }
    }

    private void endAfter(Throwable failure) {
        try {
            end();
        } catch (RuntimeException e) {
            failure.addSuppressed(e);
        }
    }

    /** Makes a character that is in no world yet. */
    public interface Characters {
        Player load(String name, PlayerClass playerClass, int level);
    }

    /** Another one of a script, which nothing calls but the scene. */
    Object newScript(String name) {
        try {
            return server.getAutowireCapableBeanFactory()
                    .createBean(Class.forName("app.l2nx.highfive.scripts." + name));
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private RecordedFight(Loop loop, SceneClock clock, ApplicationContext server, Characters characters) {
        this.loop = loop;
        this.clock = clock;
        this.server = server;
        this.characters = characters;
        adapter = server.getBean(P267Adapter.class);
        final boolean[] night = new boolean[1];
        // A timer of the server turns day and night, whatever the clock of the scene says; by night fewer blows land.
        act(() -> night[0] = night(false));
        nightOfTheServer = night[0];
    }

    /** As a connection does: by what has gone out the server knows how long it takes to fill a view, and fills it in portions. */
    private void countAsSent(ByteBuf frame) {
        final OutboundHandoff handoff = loop.networkHandoff().outbound();
        try {
            SENT_BYTES.setLong(handoff, SENT_BYTES.getLong(handoff) + frame.readableBytes());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field sentBytes() {
        try {
            final Field field = OutboundHandoff.class.getDeclaredField("sentBytes");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean night(boolean night) {
        try {
            final Field field = GameTimeTaskManager.class.getDeclaredField("night");
            field.setAccessible(true);
            final GameTimeTaskManager time = GameTimeTaskManager.getInstance();
            final boolean before = field.getBoolean(time);
            field.setBoolean(time, night);
            return before;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Game time and wall-clock time move only when the scene says so. */
    private static final class SceneClock implements GameClock {
        private static final Instant START = Instant.parse("2027-01-15T14:00:00Z");
        private long millis;

        @Override
        public long gameMillis() {
            return ORIGIN_MILLIS + millis;
        }

        @Override
        public Clock wallClock() {
            return Clock.fixed(START.plusMillis(millis), ZoneOffset.UTC);
        }
    }

    private final class Client extends GameClient {
        private final String name;
        private final ClientPort port = new ClientPort() {
            @Override
            public void emit(ViewEvent event) {
                adapter.serialize(event, Client.this, PooledByteBufAllocator.DEFAULT)
                        .forEach(Client.this::gets);
            }

            /** Written once for all who see it, as on the server, or a scene would pay for every viewer. */
            @Override
            public void emitShared(Broadcast broadcast) {
                final Object variant = adapter.frameVariant(broadcast.event(), Client.this);
                if (variant == null) {
                    emit(broadcast.event());
                    return;
                }
                List<ByteBuf> frames = broadcast.frames(adapter, variant);
                if (frames == null) {
                    frames = adapter.serialize(broadcast.event(), Client.this, PooledByteBufAllocator.DEFAULT);
                    broadcast.keep(adapter, variant, frames);
                }
                for (int i = 0; i < frames.size(); i++) {
                    gets(Frames.share(frames.get(i)));
                }
            }

            @Override
            public void emitAndClose(ViewEvent event) {
                emit(event);
                closed();
            }
        };

        Client(String name) {
            super(RecordingClient.withoutNetwork());
            this.name = name;
        }

        private void closed() {
            if (recording) {
                write(name + " is disconnected");
            }
        }

        private void gets(ByteBuf frame) {
            if (frame == null) {
                return;
            }
            countAsSent(frame);
            if (recording) {
                write(name + " gets " + ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2));
            }
            frame.release();
        }

        @Override
        public ClientPort port() {
            return port;
        }

        @Override
        public SessionState getConnectionState() {
            return SessionState.AUTHED;
        }
    }

    public Player player(String name, PlayerClass playerClass, int x) {
        return player(name, playerClass, LEVEL, x);
    }

    Player player(String name, PlayerClass playerClass, Location at, int instance) {
        return player(name, playerClass, LEVEL, at, instance);
    }

    public Player player(String name, PlayerClass playerClass, int level, int x) {
        return player(name, playerClass, level, new Location(x, 1, 0), 0);
    }

    private Player player(String name, PlayerClass playerClass, int level, Location at, int instance) {
        final Player player = characters.load(name, playerClass, level);
        // Without it the first experience gained would take the level.
        player.getStat().setExp(ExperienceData.getInstance().getExpForLevel(level));
        Health.fillHpMp(player);
        connect(name, player);
        return place(name, player, at, instance);
    }

    private void connect(String name, Player player) {
        final Client client = new Client(name);
        // What the client sends comes from the scene, but the server holds the session of whoever it sends away.
        client.connection().bind(mock(Session.class, withSettings().stubOnly()), client);
        client.setAccountName(name);
        client.setPlayer(player);
        player.setClient(client);
        player.setOnline(true);
        // Coming into the game begins it, and with it what the scripts keep of the player.
        Lives.begin(player);
    }

    /**
     * The character leaves the game and comes back at once. The steps are those of the entry into the world that show or
     * change what is worn, in their order.
     *
     * @param saved what is stored of the character, and then loads it
     */
    public Player reenter(String name, Function<Player, Supplier<Player>> saved) {
        final Player left = (Player) creatures.get(name);
        final Supplier<Player> load = saved.apply(left);
        remove(left);
        Lives.end(left);
        left.getInventory().discard();

        final Player loaded = load.get();
        connect(name, loaded);
        items.addAll(loaded.getInventory().getItems());
        loaded.getPort().emit(OwnStateShown.of(loaded));
        loaded.getInventory().showFirst();
        place(name, loaded, left.getX());
        loaded.updateEffectIcons();
        loaded.restoreEffects();
        loaded.getInventory().settleWithRunes();
        SkillList.showSoon(loaded);
        loaded.tell(CooldownsShown.of(loaded));
        loaded.getInventory().getItems().stream()
                .filter(item -> item.isShadowItem() && item.isEquipped())
                .forEach(item -> item.decreaseMana(false));
        loaded.broadcastUserInfo();
        return loaded;
    }

    public Monster monster(String name, int x) {
        return monster(name, MONSTER, x);
    }

    public Monster monster(String name, int template, int x) {
        return monster(name, template, new Location(x, 1, 0));
    }

    public Monster monster(String name, int template, Location at) {
        final Monster monster = new Monster(NpcData.getInstance().getTemplate(template));
        Health.fillHpMp(monster);
        return place(name, monster, at, 0);
    }

    public <T extends Damageable> T place(String name, T creature, int x) {
        return place(name, creature, new Location(x, 1, 0), 0);
    }

    private <T extends Damageable> T place(String name, T creature, Location at, int instance) {
        creatures.put(name, creature);
        name(creature.getObjectId(), name);
        creature.setHeading(0);
        creature.setInstanceId(instance);
        creature.spawnMe(at.getX(), at.getY(), at.getZ());
        return creature;
    }

    public void playOn(Ground ground) {
        act(() -> {
            final Geodata before = ground.enter();
            // A scene may change its ground again.
            if (groundOfTheServer == null) {
                groundOfTheServer = before;
            }
        });
    }

    /** What a script has brought into the world and takes out of it again, to be named in a packet. */
    public void name(String name, Damageable creature) {
        names.put(creature.getObjectId(), name);
    }

    /** What the transcript says for the handle. */
    void name(int handle, String name) {
        names.put(handle, name);
    }

    /** A line of the scene itself. */
    void note(String line) {
        if (recording) {
            write(line);
        }
    }

    public Item give(Player player, int template, long count) {
        final Item item = player.getInventory().addItem(ItemProcessType.REWARD, template, count, player, null);
        names.put(item.getObjectId(), "item" + template);
        items.add(item);
        return item;
    }

    public void equip(Player player, int template) {
        final Item item = give(player, template, 1);
        player.getInventory().equipItem(item);
    }

    /** From here on every packet is written down. */
    public void record() {
        recording = true;
    }

    /** The opcodes of what the client gets by it, in order; nothing goes into the transcript. */
    List<String> packetsOf(String client, Runnable work, Duration listen) {
        return heard(client, work, listen).stream().map(RecordedFight::opcode).toList();
    }

    /** The numbers of the system messages the client gets by it, in order; nothing goes into the transcript. */
    public List<Integer> messagesTo(String client, Runnable work) {
        return heard(client, work, Duration.ofMillis(STEP_MILLIS)).stream()
                .filter(packet -> packet.startsWith(SYSTEM_MESSAGE))
                .map(packet -> Integer.reverseBytes(
                        HexFormat.fromHexDigits(packet, SYSTEM_MESSAGE.length(), SYSTEM_MESSAGE.length() + 8)))
                .toList();
    }

    private List<String> heard(String client, Runnable work, Duration listen) {
        final int from = lines.size();
        recording = true;
        try {
            act(work);
            play(listen);
            final String got = " " + client + " gets ";
            return lines.subList(from, lines.size()).stream()
                    .filter(line -> line.contains(got))
                    .map(line -> line.substring(line.indexOf(got) + got.length()))
                    .toList();
        } finally {
            recording = false;
            lines.subList(from, lines.size()).clear();
        }
    }

    private static String opcode(String packet) {
        return packet.startsWith("fe")
                ? "fe:" + packet.substring(4, 6) + packet.substring(2, 4)
                : packet.substring(0, 2);
    }

    private void write(String line) {
        lines.add(playedMillis + " " + line);
    }

    /** What the scene is about must have happened, or its record would prove something else. */
    public void require(String what, BooleanSupplier happened) {
        act(() -> {
            if (!happened.getAsBoolean()) {
                throw new IllegalStateException("Not so: " + what);
            }
        });
    }

    /** Runs in the next pass; a failure fails the scene. */
    public void act(Runnable work) {
        final Throwable[] failure = new Throwable[1];
        loop.execute(() -> {
            try {
                work.run();
            } catch (RuntimeException | Error e) {
                failure[0] = e;
            }
        });
        pass();
        if (failure[0] != null) {
            throw new IllegalStateException("The scene failed after " + String.join("\n", lines), failure[0]);
        }
    }

    public void play(Duration time) {
        play(time, Duration.ofMillis(STEP_MILLIS));
    }

    /** @param step from one pass to the next, a part of a second */
    public void play(Duration time, Duration step) {
        for (long left = time.toMillis(); left > 0; left -= step.toMillis()) {
            clock.millis += step.toMillis();
            playedMillis += step.toMillis();
            if (playedMillis % SECOND == 0) {
                loop.execute(this::everySecond);
            }
            pass();
            if (!walkers.isEmpty()) {
                act(this::followTheWalkers);
            }
        }
    }

    /**
     * From here on the scene fails where one of them walks through a wall.
     *
     * @param who asked every pass, so that whoever comes later is among them
     */
    public void requireWaysAroundWalls(Supplier<List<? extends Creature>> who) {
        walkers.add(who);
    }

    private void followTheWalkers() {
        for (Supplier<List<? extends Creature>> who : walkers) {
            for (Creature walker : who.get()) {
                final Footing now = Footing.of(walker);
                final Footing before = stood.put(walker.getObjectId(), now);
                if ((before != null) && (before.instanceId == now.instanceId) && !now.isOneStepFrom(before)) {
                    throw new AssertionError("%s walked through a wall from %s to %s after %d ms"
                            .formatted(walker, before, now, playedMillis));
                }
            }
        }
    }

    /**
     * Where a walker stands exactly. The whole numbers of its place lie beside its way, and a line between them may lead
     * past the other side of a corner.
     *
     * @param way it is on, {@code null} while it stands: each begins at whole numbers, also one ordered on the way
     */
    private record Footing(Creature.MoveData way, double x, double y, int z, int instanceId) {
        static Footing of(Creature walker) {
            final Creature.MoveData way = (Creature.MoveData) ReflectionTestUtils.getField(walker, "move");
            final boolean onItsWay = (way != null) && (way.moveTimestamp != 0);
            return new Footing(
                    way,
                    onItsWay ? way.xAccurate : walker.getX(),
                    onItsWay ? way.yAccurate : walker.getY(),
                    walker.getZ(),
                    walker.getInstanceId());
        }

        boolean isOneStepFrom(Footing before) {
            final boolean sameWay = (way == before.way)
                    || ((before.way != null) && (x == before.way.xDestination) && (y == before.way.yDestination));
            return Geo.groundAfterStep(
                            sameWay ? before.x : Math.floor(before.x),
                            sameWay ? before.y : Math.floor(before.y),
                            before.z,
                            x,
                            y,
                            instanceId)
                    != GeoEngine.NO_WAY;
        }
    }

    /** One pass after that time, without what the server drives each second. */
    public void skip(Duration time) {
        clock.millis += time.toMillis();
        pass();
    }

    /** At most a minute, or the scene fails. */
    public void playUntil(BooleanSupplier happened) {
        playUntil(Duration.ofMinutes(1), happened);
    }

    public void playUntil(Duration longest, BooleanSupplier happened) {
        final boolean[] over = new boolean[1];
        for (int step = 0; step < longest.toMillis() / STEP_MILLIS; step++) {
            act(() -> over[0] = happened.getAsBoolean());
            if (over[0]) {
                return;
            }
            play(Duration.ofMillis(STEP_MILLIS));
        }
        throw new IllegalStateException("Nothing happened in " + String.join("\n", lines));
    }

    /** Read from the packet: the server decides it at the swing, and tells nobody else. */
    public boolean lastSwingHits(String attacker) {
        final Pattern swingOfTheAttacker =
                Pattern.compile(SWING.formatted(hex(creature(attacker).getObjectId())));
        return lines.reversed().stream()
                .map(swingOfTheAttacker::matcher)
                .filter(Matcher::find)
                .findFirst()
                .map(swing -> (Integer.parseInt(swing.group(1), 16) & MISSED) == 0)
                .orElse(false);
    }

    /** @param start hex of the opcode and what follows it */
    public boolean got(String name, String start) {
        return lines.stream().anyMatch(line -> line.contains(" " + name + " gets " + start));
    }

    /** @param words of a page or a line the client has been sent since {@link #record()} */
    public boolean read(String name, String words) {
        final String hex = ByteBufUtil.hexDump(words.getBytes(StandardCharsets.UTF_16LE));
        return lines.stream().anyMatch(line -> line.contains(" " + name + " gets ") && line.contains(hex));
    }

    /** An NPC has said it: the client is sent the number of the line and has the words itself. */
    public boolean heard(String name, NpcStringId line) {
        final String number = "%08x".formatted(Integer.reverseBytes(line.getId()));
        return lines.stream().anyMatch(sent -> sent.contains(" " + name + " gets 30") && sent.contains(number));
    }

    List<Creature> creatures() {
        return creatures.values().stream()
                .filter(Creature.class::isInstance)
                .map(Creature.class::cast)
                .toList();
    }

    @SuppressWarnings("unchecked")
    public <T extends Damageable> T creature(String name) {
        return (T) creatures.get(name);
    }

    // The loop of the server drives these, and it waits.
    private void everySecond() {
        AttackStanceTaskManager.getInstance().run();
        DecayTaskManager.getInstance().run();
        PvpFlagWatch.getInstance().run();
        if (living != null) {
            CreatureSeeTaskManager.getInstance().run();
            RespawnTaskManager.getInstance().run();
            return;
        }
        for (Creature creature : creatures()) {
            if (creature instanceof Monster monster && monster.isSpawned() && !monster.isDead()) {
                monster.getAI().notifyActionThink();
            }
        }
    }

    private void pass() {
        loop.runPass(clock.gameMillis());
    }

    /** @param packet hex with the opcode, a name in angle brackets for a handle */
    public void send(String name, String packet) {
        write(name + " sends " + packet);
        act(() -> sendNow(name, packet));
    }

    /** Inside a pass. */
    void sendNow(String name, String packet) {
        String bytes = packet.replace(" ", "");
        for (Map.Entry<Integer, String> known : names.entrySet()) {
            bytes = bytes.replace("<" + known.getValue() + ">", hex(known.getKey()));
        }
        final Player player = (Player) creatures.get(name);
        final ByteBuf frame = Unpooled.wrappedBuffer(ByteBufUtil.decodeHexDump(bytes));
        final Object decoded =
                adapter.lookup(frame).decoder().decode(frame, ((Client) player.getClient()).connection());
        if (decoded instanceof ClientPacket legacy) {
            legacy.run();
        } else {
            handlerOf(decoded.getClass()).handle(player, (Command) decoded);
        }
    }

    @SuppressWarnings("unchecked")
    private ContextCommandHandler<Player, Command> handlerOf(Class<?> command) {
        return server.getBeansOfType(ContextCommandHandler.class).values().stream()
                .filter(handler -> ResolvableType.forClass(handler.getClass())
                                .as(ContextCommandHandler.class)
                                .resolveGeneric(1)
                        == command)
                .findFirst()
                .orElseThrow();
    }

    /** The creatures leave the world, each for itself, and are forgotten by what the server runs. */
    private void end() {
        recording = false;
        final List<RuntimeException> failures = new ArrayList<>();
        act(() -> {
            night(nightOfTheServer);
            for (Damageable creature : creatures.values()) {
                try {
                    remove(creature);
                } catch (RuntimeException e) {
                    failures.add(e);
                }
            }
            items.forEach(RecordedFight::remove);
            if (living != null) {
                living.end();
                stopEffectsOfMonsters();
            }
            if (groundOfTheServer != null) {
                Ground.leave(groundOfTheServer);
            }
        });
        if (!failures.isEmpty()) {
            throw new IllegalStateException("Creatures of the scene stay in the world", failures.getFirst());
        }
        final LeftBehind left = new LeftBehind(loop);
        act(left::takeBack);
        act(left::endHealing);
        act(() -> {
            if (!left.names().isEmpty()) {
                throw new IllegalStateException("The scene is over and leaves behind " + left.names());
            }
        });
    }

    List<String> transcript() {
        return lines.stream().map(this::withNames).toList();
    }

    int recorded() {
        return lines.size();
    }

    /** @param from what {@link #recorded} answered then */
    List<String> since(int from) {
        return lines.subList(from, lines.size()).stream().map(this::withNames).toList();
    }

    /** Monsters bless themselves where players pass, and the timer of an effect can be stopped on the loop it was set on only. */
    private static void stopEffectsOfMonsters() {
        for (WorldObject object : World.getVisibleObjects()) {
            if ((object instanceof Attackable monster)
                    && !monster.getEffectList().getEffects().isEmpty()) {
                monster.stopAllEffects();
            }
        }
    }

    private static void remove(Damageable damageable) {
        if (!(damageable instanceof Creature creature)) {
            damageable.decayMe();
            World.removeObject(damageable);
            return;
        }
        AttackStanceTaskManager.getInstance().removeAttackStanceTask(creature);
        DecayTaskManager.getInstance().cancel(creature);
        CreatureFollowTaskManager.getInstance().remove(creature);
        if (creature instanceof Player player) {
            // Without a client it counts as gone: its worn items no longer lose mana.
            player.setClient(null);
            PvpFlagWatch.getInstance().remove(player);
            World.removePet(player.getObjectId());
        }
        creature.abortCast();
        creature.stopAllEffects();
        creature.getStatus().stopHpMpRegeneration();
        creature.decayMe();
        World.removeObject(creature);
    }

    private static void remove(Item item) {
        if (World.findObject(item.getObjectId()) instanceof GroundItem ground) {
            ground.decayMe();
        }
        LiveItems.remove(item);
    }

    private String withNames(String line) {
        String named = line;
        for (Map.Entry<Integer, String> known : names.entrySet()) {
            named = named.replace(hex(known.getKey()), "<" + known.getValue() + ">");
        }
        return named;
    }

    static String hex(int handle) {
        return "%08x".formatted(Integer.reverseBytes(handle));
    }
}
