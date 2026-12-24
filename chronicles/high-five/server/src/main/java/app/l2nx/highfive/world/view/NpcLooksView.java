/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.world.view;

import app.l2nx.highfive.entity.actor.enums.creature.Team;

/** What an NPC, a monster or a trap looks like. */
public interface NpcLooksView {
    /** The template whose model the client draws. */
    int displayId();

    /** {@code null} when the client knows it by the template. */
    String name();

    /** {@code null} when the client knows it by the template, or without one. */
    String title();

    double collisionRadius();

    double collisionHeight();

    /** An item id, {@code null} for an empty hand. */
    Integer rightHand();

    Integer leftHand();

    /** The armour a pet wears. */
    Integer chest();

    /** The glow of the weapon. */
    int enchantEffect();

    /** The masks of {@code AbnormalVisualEffect}: common and special. */
    int visualEffects();

    int specialVisualEffects();

    /** The state of its model, such as an open flower. */
    int displayEffect();

    int colorEffect();

    int pvpFlag();

    int karma();

    Team team();

    /** Of the clan that owns the castle of its town, {@code null} when it shows none. */
    ClanCrests crests();

    boolean targetable();

    boolean nameShown();

    /** Appears with the animation of a summoning. */
    boolean summoned();

    /** Never moves, for which the clients have a packet of its own. */
    boolean immobile();
}
