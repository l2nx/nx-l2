/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.util;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.item.instance.Item;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GMAudit {
    private static final Logger GMAUDIT_LOG = LoggerFactory.getLogger("gmaudit");

    public static void logAction(String gmName, String action, String target, String params) {
        GMAUDIT_LOG.info("{}>{}>{}>{}", gmName, action, target, params);
    }

    /** What a GM did to an item, and what it came from: an object of the world, another item or a word. */
    public static void logItemAction(Creature gm, String action, Object reference) {
        final WorldObject target = gm.getTarget();
        logAction(
                gm.toString(),
                action,
                target == null ? "no-target" : target.getName(),
                "Object referencing this action is: " + nameOf(reference));
    }

    private static String nameOf(Object reference) {
        return switch (reference) {
            case WorldObject object -> Objects.requireNonNullElse(object.getName(), "no-name");
            case Item item -> item.getName();
            case String word -> word;
            case null, default -> "no-reference";
        };
    }

    public static void logAction(String gmName, String action, String target) {
        GMAUDIT_LOG.info("{}>{}>{}", gmName, action, target);
    }
}
