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
package app.l2nx.highfive.handler;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import java.util.Set;

public interface IAdminCommandHandler {
    /**
     * This is the worker method that is called when someone uses a command.
     * @param player
     * @param command
     * @return command success
     */
    boolean onCommand(String command, Player player);

    /**
     * This method is called at initialization to register all commands automatically.
     * @return all known commands
     */
    String[] getCommandList();

    /**
     * Those of the list that give or take values: experience, items, points, skills, a rank. Every run of them is written
     * down ({@link app.l2nx.highfive.admin.ValueDeed}).
     */
    default Set<String> valueCommands() {
        return Set.of();
    }

    /** Whose values the command changes: the player of the target, or the game master without one. */
    default Player valueReceiver(String command, Player player) {
        final WorldObject target = player.getTarget();
        final Player ofTheTarget = target == null ? null : target.controller();
        return ofTheTarget == null ? player : ofTheTarget;
    }
}
