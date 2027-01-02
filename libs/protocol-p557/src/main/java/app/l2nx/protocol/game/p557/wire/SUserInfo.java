/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import lombok.Builder;

/**
 * The whole own state of a character. The client also takes a part of the components, told by the mask; this record
 * always writes the 22 that a real 557 client confirms.
 *
 * @param relation the bits of a clan leader and of the sides of a siege
 */
@Builder(toBuilder = true)
public record SUserInfo(
        int objectId,
        int relation,
        Identity identity,
        BaseStats baseStats,
        Points points,
        Progress progress,
        Looks looks,
        CombatStats combatStats,
        Place place,
        Speeds speeds,
        Clan clan,
        Social social)
        implements WirePacket {
    private static final int COMPONENTS = 30;
    /** One bit per component, the first one is the highest: 0 to 0x15. */
    private static final int MASK = 0xFFFFFC00;

    private static final int SIZE = 2;

    public SUserInfo {
        Objects.requireNonNull(identity, "identity");
        Objects.requireNonNull(baseStats, "baseStats");
        Objects.requireNonNull(points, "points");
        Objects.requireNonNull(progress, "progress");
        Objects.requireNonNull(looks, "looks");
        Objects.requireNonNull(combatStats, "combatStats");
        Objects.requireNonNull(place, "place");
        Objects.requireNonNull(speeds, "speeds");
        Objects.requireNonNull(clan, "clan");
        Objects.requireNonNull(social, "social");
    }

    @Builder(toBuilder = true)
    public record Identity(
            String name, boolean gameMaster, int race, int sex, int rootClassId, int classId, int level) {
        public Identity {
            Objects.requireNonNull(name, "name");
        }
    }

    @Builder(toBuilder = true)
    public record BaseStats(int strength, int dexterity, int constitution, int intelligence, int wit, int mentality) {}

    @Builder(toBuilder = true)
    public record Points(int hp, int maxHp, int mp, int maxMp, int cp, int maxCp) {}

    /** @param levelShare from 0 to 1 of the way to the next level */
    @Builder(toBuilder = true)
    public record Progress(
            long sp, long exp, double levelShare, int vitality, int fame, boolean crafts, int inventoryLimit) {}

    /** @param cursedWeaponLevel 0 without one */
    @Builder(toBuilder = true)
    public record Looks(
            int weaponEnchant,
            int hairStyle,
            int hairColor,
            int face,
            int mountType,
            int privateStoreType,
            double collisionRadius,
            double collisionHeight,
            int talismanSlots,
            int team,
            int nameColor,
            int titleColor,
            int cursedWeaponLevel) {}

    /** @param attackElement {@code null} for none */
    @Builder(toBuilder = true)
    public record CombatStats(
            boolean armed,
            int physicalAttack,
            int attackSpeed,
            int physicalDefence,
            int evasion,
            int accuracy,
            int criticalRate,
            int magicAttack,
            int castSpeed,
            int magicDefence,
            int magicCriticalRate,
            Integer attackElement,
            int attackElementPower,
            ElementDefence elementDefence) {
        public CombatStats {
            Objects.requireNonNull(elementDefence, "elementDefence");
        }
    }

    @Builder(toBuilder = true)
    public record ElementDefence(int fire, int water, int wind, int earth, int holy, int dark) {}

    /** @param waterOrFlight 0 on the ground, 1 in water, 2 flying */
    @Builder(toBuilder = true)
    public record Place(int x, int y, int z, int vehicleId, int waterOrFlight, boolean running) {}

    /** The speeds are without the multiplier. */
    @Builder(toBuilder = true)
    public record Speeds(
            int run,
            int walk,
            int swimRun,
            int swimWalk,
            int flyRun,
            int flyWalk,
            double movementMultiplier,
            double attackMultiplier) {}

    /** @param title {@code null} for none */
    @Builder(toBuilder = true)
    public record Clan(
            String title,
            int pledgeType,
            int clanId,
            int largeCrestId,
            int crestId,
            int privileges,
            boolean leader,
            int allianceId,
            int allianceCrestId,
            boolean inPartyRoom) {}

    /** @param reputation negative for karma */
    @Builder(toBuilder = true)
    public record Social(
            int pvpFlag,
            int reputation,
            boolean noblesse,
            boolean hero,
            int socialClass,
            int pkKills,
            int pvpKills,
            int recommendationsLeft,
            int recommendations) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x32);
        out.writeIntLE(objectId);
        final int size = out.writerIndex();
        out.writeZero(4);
        final int counted = out.writerIndex();
        out.writeShortLE(COMPONENTS);
        out.writeInt(MASK);
        out.writeIntLE(relation);
        sized(out, this::writeIdentity);
        sized(out, this::writeBaseStats);
        sized(out, this::writeMaxPoints);
        sized(out, this::writePointsAndExp);
        sized(out, this::writeEnchants);
        sized(out, this::writeHair);
        sized(out, this::writeStatus);
        sized(out, this::writeCombatStats);
        sized(out, this::writeElementDefence);
        sized(out, this::writePlace);
        sized(out, this::writeSpeeds);
        sized(out, this::writeMultipliers);
        sized(out, this::writeCollision);
        sized(out, this::writeAttackElement);
        sized(out, this::writeClan);
        sized(out, this::writeSocial);
        sized(out, this::writeVitalityAndFame);
        sized(out, this::writeSlots);
        sized(out, this::writeMovement);
        sized(out, this::writeColors);
        sized(out, this::writeInventoryLimit);
        // The client's count is one short of the bytes, as a real 557 client confirms.
        out.setIntLE(size, out.writerIndex() - counted - 1);
    }

    private interface Component {
        void write(ByteBuf out);
    }

    private static void sized(ByteBuf out, Component component) {
        final int start = out.writerIndex();
        out.writeZero(SIZE);
        component.write(out);
        out.setShortLE(start, out.writerIndex() - start);
    }

    private void writeIdentity(ByteBuf out) {
        Wire.writeSizedString(out, identity.name());
        out.writeByte(identity.gameMaster() ? 1 : 0);
        out.writeByte(identity.race());
        out.writeByte(identity.sex());
        out.writeIntLE(identity.rootClassId());
        out.writeIntLE(identity.classId());
        out.writeIntLE(identity.level());
        out.writeIntLE(identity.classId());
    }

    private void writeBaseStats(ByteBuf out) {
        out.writeShortLE(baseStats.strength());
        out.writeShortLE(baseStats.dexterity());
        out.writeShortLE(baseStats.constitution());
        out.writeShortLE(baseStats.intelligence());
        out.writeShortLE(baseStats.wit());
        out.writeShortLE(baseStats.mentality());
        // Luck and charisma.
        out.writeZero(2 * 2);
    }

    private void writeMaxPoints(ByteBuf out) {
        out.writeIntLE(points.maxHp());
        out.writeIntLE(points.maxMp());
        out.writeIntLE(points.maxCp());
    }

    private void writePointsAndExp(ByteBuf out) {
        out.writeIntLE(points.hp());
        out.writeIntLE(points.mp());
        out.writeIntLE(points.cp());
        out.writeLongLE(progress.sp());
        out.writeLongLE(progress.exp());
        out.writeDoubleLE(progress.levelShare());
        out.writeZero(1);
    }

    private void writeEnchants(ByteBuf out) {
        out.writeByte(looks.weaponEnchant());
        // The glow of an armour set, the cloak and two hair slots.
        out.writeZero(4);
    }

    private void writeHair(ByteBuf out) {
        out.writeIntLE(looks.hairStyle());
        out.writeIntLE(looks.hairColor());
        out.writeIntLE(looks.face());
        // The hair accessory is shown.
        out.writeByte(1);
        out.writeIntLE(looks.hairColor() + 1);
    }

    private void writeStatus(ByteBuf out) {
        out.writeByte(looks.mountType());
        out.writeByte(looks.privateStoreType());
        out.writeByte(progress.crafts() ? 1 : 0);
        out.writeZero(1);
    }

    private void writeCombatStats(ByteBuf out) {
        out.writeShortLE(combatStats.armed() ? 40 : 20);
        out.writeLongLE(combatStats.physicalAttack());
        out.writeIntLE(combatStats.attackSpeed());
        out.writeIntLE(combatStats.physicalDefence());
        out.writeIntLE(combatStats.evasion());
        out.writeIntLE(combatStats.accuracy());
        out.writeIntLE(combatStats.criticalRate());
        out.writeLongLE(combatStats.magicAttack());
        out.writeIntLE(combatStats.castSpeed());
        out.writeIntLE(combatStats.attackSpeed());
        // Magic evasion.
        out.writeZero(4);
        out.writeIntLE(combatStats.magicDefence());
        // Magic accuracy, which the game has not.
        out.writeZero(4);
        out.writeIntLE(combatStats.magicCriticalRate());
        // What the weapon adds to both attacks.
        out.writeZero(2 * 4);
        out.writeIntLE(combatStats.criticalRate());
    }

    private void writeElementDefence(ByteBuf out) {
        final ElementDefence defence = combatStats.elementDefence();
        out.writeShortLE(defence.fire());
        out.writeShortLE(defence.water());
        out.writeShortLE(defence.wind());
        out.writeShortLE(defence.earth());
        out.writeShortLE(defence.holy());
        out.writeShortLE(defence.dark());
    }

    private void writePlace(ByteBuf out) {
        out.writeIntLE(place.x());
        out.writeIntLE(place.y());
        out.writeIntLE(place.z());
        out.writeIntLE(place.vehicleId());
    }

    private void writeSpeeds(ByteBuf out) {
        out.writeShortLE(speeds.run());
        out.writeShortLE(speeds.walk());
        out.writeShortLE(speeds.swimRun());
        out.writeShortLE(speeds.swimWalk());
        // Flying on a mount, then flying itself.
        for (int i = 0; i < 2; i++) {
            out.writeShortLE(speeds.flyRun());
            out.writeShortLE(speeds.flyWalk());
        }
    }

    private void writeMultipliers(ByteBuf out) {
        out.writeDoubleLE(speeds.movementMultiplier());
        out.writeDoubleLE(speeds.attackMultiplier());
    }

    private void writeCollision(ByteBuf out) {
        out.writeDoubleLE(looks.collisionRadius());
        out.writeDoubleLE(looks.collisionHeight());
    }

    private void writeAttackElement(ByteBuf out) {
        out.writeByte(combatStats.attackElement() == null ? -2 : combatStats.attackElement());
        out.writeShortLE(combatStats.attackElementPower());
    }

    private void writeClan(ByteBuf out) {
        Wire.writeSizedString(out, clan.title() == null ? "" : clan.title());
        out.writeShortLE(clan.pledgeType());
        out.writeIntLE(clan.clanId());
        out.writeIntLE(clan.largeCrestId());
        out.writeIntLE(clan.crestId());
        out.writeIntLE(clan.privileges());
        out.writeByte(clan.leader() ? 1 : 0);
        out.writeIntLE(clan.allianceId());
        out.writeIntLE(clan.allianceCrestId());
        out.writeByte(clan.inPartyRoom() ? 1 : 0);
    }

    private void writeSocial(ByteBuf out) {
        out.writeByte(social.pvpFlag());
        out.writeIntLE(social.reputation());
        out.writeByte(social.noblesse() ? 1 : 0);
        out.writeByte(social.hero() ? 2 : 0);
        out.writeByte(social.socialClass());
        out.writeIntLE(social.pkKills());
        out.writeIntLE(social.pvpKills());
        out.writeShortLE(social.recommendationsLeft());
        out.writeShortLE(social.recommendations());
        out.writeZero(3 * 4);
    }

    private void writeVitalityAndFame(ByteBuf out) {
        out.writeIntLE(progress.vitality());
        out.writeZero(1);
        out.writeIntLE(progress.fame());
        // Raid points and what is not known.
        out.writeZero(4 + 1 + 2 + 1);
    }

    private void writeSlots(ByteBuf out) {
        out.writeByte(looks.talismanSlots());
        // Jewels.
        out.writeZero(1);
        out.writeByte(looks.team());
        // Agathions, artifacts and what is not known.
        out.writeZero(4 + 3 + 4);
    }

    private void writeMovement(ByteBuf out) {
        out.writeByte(place.waterOrFlight());
        out.writeByte(place.running() ? 1 : 0);
    }

    private void writeColors(ByteBuf out) {
        out.writeIntLE(looks.nameColor());
        out.writeIntLE(looks.titleColor());
    }

    private void writeInventoryLimit(ByteBuf out) {
        out.writeZero(2);
        out.writeIntLE(progress.inventoryLimit());
        out.writeByte(looks.cursedWeaponLevel());
        out.writeZero(2 * 4);
    }
}
