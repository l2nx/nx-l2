/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldGifts;
import io.netty.channel.EventLoop;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;

/** A character that takes dimensional items which wait for it from the merchant: parts of a line, and lines to the last piece. */
final class GiftClient extends DialogClient<HeldGifts> {
    static final String NAME = "crashgifted";

    /** One of them stands where all characters do that a scene does not place. */
    private static final int MERCHANT = 32_478;

    private static final String LIST = "ReceivePremium";
    private static final int EXTENDED_REQUEST = 0xD0;
    private static final int TAKE = 0x52;
    private static final int MOST_AT_ONCE = 20;
    /** The server hands out once a second. */
    private static final long PAUSE_NANOS = TimeUnit.SECONDS.toNanos(1);

    private final SplittableRandom random;
    private int line;
    private long pieces;
    private long doneAt = System.nanoTime() - PAUSE_NANOS;

    GiftClient(EventLoop loop, SplittableRandom random) {
        super(loop, NAME);
        this.random = random;
    }

    @Override
    protected boolean hasMoreToDo() {
        return false;
    }

    @Override
    protected void beginTheNext() {
        if (has().waiting().isEmpty() || System.nanoTime() - doneAt < PAUSE_NANOS) {
            return;
        }
        final List<Integer> lines = has().waiting().keySet().stream().sorted().toList();
        // The first line has pieces for the whole run, each of the others has one.
        line = random.nextBoolean() ? lines.getFirst() : lines.get(random.nextInt(lines.size()));
        pieces = 1 + random.nextLong(Math.min(MOST_AT_ONCE, has().waiting().get(line)));
        talk(MERCHANT, List.of());
    }

    @Override
    protected void atTheLastPage() {
        if (isOffered(LIST)) {
            final Map<Integer, Long> waiting = new HashMap<>(has().waiting());
            waiting.computeIfPresent(line, (_, left) -> left > pieces ? left - pieces : null);
            ask(LIST, new HeldGifts(waiting, has().pieces() + pieces));
            write(out -> out.writeByte(EXTENDED_REQUEST)
                    .writeShortLE(TAKE)
                    .writeIntLE(line)
                    .writeIntLE(objectId())
                    .writeLongLE(pieces));
        }
    }

    @Override
    protected void waitsForAnAnswer() {
        if (count(GiftLaws.ITEM) == has().pieces() + pieces) {
            agreed();
            doneAt = System.nanoTime();
        }
    }

    @Override
    protected String deed() {
        return "%d pieces of line %d".formatted(pieces, line);
    }
}
