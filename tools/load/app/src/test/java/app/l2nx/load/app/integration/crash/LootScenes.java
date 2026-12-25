/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.client.GameClient;
import app.l2nx.load.app.integration.client.GroundItem;
import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.protocol.p267.P267Protocol;
import io.netty.channel.EventLoop;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

/**
 * Two kill monsters that always leave the same, alone or in a party, take it up, sweep what was spoiled and hand part of it
 * on over the ground. When loot goes into the bag by itself, one of the two has a full one, and what it finds falls down. After
 * each turn all that the monsters have left is in the two bags, and the bags are stored as they are.
 */
final class LootScenes extends TurnScenes {
    static final String HUNTER = "crashhunter";
    static final String FRIEND = "crashfriend";
    static final String WARDEN = "crashwarden";
    static final List<String> NAMES = List.of(HUNTER, FRIEND, WARDEN);

    /** Animal bones, a stack, and an earring that is none: nobody else in the test has any. */
    private static final int BONES = 1_872;

    private static final int EARRING = 112;
    static final Set<Integer> TEMPLATES = Set.of(BONES, EARRING);
    private static final int BONES_OF_ONE = 5;
    private static final int BONES_OF_A_SPOIL = 3;
    /** Fills a bag. */
    private static final int FILLER = 113;

    private static final int SLOTS = 80;
    /** Of the hunter, a dwarf who spoils, and of the friend. */
    private static final int LEVEL = 40;

    private static final long EXPERIENCE = 15_422_929;
    private static final int SCAVENGER = 54;
    private static final int SPOIL = 254;
    private static final int SPOIL_LEVEL = 4;
    private static final int SWEEPER = 42;
    /** Who finds something keeps it, at random, by turns, and the last two also for the spoil. */
    private static final int DISTRIBUTIONS = 5;

    private static final int FINDERS_KEEPERS = 0;

    /** The advisory lock the test holds while the first save of loot on the ground has to wait at its commit. */
    private static final int HELD_LOOT = 909;

    /** The server writes what has lain for 30 s. */
    private static final Duration BEFORE_ITS_SAVE = Duration.ofSeconds(25);

    /** Longer than two save windows: whoever is saved apart from the held one is saved by then. */
    private static final Duration SAVES = Duration.ofSeconds(5);

    /** What has fallen from the bag of another one may not be taken for some seconds. */
    private static final Duration CLICK_AGAIN = Duration.ofSeconds(1);
    /** Longer than any skill here takes. */
    private static final Duration CAST = Duration.ofSeconds(3);

    static final int MONSTER = 899_990;
    /** In the datapack of the game server, among the NPCs of its own. */
    static final String MONSTER_FILE = "crash_test.xml";

    static final String MONSTER_DATA = """
            <?xml version="1.0" encoding="UTF-8"?>
            <list xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="../../../xsd/npcs.xsd">
              <npc id="%d" level="36" type="Monster" name="Crash Test">
                <race>ANIMAL</race>
                <sex>MALE</sex>
                <stats str="40" int="21" dex="30" wit="20" con="43" men="20">
                  <vitals hp="1" hpRegen="1" mp="1" mpRegen="1" />
                  <attack physical="1" magical="1" random="0" critical="0" accuracy="0" attackSpeed="253" type="SWORD" range="40" distance="80" width="120" />
                  <defence physical="1" magical="1" />
                  <speed>
                    <walk ground="20" />
                    <run ground="50" />
                  </speed>
                </stats>
                <ai aggroRange="0" clanHelpRange="0" isAggressive="false" />
                <corpseTime>30</corpseTime>
                <dropLists>
                  <drop>
                    <group chance="100">
                      <item id="%d" min="%d" max="%d" chance="100" />
                    </group>
                    <group chance="100">
                      <item id="%d" min="1" max="1" chance="100" />
                    </group>
                  </drop>
                  <spoil>
                    <item id="%d" min="%d" max="%d" chance="100" />
                  </spoil>
                </dropLists>
                <collision>
                  <radius normal="10" />
                  <height normal="15" />
                </collision>
              </npc>
            </list>
            """.formatted(
                    MONSTER, BONES, BONES_OF_ONE, BONES_OF_ONE, EARRING, BONES, BONES_OF_A_SPOIL, BONES_OF_A_SPOIL);

    /** On Fantasy Isle, some way from those who die there. */
    static final String PLACE = "x = -56700, y = -56889, z = -2032";

    private final EventLoop loop;
    private final SplittableRandom random;
    private final boolean isGroundSaved;
    private HunterClient hunter;
    private HunterClient friend;
    private GameMaster warden;
    private int monsters;
    /** The object id of the one alive. */
    private int monster;

    private volatile int swept;

    LootScenes(
            EventLoop loop,
            Connection connection,
            SplittableRandom random,
            Callable<P267Protocol> protocol,
            boolean isGroundSaved) {
        super("hunts", connection, protocol);
        this.loop = loop;
        this.random = random;
        this.isGroundSaved = isGroundSaved;
    }

    static void install(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                CREATE CONSTRAINT TRIGGER held_loot AFTER INSERT ON game.items
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                    WHEN (NEW.item_template_id IN (%d, %d) AND NEW.location = 'VOID')
                    EXECUTE FUNCTION crash_test.wait_for_the_test('%d')""".formatted(BONES, EARRING, HELD_LOOT));
        }
    }

    /**
     * No server is running. A turn may have been cut off anywhere, so each round begins without loot.
     *
     * @param isGroundSaved else loot goes into the bag by itself, and the friend gets a full one
     */
    static void store(Connection connection, boolean isGroundSaved) throws SQLException {
        final String names = "('" + String.join("', '", NAMES) + "')";
        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "DELETE FROM game.items WHERE item_template_id IN (%d, %d, %d)".formatted(BONES, EARRING, FILLER));
            statement.execute("UPDATE game.characters SET " + PLACE + " WHERE name IN " + names);
            statement.execute("UPDATE game.characters SET access_level = " + GameMaster.ACCESS_LEVEL + " WHERE name = '"
                    + WARDEN + "'");
            statement.execute("UPDATE game.characters SET character_level = %d, exp = %d WHERE name IN ('%s', '%s')"
                    .formatted(LEVEL, EXPERIENCE, HUNTER, FRIEND));
            statement.execute("""
                WITH dwarf AS (
                    UPDATE game.characters SET race = 'DWARF', class_id = %1$d, base_class_id = %1$d WHERE name = '%2$s'
                    RETURNING id)
                INSERT INTO game.character_skills (character_id, class_index, skill_id, skill_level)
                SELECT id, 0, skill, level FROM dwarf, (VALUES (%3$d, %4$d), (%5$d, 1)) AS skills (skill, level)
                ON CONFLICT DO NOTHING""".formatted(SCAVENGER, HUNTER, SPOIL, SPOIL_LEVEL, SWEEPER));
            if (!isGroundSaved) {
                statement.execute("""
                    INSERT INTO game.items (id, owner_id, item_template_id, count, enchant_level, location, location_slot,
                        custom_type1, custom_type2)
                    SELECT uuidv7(), id, %d, 1, 0, 'INVENTORY', slot, 0, 0
                    FROM game.characters, generate_series(1, %d) slot WHERE name = '%s'""".formatted(FILLER, SLOTS, FRIEND));
            }
        }
    }

    /** How many corpses were swept. */
    int swept() {
        return swept;
    }

    void enter() throws Exception {
        hunter = join(new HunterClient(loop, HUNTER));
        friend = join(new HunterClient(loop, FRIEND));
        warden = join(new GameMaster(loop, WARDEN));
    }

    @Override
    Collection<GameClient> players() {
        return Stream.<GameClient>of(hunter, friend, warden)
                .filter(client -> client != null)
                .toList();
    }

    /**
     * What a monster has left gets a row once it has lain for a while, when the ground is saved. It is taken while that row
     * is being written: whoever took it may not be saved before.
     */
    private void takeWhatIsBeingSaved() throws Exception {
        kill(hunter);
        TimeUnit.MILLISECONDS.sleep(BEFORE_ITS_SAVE.toMillis());
        LateCommits.hold(connection, HELD_LOOT);
        try {
            await(
                    "the first save of what lies there waits at its commit",
                    () -> LateCommits.heldCommits(connection) > 0);
            collect(hunter);
            TimeUnit.MILLISECONDS.sleep(SAVES.toMillis());
        } finally {
            LateCommits.letGo(connection, HELD_LOOT);
        }
    }

    @Override
    void turn() throws Exception {
        // The second time, so that the bones join a stack.
        if (turns() == 1) {
            if (isGroundSaved) {
                takeWhatIsBeingSaved();
            } else {
                findWithAFullBag();
            }
        } else {
            hunt();
        }
        awaitStored();
    }

    private void hunt() throws Exception {
        if (random.nextInt(4) == 0) {
            joinOrLeave();
        }
        // What one finds who is in no party is only for that one, and the friend's bag may be full.
        final HunterClient killer = random.nextInt(3) == 0 && (isGroundSaved || friend.isInParty()) ? friend : hunter;
        if (killer == hunter && random.nextInt(3) == 0) {
            spoilAndSweep();
        } else {
            kill(killer);
        }
        collect(isGroundSaved ? killer : hunter);
        if (random.nextBoolean()) {
            handOn(random.nextBoolean() ? BONES : EARRING);
        }
    }

    /** Who finds something in this party keeps it: it falls at the feet of the friend, and the hunter may take it. */
    private void findWithAFullBag() throws Exception {
        if (hunter.isInParty()) {
            leaveTheParty();
        }
        join(FINDERS_KEEPERS);
        kill(friend);
        collect(hunter);
    }

    /** Whoever changes the table of the items would wait for the held save, and every other save behind it. */
    static void awaitNoHeldSave(Connection connection) throws SQLException {
        LateCommits.hold(connection, HELD_LOOT);
        LateCommits.letGo(connection, HELD_LOOT);
    }

    private void joinOrLeave() throws Exception {
        if (hunter.isInParty()) {
            leaveTheParty();
        } else {
            join(random.nextInt(DISTRIBUTIONS));
        }
    }

    private void join(int distribution) throws Exception {
        hunter.invite(friend, distribution);
        await("both are in a party", () -> hunter.isInParty() && friend.isInParty());
    }

    private void leaveTheParty() throws Exception {
        hunter.leaveParty();
        await("the party is over", () -> !hunter.isInParty() && !friend.isInParty());
    }

    /** The bodies of the last ones lie there too, and may be shown again. */
    private void spawn() throws Exception {
        final Set<Integer> before = hunter.monsters();
        warden.spawnOnce(MONSTER);
        await("a monster stands there", () -> {
            final Set<Integer> now = new HashSet<>(hunter.monsters());
            now.removeAll(before);
            now.retainAll(friend.monsters());
            now.stream().findAny().ifPresent(id -> monster = id);
            return !now.isEmpty();
        });
        monsters++;
    }

    private void kill(HunterClient killer) throws Exception {
        spawn();
        attack(killer);
    }

    /** The first click selects it, the next one attacks; after a skill it may be dead already. */
    private void attack(HunterClient killer) throws Exception {
        killer.click(monster);
        killer.click(monster);
        awaitRepeating(
                "the monster " + monster + " has left its loot",
                () -> inBags(EARRING) == expected(EARRING) || lying(killer, EARRING) != null,
                CLICK_AGAIN,
                () -> killer.click(monster));
    }

    private void spoilAndSweep() throws Exception {
        warden.heal(hunter.objectId());
        spawn();
        hunter.click(monster);
        hunter.useSkill(SPOIL);
        final long castAt = System.nanoTime();
        await("the cast is over", () -> hunter.hasSpoiled() || System.nanoTime() - castAt > CAST.toNanos());
        attack(hunter);
        if (hunter.hasSpoiled()) {
            collect(hunter);
            swept++;
            hunter.click(monster);
            hunter.useSkill(SWEEPER);
            // Nothing is left for a second sweep.
            awaitRepeating("it is swept", () -> inBags(BONES) >= expected(BONES), CAST, () -> {
                hunter.click(monster);
                hunter.useSkill(SWEEPER);
            });
        }
    }

    private void awaitRepeating(String event, Callable<Boolean> happened, Duration pause, Runnable again)
            throws Exception {
        final AtomicLong last = new AtomicLong(System.nanoTime());
        await(event, () -> {
            if (happened.call()) {
                return true;
            }
            if (System.nanoTime() - last.get() >= pause.toNanos()) {
                last.set(System.nanoTime());
                again.run();
            }
            return false;
        });
    }

    /** Until all that monsters have left is in the bags of the two. */
    private void collect(HunterClient by) throws Exception {
        for (int template : random.nextBoolean() ? List.of(BONES, EARRING) : List.of(EARRING, BONES)) {
            while (inBags(template) < expected(template)) {
                await(
                        "what is missing lies there",
                        () -> inBags(template) >= expected(template) || lying(by, template) != null);
                if (lying(by, template) != null) {
                    pickUp(by, template);
                }
            }
        }
    }

    private void handOn(int template) throws Exception {
        final HunterClient from = held(hunter, template).isEmpty() ? friend : hunter;
        final HeldItem held = held(from, template).iterator().next();
        final long before = countOf(from, template);
        final long part = random.nextLong(held.count()) + 1;
        from.drop(held.objectId(), part);
        await("a part of it is put down", () -> {
            // The cast of a sweep goes on after its loot. A drop nobody has refused may still be on its way.
            if (from.isDropRefused()) {
                from.drop(held.objectId(), part);
            }
            return lying(hunter, template) != null
                    && lying(friend, template) != null
                    && countOf(from, template) == before - part;
        });
        pickUp(!isGroundSaved || from == friend ? hunter : friend, template);
    }

    /** In a party it may go to the other one. */
    private void pickUp(HunterClient client, int template) throws Exception {
        final int thing = lying(client, template).objectId();
        final long before = inBags(template);
        client.click(thing);
        awaitRepeating(
                client.account() + " has taken it",
                () -> inBags(template) > before,
                CLICK_AGAIN,
                () -> client.click(thing));
        // Else the next step takes it for the thing that falls then.
        await(
                "nobody sees it lie there any more",
                () -> players().stream().noneMatch(player -> player.ground().containsKey(thing)));
    }

    private void awaitStored() throws Exception {
        await("both bags are stored as they are", () -> {
            assertNothingDoubled(connection);
            return isStored(hunter) && isStored(friend);
        });
    }

    private boolean isStored(HunterClient client) throws SQLException {
        for (int template : TEMPLATES) {
            final long inTheBag = countOf(client, template);
            if (stored(connection, template, " AND location = 'INVENTORY' AND owner.name = '" + client.account() + "'")
                    != inTheBag) {
                return false;
            }
        }
        return true;
    }

    /** At any time, also after the kill. */
    void assertNothingDoubled(Connection connection) throws SQLException {
        for (int template : TEMPLATES) {
            assertThat(stored(connection, template, ""))
                    .as("pieces of the item %d after %d monsters, %d of them swept", template, monsters, swept)
                    .isLessThanOrEqualTo(expected(template));
        }
    }

    private static long stored(Connection connection, int template, String where) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT coalesce(sum(count), 0) FROM game.items LEFT JOIN game.characters owner ON owner.id = owner_id
                    WHERE item_template_id = %d%s""".formatted(template, where))) {
            row.next();
            return row.getLong(1);
        }
    }

    private long expected(int template) {
        return template == BONES ? (long) monsters * BONES_OF_ONE + (long) swept * BONES_OF_A_SPOIL : monsters;
    }

    private static GroundItem lying(GameClient client, int template) {
        return client.ground().values().stream()
                .filter(item -> item.templateId() == template)
                .findFirst()
                .orElse(null);
    }

    private static Collection<HeldItem> held(GameClient client, int template) {
        return client.bag().values().stream()
                .filter(item -> item.templateId() == template)
                .toList();
    }

    private static long countOf(GameClient client, int template) {
        return held(client, template).stream().mapToLong(HeldItem::count).sum();
    }

    private long inBags(int template) {
        return Stream.concat(held(hunter, template).stream(), held(friend, template).stream())
                .mapToLong(HeldItem::count)
                .sum();
    }
}
