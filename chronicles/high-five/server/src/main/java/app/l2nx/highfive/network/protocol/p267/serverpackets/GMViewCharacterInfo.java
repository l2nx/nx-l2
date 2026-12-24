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

import app.l2nx.highfive.character.view.CharacterInspected;
import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.P267Looks;
import app.l2nx.highfive.world.view.ClanView;
import app.l2nx.highfive.world.view.CombatStatsView;
import app.l2nx.highfive.world.view.EquipmentView;
import app.l2nx.highfive.world.view.IdentityView;
import app.l2nx.highfive.world.view.LooksView;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.highfive.world.view.ProgressView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.StandingView;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.network.codec.PacketWriter;

public class GMViewCharacterInfo extends ServerPacket {
    private final CharacterInspected event;

    public GMViewCharacterInfo(CharacterInspected event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.GM_VIEW_CHARACTER_INFO.writeId(this, buffer);
        final OwnStateShown state = event.state();
        final PlaceView place = state.place();
        final IdentityView identity = state.identity();
        final ProgressView progress = state.progress();
        final CombatStatsView stats = state.combatStats();
        final VitalsView vitals = state.vitals();
        final EquipmentView equipment = state.equipment();
        final StandingView standing = state.standing();
        final LooksView looks = state.looks();
        final ClanView clan = state.clan();
        buffer.writeInt(place.x());
        buffer.writeInt(place.y());
        buffer.writeInt(place.z());
        buffer.writeInt(place.heading());
        buffer.writeInt(state.handle());
        buffer.writeString(event.name());
        buffer.writeInt(identity.race().ordinal());
        buffer.writeInt(identity.sex() == Sex.FEMALE);
        buffer.writeInt(identity.playerClass().getId());
        buffer.writeInt(identity.level());
        buffer.writeLong(progress.exp());
        buffer.writeDouble(progress.levelShare()); // High Five exp %
        buffer.writeInt(stats.strength());
        buffer.writeInt(stats.dexterity());
        buffer.writeInt(stats.constitution());
        buffer.writeInt(stats.intelligence());
        buffer.writeInt(stats.wit());
        buffer.writeInt(stats.mentality());
        buffer.writeInt(vitals.maxHp());
        buffer.writeInt((int) vitals.hp());
        buffer.writeInt(vitals.maxMp());
        buffer.writeInt((int) vitals.mp());
        buffer.writeInt((int) progress.sp());
        buffer.writeInt(progress.load());
        buffer.writeInt(progress.maxLoad());
        buffer.writeInt(progress.pkKills());
        for (int slot : getPaperdollOrder()) {
            buffer.writeInt(equipment.itemHandle(slot));
        }

        for (int slot : getPaperdollOrder()) {
            buffer.writeInt(equipment.itemId(slot));
        }

        for (int slot : getPaperdollOrder()) {
            buffer.writeInt(orNone(equipment.augmentation(slot)));
        }

        buffer.writeInt(equipment.talismanSlots()); // CT2.3
        buffer.writeInt(equipment.cloakSlot()); // CT2.3
        buffer.writeInt((int) stats.physicalAttack());
        buffer.writeInt(state.speed().attackSpeed());
        buffer.writeInt((int) stats.physicalDefence());
        buffer.writeInt(stats.evasion());
        buffer.writeInt(stats.accuracy());
        buffer.writeInt(stats.criticalRate());
        buffer.writeInt((int) stats.magicAttack());
        buffer.writeInt(state.speed().castSpeed());
        buffer.writeInt(state.speed().attackSpeed());
        buffer.writeInt((int) stats.magicDefence());
        buffer.writeInt(standing.pvpFlag()); // 0-non-pvp 1-pvp = violett name
        buffer.writeInt(standing.karma());
        writeSpeeds(state.speed(), buffer);
        buffer.writeDouble(looks.collisionRadius()); // scale
        buffer.writeDouble(looks.collisionHeight()); // y offset ??!? fem dwarf 4033
        buffer.writeInt(P267Looks.hairStyle(looks.hairStyle(), identity.sex() == Sex.FEMALE));
        buffer.writeInt(looks.hairColor());
        buffer.writeInt(P267Looks.face(looks.face()));
        buffer.writeInt(identity.gameMaster()); // builder level
        buffer.writeString(event.title());
        buffer.writeInt(orNone(clan.clanId())); // pledge id
        buffer.writeInt(orNone(clan.crestId())); // pledge crest id
        buffer.writeInt(orNone(clan.allianceId())); // ally id
        buffer.writeByte(looks.mountType().ordinal()); // mount type
        buffer.writeByte(event.store().getId());
        buffer.writeByte(progress.crafts());
        buffer.writeInt(progress.pkKills());
        buffer.writeInt(progress.pvpKills());
        buffer.writeShort(progress.recommendationsLeft());
        buffer.writeShort(standing.recommendations()); // Blue value for name (0 = white, 255 = pure blue)
        buffer.writeInt(identity.playerClass().getId());
        buffer.writeInt(0); // special effects? circles around player...
        buffer.writeInt(vitals.maxCp());
        buffer.writeInt((int) vitals.cp());
        buffer.writeByte(state.speed().running()); // Changes the Speed display on Status Window.
        buffer.writeByte(321);
        buffer.writeInt(clan.pledgeClass()); // Changes the text above CP on Status Window.
        buffer.writeByte(standing.noblesse());
        buffer.writeByte(standing.hero());
        buffer.writeInt(looks.nameColor());
        buffer.writeInt(looks.titleColor());
        buffer.writeShort(stats.attackElement() == null ? Elementals.NONE : stats.attackElement());
        buffer.writeShort(stats.attackElementPower());
        for (byte element = 0; element < 6; element++) {
            buffer.writeShort(stats.elementDefence(element));
        }

        buffer.writeInt(progress.fame());
        buffer.writeInt(progress.vitality());
    }

    private static void writeSpeeds(SpeedView speed, PacketWriter buffer) {
        final int run = (int) Math.round(speed.run());
        final int walk = (int) Math.round(speed.walk());
        buffer.writeInt(run);
        buffer.writeInt(walk);
        buffer.writeInt((int) Math.round(speed.swimRun()));
        buffer.writeInt((int) Math.round(speed.swimWalk()));
        // On a mount and with wings of its own.
        for (int i = 0; i < 2; i++) {
            buffer.writeInt(speed.flying() ? run : 0);
            buffer.writeInt(speed.flying() ? walk : 0);
        }
        buffer.writeDouble(speed.movementMultiplier());
        buffer.writeDouble(speed.attackMultiplier());
    }

    private static int orNone(Integer value) {
        return value == null ? 0 : value;
    }
}
