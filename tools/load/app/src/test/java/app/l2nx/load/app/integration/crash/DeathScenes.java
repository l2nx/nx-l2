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
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.SplittableRandom;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * One who has karma dies again and again, loses a thing each time, and is brought back by a game master; the thing is taken
 * by another one or lies there meanwhile. Each turn begins once all of the last one is stored, so a commit has one death at
 * most.
 */
@Slf4j
@RequiredArgsConstructor
final class DeathScenes {
    static final String VICTIM = "crashvictim";
    static final String PICKER = "crashpicker";
    static final String REAPER = "crashreaper";
    static final List<String> NAMES = List.of(VICTIM, PICKER, REAPER);
    /** At war with each other: of the victim and of the one who kills it. */
    static final List<String> CLANS = List.of("crashvictims", "crashreapers");

    private static final int POINTS = 10_000;

    /** A shirt: nobody else has one. */
    static final int THING = 21;

    /** On Fantasy Isle, where no guard stands: it would kill whoever has karma before the game master does. */
    static final String PLACE = "x = -59004, y = -56889, z = -2032";

    private static final int THINGS = 3;
    private static final int LEVEL = 40;
    private static final long EXPERIENCE = 16_000_000;
    /** More than the setting l2nx.pvp.drop.min-murders. */
    private static final int KILLS = 10;
    /** Below 200 a death takes all of the karma, and a thing has to fall all the same. */
    private static final int LITTLE_KARMA = 120;

    private static final int MUCH_KARMA = 900;
    /** The advisory lock the test holds while a save of the victim has to wait at its commit. */
    private static final int HELD_VICTIM = 908;

    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);
    /** Longer than two save windows: whoever is saved apart from the held victim is saved by then. */
    private static final Duration SAVES = Duration.ofSeconds(5);

    private final EventLoop loop;
    /** Of its own: the scenes run beside the test. */
    private final Connection connection;

    private final SplittableRandom random;
    private final Callable<P267Protocol> protocol;
    private final CompletableFuture<Void> ended = new CompletableFuture<>();

    /** {@code null} while it is out of the game. */
    private VictimClient victim;

    private GameClient picker;
    private GameMaster reaper;
    /** Of the victim before its next death. */
    private int karma;
    /** Of the one who kills it, before that death. */
    private int kills;

    /** What the scenes wait for at the moment, {@code null} for nothing; one that was given up stays. */
    private volatile Wait wait;

    private volatile boolean stopping;
    private long stoppedAt;
    private volatile int turns;

    /** @param since of {@link System#nanoTime} */
    private record Wait(String event, long since) {}

    static void install(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                CREATE CONSTRAINT TRIGGER held_victim AFTER UPDATE ON game.characters
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.name = '%s' AND NEW.karma > OLD.karma)
                    EXECUTE FUNCTION crash_test.wait_for_the_test('%d')""".formatted(VICTIM, HELD_VICTIM));
        }
    }

    /**
     * No server is running. The things are new, as the last turn may have been cut off anywhere; the victim stays as it was
     * stored, dead or alive.
     */
    static void store(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            final String names = "('" + String.join("', '", NAMES) + "')";
            statement.execute("DELETE FROM game.items WHERE item_template_id = " + THING
                    + " OR owner_id IN (SELECT id FROM game.characters WHERE name IN " + names + ")");
            statement.execute("UPDATE game.characters SET " + PLACE + " WHERE name IN " + names);
            statement.execute("UPDATE game.characters SET access_level = " + GameMaster.ACCESS_LEVEL + " WHERE name = '"
                    + REAPER + "'");
            statement.execute("""
                UPDATE game.characters SET character_level = %d, exp = %d, exp_before_death = 0, karma = 0, pk_kills = %d,
                    current_hp = 100
                WHERE name = '%s' AND character_level <> %d""".formatted(LEVEL, EXPERIENCE, KILLS, VICTIM, LEVEL));
            statement.execute("""
                INSERT INTO game.items (id, owner_id, item_template_id, count, enchant_level, location, location_slot,
                    custom_type1, custom_type2)
                SELECT uuidv7(), id, %d, 1, 0, 'INVENTORY', slot, 0, 0
                FROM game.characters, generate_series(1, %d) slot WHERE name = '%s'""".formatted(THING, THINGS, VICTIM));
        }
    }

    /** No server is running; once, before the first round. */
    static void storeClans(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            for (int clan = 0; clan < CLANS.size(); clan++) {
                statement.execute("""
                    WITH clan AS (
                        INSERT INTO game.clans (id, name, clan_level, reputation_score, leader_character_id)
                        SELECT uuidv7(), '%1$s', 5, %2$d, id FROM game.characters WHERE name = '%3$s'
                        RETURNING id),
                    ranks AS (
                        INSERT INTO game.clan_rank_privileges (clan_id, power_grade, privilege_mask)
                        SELECT id, grade, 0 FROM clan, generate_series(1, 9) AS grade)
                    UPDATE game.characters SET clan_id = clan.id, power_grade = 1
                    FROM clan WHERE name = '%3$s'""".formatted(CLANS.get(clan), POINTS, clan == 0 ? VICTIM : REAPER));
            }
            statement.execute("""
                INSERT INTO game.clan_wars (clan_id, enemy_clan_id)
                SELECT one.id, other.id FROM game.clans one, game.clans other
                WHERE one.name IN ('%1$s', '%2$s') AND other.name IN ('%1$s', '%2$s') AND one.id <> other.id""".formatted(CLANS.getFirst(), CLANS.getLast()));
        }
    }

    void enter() throws Exception {
        picker = join(new GameClient(loop, PICKER, PICKER, null, 0));
        reaper = join(new GameMaster(loop, REAPER));
        enterVictim();
        if (isStored("exp_before_death > 0")) {
            reaper.resurrect(victim.objectId());
            await(
                    "the experience is back after the restart",
                    () -> isStored("exp_before_death = 0 AND exp = " + EXPERIENCE));
        }
    }

    /**
     * The death waits behind a save under way, and what has fallen is taken meanwhile: whoever took it may not be saved
     * before the death is. No other save may be held at this time.
     */
    void dieDuringASave() throws Exception {
        final int before = storedKarma();
        karma = before + MUCH_KARMA;
        LateCommits.hold(connection, HELD_VICTIM);
        try {
            reaper.setKarma(victim.objectId(), karma);
            await("a save of " + VICTIM + " waits at its commit", () -> LateCommits.heldCommits(connection) == 1);
            kill();
            await("a thing falls", () -> fallen() != null);
            pickUp(picker);
            TimeUnit.MILLISECONDS.sleep(SAVES.toMillis());
        } finally {
            LateCommits.letGo(connection, HELD_VICTIM);
        }
        // Until then the database has the state before the held save, which looks like one after a resurrection.
        await("the death after the held save is stored", () -> {
            final int stored = storedKarma();
            return stored > before && stored < karma;
        });
        raise();
        giveBack();
    }

    void play() {
        Thread.ofVirtual().name("deaths").start(() -> {
            try {
                while (!stopping) {
                    turn();
                    turns++;
                }
                ended.complete(null);
            } catch (Throwable e) {
                ended.completeExceptionally(e);
            }
        });
    }

    int turns() {
        return turns;
    }

    void assertNotBroken() {
        if (ended.isCompletedExceptionally()) {
            throw new AssertionError("The deaths have come to an end", ended.exceptionNow());
        }
    }

    /** Right before the kill, which cuts off the turn under way: how that one fails says nothing. */
    void stop() {
        stoppedAt = System.nanoTime();
        stopping = true;
    }

    /** After the kill. */
    void awaitEnd() throws Exception {
        ended.exceptionally(_ -> null).get(ENTRY_TIMEOUT.multipliedBy(3).toSeconds(), TimeUnit.SECONDS);
        connection.close();
        log.info("{} whole turns of a death", turns);
    }

    /** @param patience how long at most a turn may have waited for one thing when the server was killed */
    void assertNoHangingWait(Duration patience) {
        if (wait != null) {
            assertThat(Duration.ofNanos(stoppedAt - wait.since()))
                    .as("the wait for \"%s\" when the server was killed", wait.event())
                    .isLessThan(patience);
        }
    }

    private void turn() throws Exception {
        karma = storedKarma();
        if (karma == 0) {
            // Only from 0: karma that falls is a death for the laws.
            karma = random.nextBoolean() ? LITTLE_KARMA : MUCH_KARMA + random.nextInt(MUCH_KARMA);
            reaper.setKarma(victim.objectId(), karma);
            await("the karma is stored", () -> isStored("karma = " + karma));
        }

        kill();
        await("a thing falls", () -> fallen() != null);
        switch (random.nextInt(4)) {
            case 0 -> {
                pickUp(picker);
                raise();
            }
            case 1 -> {
                raise();
                pickUp(picker);
            }
            case 2 -> {
                // The one who lost it is out of the game, still dead.
                victim.leave();
                get("the end of " + VICTIM, victim.stopped());
                victim = null;
                pickUp(picker);
                enterVictim();
                raise();
            }
            default -> {
                raise();
                pickUp(victim);
            }
        }
        giveBack();
    }

    private void kill() throws SQLException {
        kills = (int) count("SELECT pvp_kills FROM game.characters WHERE name = '" + REAPER + "'");
        reaper.kill(victim.objectId());
    }

    private void giveBack() throws Exception {
        if (!things(picker).isEmpty()) {
            picker.drop(things(picker).iterator().next().objectId(), 1);
            await("the thing is put down", () -> fallen() != null);
            pickUp(victim);
        }
        await(
                "a kill in a war of two clans is a PvP kill for the one who did it, and no more",
                () -> count("SELECT count(*) FROM game.characters WHERE name = '" + REAPER
                                + "' AND pk_kills = 0 AND karma = 0 AND pvp_kills = " + (kills + 1))
                        == 1);
        await("all things are stored with " + VICTIM, () -> count("""
                SELECT count(*) FROM game.items JOIN game.characters owner ON owner.id = owner_id
                WHERE name = '%s' AND item_template_id = %d AND location = 'INVENTORY'""".formatted(VICTIM, THING)) == THINGS);
    }

    private int storedKarma() throws SQLException {
        return (int) count("SELECT karma FROM game.characters WHERE name = '" + VICTIM + "'");
    }

    private void enterVictim() throws Exception {
        victim = join(new VictimClient(loop, VICTIM));
        await(
                "the stored level of the death penalty is shown",
                () -> victim.isShownPenalty(
                        (int) count("SELECT death_penalty_level FROM game.characters WHERE name = '" + VICTIM + "'")));
    }

    private GroundItem fallen() {
        return picker.ground().values().stream()
                .filter(item -> item.templateId() == THING)
                .findFirst()
                .orElse(null);
    }

    private void pickUp(GameClient client) throws Exception {
        final GroundItem fallen = fallen();
        // Who has just lost it may hear of that after the others see it lie there.
        await(
                client.account() + " sees the thing, and no more in its bag",
                () -> client.ground().containsKey(fallen.objectId())
                        && !client.bag().containsKey(fallen.objectId()));
        client.click(fallen.objectId());
        await(client.account() + " has taken it", () -> client.bag().containsKey(fallen.objectId()));
        // Else the next step takes it for the thing that falls then.
        await(
                "nobody sees it lie there any more",
                () -> Stream.of(victim, picker)
                        .filter(Objects::nonNull)
                        .noneMatch(player -> player.ground().containsKey(fallen.objectId())));
    }

    private void raise() throws Exception {
        if (random.nextBoolean()) {
            // Else the death and its end are often in one commit.
            await("the death is stored", () -> isStored("exp_before_death = " + EXPERIENCE));
        }
        reaper.resurrect(victim.objectId());
        // The karma tells it from the state before the death.
        await(
                "the experience is back",
                () -> isStored("exp_before_death = 0 AND exp = %d AND karma < %d".formatted(EXPERIENCE, karma)));
    }

    private boolean isStored(String state) throws SQLException {
        return count("SELECT count(*) FROM game.characters WHERE name = '" + VICTIM + "' AND " + state) == 1;
    }

    private static Collection<HeldItem> things(GameClient client) {
        return client.bag().values().stream()
                .filter(item -> item.templateId() == THING)
                .toList();
    }

    private long count(String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet row = statement.executeQuery()) {
            row.next();
            return row.getLong(1);
        }
    }

    private void await(String event, Callable<Boolean> happened) throws Exception {
        wait = new Wait(event, System.nanoTime());
        CrashRunTest.await(event, () -> {
            if (stopping) {
                throw new IllegalStateException("The scenes were stopped before " + event);
            }
            for (GameClient client : Arrays.asList(victim, picker, reaper)) {
                if (client == null) {
                    continue;
                }
                assertThat(client.stopped().isDone())
                        .as("%s was thrown out before %s", client.account(), event)
                        .isFalse();
            }
            return happened.call();
        });
        wait = null;
    }

    private <T extends GameClient> T join(T client) throws Exception {
        get("the entry of " + client.account(), client.enter(protocol.call()));
        return client;
    }

    private void get(String event, CompletableFuture<Void> happened) throws Exception {
        wait = new Wait(event, System.nanoTime());
        happened.get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        wait = null;
    }
}
