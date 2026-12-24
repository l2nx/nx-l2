/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.AskedDeposit;
import app.l2nx.load.app.integration.crash.model.Holder;
import app.l2nx.load.app.integration.crash.model.Holder.Place;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * Moves of non-stacking items since the last start, as clients saw and requested them. A crash may lose only a recent
 * one. Not thread-safe.
 */
final class Journal {
    private final InstantSource clock;
    private final Map<Integer, List<Entry>> seen = new HashMap<>();
    private final Map<Integer, List<Entry>> requested = new HashMap<>();
    private final List<AskedDeposit> putIn = new ArrayList<>();
    /** Asked of the warehouses, by shelf and template. */
    private final Map<Shelved, List<Instant>> takenOut = new HashMap<>();

    private final BiConsumer<Place, Place> moves;

    /** @param stored the holder of every item, by template, as the server starts */
    Journal(InstantSource clock, Map<Integer, Holder> stored) {
        this(clock, stored, (_, _) -> {});
    }

    /** @param moves told of each move that is seen */
    Journal(InstantSource clock, Map<Integer, Holder> stored, BiConsumer<Place, Place> moves) {
        this.clock = clock;
        this.moves = moves;
        stored.forEach((templateId, holder) -> add(seen, templateId, holder));
    }

    void seen(int templateId, Holder holder) {
        final Holder before = last(templateId).holder();
        if (!before.equals(holder)) {
            add(seen, templateId, holder);
            moves.accept(before.place(), holder.place());
        }
    }

    /** Like {@link #seen}, unless the item has gone on meanwhile. */
    void moved(int templateId, Holder from, Holder to) {
        if (seen.containsKey(templateId) && last(templateId).holder().equals(from)) {
            add(seen, templateId, to);
        }
    }

    /** The server may make a requested move and die before telling the client. */
    void requested(int templateId, Holder holder) {
        add(requested, templateId, holder);
    }

    void askedToPutIn(String bot, int templateId, Holder shelf, long pieces) {
        putIn.add(AskedDeposit.builder()
                .at(clock.instant())
                .by(bot)
                .templateId(templateId)
                .shelf(shelf)
                .pieces(pieces)
                .build());
    }

    void askedToTakeOut(int templateId, Holder shelf) {
        takenOut.computeIfAbsent(new Shelved(templateId, shelf), _ -> new ArrayList<>())
                .add(clock.instant());
    }

    /** @param within so soon after or before a deposit a withdrawal of the same may leave no trace of it */
    List<AskedDeposit> deposits(Duration within) {
        return putIn.stream()
                .map(deposit -> deposit.toBuilder()
                        .takenFrom(
                                takenOut
                                        .getOrDefault(new Shelved(deposit.templateId(), deposit.shelf()), List.of())
                                        .stream()
                                        .anyMatch(out -> Duration.between(deposit.at(), out)
                                                        .abs()
                                                        .compareTo(within)
                                                <= 0))
                        .build())
                .toList();
    }

    /** @return whether a bot asked, not longer ago than that, for the item to leave this holder since it came there */
    boolean isAskedAway(int templateId, Holder from, Duration notLongerAgo) {
        final Instant came = seen.getOrDefault(templateId, List.of()).stream()
                .filter(entry -> entry.holder().equals(from))
                .map(Entry::at)
                .max(Comparator.naturalOrder())
                .orElse(Instant.MIN);
        final Instant oldest = clock.instant().minus(notLongerAgo);
        return requested.getOrDefault(templateId, List.of()).stream()
                .anyMatch(entry -> !entry.holder().equals(from)
                        && !entry.at().isBefore(came)
                        && !entry.at().isBefore(oldest));
    }

    /** Everything seen and requested of one item. */
    String line(int templateId) {
        return "item %d seen %s, requested %s"
                .formatted(
                        templateId,
                        seen.getOrDefault(templateId, List.of()),
                        requested.getOrDefault(templateId, List.of()));
    }

    /**
     * @param stored the holder of every item, by template, that the crash left behind
     * @param allowance the maximum age of a move the crash may lose
     */
    List<String> contradictions(Map<Integer, Holder> stored, Instant crashedAt, Duration allowance) {
        final Instant oldestLost = crashedAt.minus(allowance);
        return stored.entrySet().stream()
                .filter(item -> !isExplained(item.getKey(), item.getValue(), oldestLost))
                .map(item -> "item %d is stored at %s, seen %s, requested %s"
                        .formatted(
                                item.getKey(),
                                item.getValue(),
                                seen.get(item.getKey()),
                                requested.getOrDefault(item.getKey(), List.of())))
                .toList();
    }

    /** Everything seen and requested, one item a line. */
    List<String> lines() {
        return seen.keySet().stream().sorted().map(this::line).toList();
    }

    Map<String, Long> moves() {
        final List<String> moves = new ArrayList<>();
        for (List<Entry> entries : seen.values()) {
            for (int index = 1; index < entries.size(); index++) {
                final Place from = entries.get(index - 1).holder().place();
                moves.add(from + " to " + entries.get(index).holder().place());
            }
        }
        return moves.stream().collect(Collectors.groupingBy(move -> move, TreeMap::new, Collectors.counting()));
    }

    private boolean isExplained(int templateId, Holder stored, Instant oldestLost) {
        final List<Entry> entries = seen.get(templateId);
        Instant oldestRequest = oldestLost;
        for (int index = entries.size() - 1; index >= 0; index--) {
            if (entries.get(index).holder().equals(stored)) {
                return true;
            }
            if (index > 0 && isMailed(entries, index)) {
                // The request behind it was granted, so it explains nothing any more.
                final Instant told = entries.get(index).at();
                oldestRequest = told.isAfter(oldestLost) ? told : oldestLost;
                break;
            }
            if (index > 0 && entries.get(index).at().isBefore(oldestLost)) {
                break;
            }
        }
        final Instant oldest = oldestRequest;
        return requested.getOrDefault(templateId, List.of()).stream()
                .anyMatch(entry -> entry.holder().equals(stored) && !entry.at().isBefore(oldest));
    }

    /** What goes into a mail or comes out of one is committed before the client is told. */
    private static boolean isMailed(List<Entry> entries, int index) {
        return entries.get(index).holder().equals(Holder.MAIL)
                || entries.get(index - 1).holder().equals(Holder.MAIL);
    }

    private Entry last(int templateId) {
        return seen.get(templateId).getLast();
    }

    private void add(Map<Integer, List<Entry>> entries, int templateId, Holder holder) {
        entries.computeIfAbsent(templateId, _ -> new ArrayList<>())
                .add(Entry.builder().at(clock.instant()).holder(holder).build());
    }

    private record Shelved(int templateId, Holder shelf) {}

    @Builder(toBuilder = true)
    private record Entry(Instant at, Holder holder) {}
}
