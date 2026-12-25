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
package app.l2nx.highfive.entity.actor.view;

import static app.l2nx.highfive.repository.LegacyValues.nullIfZero;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.SummonAnimation;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.world.view.ClanCrests;
import app.l2nx.highfive.world.view.NpcLooksView;
import org.apache.commons.lang3.StringUtils;

public record SummonLooks(Summon summon) implements NpcLooksView {
    @Override
    public int displayId() {
        return summon.getTemplate().getDisplayId();
    }

    @Override
    public String name() {
        return summon.isPet() || summon.getTemplate().isUsingServerSideName()
                ? StringUtils.trimToNull(summon.getName())
                : null;
    }

    /** Its owner; a dead pet outlives the session of the owner and has none then. */
    @Override
    public String title() {
        final Player owner = summon.getOwner();
        return owner != null && owner.isOnline() ? owner.getName() : null;
    }

    @Override
    public double collisionRadius() {
        return summon.getTemplate().getFCollisionRadius();
    }

    @Override
    public double collisionHeight() {
        return summon.getTemplate().getFCollisionHeight();
    }

    @Override
    public Integer rightHand() {
        return nullIfZero(summon.getWeapon());
    }

    @Override
    public Integer leftHand() {
        return null;
    }

    @Override
    public Integer chest() {
        return nullIfZero(summon.getArmor());
    }

    @Override
    public int enchantEffect() {
        return summon.getTemplate().getWeaponEnchant();
    }

    @Override
    public int visualEffects() {
        final int effects = VisualEffects.normalOf(summon);
        return summon.isInvisible() ? effects | AbnormalVisualEffect.STEALTH.getMask() : effects;
    }

    @Override
    public int specialVisualEffects() {
        return VisualEffects.specialOf(summon);
    }

    @Override
    public int displayEffect() {
        return 0;
    }

    /** The form it has grown into; its actions follow it. */
    @Override
    public int colorEffect() {
        return summon.getFormId();
    }

    @Override
    public int pvpFlag() {
        return PvpFlag.of(summon);
    }

    @Override
    public int karma() {
        return Karma.of(summon);
    }

    @Override
    public Team team() {
        return Teams.of(summon);
    }

    @Override
    public ClanCrests crests() {
        return null;
    }

    @Override
    public boolean targetable() {
        return true;
    }

    @Override
    public boolean nameShown() {
        return true;
    }

    @Override
    public boolean summoned() {
        return SummonAnimation.isShown(summon);
    }

    @Override
    public boolean immobile() {
        return false;
    }
}
