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

import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.entity.actor.holders.npc.FakePlayerHolder;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.world.view.ClanView;
import app.l2nx.highfive.world.view.EquipmentView;
import app.l2nx.highfive.world.view.IdentityView;
import app.l2nx.highfive.world.view.LooksView;
import app.l2nx.highfive.world.view.PlayerActivityView;
import app.l2nx.highfive.world.view.StandingView;
import org.apache.commons.lang3.StringUtils;

/** An NPC that is drawn as a player: what a player has of its own comes from the template. */
public record FakePlayer(Npc npc, Clan clan)
        implements IdentityView, LooksView, EquipmentView, StandingView, ClanView, PlayerActivityView {
    private static final int[] NO_CUBICS = {};

    public FakePlayer(Npc npc) {
        this(
                npc,
                ClanTable.getInstance()
                        .getClan(npc.getTemplate().getFakePlayerInfo().getClanId()));
    }

    private FakePlayerHolder data() {
        return npc.getTemplate().getFakePlayerInfo();
    }

    @Override
    public Race race() {
        return npc.getRace();
    }

    @Override
    public Sex sex() {
        return npc.getTemplate().getSex();
    }

    @Override
    public PlayerClass playerClass() {
        return data().getPlayerClass();
    }

    @Override
    public PlayerClass baseClass() {
        return data().getPlayerClass();
    }

    @Override
    public int level() {
        return npc.getLevel();
    }

    @Override
    public boolean gameMaster() {
        return false;
    }

    @Override
    public String name() {
        return npc.getName();
    }

    @Override
    public String title() {
        return StringUtils.trimToNull(npc.getTemplate().getTitle());
    }

    @Override
    public int nameColor() {
        return data().getNameColor();
    }

    @Override
    public int titleColor() {
        return data().getTitleColor();
    }

    @Override
    public int hairStyle() {
        return data().getHair();
    }

    @Override
    public int hairColor() {
        return data().getHairColor();
    }

    @Override
    public int face() {
        return data().getFace();
    }

    @Override
    public double collisionRadius() {
        return npc.getCollisionRadius();
    }

    @Override
    public double collisionHeight() {
        return npc.getCollisionHeight();
    }

    @Override
    public Integer transformationId() {
        return null;
    }

    @Override
    public MountType mountType() {
        return MountType.NONE;
    }

    @Override
    public Integer mountNpcId() {
        return null;
    }

    @Override
    public Integer agathionId() {
        return nullIfZero(data().getAgathionId());
    }

    @Override
    public int[] cubicIds() {
        return NO_CUBICS;
    }

    @Override
    public int visualEffects() {
        return VisualEffects.normalOf(npc);
    }

    @Override
    public int specialVisualEffects() {
        return VisualEffects.specialOf(npc);
    }

    @Override
    public int eventVisualEffects() {
        return VisualEffects.eventOf(npc);
    }

    @Override
    public Team team() {
        return Teams.of(npc);
    }

    @Override
    public boolean isWorn(int slot) {
        return itemId(slot) != 0;
    }

    /** Its items are only drawn, so they have none. */
    @Override
    public int itemHandle(int slot) {
        return 0;
    }

    @Override
    public int itemId(int slot) {
        return switch (slot) {
            case Inventory.PAPERDOLL_HEAD -> data().getEquipHead();
            case Inventory.PAPERDOLL_RHAND -> data().getEquipRHand();
            case Inventory.PAPERDOLL_LHAND -> data().getEquipLHand();
            case Inventory.PAPERDOLL_GLOVES -> data().getEquipGloves();
            case Inventory.PAPERDOLL_CHEST -> data().getEquipChest();
            case Inventory.PAPERDOLL_LEGS -> data().getEquipLegs();
            case Inventory.PAPERDOLL_FEET -> data().getEquipFeet();
            case Inventory.PAPERDOLL_CLOAK -> data().getEquipCloak();
            case Inventory.PAPERDOLL_HAIR -> data().getEquipHair();
            case Inventory.PAPERDOLL_HAIR2 -> data().getEquipHair2();
            default -> 0;
        };
    }

    @Override
    public Integer augmentation(int slot) {
        return null;
    }

    @Override
    public int enchantEffect() {
        return data().getWeaponEnchantLevel();
    }

    @Override
    public int talismanSlots() {
        return 0;
    }

    @Override
    public boolean cloakSlot() {
        return true;
    }

    @Override
    public boolean weaponEquipped() {
        return data().getEquipRHand() != 0;
    }

    @Override
    public int pvpFlag() {
        return npc.getScriptValue();
    }

    @Override
    public int karma() {
        return Karma.of(npc);
    }

    @Override
    public boolean noblesse() {
        return data().getNobleLevel() > 0;
    }

    @Override
    public boolean hero() {
        return data().isHero();
    }

    @Override
    public int recommendations() {
        return data().getRecommends();
    }

    @Override
    public Integer cursedWeaponLevel() {
        return null;
    }

    @Override
    public SiegeSide siegeSide() {
        return null;
    }

    @Override
    public Integer clanId() {
        return clan == null ? null : clan.getId();
    }

    @Override
    public Integer crestId() {
        return clan == null ? null : nullIfZero(clan.getCrestId());
    }

    @Override
    public Integer largeCrestId() {
        return clan == null ? null : nullIfZero(clan.getCrestLargeId());
    }

    @Override
    public Integer allianceId() {
        return clan == null ? null : nullIfZero(clan.getAllyId());
    }

    @Override
    public Integer allianceCrestId() {
        return clan == null ? null : nullIfZero(clan.getAllyCrestId());
    }

    @Override
    public boolean leader() {
        return false;
    }

    @Override
    public int reputation() {
        return 0;
    }

    @Override
    public int pledgeClass() {
        return data().getPledgeStatus();
    }

    @Override
    public int pledgeType() {
        return 0;
    }

    @Override
    public boolean inCombat() {
        return npc.isInCombat();
    }

    @Override
    public boolean seated() {
        return data().isSitting();
    }

    @Override
    public PrivateStoreType privateStore() {
        return PrivateStoreType.findById(data().getPrivateStoreType());
    }

    @Override
    public boolean seeksParty() {
        return false;
    }

    @Override
    public Location bait() {
        return data().isFishing()
                ? new Location(data().getBaitLocationX(), data().getBaitLocationY(), data().getBaitLocationZ())
                : null;
    }
}
