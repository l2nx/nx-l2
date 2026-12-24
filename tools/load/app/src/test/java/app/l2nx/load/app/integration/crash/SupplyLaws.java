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
import java.util.stream.Collectors;

/**
 * What a character uses up goes in the commit that has what came of it: a stone with the attribute of the armour, a weapon with
 * its crystals, a box with its contents, a potion with its effect. Stones never fail in this test.
 */
final class SupplyLaws {
    /** Fire. */
    static final int STONE = 9_546;

    static final int STONES_OF_AN_ARMOUR = 10;
    /** Of grade S, of which stones make up to {@link #STONES_OF_AN_ARMOUR} steps. */
    static final List<Integer> ARMOURS = List.of(6_373, 9_416, 9_417, 9_418, 9_419);

    static final long STONES = (long) ARMOURS.size() * STONES_OF_AN_ARMOUR;

    /** A dagger of mana, for crystals of grade D. No bot has one: they follow each weapon of theirs, of which there is one. */
    static final int WEAPON = 238;

    static final int CRYSTAL = 1_458;
    static final long CRYSTALS_OF_A_WEAPON = 1_373;

    /** A pack of feathers of blessing. */
    static final int BOX = 13_082;

    static final int CONTENT = 10_649;
    static final long CONTENTS_OF_A_BOX = 3;

    /** A greater haste potion. */
    static final int POTION = 1_374;

    static final int EFFECT = 2_034;

    private static final int STEP = 6;

    private final Map<String, Piece> items = new HashMap<>();
    /** By item. */
    private final Map<String, Integer> attributes = new HashMap<>();

    private String character;
    /** The end of the effect of the potion, {@code null} without one. */
    private String effect;
    /** A character that enters gets its effects back, and their end moves by the time it was away. */
    private boolean isBack;

    private final Map<String, Integer> deeds = new HashMap<>();
    private boolean begun;
    private String violation;

    private record Piece(int templateId, long count) {}

    /** @return the commit without its things, for the laws of all others */
    Commit accept(Commit commit) {
        final Map<Integer, Long> before = held();
        final long powerBefore = power();
        final String effectBefore = effect;
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        isBack |= commit.marks().contains(StreamMark.STARTING);
        if (begun && violation == null) {
            final String broken = broken(before, held(), power() - powerBefore, effectBefore);
            if (broken != null) {
                violation = "Commit %d (transaction %d): %s%n%s"
                        .formatted(
                                commit.number(),
                                commit.transactionId(),
                                broken,
                                commit.changes().stream()
                                        .map(RowChange::toString)
                                        .collect(Collectors.joining("\n")));
            }
        }
        begun |= commit.marks().contains(StreamMark.SUPPLIES_STORED);
        return commit.toBuilder().changes(ofOthers).build();
    }

    /** @return what is wrong, {@code null} for nothing */
    private String broken(Map<Integer, Long> before, Map<Integer, Long> now, long power, String effectBefore) {
        final long stones = used(STONE, before, now);
        if (stones < 0 || power != stones * STEP) {
            return "%d stones gave %d of an attribute".formatted(stones, power);
        }
        final long weapons = used(WEAPON, before, now);
        final long crystals = -used(CRYSTAL, before, now);
        if (weapons < 0 || crystals != weapons * CRYSTALS_OF_A_WEAPON) {
            return "%d weapons gave %d crystals".formatted(weapons, crystals);
        }
        final long boxes = used(BOX, before, now);
        final long contents = -used(CONTENT, before, now);
        if (boxes < 0 || contents != boxes * CONTENTS_OF_A_BOX) {
            return "%d boxes gave %d pieces".formatted(boxes, contents);
        }
        final long potions = used(POTION, before, now);
        final boolean hasEffect = effect != null && !effect.equals(effectBefore);
        if (potions < 0 || (potions > 0 && !hasEffect) || (potions == 0 && hasEffect && !isBack)) {
            return "%d potions, and their effect ends at %s instead of %s".formatted(potions, effect, effectBefore);
        }
        isBack &= !hasEffect;
        count("stones", stones);
        count("weapons", weapons);
        count("boxes", boxes);
        count("potions", potions);
        return null;
    }

    private static long used(int templateId, Map<Integer, Long> before, Map<Integer, Long> now) {
        return before.getOrDefault(templateId, 0L) - now.getOrDefault(templateId, 0L);
    }

    private void count(String kind, long pieces) {
        if (pieces > 0) {
            deeds.merge(kind, (int) pieces, Integer::sum);
        }
    }

    boolean hasBegun() {
        return begun;
    }

    /** How many of each kind are used up. */
    Map<String, Integer> deeds() {
        return Map.copyOf(deeds);
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private Map<Integer, Long> held() {
        return items.values().stream().collect(Collectors.toMap(Piece::templateId, Piece::count, Long::sum));
    }

    private long power() {
        return attributes.values().stream().mapToLong(Integer::longValue).sum();
    }

    /** @return whether it is about a thing of the character */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case "game.characters" -> {
                if (!gone && SupplyClient.NAME.equals(row.get("name"))) {
                    character = row.get("id");
                }
            }
            case "game.items" -> {
                final boolean its = items.remove(row.get("id")) != null;
                if (gone || character == null || !character.equals(row.get("owner_id"))) {
                    return its;
                }
                items.put(
                        row.get("id"),
                        new Piece(Integer.parseInt(row.get("item_template_id")), Long.parseLong(row.get("count"))));
                return true;
            }
            case "game.item_elementals" -> {
                if (gone) {
                    return attributes.remove(row.get("item_id")) != null;
                }
                if (items.containsKey(row.get("item_id"))) {
                    attributes.put(row.get("item_id"), Integer.valueOf(row.get("element_value")));
                    return true;
                }
            }
            case "game.character_skill_saves" -> {
                if (character != null
                        && character.equals(row.get("character_id"))
                        && Integer.parseInt(row.get("skill_id")) == EFFECT
                        && "EFFECT".equals(row.get("restore_type"))) {
                    effect = gone ? null : row.get("ends_at_game_ms");
                }
            }
            default -> {}
        }
        return false;
    }
}
