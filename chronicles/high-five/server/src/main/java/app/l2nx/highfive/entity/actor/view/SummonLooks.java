/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import static app.l2nx.highfive.repository.LegacyValues.nullIfZero;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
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
        final int effects = summon.getAbnormalVisualEffects();
        return summon.isInvisible() ? effects | AbnormalVisualEffect.STEALTH.getMask() : effects;
    }

    @Override
    public int specialVisualEffects() {
        return summon.getAbnormalVisualEffectSpecial();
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
        return summon.getKarma();
    }

    @Override
    public Team team() {
        return summon.getTeam();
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
        return summon.isShowSummonAnimation();
    }

    @Override
    public boolean immobile() {
        return false;
    }
}
