/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.mechanics.stats;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.functions.AbstractFunction;

/**
 * Functions of one stat sorted by order, equal orders in insertion order. Immutable, so NPCs share the standard
 * calculators.
 */
public final class Calculator {
    private final AbstractFunction[] functions;

    private Calculator(AbstractFunction[] functions) {
        this.functions = functions;
    }

    public static Calculator of(AbstractFunction function) {
        return new Calculator(new AbstractFunction[] {function});
    }

    /**
     * Check if 2 calculators are equals.
     * @param c1
     * @param c2
     * @return
     */
    public static boolean equalsCals(Calculator c1, Calculator c2) {
        if (c1 == c2) {
            return true;
        }

        if ((c1 == null) || (c2 == null)) {
            return false;
        }

        final AbstractFunction[] funcs1 = c1.functions;
        final AbstractFunction[] funcs2 = c2.functions;
        if (funcs1 == funcs2) {
            return true;
        }

        if (funcs1.length != funcs2.length) {
            return false;
        }

        for (int i = 0; i < funcs1.length; i++) {
            if (funcs1[i] != funcs2[i]) {
                return false;
            }
        }

        return true;
    }

    public int size() {
        return functions.length;
    }

    public Calculator with(AbstractFunction function) {
        final AbstractFunction[] funcs = functions;
        final AbstractFunction[] tmp = new AbstractFunction[funcs.length + 1];
        final int order = function.getOrder();
        int i = 0;
        while ((i < funcs.length) && (order >= funcs[i].getOrder())) {
            i++;
        }

        System.arraycopy(funcs, 0, tmp, 0, i);
        tmp[i] = function;
        System.arraycopy(funcs, i, tmp, i + 1, funcs.length - i);
        return new Calculator(tmp);
    }

    public Calculator withoutOwner(Object owner) {
        final AbstractFunction[] funcs = functions;
        int kept = 0;
        for (AbstractFunction func : funcs) {
            if (func.getFuncOwner() != owner) {
                kept++;
            }
        }

        if (kept == funcs.length) {
            return this;
        }

        final AbstractFunction[] tmp = new AbstractFunction[kept];
        int i = 0;
        for (AbstractFunction func : funcs) {
            if (func.getFuncOwner() != owner) {
                tmp[i++] = func;
            }
        }

        return new Calculator(tmp);
    }

    /**
     * Run each function of the Calculator.
     * @param caster the caster
     * @param target the target
     * @param skill the skill
     * @param initVal the initial value
     * @return the calculated value
     */
    public double calc(Creature caster, Creature target, Skill skill, double initVal) {
        double value = initVal;
        for (AbstractFunction func : functions) {
            value = func.calc(caster, target, skill, value);
        }

        return value;
    }
}
