/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A certificate of a subclass is a book or the skill the book was given for: in each commit one of them is there for every
 * certificate on record, and nothing else is. Only the paid cancellation ends certificates, all of them at once.
 */
final class CertificateLaws {
    static final long FEE = 10_000_000;

    static final int EMERGENT = 10_280;
    static final int MASTER = 10_612;

    /** What each book is given for, of those the two subclasses can have. */
    static final Map<Integer, List<Integer>> SKILLS = Map.of(
            EMERGENT,
            List.of(631, 632, 633, 634),
            MASTER,
            List.of(799, 800),
            10_284,
            List.of(646, 654, 802),
            10_286,
            List.of(643, 1_489, 1_491),
            10_292,
            List.of(659),
            10_294,
            List.of(660));

    /** Of a sorcerer and a warlock, in the order in which the server looks for the book that pays. */
    static final List<Certificate> CERTIFICATES = List.of(
            new Certificate(65, 1, List.of(EMERGENT)),
            new Certificate(65, 2, List.of(EMERGENT)),
            new Certificate(70, 1, List.of(EMERGENT)),
            new Certificate(70, 2, List.of(EMERGENT)),
            new Certificate(75, 1, List.of(MASTER, 10_284)),
            new Certificate(75, 2, List.of(MASTER, 10_286)),
            new Certificate(80, 1, List.of(10_292)),
            new Certificate(80, 2, List.of(10_294)));

    private static final Map<String, Certificate> BY_NAME =
            CERTIFICATES.stream().collect(Collectors.toUnmodifiableMap(Certificate::name, Function.identity()));

    private static final String CHARACTERS = "game.characters";
    private static final String ITEMS = "game.items";
    private static final String TAKEN = "game.character_certificates";
    private static final String LEARNED = "game.character_skills";
    private static final String GIVEN_FOR_A_SKILL = ";";
    /** Of the class that learns them. */
    private static final String MAIN_CLASS = "0";

    private final Map<String, Piece> items = new HashMap<>();
    /** By name: the item id of the book, or the skill and a semicolon. */
    private final Map<String, String> records = new HashMap<>();

    private final Map<Integer, Integer> levels = new HashMap<>();
    private String character;
    private int skills;
    private int cancellations;
    private boolean begun;
    private String violation;

    /**
     * @param level the subclass needs
     * @param subclass its index
     * @param books one of which is given
     */
    record Certificate(int level, int subclass, List<Integer> books) {
        String name() {
            return name(level, subclass);
        }

        static String name(Object level, Object subclass) {
            return level + "-" + subclass;
        }
    }

    private record Piece(int templateId, long count) {}

    /** @return the commit without what the character holds, for the laws of all others */
    Commit accept(Commit commit) {
        final Map<String, Integer> before = proofs();
        final long adenaBefore = adena();
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        if (begun && violation == null) {
            final List<String> broken = new ArrayList<>();
            final long paid = adenaBefore - adena();
            if (paid < 0 || paid % FEE != 0) {
                broken.add("%d adena paid, and a cancellation costs %d".formatted(paid, FEE));
            }
            compareWithTheRecords(broken);
            follow(before, paid > 0, broken);
            cancellations += (int) (paid / FEE);
            if (!broken.isEmpty()) {
                violation = "Commit %d (transaction %d): %s\n%s"
                        .formatted(
                                commit.number(),
                                commit.transactionId(),
                                String.join("; ", broken),
                                commit.changes().stream()
                                        .map(RowChange::toString)
                                        .collect(Collectors.joining("\n")));
            }
        }
        begun |= commit.marks().contains(StreamMark.CERTIFIED_STORED);
        return commit.toBuilder().changes(ofOthers).build();
    }

    private void compareWithTheRecords(List<String> broken) {
        final Map<String, Long> named = records.values().stream()
                .filter(proof -> !isASkill(proof))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        final Map<String, Long> held = items.entrySet().stream()
                .filter(item -> SKILLS.containsKey(item.getValue().templateId()))
                .collect(Collectors.toMap(
                        Map.Entry::getKey, item -> item.getValue().count()));
        if (!named.equals(held)) {
            broken.add("the records name the books %s, and the character holds %s".formatted(named, held));
        }
        final Map<Integer, Integer> paidFor = records.values().stream()
                .filter(CertificateLaws::isASkill)
                .collect(Collectors.toMap(CertificateLaws::skill, _ -> 1, Integer::sum));
        if (!paidFor.equals(levels)) {
            broken.add("the records name the skills %s, and the character has learned %s".formatted(paidFor, levels));
        }
    }

    private void follow(Map<String, Integer> before, boolean cancelled, List<String> broken) {
        final Map<String, Integer> after = proofs();
        after.forEach((name, proof) -> {
            final List<Integer> books = BY_NAME.get(name).books();
            if (!books.contains(proof)
                    && books.stream().noneMatch(book -> SKILLS.get(book).contains(proof))) {
                broken.add("%s is %d".formatted(name, proof));
            }
            if (!SKILLS.containsKey(proof) && !proof.equals(before.get(name))) {
                skills++;
            }
        });
        if (cancelled) {
            return;
        }
        before.forEach((name, proof) -> {
            final Integer now = after.get(name);
            if (now == null) {
                broken.add("%s is gone, and nothing was paid".formatted(name));
            } else if (!now.equals(proof)
                    && !SKILLS.getOrDefault(proof, List.of()).contains(now)) {
                broken.add("%s was %d and is %d".formatted(name, proof, now));
            }
        });
    }

    boolean hasBegun() {
        return begun;
    }

    /** How many books were given for one. */
    int skills() {
        return skills;
    }

    int cancellations() {
        return cancellations;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    /** By name: the template of the book, 0 for one that is not there, or the skill. */
    private Map<String, Integer> proofs() {
        final Map<String, Integer> proofs = new HashMap<>();
        records.forEach((name, proof) -> {
            if (isASkill(proof)) {
                proofs.put(name, skill(proof));
            } else {
                final Piece book = items.get(proof);
                proofs.put(name, book == null ? 0 : book.templateId());
            }
        });
        return proofs;
    }

    /** @param proof what is on record: the id of a book, or a skill it was given for */
    static boolean isASkill(String proof) {
        return proof.endsWith(GIVEN_FOR_A_SKILL);
    }

    static int skill(String proof) {
        return Integer.parseInt(proof.substring(0, proof.length() - GIVEN_FOR_A_SKILL.length()));
    }

    private long adena() {
        return items.values().stream()
                .filter(piece -> piece.templateId() == SeededItems.ADENA)
                .mapToLong(Piece::count)
                .sum();
    }

    /** @return whether it is about an item of the character */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case CHARACTERS -> {
                if (!gone && CertificateClient.NAME.equals(row.get("name"))) {
                    character = row.get("id");
                }
            }
            case TAKEN -> {
                if (row.get("character_id").equals(character)) {
                    final String name = Certificate.name(row.get("certificate_level"), row.get("class_index"));
                    if (gone) {
                        records.remove(name);
                    } else {
                        final String book = row.get("item_id");
                        records.put(name, book == null ? row.get("skill_id") + GIVEN_FOR_A_SKILL : book);
                    }
                }
            }
            case LEARNED -> {
                final int skill = Integer.parseInt(row.get("skill_id"));
                if (row.get("character_id").equals(character)
                        && MAIN_CLASS.equals(row.get("class_index"))
                        && SKILLS.values().stream().anyMatch(ofABook -> ofABook.contains(skill))) {
                    if (gone) {
                        levels.remove(skill);
                    } else {
                        levels.put(skill, Integer.valueOf(row.get("skill_level")));
                    }
                }
            }
            case ITEMS -> {
                final boolean theirs = items.remove(row.get("id")) != null;
                if (!gone && character != null && character.equals(row.get("owner_id"))) {
                    items.put(
                            row.get("id"),
                            new Piece(Integer.parseInt(row.get("item_template_id")), Long.parseLong(row.get("count"))));
                    return true;
                }
                return theirs;
            }
            default -> {}
        }
        return false;
    }
}
