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

import static app.l2nx.highfive.repository.LegacyValues.zeroIfNull;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.P267Looks;
import app.l2nx.highfive.replication.view.PlayerShown;
import app.l2nx.highfive.world.view.ClanView;
import app.l2nx.highfive.world.view.EquipmentView;
import app.l2nx.highfive.world.view.LooksView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.StandingView;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class CharInfo extends ServerPacket {
    private static final int[] PAPERDOLL_ORDER = {
        Inventory.PAPERDOLL_UNDER,
        Inventory.PAPERDOLL_HEAD,
        Inventory.PAPERDOLL_RHAND,
        Inventory.PAPERDOLL_LHAND,
        Inventory.PAPERDOLL_GLOVES,
        Inventory.PAPERDOLL_CHEST,
        Inventory.PAPERDOLL_LEGS,
        Inventory.PAPERDOLL_FEET,
        Inventory.PAPERDOLL_CLOAK,
        Inventory.PAPERDOLL_RHAND,
        Inventory.PAPERDOLL_HAIR,
        Inventory.PAPERDOLL_HAIR2,
        Inventory.PAPERDOLL_RBRACELET,
        Inventory.PAPERDOLL_LBRACELET,
        Inventory.PAPERDOLL_DECO1,
        Inventory.PAPERDOLL_DECO2,
        Inventory.PAPERDOLL_DECO3,
        Inventory.PAPERDOLL_DECO4,
        Inventory.PAPERDOLL_DECO5,
        Inventory.PAPERDOLL_DECO6,
        Inventory.PAPERDOLL_BELT
    };

    /** 424 bytes, a name and a title. */
    private static final int SIZE_HINT = 512;

    private static final int NPC_ID_OFFSET = 1_000_000;
    private static final int SWIMMING = 1;
    private static final int FLYING = 2;

    private final PlayerShown player;

    @Override
    protected int sizeHint() {
        return SIZE_HINT;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        final LooksView looks = player.looks();
        final StandingView standing = player.standing();
        final ClanView clan = player.clan();
        final SpeedView speed = player.speed();
        final boolean female = player.identity().sex() == Sex.FEMALE;
        ServerPackets.CHAR_INFO.writeId(this, buffer);
        buffer.writeInt(player.place().x());
        buffer.writeInt(player.place().y());
        buffer.writeInt(player.place().z());
        buffer.writeInt(zeroIfNull(player.place().vehicle()));
        buffer.writeInt(player.handle());
        buffer.writeString(looks.name());
        buffer.writeInt(player.identity().race().ordinal());
        buffer.writeInt(female);
        buffer.writeInt(player.identity().baseClass().getId());
        writeEquipment(player.equipment(), buffer);
        buffer.writeInt(standing.pvpFlag());
        buffer.writeInt(standing.karma());
        writeSpeed(speed, buffer);
        buffer.writeDouble(looks.collisionRadius());
        buffer.writeDouble(looks.collisionHeight());
        buffer.writeInt(P267Looks.hairStyle(looks.hairStyle(), female));
        buffer.writeInt(looks.hairColor());
        buffer.writeInt(P267Looks.face(looks.face()));
        buffer.writeString(player.invisible() ? "Invisible" : looks.title());
        final boolean clanShown = standing.cursedWeaponLevel() == null;
        buffer.writeInt(clanShown ? zeroIfNull(clan.clanId()) : 0);
        buffer.writeInt(clanShown ? zeroIfNull(clan.crestId()) : 0);
        buffer.writeInt(clanShown ? zeroIfNull(clan.allianceId()) : 0);
        buffer.writeInt(clanShown ? zeroIfNull(clan.allianceCrestId()) : 0);
        buffer.writeByte(!player.activity().seated());
        buffer.writeByte(speed.running());
        buffer.writeByte(player.activity().inCombat());
        buffer.writeByte(player.health().looksDead());
        buffer.writeByte(0); // not to be seen: such a player is in the view of game masters only
        buffer.writeByte(looks.mountType().ordinal());
        buffer.writeByte(player.activity().privateStore().getId());
        final int[] cubics = looks.cubicIds();
        buffer.writeShort(cubics.length);
        for (int cubic : cubics) {
            buffer.writeShort(cubic);
        }
        buffer.writeByte(player.activity().seeksParty());
        buffer.writeInt(
                player.invisible()
                        ? looks.visualEffects() | AbnormalVisualEffect.STEALTH.getMask()
                        : looks.visualEffects());
        // Of a wyvern the client knows by the mount that it flies.
        final boolean fliesByItself = speed.flying() && looks.transformationId() != null;
        buffer.writeByte(speed.inWater() ? SWIMMING : fliesByItself ? FLYING : 0);
        buffer.writeShort(standing.recommendations());
        buffer.writeInt(zeroIfNull(looks.mountNpcId()) + NPC_ID_OFFSET);
        buffer.writeInt(player.identity().playerClass().getId());
        buffer.writeInt(0);
        buffer.writeByte(player.equipment().enchantEffect());
        buffer.writeByte(looks.team().getId());
        buffer.writeInt(zeroIfNull(clan.largeCrestId()));
        buffer.writeByte(standing.noblesse());
        buffer.writeByte(standing.hero());
        writeBait(player.activity().bait(), buffer);
        buffer.writeInt(looks.nameColor());
        buffer.writeInt(player.place().heading());
        buffer.writeInt(clan.pledgeClass());
        buffer.writeInt(clan.pledgeType());
        buffer.writeInt(looks.titleColor());
        buffer.writeInt(zeroIfNull(standing.cursedWeaponLevel()));
        buffer.writeInt(clan.reputation());
        buffer.writeInt(zeroIfNull(looks.transformationId()));
        buffer.writeInt(zeroIfNull(looks.agathionId()));
        buffer.writeInt(1);
        buffer.writeInt(looks.specialVisualEffects());
    }

    private static void writeEquipment(EquipmentView equipment, PacketWriter buffer) {
        for (int slot : PAPERDOLL_ORDER) {
            buffer.writeInt(equipment.itemId(slot));
        }
        for (int slot : PAPERDOLL_ORDER) {
            buffer.writeInt(zeroIfNull(equipment.augmentation(slot)));
        }
        buffer.writeInt(equipment.talismanSlots());
        buffer.writeInt(equipment.cloakSlot());
    }

    private static void writeSpeed(SpeedView speed, PacketWriter buffer) {
        final int run = (int) Math.round(speed.run());
        final int walk = (int) Math.round(speed.walk());
        final int flyRun = speed.flying() ? run : 0;
        final int flyWalk = speed.flying() ? walk : 0;
        buffer.writeInt(speed.castSpeed());
        buffer.writeInt(speed.attackSpeed());
        buffer.writeInt(0);
        buffer.writeInt(run);
        buffer.writeInt(walk);
        buffer.writeInt((int) Math.round(speed.swimRun()));
        buffer.writeInt((int) Math.round(speed.swimWalk()));
        buffer.writeInt(flyRun);
        buffer.writeInt(flyWalk);
        buffer.writeInt(flyRun);
        buffer.writeInt(flyWalk);
        buffer.writeDouble(speed.movementMultiplier());
        buffer.writeDouble(speed.attackMultiplier());
    }

    private static void writeBait(Location bait, PacketWriter buffer) {
        buffer.writeByte(bait != null);
        buffer.writeInt(bait == null ? 0 : bait.getX());
        buffer.writeInt(bait == null ? 0 : bait.getY());
        buffer.writeInt(bait == null ? 0 : bait.getZ());
    }
}
