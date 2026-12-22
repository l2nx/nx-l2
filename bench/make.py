"""Run from the root of a tree: writes the benchmark of one shot from CharacterDiffBenchmark, which has a real player."""
import re, os
J = 'chronicles/high-five/server/src/jmh/java/app/l2nx/highfive/'
H = '/*\n * SPDX-FileCopyrightText: 2026 L2NX contributors\n * SPDX-License-Identifier: Apache-2.0\n */\n'
def w(p, s):
    os.makedirs(os.path.dirname(J + p), exist_ok=True); open(J + p, 'w', encoding='utf-8', newline='\n').write(H + s)
w('network/protocol/p267/mapper/BenchMappers.java', '''package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.data.xml.ItemData;
import java.util.List;

public final class BenchMappers {
    private BenchMappers() {}

    public static P267Mappers inventory(ItemData items) {
        return new P267Mappers(List.of(), List.of(new InventoryMappers(items)));
    }
}
''')
w('entity/actor/BenchShots.java', '''package app.l2nx.highfive.entity.actor;

public final class BenchShots {
    private BenchShots() {}

    public static void arrow(Player player) {
        player.reduceArrowCount(false);
    }
}
''')
s = open(J + 'partition/CharacterDiffBenchmark.java', encoding='utf-8').read()
def r(a, b, n=1):
    global s
    assert s.count(a) == n, (s.count(a), a); s = s.replace(a, b)
s = s.replace('CharacterDiffBenchmark', 'InventoryShotBenchmark')
s = s.replace('import org.openjdk.jmh.annotations.Param;\n', '')
r('    @Param({"0", "10"})\n    public int changedRows;\n', '''    private final int changedRows = 0;
    private static final Duration BETWEEN_SHOTS = Duration.ofMillis(700);

    private Loop world;
    private ManualGameClock time;
    private Player player;
    private Item shots;
    private FrameClient client;
''')
r('    @Param({"items", "character_skills", "character_shortcuts", "character_quests", "character_macros"})\n    public String table;\n', '    private final String table = "items";\n')
r('    @Benchmark\n    public RowChanges<?, ?> diffTable() {', '    public RowChanges<?, ?> diffTable() {')
r('@OutputTimeUnit(TimeUnit.MICROSECONDS)', '@OutputTimeUnit(TimeUnit.NANOSECONDS)')
r('        previous = WorldPartition.swap(loop);\n', '        previous = WorldPartition.swap(loop);\n        world = loop;\n        time = clock;\n')
r('        previousReplication = Replication.swap(new StateReplication(', '        final StateReplication replication = new StateReplication(')
r('                new P267StatePackets()));\n', '                new P267StatePackets());\n        replication.install(loop);\n        previousReplication = Replication.swap(replication);\n')
r('            final Player player = Player.load(stored);', '            player = Player.load(stored);')
r('''        final int changed = changed(diff());
        if (changed != changedRows) {
            throw new IllegalStateException("The fixture has " + changed + " changed rows, not " + changedRows);
        }
''', '''        arm(registry);
''')
r('''    @Benchmark
    public List<RowChanges<?, ?>> diff() {''', '''    private void arm(IdentityRegistry registry) {
        final ItemData items = new Catalogue();
        EnchantItemOptionsData.getInstance();
        PlayerConfig.ALT_WEIGHT_LIMIT = 1;
        client = new FrameClient(new P267Adapter(BenchMappers.inventory(items)));
        client.setPlayer(player);
        final Item arrows = new Item(registry.allocateTransient(), items.getTemplate(17));
        arrows.setCount(100_000_000);
        shots = new Item(registry.allocateTransient(), items.getTemplate(1835));
        shots.setCount(100_000_000);
        player.getInventory().addItem(ItemProcessType.NONE, arrows, null, null);
        player.getInventory().addItem(ItemProcessType.NONE, shots, null, null);
        player.getInventory().setPaperdollItem(Inventory.PAPERDOLL_LHAND, arrows);
        player.setClient(client);
        try {
            PlayerInventory.class.getMethod("showFirst").invoke(player.getInventory());
        } catch (NoSuchMethodException e) {
            // Before the switch.
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        settle();
        settle();
        client.frames = 0;
        final long before = arrows.getCount();
        arrow();
        // The update, and after the switch the load behind it.
        if ((arrows.getCount() != before - 1) || (client.frames < 1)) {
            throw new IllegalStateException("A shot took " + (before - arrows.getCount()) + " and sent " + client.frames);
        }
        System.out.println("frames of an arrow: " + client.frames);
        client.frames = 0;
        arrowAndSoulshot();
        System.out.println("frames of an arrow and a soulshot: " + client.frames);
    }

    /** The items of the fixture and the two kinds that are shot; the constructor makes it the one the engine asks. */
    private static final class Catalogue extends ItemData {
        // An array, as in the real one.
        private final EtcItem[] known = new EtcItem[100_000];

        @Override
        public ItemTemplate getTemplate(int id) {
            if ((id != 17) && (id != 1835) && (id < FIRST_ITEM_TEMPLATE)) {
                return null;
            }
            if (known[id] == null) {
                known[id] = new EtcItem(new StatSet(Map.of("item_id", id, "name", "Bench " + id, "is_stackable", true)));
            }
            return known[id];
        }
    }

    // The next shot comes when the client has been told of this one.
    private long settle() {
        time.advance(BETWEEN_SHOTS);
        world.runPass(time.gameMillis());
        return client.bytes;
    }

    @Benchmark
    public long arrow() {
        BenchShots.arrow(player);
        return settle();
    }

    @Benchmark
    public long arrowAndSoulshot() {
        player.destroyItem(ItemProcessType.NONE, shots, 1, null, false);
        BenchShots.arrow(player);
        return settle();
    }

    /** As in a fight: the arrow goes when the attack starts, the soulshot when it hits, passes later. */
    @Benchmark
    public long arrowThenSoulshot() {
        BenchShots.arrow(player);
        settle();
        player.destroyItem(ItemProcessType.NONE, shots, 1, null, false);
        return settle();
    }

    /** What the loop costs without a shot. */
    @Benchmark
    public long nothing() {
        return settle();
    }

    private static final class FrameClient extends GameClient {
        private final P267Adapter adapter;
        private long bytes;
        private int frames;
        private final ClientPort port = new ClientPort() {
            @Override
            public void emit(ViewEvent event) {
                adapter.serialize(event, FrameClient.this, PooledByteBufAllocator.DEFAULT).forEach(FrameClient.this::keep);
            }

            @Override
            public void emitAndClose(ViewEvent event) {
                emit(event);
            }

            @Override
            public void legacy(LegacyPacket packet) {
                keep(adapter.serializeLegacy(packet, FrameClient.this, PooledByteBufAllocator.DEFAULT));
            }

            @Override
            public void legacyAndClose(LegacyPacket packet) {
                legacy(packet);
            }
        };

        private FrameClient(P267Adapter adapter) {
            super(withoutNetwork());
            this.adapter = adapter;
        }

        private static GameConnection withoutNetwork() {
            final EmbeddedChannel channel = new EmbeddedChannel();
            final GameFrameCipher cipher = GameFrameCipher.server();
            final NetworkProperties properties = NetworkProperties.defaults();
            final NetworkMetrics metrics = NetworkMetrics.noop();
            return new GameConnection(channel, cipher, new OutboundQueue(cipher, properties, metrics), metrics, properties);
        }

        private void keep(ByteBuf frame) {
            bytes += frame.readableBytes();
            frames++;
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

    public List<RowChanges<?, ?>> diff() {''')
q = 'app.l2nx.highfive.'
new = ['app.l2nx.engine.core.session.SessionState', 'app.l2nx.engine.core.session.outbound.ClientPort', 'app.l2nx.engine.core.session.outbound.LegacyPacket', 'app.l2nx.engine.core.session.outbound.ViewEvent',
       q + 'data.xml.EnchantItemOptionsData', q + 'entity.item.ItemTemplate', q + 'entity.actor.BenchShots', q + 'entity.item.enums.ItemProcessType', q + 'entity.itemcontainer.Inventory', q + 'entity.itemcontainer.PlayerInventory',
       q + 'network.GameClient', q + 'network.GameConnection', q + 'network.protocol.p267.P267Adapter', q + 'network.protocol.p267.mapper.BenchMappers',
       'app.l2nx.network.channel.outbound.OutboundQueue', 'app.l2nx.network.config.NetworkProperties', 'app.l2nx.network.metrics.NetworkMetrics', 'app.l2nx.protocol.codec.crypt.GameFrameCipher',
       'io.netty.buffer.ByteBuf', 'io.netty.buffer.PooledByteBufAllocator', 'io.netty.channel.embedded.EmbeddedChannel']
L = s.split('\n'); i = [k for k, l in enumerate(L) if l.startswith('import ') and not l.startswith('import static')]
L[i[0]:i[-1] + 1] = sorted(set(l for l in L[i[0]:i[-1] + 1] if l) | {f'import {n};' for n in new}); s = '\n'.join(L)
if os.environ.get('TAKE'):  # delivery 3a: a shot is taken by ItemTransfers.take
    r('player.destroyItem(ItemProcessType.NONE, shots, 1, null, false);', 'ItemTransfers.take(ItemProcessType.NONE, player, shots, 1, null);', 2)
    r('import app.l2nx.highfive.network.GameClient;\n', 'import app.l2nx.highfive.item.ItemTransfers;\nimport app.l2nx.highfive.network.GameClient;\n')
open(J + 'partition/InventoryShotBenchmark.java', 'w', encoding='utf-8', newline='\n').write(s)
if os.environ.get('NOLOAD'):
    p = 'chronicles/high-five/server/src/main/java/app/l2nx/highfive/network/protocol/p267/mapper/InventoryMappers.java'
    t = open(p, encoding='utf-8').read(); assert t.count('        packets.add(load);\n') == 1
    open(p, 'w', encoding='utf-8', newline='\n').write(t.replace('        packets.add(load);\n', ''))
print('jmh: written')
