/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.stats;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.enums.creature.Position;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Caches the folded coefficients of each stat, not its value: readers bring their own base, and a level or
 * STR change invalidates nothing.
 */
@SingleWriter
public final class Stats {
    private Map<Object, List<Modifier>> sources;
    private Modified[] byStat;
    /** Count of {@link When.State} modifiers: lets {@link #recheck()}, run on every HP change, return at once. */
    private int states;
    /** Changed since the client was told last, {@code null} for none. */
    private Set<Stat> marked;

    private boolean shownMeanwhile;

    private record Applied(Object source, Modifier modifier) {}

    private static final class Asked {
        private final Modifier modifier;
        private boolean held;

        private Asked(Modifier modifier) {
            this.modifier = modifier;
            held = isState() && holds(modifier.when(), null);
        }

        private boolean isState() {
            return modifier.when() instanceof When.State;
        }
    }

    private static final class Modified {
        /** In the order the sources came: of two {@code SET} the later one counts. */
        private final List<Applied> applied = new ArrayList<>(2);

        private boolean folded;
        private boolean hasWorn;
        private boolean asksSide;
        private List<Asked> asked;

        private double set;
        private double base;
        private double mul;
        private double add;

        private void unfold() {
            folded = false;
            asked = null;
        }
    }

    /** @return the stats whose modifiers from this source differ from before */
    public List<Stat> put(Object source, List<Modifier> modifiers) {
        WorldPartition.assertOwner();
        final List<Modifier> before = sources == null ? List.of() : sources.getOrDefault(source, List.of());
        if (before.equals(modifiers)) {
            return List.of();
        }

        remove(source);
        if (!modifiers.isEmpty()) {
            if (sources == null) {
                sources = new IdentityHashMap<>();
                byStat = new Modified[Stat.NUM_STATS];
            }
            sources.put(source, List.copyOf(modifiers));
            for (Modifier modifier : modifiers) {
                final int stat = modifier.stat().ordinal();
                if (byStat[stat] == null) {
                    byStat[stat] = new Modified();
                }
                byStat[stat].applied.add(new Applied(source, modifier));
                byStat[stat].unfold();
                states += modifier.when() instanceof When.State ? 1 : 0;
            }
        }

        final Map<Stat, List<Modifier>> old = before.stream().collect(Collectors.groupingBy(Modifier::stat));
        final Map<Stat, List<Modifier>> now = modifiers.stream().collect(Collectors.groupingBy(Modifier::stat));
        return Stream.concat(before.stream(), modifiers.stream())
                .map(Modifier::stat)
                .distinct()
                .filter(stat -> !Objects.equals(old.get(stat), now.get(stat)))
                .toList();
    }

    public List<Stat> remove(Object source) {
        WorldPartition.assertOwner();
        final List<Modifier> modifiers = sources == null ? null : sources.remove(source);
        if (modifiers == null) {
            return List.of();
        }

        for (Modifier modifier : modifiers) {
            states -= modifier.when() instanceof When.State ? 1 : 0;
            final int stat = modifier.stat().ordinal();
            final Modified modified = byStat[stat];
            if (modified != null) {
                modified.applied.removeIf(applied -> applied.source() == source);
                modified.unfold();
                if (modified.applied.isEmpty()) {
                    byStat[stat] = null;
                }
            }
        }
        if (sources.isEmpty()) {
            sources = null;
            byStat = null;
        }

        return modifiers.stream().map(Modifier::stat).distinct().toList();
    }

    public void equipmentChanged() {
        WorldPartition.assertOwner();
        if (byStat == null) {
            return;
        }

        for (Modified modified : byStat) {
            if ((modified != null) && modified.hasWorn) {
                modified.unfold();
            }
        }
    }

    /** After a change of HP: the stats whose {@link When.State} answers differently than the last time. */
    public List<Stat> recheck() {
        WorldPartition.assertOwner();
        if (states == 0) {
            return List.of();
        }

        List<Stat> flipped = List.of();
        for (Modified modified : byStat) {
            if ((modified == null) || (modified.asked == null)) {
                continue;
            }
            for (Asked asked : modified.asked) {
                if (asked.isState() && (holds(asked.modifier.when(), null) != asked.held)) {
                    asked.held = !asked.held;
                    if (flipped.isEmpty()) {
                        flipped = new ArrayList<>(2);
                    }
                    flipped.add(asked.modifier.stat());
                }
            }
        }

        return flipped;
    }

    /** Whether a read needs to know where the attacker stands, which costs trigonometry. */
    public boolean asksSide(Stat stat) {
        WorldPartition.assertOwner();
        final Modified modified = byStat == null ? null : byStat[stat.ordinal()];
        if (modified == null) {
            return false;
        }

        if (!modified.folded) {
            fold(modified);
        }

        return modified.asksSide;
    }

    public boolean isMarked() {
        WorldPartition.assertOwner();
        return marked != null;
    }

    /** @return whether these are the first since {@link #takeMarked()} */
    public boolean mark(Collection<Stat> stats) {
        WorldPartition.assertOwner();
        if (marked != null) {
            marked.addAll(stats);
            return false;
        }

        marked = EnumSet.noneOf(Stat.class);
        marked.addAll(stats);
        return true;
    }

    /** Somebody has been sent the stats as they are in the middle of a change. */
    public void shownMeanwhile() {
        WorldPartition.assertOwner();
        shownMeanwhile = marked != null;
    }

    public boolean wasShownMeanwhile() {
        WorldPartition.assertOwner();
        return shownMeanwhile;
    }

    public Set<Stat> takeMarked() {
        WorldPartition.assertOwner();
        shownMeanwhile = false;
        final Set<Stat> taken = marked;
        marked = null;
        return taken;
    }

    public boolean changes(Stat stat) {
        WorldPartition.assertOwner();
        return (byStat != null) && (byStat[stat.ordinal()] != null);
    }

    /**
     * What a stat makes of its base and what is added to it. It is given the creature, since a function that holds one is made anew for
     * each of the dozens of stats a blow reads.
     */
    @FunctionalInterface
    public interface Formula {
        double of(Creature creature, Stat stat, double sum);
    }

    /**
     * @param side {@code null} when there is no target: modifiers that ask for a side are left out
     * @param creature for the formula only
     */
    public double get(Stat stat, double base, Position side, Formula formula, Creature creature) {
        WorldPartition.assertOwner();
        final Modified modified = byStat == null ? null : byStat[stat.ordinal()];
        if (modified == null) {
            return formula.of(creature, stat, base);
        }

        if (!modified.folded) {
            fold(modified);
        }

        double set = modified.set;
        double sum = modified.base;
        double mul = modified.mul;
        double add = modified.add;
        if (modified.asked != null) {
            for (Asked asked : modified.asked) {
                final Modifier modifier = asked.modifier;
                if (!holds(modifier.when(), side)) {
                    continue;
                }
                switch (modifier.op()) {
                    case SET -> set = modifier.value();
                    case BASE -> sum += modifier.value();
                    case MUL -> mul *= modifier.value();
                    case ADD -> add += modifier.value();
                }
            }
        }

        return (formula.of(creature, stat, (Double.isNaN(set) ? base : set) + sum) * mul) + add;
    }

    private static void fold(Modified modified) {
        modified.set = Double.NaN;
        modified.base = 0;
        modified.mul = 1;
        modified.add = 0;
        modified.hasWorn = false;
        modified.asksSide = false;
        for (Applied applied : modified.applied) {
            final Modifier modifier = applied.modifier();
            if (modifier.when() instanceof When.Worn worn) {
                modified.hasWorn = true;
                if (!worn.holds().getAsBoolean()) {
                    continue;
                }
            } else if (modifier.when() != null) {
                if (modified.asked == null) {
                    modified.asked = new ArrayList<>(1);
                }
                modified.asked.add(new Asked(modifier));
                modified.asksSide |= modifier.when() instanceof When.From;
                continue;
            }

            switch (modifier.op()) {
                case SET -> modified.set = modifier.value();
                case BASE -> modified.base += modifier.value();
                case MUL -> modified.mul *= modifier.value();
                case ADD -> modified.add += modifier.value();
            }
        }
        modified.folded = true;
    }

    private static boolean holds(When when, Position side) {
        return switch (when) {
            case When.State state -> state.holds().getAsBoolean();
            case When.From from -> (side != null) && from.positions().contains(side);
            case When.Worn worn -> worn.holds().getAsBoolean();
        };
    }
}
