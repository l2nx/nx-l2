/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.clan.ClanMemberships;
import app.l2nx.highfive.clan.SocialClasses;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.matching.MatchingRooms;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.P267Looks;
import app.l2nx.highfive.pet.Agathions;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.recipe.RecipeBooks;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.skill.Cubics;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.vitality.Recommendations;
import app.l2nx.highfive.vitality.Vitality;
import app.l2nx.network.codec.PacketWriter;

public class UserInfo extends ServerPacket {
    private final Player player;
    private int relation;
    private int airShipHelm;
    private final int runSpd;
    private final int walkSpd;
    private final int swimRunSpd;
    private final int swimWalkSpd;
    private final int flyRunSpd;
    private final int flyWalkSpd;
    private final double moveMultiplier;

    public UserInfo(Player player) {
        this.player = player;
        relation = this.player.isClanLeader() ? 0x40 : 0;
        relation |= switch (SiegeSides.shown(player)) {
            case ATTACKER -> 0x180;
            case DEFENDER -> 0x80;
            case TERRITORY_ATTACKER -> 0x1000;
            case null -> 0;
        };
        airShipHelm = Helm.isHeldBy(player) ? Helm.ITEM : 0;

        moveMultiplier = player.getMovementSpeedMultiplier();
        runSpd = (int) Math.round(player.getRunSpeed() / moveMultiplier);
        walkSpd = (int) Math.round(player.getWalkSpeed() / moveMultiplier);
        swimRunSpd = (int) Math.round(player.getSwimRunSpeed() / moveMultiplier);
        swimWalkSpd = (int) Math.round(player.getSwimWalkSpeed() / moveMultiplier);
        flyRunSpd = player.isFlying() ? runSpd : 0;
        flyWalkSpd = player.isFlying() ? walkSpd : 0;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.USER_INFO.writeId(this, buffer);
        buffer.writeInt(player.getX());
        buffer.writeInt(player.getY());
        buffer.writeInt(player.getZ());
        buffer.writeInt(Vehicle.of(player) != null ? Vehicle.of(player).getObjectId() : 0);
        buffer.writeInt(player.getObjectId());
        final PlayerAppearance appearance = player.getAppearance();
        buffer.writeString(appearance.getVisibleName());
        buffer.writeInt(player.getRace().ordinal());
        buffer.writeInt(appearance.isFemale());
        buffer.writeInt(PlayerClasses.of(player).getBase());
        buffer.writeInt(player.getLevel());
        buffer.writeLong(player.getExp());
        buffer.writeDouble(
                (float) (player.getExp() - ExperienceData.getInstance().getExpForLevel(player.getLevel()))
                        / (ExperienceData.getInstance().getExpForLevel(player.getLevel() + 1)
                                - ExperienceData.getInstance().getExpForLevel(player.getLevel())));
        buffer.writeInt(player.getSTR());
        buffer.writeInt(player.getDEX());
        buffer.writeInt(player.getCON());
        buffer.writeInt(player.getINT());
        buffer.writeInt(player.getWIT());
        buffer.writeInt(player.getMEN());
        buffer.writeInt(player.getMaxHp());
        buffer.writeInt((int) Math.round(player.getCurrentHp()));
        buffer.writeInt(player.getMaxMp());
        buffer.writeInt((int) Math.round(player.getCurrentMp()));
        buffer.writeInt((int) player.getSp());
        buffer.writeInt(player.getCurrentLoad());
        buffer.writeInt(player.getMaxLoad());
        buffer.writeInt(player.getActiveWeaponItem() != null ? 40 : 20); // 20 no weapon, 40 weapon equipped

        for (int slot : getPaperdollOrder()) {
            buffer.writeInt(player.getInventory().getPaperdollObjectId(slot));
        }

        for (int slot : getPaperdollOrder()) {
            buffer.writeInt(player.getInventory().getPaperdollItemDisplayId(slot));
        }

        for (int slot : getPaperdollOrder()) {
            buffer.writeInt(player.getInventory().getPaperdollAugmentationId(slot));
        }

        buffer.writeInt(player.getInventory().getTalismanSlots());
        buffer.writeInt(player.getInventory().canEquipCloak());
        buffer.writeInt((int) player.getPAtk(null));
        buffer.writeInt((int) player.getPAtkSpd());
        buffer.writeInt((int) player.getPDef(null));
        buffer.writeInt(player.getEvasionRate(null));
        buffer.writeInt(player.getAccuracy());
        buffer.writeInt(player.getCriticalHit(null, null));
        buffer.writeInt((int) player.getMAtk(null, null));
        buffer.writeInt(player.getMAtkSpd());
        buffer.writeInt((int) player.getPAtkSpd());
        buffer.writeInt((int) player.getMDef(null, null));
        buffer.writeInt(PvpFlag.of(player));
        buffer.writeInt(Karma.of(player));
        buffer.writeInt(runSpd);
        buffer.writeInt(walkSpd);
        buffer.writeInt(swimRunSpd);
        buffer.writeInt(swimWalkSpd);
        buffer.writeInt(flyRunSpd);
        buffer.writeInt(flyWalkSpd);
        buffer.writeInt(flyRunSpd);
        buffer.writeInt(flyWalkSpd);
        buffer.writeDouble(moveMultiplier);
        buffer.writeDouble(player.getAttackSpeedMultiplier());
        buffer.writeDouble(player.getCollisionRadius());
        buffer.writeDouble(player.getCollisionHeight());
        buffer.writeInt(P267Looks.hairStyle(appearance.getHairStyle(), appearance.isFemale()));
        buffer.writeInt(appearance.getHairColor());
        buffer.writeInt(P267Looks.face(appearance.getFace()));
        buffer.writeInt(player.isGM()); // builder level

        String title = player.getTitle();
        if (player.isGM() && player.isInvisible()) {
            title = "[Invisible]";
        }

        buffer.writeString(title);

        buffer.writeInt(player.getClanId());
        buffer.writeInt(player.getClanCrestId());
        buffer.writeInt(player.getAllyId());
        buffer.writeInt(player.getAllyCrestId());

        // 0x40 leader rights
        // siege flags: attacker - 0x180 sword over name, defender - 0x80 shield, 0xC0 crown (|leader), 0x1C0 flag
        // (|leader)
        buffer.writeInt(relation);
        buffer.writeByte(Mounts.typeOf(player).ordinal());
        buffer.writeByte(PrivateStores.kindOf(player).getId());
        buffer.writeByte(RecipeBooks.dwarvenCraftLevelOf(player) > 0);
        buffer.writeInt(Kills.murders(player));
        buffer.writeInt(Kills.won(player));

        final int[] cubicIds = Cubics.idsOf(player);
        buffer.writeShort(cubicIds.length);
        for (int cubicId : cubicIds) {
            buffer.writeShort(cubicId);
        }

        buffer.writeByte(MatchingRooms.isInRoom(player));
        buffer.writeInt(
                player.isInvisible()
                        ? VisualEffects.normalOf(player) | AbnormalVisualEffect.STEALTH.getMask()
                        : VisualEffects.normalOf(player));
        buffer.writeByte(player.isInsideZone(ZoneId.WATER) ? 1 : player.isFlyingMounted() ? 2 : 0);
        buffer.writeInt(ClanMemberships.privilegesOf(player).mask());
        buffer.writeShort(Recommendations.leftToGive(player));
        buffer.writeShort(Recommendations.receivedBy(player));
        buffer.writeInt(Mounts.npcIdOf(player) > 0 ? Mounts.npcIdOf(player) + 1000000 : 0);
        buffer.writeShort(player.getInventoryLimit());
        buffer.writeInt(player.getPlayerClass().getId());
        buffer.writeInt(0); // special effects? circles around player...
        buffer.writeInt(player.getMaxCp());
        buffer.writeInt((int) player.getCurrentCp());
        buffer.writeByte(player.isMounted() || (airShipHelm != 0) ? 0 : player.getEnchantEffect());
        buffer.writeByte(Teams.of(player).getId());
        buffer.writeInt(player.getClanCrestLargeId());
        buffer.writeByte(Ranks.isNoble(player)); // 1: symbol on char menu ctrl+I
        buffer.writeByte(Ranks.isHero(player)
                || (player.isGM() && GameSettings.ADMIN.get().heroGlow()));

        final Location bait = Angling.baitOf(player);
        buffer.writeByte(bait != null);
        buffer.writeInt(bait == null ? 0 : bait.getX());
        buffer.writeInt(bait == null ? 0 : bait.getY());
        buffer.writeInt(bait == null ? 0 : bait.getZ());

        buffer.writeInt(appearance.getNameColor());

        // new c5
        buffer.writeByte(player.isRunning()); // changes the Speed display on Status Window
        buffer.writeInt(SocialClasses.of(player)); // changes the text above CP on Status Window
        buffer.writeInt(ClanMemberships.subunitOf(player));
        buffer.writeInt(appearance.getTitleColor());
        buffer.writeInt(
                CursedHolders.isHolder(player)
                        ? CursedWeaponsManager.getInstance().getLevel(CursedHolders.weaponOf(player))
                        : 0);

        // T1 Starts
        buffer.writeInt(Shapes.displayIdOf(player));
        final byte attackAttribute = player.getAttackElement();
        buffer.writeShort(attackAttribute);
        buffer.writeShort(player.getAttackElementValue(attackAttribute));
        buffer.writeShort(player.getDefenseElementValue(Elementals.FIRE));
        buffer.writeShort(player.getDefenseElementValue(Elementals.WATER));
        buffer.writeShort(player.getDefenseElementValue(Elementals.WIND));
        buffer.writeShort(player.getDefenseElementValue(Elementals.EARTH));
        buffer.writeShort(player.getDefenseElementValue(Elementals.HOLY));
        buffer.writeShort(player.getDefenseElementValue(Elementals.DARK));
        buffer.writeInt(Agathions.of(player));

        // T2 Starts
        buffer.writeInt(Fame.of(player));
        buffer.writeInt(Radar.isMapAllowed(player));
        buffer.writeInt(Vitality.pointsOf(player));
        buffer.writeInt(VisualEffects.specialOf(player));
        // buffer.writeInt(territoryId); // CT2.3
    }
}
