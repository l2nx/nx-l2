/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.MountType;

/** The name and title are those the others see. */
public interface LooksView {
    String name();

    /** {@code null} without one. */
    String title();

    int nameColor();

    int titleColor();

    int hairStyle();

    int hairColor();

    int face();

    double collisionRadius();

    double collisionHeight();

    /** {@code null} when not transformed. */
    Integer transformationId();

    MountType mountType();

    /** The template of the mount, {@code null} on foot. */
    Integer mountNpcId();

    /** {@code null} without one. */
    Integer agathionId();

    int[] cubicIds();

    /** The masks of {@code AbnormalVisualEffect}: common, special and event effects. */
    int visualEffects();

    int specialVisualEffects();

    int eventVisualEffects();

    Team team();
}
