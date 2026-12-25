/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import lombok.Builder;

/**
 * What one function of one kind of residence costs.
 *
 * @param of for messages
 * @param days the fee is due again after so many
 * @param levels by what they give: percent of HP, MP and EXP, the stage of the others
 */
@Builder(toBuilder = true)
public record RentTerms(String of, int days, Map<Integer, Level> levels) {
    public RentTerms {
        levels = Collections.unmodifiableMap(new TreeMap<>(levels));
    }

    /** @param grades of the clan halls that offer it; empty for a castle and a fortress, where all levels are offered */
    @Builder(toBuilder = true)
    public record Level(int fee, Set<Integer> grades) {
        public Level {
            grades = Set.copyOf(grades);
        }

        private boolean isOfferedAt(int grade) {
            return grades.isEmpty() || grades.contains(grade);
        }
    }

    public int feeOf(int level) {
        final Level found = levels.get(level);
        if (found == null) {
            throw new IllegalArgumentException("There is no level " + level + " of " + of);
        }
        return found.fee();
    }

    /** The lowest one first. */
    public List<Integer> levelsAt(int grade) {
        return levels.entrySet().stream()
                .filter(level -> level.getValue().isOfferedAt(grade))
                .map(Map.Entry::getKey)
                .toList();
    }

    public long periodMillis() {
        return Duration.ofDays(days).toMillis();
    }
}
