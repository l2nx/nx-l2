"""Run after make.py (TAKE=1): adds the loot of an epic boss to the benchmark of a shot, which has a real player."""
J = 'chronicles/high-five/server/src/jmh/java/app/l2nx/highfive/'
H = '/*\n * SPDX-FileCopyrightText: 2026 L2NX contributors\n * SPDX-License-Identifier: Apache-2.0\n */\n'
def w(p, s): open(J + p, 'w', encoding='utf-8', newline='\n').write(H + s)
w('network/protocol/p267/mapper/BenchMappers.java', '''package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.data.xml.ItemData;
import java.util.List;

public final class BenchMappers {
    private BenchMappers() {}

    public static P267Mappers inventory(ItemData items) {
        return new P267Mappers(List.of(new MessageShownMapper(null, null, items)), List.of(new InventoryMappers(items)));
    }
}
''')
w('entity/BenchViewers.java', '''package app.l2nx.highfive.entity;

import app.l2nx.highfive.entity.actor.Player;
import java.lang.reflect.Field;

public final class BenchViewers {
    private BenchViewers() {}

    public static void see(WorldObject shown, Iterable<Player> players) throws ReflectiveOperationException {
        final Viewers viewers = new Viewers();
        for (Player player : players) {
            viewers.add(player, null);
        }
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

    private static final int MEMBERS = 9;
    private static final int ONE_OF_A_KIND = 90_000;
    private final List<Player> members = new ArrayList<>();
    private Player loner;
    private app.l2nx.highfive.entity.actor.Attackable boss;
    private app.l2nx.highfive.entity.actor.templates.NpcTemplate bossTemplate;
''')
r('            player = Player.load(stored);', '''            player = Player.load(stored);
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
                return new ArrayList<>(drops);
            }
        };
        bossTemplate.setSkills(Map.of());
        bossTemplate.setParameters(new StatSet());
        new InstanceManager();
        boss = new app.l2nx.highfive.entity.actor.Attackable(bossTemplate);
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
            app.l2nx.highfive.config.GeneralConfig.AUTODESTROY_ITEM_AFTER = 0;
            app.l2nx.highfive.config.GeneralConfig.MULTIPLE_ITEM_DROP = true;
            for (int i = 0; i < viewers; i++) {
                final Player viewer = (Player) bare.newInstance();
                put(app.l2nx.highfive.entity.WorldObject.class, viewer, "objectId", 900_000_000 + i);
                put(app.l2nx.highfive.entity.WorldObject.class, viewer, "location", new app.l2nx.highfive.entity.Location(i % 50, i / 50, 0));
                put(Player.class, viewer, "accessLevel", bareOf(ACCESS_LEVEL.class));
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
        final long lay = layOnce();
        if (lay != 40) {
            throw new IllegalStateException("On the ground lay " + lay);
        }
        final long alone = adena(List.of(loner));
        epicToOne();
        if (adena(List.of(loner)) - alone != 5 * 1_000_003L) {
            throw new IllegalStateException("The loner got " + (adena(List.of(loner)) - alone));
        }
    }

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

    private long layOnce() {
        PlayerConfig.AUTO_LOOT_RAIDS = false;
        boss.doItemDrop(bossTemplate, loner);
        PlayerConfig.AUTO_LOOT_RAIDS = true;
        final long lay = lying().count();
        epicToTheGround();
        if (lying().count() != 0) {
            throw new IllegalStateException("Something stays on the ground");
        }
        return lay;
    }

    private static java.util.stream.Stream<app.l2nx.highfive.entity.WorldObject> lying() {
        return app.l2nx.highfive.entity.World.getVisibleObjects().stream().filter(object -> object.isSpawned()
                && (object.getInstanceType() == app.l2nx.highfive.entity.actor.enums.creature.InstanceType.Item));
    }

    /** Without auto loot: all of it falls to the ground, is seen by everybody around and vanishes again. */
    @Benchmark
    public long epicToTheGround() {
        PlayerConfig.AUTO_LOOT_RAIDS = false;
        boss.doItemDrop(bossTemplate, loner);
        PlayerConfig.AUTO_LOOT_RAIDS = true;
        lying().toList().forEach(app.l2nx.highfive.entity.WorldObject::decayMe);
        return settle();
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
for name in ('ItemRepository', 'WorldMail', 'BackgroundQueries', 'DropType', 'GeoPoint', 'AccessLevel'):
    f = [x for x in subprocess.check_output(['git', 'ls-files', f'*/{name}.java'], text=True).split() if '/src/main/java/' in x][0]
    s = s.replace({'GeoPoint': 'GEO_POINT', 'AccessLevel': 'ACCESS_LEVEL', 'ItemRepository': 'ITEM_REPOSITORY', 'WorldMail': 'WORLD_MAIL', 'BackgroundQueries': 'BACKGROUND_QUERIES', 'DropType': 'DROP_TYPE'}[name], f.split('/src/main/java/')[1][:-5].replace('/', '.'))
s = re.sub(r'@OutputTimeUnit\(TimeUnit\.\w+\)', '@OutputTimeUnit(TimeUnit.MICROSECONDS)', s)
import os
os.remove(p)
open(J + 'partition/EpicLootBenchmark.java', 'w', encoding='utf-8', newline='\n').write(s)
print('jmh: epic loot written')
