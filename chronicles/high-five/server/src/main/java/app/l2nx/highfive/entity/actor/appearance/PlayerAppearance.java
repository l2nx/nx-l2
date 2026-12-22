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
package app.l2nx.highfive.entity.actor.appearance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;

@SingleWriter
public class PlayerAppearance {
    private static final int MAX_COLOR = 0xFFFFFF;

    public static final int DEFAULT_TITLE_COLOR = 0xECF9A2;

    private Player owner;

    private byte face;

    private byte hairColor;

    private byte hairStyle;

    private boolean female;

    private String visibleName;

    private String visibleTitle;

    private int nameColor = 0xFFFFFF;

    private int titleColor = DEFAULT_TITLE_COLOR;

    public PlayerAppearance(byte face, byte hColor, byte hStyle, boolean isFemale) {
        this.face = face;
        hairColor = hColor;
        hairStyle = hStyle;
        female = isFemale;
    }

    public Player getOwner() {
        WorldPartition.assertOwner();
        return owner;
    }

    public void setOwner(Player owner) {
        WorldPartition.assertOwner();
        this.owner = owner;
    }

    public byte getFace() {
        WorldPartition.assertOwner();
        return face;
    }

    public byte getHairColor() {
        WorldPartition.assertOwner();
        return hairColor;
    }

    public byte getHairStyle() {
        WorldPartition.assertOwner();
        return hairStyle;
    }

    public boolean isFemale() {
        WorldPartition.assertOwner();
        return female;
    }

    public String getVisibleName() {
        WorldPartition.assertOwner();
        return visibleName == null ? owner.getName() : visibleName;
    }

    public void setVisibleName(String visibleName) {
        WorldPartition.assertOwner();
        this.visibleName = visibleName;
    }

    public String getVisibleTitle() {
        WorldPartition.assertOwner();
        return visibleTitle == null ? owner.getTitle() : visibleTitle;
    }

    public void setVisibleTitle(String visibleTitle) {
        WorldPartition.assertOwner();
        this.visibleTitle = visibleTitle;
    }

    public int getNameColor() {
        WorldPartition.assertOwner();
        return nameColor;
    }

    public int getTitleColor() {
        WorldPartition.assertOwner();
        return titleColor;
    }

    public void setFace(int value) {
        WorldPartition.assertOwner();
        face = (byte) value;
    }

    public void setHairColor(int value) {
        WorldPartition.assertOwner();
        hairColor = (byte) value;
    }

    public void setHairStyle(int value) {
        WorldPartition.assertOwner();
        hairStyle = (byte) value;
    }

    public void setFemale() {
        WorldPartition.assertOwner();
        female = true;
    }

    public void setMale() {
        WorldPartition.assertOwner();
        female = false;
    }

    public void setNameColor(int nameColor) {
        WorldPartition.assertOwner();
        if (nameColor < 0) {
            return;
        }

        this.nameColor = nameColor;
    }

    public void setNameColor(int red, int green, int blue) {
        WorldPartition.assertOwner();
        nameColor = (red & 0xFF) + ((green & 0xFF) << 8) + ((blue & 0xFF) << 16);
    }

    public void setTitleColor(int titleColor) {
        WorldPartition.assertOwner();
        if ((titleColor < 0) || (titleColor > MAX_COLOR)) {
            return;
        }

        this.titleColor = titleColor;
    }

    public void setTitleColor(int red, int green, int blue) {
        WorldPartition.assertOwner();
        titleColor = (red & 0xFF) + ((green & 0xFF) << 8) + ((blue & 0xFF) << 16);
    }
}
