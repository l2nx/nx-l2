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
package app.l2nx.highfive.entity.actor.view;

import static app.l2nx.highfive.repository.LegacyValues.nullIfZero;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.ChampionMonstersConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.SummonAnimation;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.TownZone;
import app.l2nx.highfive.managers.TownManager;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.npc.NpcSettings;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.world.view.ClanCrests;
import app.l2nx.highfive.world.view.NpcLooksView;
import java.util.Set;
import java.util.StringJoiner;
import org.apache.commons.lang3.StringUtils;

public record NpcLooks(Npc npc) implements NpcLooksView {
    // Fantasy Isle and the base of Keucereus belong to no castle.
    private static final Set<Integer> TOWNS_WITHOUT_CRESTS = Set.of(22, 33);

    @Override
    public int displayId() {
        return npc.getTemplate().getDisplayId();
    }

    @Override
    public String name() {
        return npc.getTemplate().isUsingServerSideName() ? StringUtils.trimToNull(npc.getName()) : null;
    }

    @Override
    public String title() {
        final String title = StringUtils.trimToNull(ownTitle());
        final NpcSettings settings = GameSettings.NPC.get();
        if (npc instanceof Monster monster && (settings.levelShown() || settings.aggressionShown())) {
            return withLevel(monster, title);
        }
        return ChampionMonstersConfig.CHAMPION_ENABLE && npc.isChampion() ? ChampionMonstersConfig.CHAMP_TITLE : title;
    }

    private String ownTitle() {
        if (npc.isInvisible()) {
            return "Invisible";
        }
        if (npc instanceof Trap trap) {
            return trap.getOwner() == null ? null : trap.getOwner().getName();
        }
        return npc.getTemplate().isUsingServerSideTitle() ? npc.getTemplate().getTitle() : npc.getTitle();
    }

    private static String withLevel(Monster monster, String title) {
        final StringJoiner parts = new StringJoiner(" ");
        if (monster.isChampion()) {
            parts.add(ChampionMonstersConfig.CHAMP_TITLE);
        }
        final NpcSettings settings = GameSettings.NPC.get();
        if (settings.levelShown()) {
            parts.add("Lv " + monster.getLevel());
        }
        if (settings.aggressionShown()) {
            final String marks = marks(monster);
            if (!marks.isEmpty()) {
                parts.add(marks);
            }
        }
        if (title != null) {
            parts.add(title);
        }
        return StringUtils.trimToNull(parts.toString());
    }

    /** {@code [A]} is aggressive, {@code [G]} calls its group for help. */
    private static String marks(Monster monster) {
        final boolean group = monster.getTemplate().getClans() != null
                && monster.getTemplate().getClanHelpRange() > 0;
        return (monster.isAggressive() ? "[A]" : "") + (group ? "[G]" : "");
    }

    @Override
    public double collisionRadius() {
        return npc.getTemplate().getFCollisionRadius();
    }

    @Override
    public double collisionHeight() {
        return npc.getTemplate().getFCollisionHeight();
    }

    @Override
    public Integer rightHand() {
        return nullIfZero(npc.getRightHandItem());
    }

    @Override
    public Integer leftHand() {
        return nullIfZero(npc.getLeftHandItem());
    }

    @Override
    public Integer chest() {
        return null;
    }

    @Override
    public int enchantEffect() {
        return npc.getEnchantEffect();
    }

    @Override
    public int visualEffects() {
        final int effects = VisualEffects.normalOf(npc);
        return npc.isInvisible() ? effects | AbnormalVisualEffect.STEALTH.getMask() : effects;
    }

    @Override
    public int specialVisualEffects() {
        return VisualEffects.specialOf(npc);
    }

    @Override
    public int displayEffect() {
        return npc.getDisplayEffect();
    }

    @Override
    public int colorEffect() {
        return npc.getColorEffect();
    }

    @Override
    public int pvpFlag() {
        return (npc instanceof Trap trap) ? PvpFlag.of(trap) : 0;
    }

    @Override
    public int karma() {
        return Karma.of(npc);
    }

    @Override
    public Team team() {
        return Teams.of(npc);
    }

    @Override
    public ClanCrests crests() {
        if (!showsCrests()) {
            return null;
        }
        final TownZone town = TownManager.getTown(npc.getX(), npc.getY(), npc.getZ());
        if (town == null || TOWNS_WITHOUT_CRESTS.contains(town.getTownId())) {
            return null;
        }
        final Clan clan = ClanTable.getInstance().getClan(npc.getCastle().getOwnerId());
        return ClanCrests.builder()
                .clanId(clan.getId())
                .crestId(nullIfZero(clan.getCrestId()))
                .largeCrestId(nullIfZero(clan.getCrestLargeId()))
                .allianceId(nullIfZero(clan.getAllyId()))
                .allianceCrestId(nullIfZero(clan.getAllyCrestId()))
                .build();
    }

    private boolean showsCrests() {
        return npc.isTargetable()
                && npc.isShowName()
                && !npc.isMonster()
                && !(npc instanceof Trap)
                && npc.isInsideZone(ZoneId.TOWN)
                && (GameSettings.NPC.get().crestWithoutQuest()
                        || npc.getCastle().getShowNpcCrest())
                && npc.getCastle().getOwnerId() != 0;
    }

    @Override
    public boolean targetable() {
        return npc.isTargetable();
    }

    @Override
    public boolean nameShown() {
        return npc.isShowName();
    }

    @Override
    public boolean summoned() {
        return SummonAnimation.isShown(npc);
    }

    /** A trap too stands still, but it is shown as what may be fought. */
    @Override
    public boolean immobile() {
        return npc.getRunSpeed() == 0 && !(npc instanceof Trap);
    }
}
