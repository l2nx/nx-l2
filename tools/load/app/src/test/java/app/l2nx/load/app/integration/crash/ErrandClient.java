/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldErrands;
import io.netty.channel.EventLoop;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;

/** A dwarf is transferred to its next class, gives the coupons it gets for that for weapons, and teleports all the time. */
final class ErrandClient extends DialogClient<HeldErrands> {
    static final String NAME = "crasherrand";
    static final int GATEKEEPER = 50_009;
    /** The one a client takes the gatekeeper for: she looks like another NPC. */
    private static final int SEEN_GATEKEEPER = 30_006;

    /** Transfers dwarves, and takes the coupons. */
    static final int WAREHOUSE_CHIEF = 30_498;

    private static final String TRANSFER = "Script DwarfWarehouseChange1";
    private static final int COUPONS_LIST = 306_893_001;
    private static final int CHOOSE = 0xB0;
    /** The first line of the list. */
    private static final int LINE = 100_000;

    private static final int ATTRIBUTES_OF_A_LINE = 9 * Short.BYTES + 2 * Integer.BYTES;
    private static final int ONE_IN = 4;
    /** After a teleport the NPCs have to be seen again, and the server takes one exchange a second. */
    private static final long PAUSE_NANOS = TimeUnit.SECONDS.toNanos(1);

    private final SplittableRandom random;
    private Deed deed;
    /** The test puts it at the first of the two places before each start. */
    private int place;

    private long doneAt = System.nanoTime() - PAUSE_NANOS;

    /** @param packet follows the last link, {@code null} for none */
    private record Deed(int npc, List<String> links, String last, Runnable packet, HeldErrands after) {}

    ErrandClient(EventLoop loop, SplittableRandom random) {
        super(loop, NAME);
        this.random = random;
    }

    @Override
    protected boolean hasMoreToDo() {
        return false;
    }

    @Override
    protected void beginTheNext() {
        if (System.nanoTime() - doneAt < PAUSE_NANOS) {
            return;
        }
        if (has().proofs() > 0) {
            deed = transfer();
        } else if (has().coupons() > 0 && random.nextInt(ONE_IN) == 0) {
            deed = exchange();
        } else {
            deed = teleport();
        }
        talk(deed.npc(), deed.links());
    }

    private Deed transfer() {
        return new Deed(
                WAREHOUSE_CHIEF,
                List.of(TRANSFER, TRANSFER + " 30498-02.htm"),
                TRANSFER + " " + ErrandLaws.SCAVENGER,
                null,
                has().toBuilder()
                        .proofs(0)
                        .coupons(has().coupons() + ErrandLaws.COUPONS_OF_A_TRANSFER)
                        .build());
    }

    private Deed exchange() {
        return new Deed(
                WAREHOUSE_CHIEF,
                List.of("Script ShadowWeapons"),
                "multisell " + COUPONS_LIST,
                () -> write(out -> out.writeByte(CHOOSE)
                        .writeIntLE(COUPONS_LIST)
                        .writeIntLE(LINE)
                        .writeLongLE(1)
                        .writeZero(ATTRIBUTES_OF_A_LINE)),
                has().toBuilder()
                        .coupons(has().coupons() - 1)
                        .weapons(has().weapons() + 1)
                        .build());
    }

    private Deed teleport() {
        return new Deed(
                SEEN_GATEKEEPER,
                List.of("showTeleports " + ErrandScenes.TELEPORTS),
                "teleport " + ErrandScenes.TELEPORTS + " " + (1 - place),
                null,
                has().toBuilder().adena(has().adena() - ErrandLaws.FARE).build());
    }

    @Override
    protected void atTheLastPage() {
        if (isOffered(deed.last())) {
            ask(deed.last(), deed.after());
            if (deed.packet() != null) {
                deed.packet().run();
            }
        }
    }

    /** No message tells of the deed as such, but each changes something in the bag. */
    @Override
    protected void waitsForAnAnswer() {
        final HeldErrands after = deed.after();
        if (adena() == after.adena()
                && count(ErrandLaws.PROOF) == after.proofs()
                && count(ErrandLaws.COUPON) == after.coupons()
                && count(ErrandLaws.WEAPON) == after.weapons()) {
            if (after.adena() < has().adena()) {
                place = 1 - place;
            }
            agreed();
            doneAt = System.nanoTime();
        }
    }

    @Override
    protected String deed() {
        return String.valueOf(deed);
    }
}
