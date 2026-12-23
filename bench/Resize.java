import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** The longest single put while a map grows to n entries, by the entry count at which it came. */
public class Resize {
    public static void main(String[] args) {
        final int n = Integer.parseInt(args[0]);
        final int size = args.length > 1 ? Integer.parseInt(args[1]) : 16;
        for (int round = 0; round < 4; round++) {
            final ConcurrentHashMap<UUID, Integer> handles = new ConcurrentHashMap<>(size);
            final ConcurrentHashMap<Integer, UUID> ids = new ConcurrentHashMap<>(size);
            final StringBuilder slow = new StringBuilder();
            for (int i = 0; i < n; i++) {
                final UUID id = new UUID(System.nanoTime(), ThreadLocalRandom.current().nextLong());
                final Integer handle = 268_435_456 + i;
                long at = System.nanoTime();
                handles.put(id, handle);
                long took = System.nanoTime() - at;
                if (took > 5_000_000) slow.append(String.format("  handles@%,d %.1f ms%n", i, took / 1e6));
                at = System.nanoTime();
                ids.put(handle, id);
                took = System.nanoTime() - at;
                if (took > 5_000_000) slow.append(String.format("  ids@%,d %.1f ms%n", i, took / 1e6));
            }
            System.out.printf("round %d, %,d entries%n%s", round, handles.size() + ids.size(), slow);
        }
    }
}
