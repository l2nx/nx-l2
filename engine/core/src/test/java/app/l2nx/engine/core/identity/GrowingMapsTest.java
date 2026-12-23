package app.l2nx.engine.core.identity;

import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class GrowingMapsTest {
    @Test
    void measure() {
        final int n = 1_700_000;
        final UUID[] ids = new UUID[n];
        final String[] names = new String[n];
        final Object[] objects = new Object[n];
        final SplittableRandom random = new SplittableRandom(1);
        for (int i = 0; i < n; i++) { ids[i] = new UUID(random.nextLong(), random.nextLong()); names[i] = "Player" + random.nextInt(1 << 30) + i; objects[i] = new Object(); }
        for (int round = 0; round < 4; round++) {
            grow(round, "Int2Object (World, names)", n, () -> { final var m = new Int2ObjectOpenHashMap<Object>(); return i -> m.put(268_435_456 + i, objects[i]); });
            grow(round, "Object2Int<String> (idsByName)", n, () -> { final var m = new Object2IntOpenHashMap<String>(); return i -> m.put(names[i], i); });
            grow(round, "HashMap<UUID> (registered)", n, () -> { final var m = new HashMap<UUID, Object>(); return i -> m.put(ids[i], objects[i]); });
            grow(round, "Int2LongLinked (lastDeathTimes)", n, () -> { final var m = new Int2LongLinkedOpenHashMap(); return i -> m.put(268_435_456 + i, i); });
            grow(round, "ArrayDeque (quarantine)", n, () -> { final var m = new ArrayDeque<Object>(); return i -> m.add(objects[i]); });
        }
    }

    private static void grow(int round, String name, int n, Supplier<IntConsumer> map) {
        final IntConsumer put = map.get();
        final StringBuilder line = new StringBuilder();
        long longest = 0; int at = 0; int step = 16_384;
        for (int i = 0; i < n; i++) {
            final long start = System.nanoTime();
            put.accept(i);
            final long took = System.nanoTime() - start;
            if (took > longest) { longest = took; at = i; }
            if (i == step || i == n - 1) { line.append(String.format(" | <%,d: %.1f @%,d", step, longest / 1e6, at)); longest = 0; step *= 2; }
        }
        System.out.println("GROW " + round + " " + name + line);
    }
}
