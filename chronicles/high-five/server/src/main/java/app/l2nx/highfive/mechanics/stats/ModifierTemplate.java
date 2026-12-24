/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.stats;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.conditions.StatCondition;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.Getter;

public final class ModifierTemplate {
    private final Condition attachCondition;
    private final StatCondition condition;

    @Getter
    private final Stat stat;

    private final Op op;

    @Getter
    private final double value;

    /** @param condition {@code null} for a modifier that always counts, like {@code attachCondition} */
    public ModifierTemplate(Condition attachCondition, Condition condition, Stat stat, Op op, double value) {
        this.attachCondition = attachCondition;
        this.condition = condition == null ? null : new StatCondition(condition);
        this.stat = stat;
        this.op = op;
        this.value = value;
    }

    /** @param function a skill or augmentation file tag; {@code add} and {@code sub} apply after the stat formula */
    public static ModifierTemplate of(
            Condition attachCondition, Condition condition, String function, Stat stat, double value) {
        return switch (function.toLowerCase(Locale.ROOT)) {
            case "set" -> new ModifierTemplate(attachCondition, condition, stat, Op.SET, value);
            case "mul" -> new ModifierTemplate(attachCondition, condition, stat, Op.MUL, value);
            case "div" -> new ModifierTemplate(attachCondition, condition, stat, Op.MUL, 1 / value);
            case "add" -> new ModifierTemplate(attachCondition, condition, stat, Op.ADD, value);
            case "sub" -> new ModifierTemplate(attachCondition, condition, stat, Op.ADD, -value);
            default -> throw new IllegalArgumentException("Unknown stat function " + function);
        };
    }

    /** @param owner whose stats change; {@code caster} and {@code target} are for the attach condition */
    public static List<Modifier> bind(
            List<ModifierTemplate> templates, Creature owner, Creature caster, Damageable target, Skill skill) {
        final List<Modifier> modifiers = new ArrayList<>(templates.size());
        for (ModifierTemplate template : templates) {
            if ((template.attachCondition == null) || template.attachCondition.test(caster, target, skill)) {
                final Modifier modifier = Modifier.builder()
                        .stat(template.stat)
                        .op(template.op)
                        .value(template.value)
                        .when(template.condition == null ? null : template.condition.of(owner))
                        .build();
                // A player keeps no-ops: they let a transformation replace the base of a stat with no formula.
                if (owner.isPlayer() || !modifier.changesNothing()) {
                    modifiers.add(modifier);
                }
            }
        }

        return modifiers;
    }
}
