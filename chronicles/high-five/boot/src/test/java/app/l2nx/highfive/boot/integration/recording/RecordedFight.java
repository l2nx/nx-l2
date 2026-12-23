/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.outbound.Broadcast;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameClientAdapter;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.P267StatePackets;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ClientPacket;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.SceneLoop;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.system.ReplicationMetrics;
import app.l2nx.highfive.replication.system.ReplicationProperties;
import app.l2nx.highfive.replication.system.StateReplication;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.taskmanagers.CreatureFollowTaskManager;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import app.l2nx.highfive.taskmanagers.GameTimeTaskManager;
import app.l2nx.highfive.taskmanagers.PvpFlagTaskManager;
import app.l2nx.highfive.taskmanagers.RandomAnimationTaskManager;
import app.l2nx.protocol.codec.Frames;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.context.ApplicationContext;
import org.springframework.core.ResolvableType;

/**
 * A fight on the booted server, and every byte its players get, in order. A line is the time since the start in
 * milliseconds, who got it, and the packet without its length; handles are written as names, since they differ from run to
 * run. World loop of the scene only.
 *
 * <p>Nobody arrives anywhere: the systems of movement run on the loop of the server. Who has to reach somebody starts
 * beside it.
 */
public final class RecordedFight {
    private static final int LEVEL = 40;
    /** Of the same level, with nothing but its claws. */
    private static final int MONSTER = 20_148;

    private static final int STEP_MILLIS = 50;
    private static final int SECOND = 1_000;
    // After the attacker: target and damage, then the flags of the first blow.
    private static final String SWING = " gets 33%s[0-9a-f]{16}([0-9a-f]{2})";
    private static final int MISSED = 0x80;

    private final List<String> lines = new ArrayList<>();
    private final Map<String, Creature> creatures = new LinkedHashMap<>();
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

    /** Inside a task of the server's loop, which waits until the scene is over. Returns the transcript. */
    public P267Adapter adapter() {
        return adapter;
    }

    public static List<String> stage(
            ApplicationContext server, Characters characters, long seed, Consumer<RecordedFight> scene) {
        // Made by a scene, they would set their timers on its loop, which ends with it.
        AttackStanceTaskManager.getInstance();
        CreatureFollowTaskManager.getInstance();
        DecayTaskManager.getInstance();
        PvpFlagTaskManager.getInstance();
        RandomAnimationTaskManager.getInstance();
        final StateReplication replication = new StateReplication(
                server.getBean(ReplicationProperties.class),
                new ReplicationMetrics(new SimpleMeterRegistry()),
                () -> 0,
                server.getBean(P267StatePackets.class));
        final StateReplication ofTheServer = Replication.swap(replication);
        final MassWork workOfTheServer = MassWork.swap(new MassWork(() -> 0));
        final SceneClock clock = new SceneClock();
        final List<String> transcript = new ArrayList<>();
        try {
            SceneLoop.run(clock, seed, loop -> {
                loop.execute(() -> replication.install(loop));
                final RecordedFight fight = new RecordedFight(loop, clock, server, characters);
                try {
                    scene.accept(fight);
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
        }
        return transcript;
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

            @Override
            public void legacy(LegacyPacket packet) {
                gets(adapter.serializeLegacy(packet, Client.this, PooledByteBufAllocator.DEFAULT));
            }

            @Override
            public void legacyAndClose(LegacyPacket packet) {
                legacy(packet);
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

    /** A player whose client is told everything through a connection, as on a server; nothing it gets is recorded. */
    public Player player(String name, PlayerClass playerClass, int x, GameConnection connection) {
        final ClientPort port = new GameClientAdapter(connection);
        return player(name, playerClass, x, new GameClient(connection) {
            @Override
            public ClientPort port() {
                return port;
            }

            @Override
            public SessionState getConnectionState() {
                return SessionState.AUTHED;
            }
        });
    }

    public Player player(String name, PlayerClass playerClass, int x) {
        return player(name, playerClass, x, new Client(name));
    }

    private Player player(String name, PlayerClass playerClass, int x, GameClient client) {
        final Player player = characters.load(name, playerClass, LEVEL);
        client.connection().bind(null, client);
        client.setAccountName(name);
        client.setPlayer(player);
        player.setClient(client);
        player.setOnline(true);
        // Without it the first experience gained would take the level.
        player.getStat().setExp(ExperienceData.getInstance().getExpForLevel(LEVEL));
        player.setCurrentHpMp(player.getMaxHp(), player.getMaxMp());
        return place(name, player, x);
    }

    public Monster monster(String name, int x) {
        return monster(name, MONSTER, x);
    }

    public Monster monster(String name, int template, int x) {
        final Monster monster = new Monster(NpcData.getInstance().getTemplate(template));
        monster.setCurrentHpMp(monster.getMaxHp(), monster.getMaxMp());
        return place(name, monster, x);
    }

    public <T extends Creature> T place(String name, T creature, int x) {
        creatures.put(name, creature);
        names.put(creature.getObjectId(), name);
        creature.setHeading(0);
        creature.spawnMe(x, 1, 0);
        return creature;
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
        for (long left = time.toMillis(); left > 0; left -= STEP_MILLIS) {
            clock.millis += STEP_MILLIS;
            playedMillis += STEP_MILLIS;
            if (playedMillis % SECOND == 0) {
                loop.execute(this::everySecond);
            }
            pass();
        }
    }

    /** One pass after that time, without what the server drives each second. */
    public void skipShort(Duration time) {
        skip(time);
    }

    void skip(Duration time) {
        clock.millis += time.toMillis();
        pass();
    }

    /** At most a minute, or the scene fails. */
    public void playUntil(BooleanSupplier happened) {
        final boolean[] over = new boolean[1];
        for (int step = 0; step < 60 * 1_000 / STEP_MILLIS; step++) {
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

    Collection<Creature> creatures() {
        return creatures.values();
    }

    @SuppressWarnings("unchecked")
    public <T extends Creature> T creature(String name) {
        return (T) creatures.get(name);
    }

    // The loop of the server drives these, and it waits.
    private void everySecond() {
        AttackStanceTaskManager.getInstance().run();
        DecayTaskManager.getInstance().run();
        PvpFlagTaskManager.getInstance().run();
        for (Creature creature : List.copyOf(creatures.values())) {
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
        String bytes = packet.replace(" ", "");
        for (Map.Entry<Integer, String> known : names.entrySet()) {
            bytes = bytes.replace("<" + known.getValue() + ">", hex(known.getKey()));
        }
        final Player player = (Player) creatures.get(name);
        final ByteBuf frame = Unpooled.wrappedBuffer(ByteBufUtil.decodeHexDump(bytes));
        act(() -> {
            final Object decoded =
                    adapter.lookup(frame).decoder().decode(frame, ((Client) player.getClient()).connection());
            if (decoded instanceof ClientPacket legacy) {
                legacy.run();
            } else {
                handlerOf(decoded.getClass()).handle(player, (Command) decoded);
            }
        });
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
            for (Creature creature : creatures.values()) {
                try {
                    remove(creature);
                } catch (RuntimeException e) {
                    failures.add(e);
                }
            }
            items.forEach(RecordedFight::remove);
        });
        if (!failures.isEmpty()) {
            throw new IllegalStateException("Creatures of the scene stay in the world", failures.getFirst());
        }
    }

    List<String> transcript() {
        return lines.stream().map(this::withNames).toList();
    }

    private static void remove(Creature creature) {
        AttackStanceTaskManager.getInstance().removeAttackStanceTask(creature);
        DecayTaskManager.getInstance().cancel(creature);
        CreatureFollowTaskManager.getInstance().remove(creature);
        if (creature instanceof Player player) {
            PvpFlagTaskManager.getInstance().remove(player);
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
        World.removeObject(item);
    }

    private String withNames(String line) {
        String named = line;
        for (Map.Entry<Integer, String> known : names.entrySet()) {
            named = named.replace(hex(known.getKey()), "<" + known.getValue() + ">");
        }
        return named;
    }

    private static String hex(int handle) {
        return "%08x".formatted(Integer.reverseBytes(handle));
    }
}
