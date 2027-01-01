/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.gracia;

import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.time.DateFormatUtils;
import org.springframework.stereotype.Component;

/**
 * The Seed of Destruction is attacked until Tiat has been killed often enough (1), and then it stands open for some hours (2). Its defence
 * (3) the server does not have.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeedOfDestruction {
    public static final Location BEFORE_THE_GATE = new Location(-248717, 250260, 4337);

    private static final int ATTACKED = 1;
    private static final int OPEN = 2;
    private static final int DEFENDED = 3;

    private static final int FIRST_DOOR = 12240003;
    private static final int LAST_DOOR = 12240031;
    private static final int INSIDE = 60009;
    private static final int EDRIC = 32527;
    private static final Location PLACE_OF_EDRIC = new Location(-248525, 250048, 4307, 24576);

    private final Spawns spawns;

    /** Goes on where the server has stopped. Nobody is told: no script is there yet. */
    @StartupPass
    public void resume() {
        final long left = closesAt() - ClockBridge.wallMillis();
        if (isOpen() && (left > 0)) {
            closeAfter(left);
            moveDoors(Doors::open);
        } else if (isOpen() || (stage() == DEFENDED)) {
            store(ATTACKED, 0);
        }
        moveEdric();
        log.info("The Seed of Destruction is at stage {}", stage());
    }

    private static SeedState state() {
        return GraciaSeeds.of(GraciaSeed.DESTRUCTION);
    }

    private static void store(int stage, int kills) {
        GraciaSeeds.set(
                GraciaSeed.DESTRUCTION,
                state().toBuilder()
                        .stage(stage)
                        .kills(kills)
                        .stageBeganAt(ClockBridge.wallMillis())
                        .build());
    }

    public int stage() {
        return state().stage();
    }

    public boolean isOpen() {
        return stage() == OPEN;
    }

    public int tiatKills() {
        return state().kills();
    }

    /** @return in milliseconds of the wall clock; 0 while the seed is not open */
    public long closesAt() {
        return isOpen() ? state().stageBeganAt() + openForMillis() : 0;
    }

    private static long openForMillis() {
        return GameSettings.GRACIA.get().destruction().openFor().toMillis();
    }

    /** The last kill needed opens the seed. */
    public void countTiat() {
        if (stage() != ATTACKED) {
            return;
        }

        final int kills = tiatKills() + 1;
        GraciaSeeds.set(GraciaSeed.DESTRUCTION, state().toBuilder().kills(kills).build());
        if (kills >= GameSettings.GRACIA.get().destruction().tiatKills()) {
            begin(OPEN);
        }
    }

    /** The only way from one stage to another. The same stage begins anew: its time, or the count of Tiat. */
    public void begin(int stage) {
        final boolean wasOpen = isOpen();
        final int next = stage == DEFENDED ? ATTACKED : stage;
        store(next, next == ATTACKED ? 0 : tiatKills());
        log.info("The Seed of Destruction begins stage {}", next);
        moveEdric();
        if (isOpen()) {
            open();
        } else if (wasOpen) {
            close();
        }
        DomainEvents.publish(new SeedOfDestructionStageBegan(next));
    }

    private void open() {
        log.info("The Seed of Destruction is open until {}", DateFormatUtils.format(closesAt(), "dd/MM/yyyy HH:mm:ss"));
        closeAfter(openForMillis());
        moveDoors(Doors::open);
    }

    private void closeAfter(long millis) {
        final long openSince = state().stageBeganAt();
        WorldPartition.loop().schedule(() -> endOpeningOf(openSince), millis, TimeUnit.MILLISECONDS);
    }

    /** Does nothing when the seed has closed meanwhile, or opened anew. */
    private void endOpeningOf(long openSince) {
        if (isOpen() && (state().stageBeganAt() == openSince)) {
            begin(ATTACKED);
        }
    }

    private void close() {
        log.info("The Seed of Destruction closes");
        moveDoors(Doors::close);
        final ZoneType inside = ZoneManager.getInstance().getZoneById(INSIDE);
        Parting.sendAwayWithLateOnes(
                inside,
                inside.getPlayersInside(),
                // The zone holds those in an instance as well, such as the battle of quest 693.
                player -> !isOpen() && (player.getInstanceId() == 0) && inside.isCharacterInZone(player),
                player -> player.teleToLocation(BEFORE_THE_GATE));
    }

    /** He stands at the seed while it is open. */
    private void moveEdric() {
        final Npc edric = spawns.find(EDRIC);
        if (isOpen() && (edric == null)) {
            spawns.spawn(EDRIC, PLACE_OF_EDRIC);
        } else if (!isOpen() && (edric != null)) {
            spawns.despawn(edric);
        }
    }

    private static void moveDoors(Consumer<Door> move) {
        IntStream.rangeClosed(FIRST_DOOR, LAST_DOOR).mapToObj(Doors::get).forEach(move);
    }
}
