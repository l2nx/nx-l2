/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import static app.l2nx.highfive.repository.LegacyValues.nullIfZero;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.pet.Agathions;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.Cubics;
import app.l2nx.highfive.world.view.LooksView;
import org.apache.commons.lang3.StringUtils;

public record PlayerLooks(Player player) implements LooksView {
    @Override
    public String name() {
        return player.getAppearance().getVisibleName();
    }

    @Override
    public String title() {
        final String title = player.getAppearance().getVisibleTitle();
        return StringUtils.isBlank(title) ? null : title;
    }

    @Override
    public int nameColor() {
        return player.getAppearance().getNameColor();
    }

    @Override
    public int titleColor() {
        return player.getAppearance().getTitleColor();
    }

    @Override
    public int hairStyle() {
        return player.getAppearance().getHairStyle();
    }

    @Override
    public int hairColor() {
        return player.getAppearance().getHairColor();
    }

    @Override
    public int face() {
        return player.getAppearance().getFace();
    }

    @Override
    public double collisionRadius() {
        return player.getCollisionRadius();
    }

    @Override
    public double collisionHeight() {
        return player.getCollisionHeight();
    }

    @Override
    public Integer transformationId() {
        return nullIfZero(Shapes.displayIdOf(player));
    }

    @Override
    public MountType mountType() {
        return Mounts.typeOf(player);
    }

    @Override
    public Integer mountNpcId() {
        return nullIfZero(Mounts.npcIdOf(player));
    }

    @Override
    public Integer agathionId() {
        return nullIfZero(Agathions.of(player));
    }

    @Override
    public int[] cubicIds() {
        return Cubics.idsOf(player);
    }

    @Override
    public int visualEffects() {
        return VisualEffects.normalOf(player);
    }

    @Override
    public int specialVisualEffects() {
        return VisualEffects.specialOf(player);
    }

    @Override
    public int eventVisualEffects() {
        return VisualEffects.eventOf(player);
    }

    @Override
    public Team team() {
        return Teams.of(player);
    }
}
