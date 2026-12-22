/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.SkillLevel;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * What must hold after every commit for a character who only learns: what is left and what the learned levels cost make
 * what there was at the beginning. A skill saved without its price breaks it, and a price without its skill. No level is
 * ever lost, not even together with its price.
 */
final class LearningLaws {
    private static final String CHARACTERS = "game.characters";
    private static final String CLANS = "game.clans";
    private static final String CHARACTER_SKILLS = "game.character_skills";
    private static final String CLAN_SKILLS = "game.clan_skills";
    private static final String ITEMS = "game.items";

    private final String name;
    private final SkillPrices ofTheClass;
    private final SkillPrices ofTheClan;
    private final Map<String, SkillLevel> skills = new HashMap<>();
    private final Map<String, SkillLevel> clanSkills = new HashMap<>();
    private final Map<String, Piece> items = new HashMap<>();
    private final List<String> lost = new ArrayList<>();
    private String character;
    private String clan;
    private long sp;
    private long reputation;
    private Wealth begun;
    private String violation;

    LearningLaws(String name, SkillPrices ofTheClass, SkillPrices ofTheClan) {
        this.name = name;
        this.ofTheClass = ofTheClass;
        this.ofTheClan = ofTheClan;
    }

    void accept(Commit commit) {
        lost.clear();
        commit.changes().forEach(this::apply);
        if (commit.marks().contains(StreamMark.LEARNER_STORED)) {
            begun = wealth();
        }
        if (begun == null || violation != null) {
            return;
        }
        final List<String> broken = begun.differences(wealth());
        broken.addAll(lost);
        if (!broken.isEmpty()) {
            violation = "Commit %d (transaction %d): %s\n%s"
                    .formatted(
                            commit.number(),
                            commit.transactionId(),
                            String.join("; ", broken),
                            commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
        }
    }

    boolean hasBegun() {
        return begun != null;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private void apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case CHARACTERS -> {
                if (!gone && row.get("name").equals(name)) {
                    character = row.get("id");
                    sp = Long.parseLong(row.get("sp"));
                }
            }
            case CLANS -> {
                if (!gone && row.get("leader_character_id").equals(character)) {
                    clan = row.get("id");
                    reputation = Long.parseLong(row.get("reputation_score"));
                }
            }
            case CHARACTER_SKILLS -> {
                if (row.get("character_id").equals(character)) {
                    // The learner has one class.
                    put(skills, row.get("skill_id"), gone, row);
                }
            }
            case CLAN_SKILLS -> {
                // A deleted row names its id only.
                if (gone || row.get("clan_id").equals(clan)) {
                    put(clanSkills, row.get("id"), gone, row);
                }
            }
            case ITEMS -> {
                // What lies on the ground has no owner.
                if (!gone && character != null && character.equals(row.get("owner_id"))) {
                    items.put(
                            row.get("id"),
                            new Piece(Integer.parseInt(row.get("item_template_id")), Long.parseLong(row.get("count"))));
                } else {
                    items.remove(row.get("id"));
                }
            }
            default -> {}
        }
    }

    private void put(Map<String, SkillLevel> levels, String key, boolean gone, Map<String, String> row) {
        final SkillLevel before = levels.remove(key);
        final SkillLevel now = gone
                ? null
                : new SkillLevel(Integer.parseInt(row.get("skill_id")), Integer.parseInt(row.get("skill_level")));
        if (now != null) {
            levels.put(key, now);
        }
        if (before != null && (now == null || now.level() < before.level())) {
            lost.add("%s became %s".formatted(before, now));
        }
    }

    /** What is left with what is paid. */
    private Wealth wealth() {
        final Map<Integer, Long> pieces = new TreeMap<>();
        ofTheClass.items().keySet().forEach(template -> pieces.put(template, 0L));
        ofTheClan.items().keySet().forEach(template -> pieces.put(template, 0L));
        items.values().forEach(piece -> pieces.computeIfPresent(piece.templateId(), (_, sum) -> sum + piece.count()));
        ofTheClass.items(skills.values()).forEach((template, count) -> pieces.merge(template, count, Long::sum));
        ofTheClan.items(clanSkills.values()).forEach((template, count) -> pieces.merge(template, count, Long::sum));
        return new Wealth(
                sp + ofTheClass.points(skills.values()), reputation + ofTheClan.points(clanSkills.values()), pieces);
    }

    private record Piece(int templateId, long count) {}

    private record Wealth(long sp, long reputation, Map<Integer, Long> pieces) {
        private List<String> differences(Wealth now) {
            final List<String> differences = new ArrayList<>();
            compare(differences, "SP", sp, now.sp);
            compare(differences, "reputation of the clan", reputation, now.reputation);
            pieces.forEach((template, count) ->
                    compare(differences, "pieces of the item " + template, count, now.pieces.get(template)));
            return differences;
        }

        private static void compare(List<String> differences, String what, long begun, long now) {
            if (begun != now) {
                differences.add(
                        "%s: %d at the beginning, %d with what the learned skills cost".formatted(what, begun, now));
            }
        }
    }
}
