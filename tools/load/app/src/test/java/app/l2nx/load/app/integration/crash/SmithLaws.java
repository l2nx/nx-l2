/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.SmithBench;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What must hold after every commit for a character who only augments and enchants a skill: the stones and books that are
 * gone say how often it did what, and that explains the gemstones, the adena, the SP, the augmented weapons and the level
 * of the skill. A commit may hold several deeds.
 */
final class SmithLaws {
    /** Of grade S, for the gemstones and the price of a removal. */
    static final int WEAPON = 6364;

    static final int LIFE_STONE = 8762;
    static final int GEMSTONE = 2131;
    static final int GEMSTONES = 25;
    static final int REMOVAL_FEE = 480_000;

    /** A warrior learns 22 levels of it. */
    static final int SKILL = 261;

    static final int PLAIN_LEVEL = 22;
    static final int ENCHANTED_LEVEL = 101;
    static final int BOOK = 6622;
    static final int UNTRAIN_BOOK = 9625;
    /** Of the first step, either way. */
    static final int STEP_FEE = 133_650;

    static final int STEP_SP = 1_036_764;
    static final int SP_GIVEN_BACK = 829_411;

    private static final Set<Integer> STACKS = Set.of(LIFE_STONE, GEMSTONE, BOOK, UNTRAIN_BOOK, SeededItems.ADENA);

    private static final String CHARACTERS = "game.characters";
    private static final String CHARACTER_SKILLS = "game.character_skills";
    private static final String ITEMS = "game.items";
    private static final String AUGMENTATIONS = "game.item_augmentations";

    private final String name;
    private final Map<String, Piece> stacks = new HashMap<>();
    private final Set<String> weapons = new HashSet<>();
    private final Map<String, String> augmentations = new HashMap<>();
    private String character;
    private int skillLevel;
    private long sp;
    private State before;
    private String violation;

    SmithLaws(String name) {
        this.name = name;
    }

    /** @return the commit without the stacks of the character, which the laws of all items do not know */
    Commit accept(Commit commit) {
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        final State now = state();
        if (commit.marks().contains(StreamMark.SMITH_STORED)) {
            before = now;
        }
        if (before != null && violation == null && !isExplained(before, now)) {
            violation = "Commit %d (transaction %d): nothing the smith does leads from %s to %s\n%s"
                    .formatted(
                            commit.number(),
                            commit.transactionId(),
                            before,
                            now,
                            commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
        }
        if (before != null) {
            before = now;
        }
        return commit.toBuilder().changes(ofOthers).build();
    }

    boolean hasBegun() {
        return before != null;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    /** @return whether the row is a stack of the character */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case CHARACTERS -> {
                if (!gone && row.get("name").equals(name)) {
                    character = row.get("id");
                    sp = Long.parseLong(row.get("sp"));
                }
            }
            case CHARACTER_SKILLS -> {
                if (row.get("character_id").equals(character) && Integer.parseInt(row.get("skill_id")) == SKILL) {
                    skillLevel = gone ? 0 : Integer.parseInt(row.get("skill_level"));
                }
            }
            case AUGMENTATIONS -> {
                // A row may come before that of its item.
                if (gone) {
                    augmentations.remove(row.get("item_id"));
                } else {
                    augmentations.put(row.get("item_id"), row.get("augmentation_id"));
                }
            }
            case ITEMS -> {
                final String id = row.get("id");
                weapons.remove(id);
                final boolean known = stacks.remove(id) != null;
                if (gone || character == null || !character.equals(row.get("owner_id"))) {
                    return known;
                }
                final int templateId = Integer.parseInt(row.get("item_template_id"));
                if (templateId == WEAPON) {
                    weapons.add(id);
                } else if (STACKS.contains(templateId)) {
                    stacks.put(id, new Piece(templateId, Long.parseLong(row.get("count"))));
                    return true;
                }
            }
            default -> {}
        }
        return false;
    }

    private State state() {
        final Map<String, String> ofWeapons = new HashMap<>(augmentations);
        ofWeapons.keySet().retainAll(weapons);
        return new State(
                Set.copyOf(weapons),
                ofWeapons,
                SmithBench.builder()
                        .augmented(ofWeapons.size())
                        .lifeStones(count(LIFE_STONE))
                        .gemstones(count(GEMSTONE))
                        .skillLevel(skillLevel)
                        .books(count(BOOK))
                        .untrainBooks(count(UNTRAIN_BOOK))
                        .sp(sp)
                        .adena(count(SeededItems.ADENA))
                        .build());
    }

    private long count(int templateId) {
        return stacks.values().stream()
                .filter(stack -> stack.templateId == templateId)
                .mapToLong(Piece::count)
                .sum();
    }

    private static boolean isExplained(State before, State now) {
        final SmithBench had = before.bench;
        final SmithBench has = now.bench;
        final long rolls = had.lifeStones() - has.lifeStones();
        final long removals = rolls - (has.augmented() - had.augmented());
        final long steps = had.books() - has.books();
        final long stepsBack = had.untrainBooks() - has.untrainBooks();
        final long successes = step(has) - step(had) + stepsBack;
        // Another option on a weapon: one roll and one removal at least.
        final long rolledAgain = now.augmentations.entrySet().stream()
                .filter(weapon -> before.augmentations.containsKey(weapon.getKey())
                        && !weapon.getValue().equals(before.augmentations.get(weapon.getKey())))
                .count();
        final long cleared = before.augmentations.keySet().stream()
                .filter(weapon -> !now.augmentations.containsKey(weapon))
                .count();
        return before.weapons.equals(now.weapons)
                && stepsBack >= 0
                && removals >= cleared + rolledAgain
                && successes >= 0
                && successes <= steps
                && had.gemstones() - has.gemstones() == rolls * GEMSTONES
                && had.sp() - has.sp() == steps * STEP_SP - stepsBack * SP_GIVEN_BACK
                && had.adena() - has.adena() == removals * REMOVAL_FEE + (steps + stepsBack) * STEP_FEE;
    }

    private static int step(SmithBench bench) {
        return switch (bench.skillLevel()) {
            case PLAIN_LEVEL -> 0;
            case ENCHANTED_LEVEL -> 1;
            // No deed leads there.
            default -> Integer.MIN_VALUE / 2;
        };
    }

    private record Piece(int templateId, long count) {}

    /** @param augmentations by weapon */
    private record State(Set<String> weapons, Map<String, String> augmentations, SmithBench bench) {}
}
