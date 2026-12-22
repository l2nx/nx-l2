/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.conditions;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.enums.creature.Position;
import app.l2nx.highfive.entity.actor.enums.player.PlayerState;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.When;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

public final class StatCondition {
    private final Condition condition;
    private final boolean worn;
    private final When.From from;

    /** @throws IllegalArgumentException when the condition mixes the side of the target with something else */
    public StatCondition(Condition condition) {
        this.condition = condition;
        final List<Condition> asked = leaves(condition);
        worn = asked.stream().allMatch(ConditionUsingItemType.class::isInstance);
        if (asked.stream().noneMatch(StatCondition::asksSide)) {
            from = null;
        } else if (asked.stream().allMatch(StatCondition::asksSide)) {
            from = new When.From(Arrays.stream(Position.values())
                    .filter(side -> holds(condition, side))
                    .collect(Collectors.toUnmodifiableSet()));
        } else {
            throw new IllegalArgumentException("A stat condition asks for the side of the target and for more");
        }
    }

    public When of(Creature creature) {
        if (from != null) {
            return from;
        }

        final BooleanSupplier holds = () -> condition.test(creature, null, (Skill) null);
        return worn ? new When.Worn(holds) : new When.State(holds);
    }

    private static List<Condition> leaves(Condition condition) {
        return switch (condition) {
            case ConditionLogicAnd and ->
                Arrays.stream(and.conditions)
                        .flatMap(part -> leaves(part).stream())
                        .toList();
            case ConditionLogicOr or ->
                Arrays.stream(or.conditions)
                        .flatMap(part -> leaves(part).stream())
                        .toList();
            case ConditionLogicNot not -> leaves(not.negated());
            default -> List.of(condition);
        };
    }

    private static boolean asksSide(Condition leaf) {
        return (leaf instanceof ConditionPlayerState state)
                && ((state.getCheck() == PlayerState.BEHIND) || (state.getCheck() == PlayerState.FRONT));
    }

    private static boolean holds(Condition condition, Position side) {
        return switch (condition) {
            case ConditionLogicAnd and -> Arrays.stream(and.conditions).allMatch(part -> holds(part, side));
            case ConditionLogicOr or -> Arrays.stream(or.conditions).anyMatch(part -> holds(part, side));
            case ConditionLogicNot not -> !holds(not.negated(), side);
            case ConditionPlayerState state ->
                (side == (state.getCheck() == PlayerState.BEHIND ? Position.BACK : Position.FRONT))
                        == state.isRequired();
            default -> throw new IllegalStateException("Not a side: " + condition);
        };
    }
}
