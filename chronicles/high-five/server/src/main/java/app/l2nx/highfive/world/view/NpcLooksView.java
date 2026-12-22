/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
