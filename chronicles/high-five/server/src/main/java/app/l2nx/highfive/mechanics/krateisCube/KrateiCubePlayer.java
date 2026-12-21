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
package app.l2nx.highfive.mechanics.krateisCube;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;

/**
 * @author LordWinter
 */
@SingleWriter
public class KrateiCubePlayer {
    private final Player player;
    private boolean inside = false;
    private boolean register = false;
    private int points = 0;

    public KrateiCubePlayer(Player player) {
        this.player = player;
    }

    public Player getPlayer() {
        WorldPartition.assertOwner();
        return player;
    }

    public boolean isInside() {
        WorldPartition.assertOwner();
        return inside;
    }

    public boolean isRegister() {
        WorldPartition.assertOwner();
        return register;
    }

    public int getPoints() {
        WorldPartition.assertOwner();
        return points;
    }

    public void setIsRegister(boolean value) {
        WorldPartition.assertOwner();
        register = value;
    }

    public void setIsInside(boolean value) {
        WorldPartition.assertOwner();
        inside = value;
    }

    public void addPoints(int points) {
        WorldPartition.assertOwner();
        this.points = points;
    }
}
