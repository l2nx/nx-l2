/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot;

import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.report.model.KnownNearestStats;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.concurrent.atomic.LongAdder;
import java.util.stream.IntStream;
import org.HdrHistogram.Histogram;
import org.HdrHistogram.Recorder;

/**
 * Whether the client of a load bot has been shown the 100 and the 400 load bots that stand nearest to it. All of them live in this
 * process, so who is nearest is known without the server. Asked by each load bot on its own event loop whenever it reports its
 * place, once a second.
 */
public final class KnownNearest {
    /** One in a hundred may be missing: a place is up to a second old, and in a crowd somebody is always on the way. */
    private static final int MISSING_OF = 100;

    /** Whoever is nearer than a region of the server is in view wherever that region ends. */
    private static final long IN_VIEW = 2_048;

    private static final long KNOWN = Long.MIN_VALUE;
    private static final double NANOS_PER_SECOND = 1e9;

    private final AtomicReferenceArray<Position> places;
    private final List<Nearest> sizes;

    private static final class Nearest {
        private final int size;
        private final LongAdder asked = new LongAdder();
        private final LongAdder known = new LongAdder();
        private final Recorder gaps = new Recorder(3);
        /** Of each load bot, touched by its event loop only. */
        private final long[] missingSince;

        private Nearest(int size, int bots) {
            this.size = size;
            missingSince = new long[bots];
            Arrays.fill(missingSince, KNOWN);
        }

        private void answer(int bot, int missing, long now) {
            asked.increment();
            final long since = missingSince[bot];
            if (missing > size / MISSING_OF) {
                missingSince[bot] = since == KNOWN ? now : since;
                return;
            }
            known.increment();
            if (since != KNOWN) {
                gaps.recordValue(now - since);
                missingSince[bot] = KNOWN;
            }
        }

        private KnownNearestStats stats() {
            final Histogram histogram = gaps.getIntervalHistogram();
            final long count = asked.sum();
            return KnownNearestStats.builder()
                    .asked(count)
                    .knownShare(count == 0 ? 0 : (double) known.sum() / count)
                    .gaps(histogram.getTotalCount())
                    .openGaps((int) Arrays.stream(missingSince)
                            .filter(since -> since != KNOWN)
                            .count())
                    .p50Seconds(histogram.getValueAtPercentile(50) / NANOS_PER_SECOND)
                    .p99Seconds(histogram.getValueAtPercentile(99) / NANOS_PER_SECOND)
                    .maxSeconds(histogram.getMaxValue() / NANOS_PER_SECOND)
                    .build();
        }
    }

    public KnownNearest(int bots) {
        places = new AtomicReferenceArray<>(bots);
        sizes = IntStream.of(100, 400).mapToObj(size -> new Nearest(size, bots)).toList();
    }

    void ask(int bot, Position place, Collection<ObjectSeen> shown, long now) {
        stand(bot, place);
        final long[] near = near(bot, place);
        final BitSet known = new BitSet(places.length());
        for (ObjectSeen seen : shown) {
            if (seen.loadBot() != null) {
                known.set(seen.loadBot());
            }
        }
        int missing = 0;
        int next = 0;
        for (Nearest nearest : sizes) {
            if (near.length < nearest.size) {
                // So many do not stand here: nothing to know.
                nearest.missingSince[bot] = KNOWN;
                continue;
            }
            for (; next < nearest.size; next++) {
                missing += known.get((int) near[next]) ? 0 : 1;
            }
            nearest.answer(bot, missing, now);
        }
    }

    /** @return the others in view, the nearest first: the square of the distance and below it the index */
    private long[] near(int bot, Position place) {
        final long[] near = new long[places.length()];
        int count = 0;
        for (int other = 0; other < near.length; other++) {
            final Position there = other == bot ? null : places.get(other);
            if (there == null) {
                continue;
            }
            final long x = (long) there.x() - place.x();
            final long y = (long) there.y() - place.y();
            final long square = x * x + y * y;
            if (square < IN_VIEW * IN_VIEW) {
                near[count++] = square << Integer.SIZE | other;
            }
        }
        final long[] sorted = Arrays.copyOf(near, count);
        Arrays.sort(sorted);
        return sorted;
    }

    void stand(int bot, Position place) {
        places.set(bot, place);
    }

    void leave(int bot) {
        places.set(bot, null);
    }

    /** After the run. */
    public Map<Integer, KnownNearestStats> stats() {
        final Map<Integer, KnownNearestStats> stats = new TreeMap<>();
        sizes.forEach(nearest -> stats.put(nearest.size, nearest.stats()));
        return Collections.unmodifiableMap(stats);
    }
}
