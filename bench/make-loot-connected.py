"""As make-loot.py, but everybody around has a real connection up to the socket: cipher, queue, frames. Run after make.py (TAKE=1): adds the loot of an epic boss to the benchmark of a shot, which has a real player."""
J = 'chronicles/high-five/server/src/jmh/java/app/l2nx/highfive/'
H = '/*\n * SPDX-FileCopyrightText: 2026 L2NX contributors\n * SPDX-License-Identifier: Apache-2.0\n */\n'
def w(p, s): open(J + p, 'w', encoding='utf-8', newline='\n').write(H + s)
w('network/protocol/p267/mapper/BenchMappers.java', '''package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.data.xml.ItemData;
import java.util.List;

public final class BenchMappers {
    private BenchMappers() {}

    public static P267Mappers inventory(ItemData items) {
        return new P267Mappers(List.of(new MessageShownMapper(null, null, items)), List.of(new InventoryMappers(items), new ReplicationMappers()));
    }
}
''')
w('entity/BenchViewers.java', '''package app.l2nx.highfive.entity;

import app.l2nx.highfive.entity.actor.Player;
import java.lang.reflect.Field;

public final class BenchViewers {
    private BenchViewers() {}

    public static void see(WorldObject shown, Iterable<Player> players) throws ReflectiveOperationException {
        final Field lane = ClientView.class.getDeclaredField("lane");
        lane.setAccessible(true);
        for (Player player : players) {
            lane.set(player.clientView(), app.l2nx.highfive.network.GameClientGroup.laneOf(player.getPort()));
        }
        final Viewers viewers = Viewers.of(players);
        final Field field = WorldObject.class.getDeclaredField("viewers");
        field.setAccessible(true);
        field.set(shown, viewers);
    }
}
''')
p = J + 'partition/InventoryShotBenchmark.java'
s = open(p, encoding='utf-8').read()
def r(a, b, n=1):
    global s
    assert s.count(a) == n, (s.count(a), a); s = s.replace(a, b)
s = s.replace('InventoryShotBenchmark', 'EpicLootBenchmark')
r('    private FrameClient client;\n', '''    private FrameClient client;

    @org.openjdk.jmh.annotations.Param({"0", "2500"})
    public int viewers;

    @org.openjdk.jmh.annotations.Param({"8", "2"})
    public int ioThreads;

    private static final int MEMBERS = 9;
    private static final int HITTERS = 2_500;
    private final List<Player> hitters = new ArrayList<>();
    private boolean onlyExperience;
    private static final int ONE_OF_A_KIND = 90_000;
    private final List<Player> members = new ArrayList<>();
    private Player loner;
    private app.l2nx.highfive.entity.actor.Attackable boss;
    private app.l2nx.highfive.entity.actor.templates.NpcTemplate bossTemplate;
''')
r('            player = Player.load(stored);', '''            player = Player.load(stored);
            for (int i = 0; (viewers > 0) && (i < HITTERS); i++) {
                final Player hitter = Player.load(stored(EntityIds.next()));
                app.l2nx.highfive.vitality.model.Recommendation.KEY.attach(
                        hitter, new app.l2nx.highfive.vitality.model.Recommendation());
                hitters.add(hitter);
            }
            for (int i = 0; i <= MEMBERS; i++) {
                members.add(Player.load(stored(EntityIds.next())));
            }
            loner = members.remove(MEMBERS);''')
r('if ((id != 17) && (id != 1835) &&', 'if ((id != 57) && (id != 17) && (id != 1835) &&')
r('"is_stackable", true)', '"is_stackable", id < ONE_OF_A_KIND)')
r('    // The next shot comes when the client', '''    private void kill(ItemData items, IdentityRegistry registry) {
        new app.l2nx.highfive.managers.ItemManager(
                mock(ITEM_REPOSITORY.class),
                registry,
                mock(WORLD_MAIL.class),
                mock(BACKGROUND_QUERIES.class));
        new CursedWeaponsManager(null, null, null, null, null, null);
        replication = new P267Adapter(BenchMappers.inventory(items));
        PlayerConfig.PLAYER_MAXIMUM_LEVEL = 86;
        final var experience = new app.l2nx.highfive.data.xml.ExperienceData();
        experience.load();
        for (Player hitter : hitters) {
            hitter.getStat().setLevel((byte) 80);
            hitter.getStat().setExp(experience.getExpForLevel(80) + 1);
        }
        try {
            formChannel();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        PlayerConfig.MAX_ADENA = Long.MAX_VALUE / 2;
        PlayerConfig.ALT_PARTY_RANGE = 1600;
        PlayerConfig.AUTO_LOOT_RAIDS = true;
        PlayerConfig.AUTO_LOOT_SLOT_LIMIT = true;
        PlayerConfig.AUTO_LOOT_ITEM_IDS = java.util.Set.of();
        PlayerConfig.INVENTORY_MAXIMUM_NO_DWARF = 1_000;
        PlayerConfig.INVENTORY_MAXIMUM_DWARF = 1_000;
        PlayerConfig.INVENTORY_MAXIMUM_QUEST_ITEMS = 100;
        // Forty things: adena in five heaps, twenty-five stacks, ten that do not stack.
        final List<app.l2nx.highfive.entity.item.holders.ItemHolder> drops = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            drops.add(new app.l2nx.highfive.entity.item.holders.ItemHolder(57, 1_000_003));
        }
        for (int i = 0; i < 25; i++) {
            drops.add(new app.l2nx.highfive.entity.item.holders.ItemHolder(80_000 + i, 7));
        }
        for (int i = 0; i < 10; i++) {
            drops.add(new app.l2nx.highfive.entity.item.holders.ItemHolder(ONE_OF_A_KIND + i, 1));
        }
        bossTemplate = new app.l2nx.highfive.entity.actor.templates.NpcTemplate(
                new StatSet(Map.of("id", 29_068, "name", "Epic", "baseHpMax", 1_000))) {
            @Override
            public List<app.l2nx.highfive.entity.item.holders.ItemHolder> calculateDrops(
                    DROP_TYPE type,
                    app.l2nx.highfive.entity.actor.Creature victim,
                    app.l2nx.highfive.entity.actor.Creature killer) {
                return onlyExperience ? new ArrayList<>() : new ArrayList<>(drops);
            }
        };
        bossTemplate.setSkills(Map.of());
        bossTemplate.setParameters(new StatSet());
        new InstanceManager();
        boss = new app.l2nx.highfive.entity.actor.Attackable(bossTemplate) {
            @Override
            public long getExpReward(int level) {
                return HITTERS * 1_000L;
            }

            @Override
            public int getSpReward(int level) {
                return HITTERS * 100;
            }
        };
        boss.setMustRewardExpSp(true);
        app.l2nx.highfive.config.RatesConfig.MONSTER_EXP_MAX_LEVEL_DIFFERENCE = 200;
        boss.setIsRaid(true);
        try {
            final var party = new app.l2nx.highfive.entity.groups.Party(
                    members.get(0), app.l2nx.highfive.entity.groups.PartyDistributionType.RANDOM);
            final var ofParty = app.l2nx.highfive.entity.groups.Party.class.getDeclaredField("members");
            ofParty.setAccessible(true);
            final var partyOf = Player.class.getDeclaredField("party");
            partyOf.setAccessible(true);
            for (Player member : members) {
                if (member != members.get(0)) {
                    ((List<Player>) ofParty.get(party)).add(member);
                }
                partyOf.set(member, party);
            }
            final List<Player> around = new ArrayList<>();
            final var bare = sun.reflect.ReflectionFactory.getReflectionFactory()
                    .newConstructorForSerialization(Player.class, Object.class.getDeclaredConstructor());
            app.l2nx.highfive.entity.World.init();
            final app.l2nx.engine.geo.GeoEngine geo = (app.l2nx.engine.geo.GeoEngine) java.lang.reflect.Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[] {app.l2nx.engine.geo.GeoEngine.class}, (_, method, args) -> {
                        if (method.getName().equals("reachable")) {
                            return new GEO_POINT((int) args[3], (int) args[4], (int) args[5]);
                        }
                        return method.getReturnType() == boolean.class ? (Object) true : method.getReturnType() == int.class ? (Object) 0 : null;
                    });
            app.l2nx.highfive.geo.Geo.bind(geo, null);
            app.l2nx.highfive.config.GeneralConfig.LIST_PROTECTED_ITEMS = java.util.Set.of();
            app.l2nx.highfive.config.GeneralConfig.AUTODESTROY_ITEM_AFTER = 60;
            app.l2nx.highfive.config.GeneralConfig.MULTIPLE_ITEM_DROP = true;
            for (int i = 0; i < viewers; i++) {
                final Player viewer = (Player) bare.newInstance();
                put(app.l2nx.highfive.entity.WorldObject.class, viewer, "objectId", 900_000_000 + i);
                put(app.l2nx.highfive.entity.WorldObject.class, viewer, "location", new app.l2nx.highfive.entity.Location(i % 50, i / 50, 0));
                put(Player.class, viewer, "accessLevel", bareOf(ACCESS_LEVEL.class));
                put(Player.class, viewer, "client", connection(i));
                put(Player.class, viewer, "clientView", new app.l2nx.highfive.entity.ClientView(viewer));
                put(app.l2nx.highfive.entity.WorldObject.class, viewer, "spawned", true);
                final var region = app.l2nx.highfive.entity.World.regionAt(viewer);
                put(app.l2nx.highfive.entity.WorldObject.class, viewer, "worldRegion", region);
                region.addVisibleObject(viewer);
                around.add(viewer);
            }
            boss.setXYZ(10, 10, 0);
            for (Player near : members) {
                put(app.l2nx.highfive.entity.WorldObject.class, near, "location", new app.l2nx.highfive.entity.Location(10, 10, 0));
            }
            put(app.l2nx.highfive.entity.WorldObject.class, loner, "location", new app.l2nx.highfive.entity.Location(10, 10, 0));
            app.l2nx.highfive.entity.BenchViewers.see(boss, around);
            final var place = app.l2nx.highfive.entity.World.regionAt(boss);
            put(app.l2nx.highfive.entity.WorldObject.class, boss, "worldRegion", place);
            for (Player hitter : hitters) {
                put(app.l2nx.highfive.entity.WorldObject.class, hitter, "location", new app.l2nx.highfive.entity.Location(10, 10, 0));
                put(app.l2nx.highfive.entity.WorldObject.class, hitter, "worldRegion", place);
                put(Player.class, hitter, "client", connection(hitters.indexOf(hitter)));
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        for (Player each : members) {
            connect(each, items);
        }
        final FrameClient ofLast = client;
        connect(loner, items);
        settle();
        settle();
        final long before = adena(members);
        final int frames = ofLast.frames;
        epicToAParty();
        if (adena(members) - before != 5 * 1_000_003L) {
            throw new IllegalStateException("The party got " + (adena(members) - before));
        }
        if (ofLast.frames - frames < 40) {
            throw new IllegalStateException("The last member was told " + (ofLast.frames - frames));
        }
        System.out.println("frames of the last member: " + (ofLast.frames - frames));
        final long alone = adena(List.of(loner));
        epicToOne();
        if (adena(List.of(loner)) - alone != 5 * 1_000_003L) {
            throw new IllegalStateException("The loner got " + (adena(List.of(loner)) - alone));
        }
    }

    private final List<io.netty.channel.embedded.EmbeddedChannel> channels = new ArrayList<>();
    private P267Adapter replication;

    // As the IO threads of a server: a few for all, so what all get is handed over a few times.
    private io.netty.util.concurrent.EventExecutor[] io;

    private app.l2nx.highfive.network.GameClient connection(int number) throws ReflectiveOperationException {
        if (io == null) {
            io = java.util.stream.Stream.generate(io.netty.util.concurrent.DefaultEventExecutor::new)
                    .limit(ioThreads)
                    .toArray(io.netty.util.concurrent.EventExecutor[]::new);
        }
        final var cipher = app.l2nx.protocol.codec.crypt.GameFrameCipher.server();
        final byte[] key = app.l2nx.protocol.game.p267.GameXorKeys.random();
        cipher.setKey(key);
        final var defaults = app.l2nx.network.config.NetworkProperties.defaults();
        final var noop = app.l2nx.network.metrics.NetworkMetrics.noop();
        final var outbound = new app.l2nx.network.channel.outbound.OutboundQueue(cipher, defaults, noop);
        final var channel = app.l2nx.network.test.TestChannels.embedded();
        channel.pipeline().addLast(io[number % io.length], outbound);
        io[number % io.length].submit(() -> {}).syncUninterruptibly();
        final var connection = new app.l2nx.highfive.network.GameConnection(channel, cipher, outbound, noop, defaults);
        channel.attr(app.l2nx.highfive.network.GameConnection.KEY).set(connection);
        final var viewersClient = new app.l2nx.highfive.network.GameClient(connection);
        final var session = bareOf(app.l2nx.engine.core.session.Session.class);
        session.bindPort(new app.l2nx.highfive.network.GameClientAdapter(connection));
        connection.bind(session, viewersClient);
        connection.accept(replication, 267);
        connection.outbound().send(replication.keyFrame(channel.alloc(), key));
        channels.add(channel);
        return viewersClient;
    }

    /** What the IO threads do, outside of the measured time. */
    @org.openjdk.jmh.annotations.TearDown(org.openjdk.jmh.annotations.Level.Invocation)
    public void write() {
        drain();
    }

    private void drain() {
        for (var thread : io) {
            thread.submit(() -> {}).syncUninterruptibly();
        }
        long frames = 0;
        for (var channel : channels) {
            channel.runPendingTasks();
            frames += channel.outboundMessages().size();
            channel.releaseOutbound();
        }
        if (!told && (frames > 0)) {
            told = true;
            System.out.println("frames written to those around: " + frames);
        }
    }

    private boolean told;

    private static void put(Class<?> owner, Object target, String name, Object value) throws ReflectiveOperationException {
        final var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static <T> T bareOf(Class<T> type) throws ReflectiveOperationException {
        return type.cast(sun.reflect.ReflectionFactory.getReflectionFactory()
                .newConstructorForSerialization(type, Object.class.getDeclaredConstructor())
                .newInstance());
    }

    private void connect(Player player, ItemData items) {
        client = new FrameClient(new P267Adapter(BenchMappers.inventory(items)));
        client.setPlayer(player);
        player.setClient(client);
        player.getInventory().showFirst();
    }

    private static long adena(List<Player> players) {
        return players.stream().mapToLong(each -> each.getInventory().getAdena()).sum();
    }

    /** What does not stack is taken away again, or the bags would grow. */
    private static void clear(Player player) {
        for (Item item : List.copyOf(player.getInventory().getItems())) {
            if (item.getId() >= ONE_OF_A_KIND) {
                ItemTransfers.take(ItemProcessType.NONE, player, item, 1, null);
            }
        }
    }

    @Benchmark
    public long epicToAParty() {
        boss.doItemDrop(bossTemplate, members.get(0));
        members.forEach(EpicLootBenchmark::clear);
        return settle();
    }

    private static java.util.stream.Stream<app.l2nx.highfive.entity.WorldObject> lying() {
        return app.l2nx.highfive.entity.World.getVisibleObjects().stream().filter(object -> object.isSpawned()
                && (object.getInstanceType() == app.l2nx.highfive.entity.actor.enums.creature.InstanceType.Item));
    }

    private final List<Pass> laying = new ArrayList<>();
    private final List<Pass> vanishing = new ArrayList<>();
    private final List<Pass> telling = new ArrayList<>();
    private final List<Pass> paying = new ArrayList<>();
    private final List<Pass> sharing = new ArrayList<>();
    private final List<Pass> wholeDeath = new ArrayList<>();
    private int passes;

    /** The time of the clock, of it what the thread has worked, and what the collector took meanwhile. */
    private record Pass(long nanos, long cpu, long waited, long gcMillis, int number, long[] slept, long uptime) {}

    /** Times this thread went to sleep by itself, pages it read from the disk, and what the hypervisor took from all cores in 10 ms. */
    private static long[] sleeps() {
        try {
            final var self = java.nio.file.Path.of("/proc")
                    .resolve(java.nio.file.Files.readSymbolicLink(java.nio.file.Path.of("/proc/thread-self")));
            final long voluntary = java.nio.file.Files.readAllLines(self.resolve("status")).stream()
                    .filter(line -> line.startsWith("voluntary_ctxt_switches"))
                    .mapToLong(line -> Long.parseLong(line.split(":")[1].trim()))
                    .findFirst()
                    .orElseThrow();
            final String stat = java.nio.file.Files.readString(self.resolve("stat"));
            // After the name in brackets the third field is next.
            final long majorFaults = Long.parseLong(stat.substring(stat.lastIndexOf(')') + 2).split(" ")[9]);
            final long steal = Long.parseLong(
                    java.nio.file.Files.readAllLines(java.nio.file.Path.of("/proc/stat")).getFirst().trim().split("\\\\s+")[8]);
            return new long[] {voluntary, majorFaults, steal};
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** How long this thread was ready to run and had no core, by the kernel. */
    private static long waitedForACore() {
        try {
            final var stat = java.nio.file.Path.of("/proc")
                    .resolve(java.nio.file.Files.readSymbolicLink(java.nio.file.Path.of("/proc/thread-self")))
                    .resolve("schedstat");
            return Long.parseLong(java.nio.file.Files.readString(stat).trim().split(" ")[1]);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static long gcMillis() {
        return java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().stream()
                .mapToLong(java.lang.management.GarbageCollectorMXBean::getCollectionTime)
                .sum();
    }

    /** @return the longest pass until it is done */
    private Pass longestPass(java.util.function.BooleanSupplier done, java.time.Duration firstStep) {
        final var threads = java.lang.management.ManagementFactory.getThreadMXBean();
        Pass longest = new Pass(0, 0, 0, 0, 0, new long[3], 0);
        java.time.Duration step = firstStep;
        for (int pass = 0; pass < 400; pass++) {
            time.advance(step);
            step = java.time.Duration.ofMillis(25);
            final long gc = gcMillis();
            final long[] before = sleeps();
            final long uptime = java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime();
            final long waited = waitedForACore();
            final long cpu = threads.getCurrentThreadCpuTime();
            final long start = System.nanoTime();
            world.runPass(time.gameMillis());
            final long nanos = System.nanoTime() - start;
            if (nanos > longest.nanos()) {
                longest = new Pass(nanos, threads.getCurrentThreadCpuTime() - cpu, waitedForACore() - waited, gcMillis() - gc, laying.size(), before, uptime);
                final long[] after = sleeps();
                for (int i = 0; i < after.length; i++) {
                    before[i] = after[i] - before[i];
                }
            }
            passes++;
            drain();
            if (done.getAsBoolean()) {
                return longest;
            }
        }
        throw new IllegalStateException("Not done in 400 passes, there lie " + lying().count());
    }

    private final List<app.l2nx.highfive.entity.groups.Party> parties = new ArrayList<>();
    private app.l2nx.highfive.entity.groups.CommandChannel channel;

    private void formChannel() throws ReflectiveOperationException {
        final var ofParty = app.l2nx.highfive.entity.groups.Party.class.getDeclaredField("members");
        ofParty.setAccessible(true);
        for (int i = 0; i < hitters.size(); i += 9) {
            final var party = new app.l2nx.highfive.entity.groups.Party(
                    hitters.get(i), app.l2nx.highfive.entity.groups.PartyDistributionType.RANDOM);
            put(app.l2nx.highfive.entity.groups.Party.class, party, "level", 80);
            for (Player member : hitters.subList(i + 1, Math.min(i + 9, hitters.size()))) {
                ((List<Player>) ofParty.get(party)).add(member);
            }
            parties.add(party);
        }
        channel = bareOf(app.l2nx.highfive.entity.groups.CommandChannel.class);
        put(app.l2nx.highfive.entity.groups.CommandChannel.class, channel, "parties",
                new it.unimi.dsi.fastutil.objects.ObjectArrayList<>(parties));
        put(app.l2nx.highfive.entity.groups.CommandChannel.class, channel, "leader", hitters.getFirst());
        put(app.l2nx.highfive.entity.groups.CommandChannel.class, channel, "level", 80);
        PlayerConfig.PARTY_XP_CUTOFF_METHOD = PARTY_EXP_TYPE.LEVEL;
        PlayerConfig.PARTY_XP_CUTOFF_LEVEL = 20;
        java.util.Arrays.fill(app.l2nx.highfive.config.custom.ClassBalanceConfig.EXP_AMOUNT_MULTIPLIERS, 1);
        java.util.Arrays.fill(app.l2nx.highfive.config.custom.ClassBalanceConfig.SP_AMOUNT_MULTIPLIERS, 1);
        app.l2nx.highfive.config.RatesConfig.RATE_PARTY_XP = 1;
        app.l2nx.highfive.config.RatesConfig.RATE_PARTY_SP = 1;
    }

    private void join(app.l2nx.highfive.entity.groups.CommandChannel joined) {
        try {
            for (int i = 0; i < hitters.size(); i++) {
                put(Player.class, hitters.get(i), "party", joined == null ? null : parties.get(i / 9));
            }
            for (var party : parties) {
                put(app.l2nx.highfive.entity.groups.Party.class, party, "commandChannel", joined);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private Pass payAll() {
        final long[] before = hitters.stream().mapToLong(Player::getExp).toArray();
        world.execute(() -> {
            boss.clearAggroList();
            hitters.forEach(hitter -> boss.addDamageHate(hitter, 1_000, 1));
            try {
                final var share = app.l2nx.highfive.entity.actor.Attackable.class.getDeclaredMethod(
                        "calculateRewards", app.l2nx.highfive.entity.actor.Creature.class);
                share.setAccessible(true);
                share.invoke(boss, hitters.getLast());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        final boolean drops = !onlyExperience;
        return longestPass(
                () -> {
                    for (int i = 0; i < before.length; i++) {
                        if (hitters.get(i).getExp() <= before[i]) {
                            return false;
                        }
                    }
                    return !drops || (lying().count() == 40);
                },
                java.time.Duration.ofMillis(25));
    }

    /** The real way: laid in the pass of the kill, taken by the auto destroy a minute later. */
    @Benchmark
    public long epicPasses() {
        PlayerConfig.AUTO_LOOT_RAIDS = false;
        world.execute(() -> boss.doItemDrop(bossTemplate, loner));
        laying.add(longestPass(() -> lying().count() == 40, java.time.Duration.ofMillis(25)));
        PlayerConfig.AUTO_LOOT_RAIDS = true;
        vanishing.add(longestPass(() -> lying().count() == 0, java.time.Duration.ofSeconds(66)));
        world.execute(() -> boss.doItemDrop(bossTemplate, loner));
        telling.add(longestPass(() -> true, java.time.Duration.ofMillis(25)));
        clear(loner);
        if (!hitters.isEmpty()) {
            onlyExperience = true;
            paying.add(payAll());
            join(channel);
            sharing.add(payAll());
            join(null);
            // All of a death in one: the drop and what a channel shares.
            onlyExperience = false;
            PlayerConfig.AUTO_LOOT_RAIDS = false;
            join(channel);
            wholeDeath.add(payAll());
            join(null);
            PlayerConfig.AUTO_LOOT_RAIDS = true;
            longestPass(() -> lying().count() == 0, java.time.Duration.ofSeconds(66));
        }
        return passes;
    }

    @org.openjdk.jmh.annotations.TearDown
    public void report() {
        report("laid", laying);
        report("vanished", vanishing);
        report("told and into the bag", telling);
        report("experience to " + HITTERS, paying);
        report("experience to a channel of " + HITTERS, sharing);
        report("drop and experience to a channel of " + HITTERS, wholeDeath);
        for (var thread : io) {
            thread.shutdownGracefully();
        }
    }

    private void report(String what, List<Pass> all) {
        // The first half is warm up.
        final List<Pass> sorted = all.subList(all.size() / 2, all.size()).stream()
                .sorted(java.util.Comparator.comparingLong(Pass::nanos))
                .toList();
        if (sorted.isEmpty()) {
            return;
        }
        final long[] cpu = sorted.stream().mapToLong(Pass::cpu).sorted().toArray();
        System.out.printf("%nLONGEST PASS viewers=%d io=%d %s: median %.2f ms, p90 %.2f, max %.2f; worked: median %.2f, max %.2f; of %d; top:",
                viewers, ioThreads, what, sorted.get(sorted.size() / 2).nanos() / 1e6, sorted.get(sorted.size() * 9 / 10).nanos() / 1e6,
                sorted.getLast().nanos() / 1e6, cpu[cpu.length / 2] / 1e6, cpu[cpu.length - 1] / 1e6, sorted.size());
        for (Pass pass : sorted.reversed().subList(0, Math.min(4, sorted.size()))) {
            System.out.printf(" %.1f=cpu%.1f+wait%.1f,gc%d,#%d,slept%d,maj%d,steal%d,at%.3f", pass.nanos() / 1e6, pass.cpu() / 1e6, pass.waited() / 1e6, pass.gcMillis(), pass.number(), pass.slept()[0], pass.slept()[1], pass.slept()[2], pass.uptime() / 1e3);
        }
        System.out.println();
    }

    @Benchmark
    public long epicToOne() {
        boss.doItemDrop(bossTemplate, loner);
        clear(loner);
        return settle();
    }

    // The next shot comes when the client''')
r('''    // The next shot comes when the client has been told of this one.
''', '')
# after the shot has been armed
r('        arm(registry);\n', '        arm(registry);\n        kill(ItemData.getInstance(), registry);\n')
import subprocess, re
for name in ('ItemRepository', 'WorldMail', 'BackgroundQueries', 'DropType', 'GeoPoint', 'AccessLevel', 'PartyExpType'):
    f = [x for x in subprocess.check_output(['git', 'ls-files', f'*/{name}.java'], text=True).split() if '/src/main/java/' in x][0]
    s = s.replace({'PartyExpType': 'PARTY_EXP_TYPE', 'GeoPoint': 'GEO_POINT', 'AccessLevel': 'ACCESS_LEVEL', 'ItemRepository': 'ITEM_REPOSITORY', 'WorldMail': 'WORLD_MAIL', 'BackgroundQueries': 'BACKGROUND_QUERIES', 'DropType': 'DROP_TYPE'}[name], f.split('/src/main/java/')[1][:-5].replace('/', '.'))
if subprocess.check_output(['git', 'ls-files', '*/partition/MassWork.java'], text=True).strip():
    assert s.count('        time = clock;\n') == 1
    s = s.replace('        time = clock;\n', '        time = clock;\n        app.l2nx.highfive.partition.MassWork.swap(new app.l2nx.highfive.partition.MassWork(System::nanoTime));\n')
s = re.sub(r'@OutputTimeUnit\(TimeUnit\.\w+\)', '@OutputTimeUnit(TimeUnit.MICROSECONDS)', s)
# A mock remembers every call: the heap of a long run was full of them.
s = re.sub(r'(?<![\w.])mock\(([\w.]+\.class)\)', r'mock(\1, org.mockito.Mockito.withSettings().stubOnly())', s)
r('withSettings().mockMaker(MockMakers.INLINE);', 'withSettings().mockMaker(MockMakers.INLINE).stubOnly();')
import os
os.remove(p)
open(J + 'partition/EpicLootBenchmark.java', 'w', encoding='utf-8', newline='\n').write(s)
print('jmh: epic loot written')
