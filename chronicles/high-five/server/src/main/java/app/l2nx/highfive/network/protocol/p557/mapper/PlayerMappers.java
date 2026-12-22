/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;
import static app.l2nx.highfive.network.protocol.ViewMapping.shared;
import static app.l2nx.highfive.repository.LegacyValues.zeroIfNull;

import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.replication.view.PlayerShown;
import app.l2nx.highfive.replication.view.RelationShown;
import app.l2nx.highfive.replication.view.RelationsShown;
import app.l2nx.highfive.world.combat.Relation;
import app.l2nx.highfive.world.combat.Relations;
import app.l2nx.highfive.world.view.ClanView;
import app.l2nx.highfive.world.view.EquipmentView;
import app.l2nx.highfive.world.view.LooksView;
import app.l2nx.highfive.world.view.PlayerActivityView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.StandingView;
import app.l2nx.protocol.game.p557.wire.SExCharInfo;
import app.l2nx.protocol.game.p557.wire.SRelationChanged;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/** Other players, and what they are to the viewer. */
@Component
final class PlayerMappers implements P557Table {
    private static final int PLAYER_FRAME = 512;
    private static final int NPC_ID_OFFSET = 1_000_000;

    private static final List<Integer> WORN = List.of(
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
            Inventory.PAPERDOLL_HAIR2);

    private static final List<Integer> AUGMENTED = List.of(
            Inventory.PAPERDOLL_RHAND,
            Inventory.PAPERDOLL_LHAND,
            Inventory.PAPERDOLL_RHAND,
            Inventory.PAPERDOLL_HAIR,
            Inventory.PAPERDOLL_HAIR2,
            Inventory.PAPERDOLL_CLOAK);

    private static final int COMMON_PARTY = 0x20;
    /** By the place in the party: the leader, then the members. */
    private static final int[] PARTY_PLACES = {0x10, 0x8, 0x7, 0x6, 0x5, 0x4, 0x3, 0x2, 0x1};

    /** As in High Five, but for the wars, which are one bit lower. */
    private static final Map<Relation, Integer> BITS = Map.ofEntries(
            Map.entry(Relation.CLAN_MEMBER, 0x40),
            Map.entry(Relation.CLAN_LEADER, 0x80),
            Map.entry(Relation.SAME_CLAN, 0x100),
            Map.entry(Relation.IN_SIEGE, 0x200),
            Map.entry(Relation.SIEGE_ATTACKER, 0x400),
            Map.entry(Relation.SIEGE_ALLY, 0x800),
            Map.entry(Relation.SIEGE_ENEMY, 0x1000),
            Map.entry(Relation.ONE_SIDED_WAR, 0x2000),
            Map.entry(Relation.MUTUAL_WAR, 0x6000),
            Map.entry(Relation.ALLIANCE_MEMBER, 0x1_0000),
            Map.entry(Relation.TERRITORY_WAR, 0x8_0000));

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(PlayerShown.class, PlayerMappers::player).sizeHint(PLAYER_FRAME),
                perViewer(RelationShown.class, (event, _) -> relation(event)),
                perViewer(
                        RelationsShown.class,
                        (event, _) -> event.relations().stream()
                                .map(PlayerMappers::relation)
                                .toList()));
    }

    private static Object player(PlayerShown event) {
        final LooksView looks = event.looks();
        final SpeedView speed = event.speed();
        final StandingView standing = event.standing();
        final ClanView clan = event.clan();
        final PlayerActivityView activity = event.activity();
        final boolean clanShown = standing.cursedWeaponLevel() == null;
        final SExCharInfo.SExCharInfoBuilder packet = SExCharInfo.builder()
                .objectId(event.handle())
                .race(event.identity().race().ordinal())
                .sex(event.identity().sex().ordinal())
                .baseClassId(event.identity().baseClass().getRootClass().getId())
                .wornItemIds(WORN.stream()
                        .map(slot -> itemId(event.equipment(), slot))
                        .toList())
                .augmentations(AUGMENTED.stream()
                        .map(slot -> augmentation(event.equipment(), slot))
                        .toList())
                .pvpFlag(standing.pvpFlag())
                .reputation(-standing.karma())
                .castSpeed(speed.castSpeed())
                .attackSpeed(speed.attackSpeed())
                .speeds(speeds(speed))
                .movementMultiplier(speed.movementMultiplier())
                .attackSpeedMultiplier(speed.attackMultiplier())
                .collisionRadius(looks.collisionRadius())
                .collisionHeight(looks.collisionHeight())
                .hairStyle(looks.hairStyle())
                .hairColor(looks.hairColor())
                .face(looks.face())
                .title(event.invisible() ? "Invisible" : looks.title())
                .clanId(clanShown ? zeroIfNull(clan.clanId()) : 0)
                .clanCrestId(clanShown ? zeroIfNull(clan.crestId()) : 0)
                .allianceId(clanShown ? zeroIfNull(clan.allianceId()) : 0)
                .allianceCrestId(clanShown ? zeroIfNull(clan.allianceCrestId()) : 0)
                .standing(!activity.seated())
                .running(speed.running())
                .inCombat(activity.inCombat())
                // No kind of mount: this client draws it by its NPC.
                .mountNpcId(looks.mountNpcId() == null ? 0 : looks.mountNpcId() + NPC_ID_OFFSET)
                .privateStoreType(storeType(activity.privateStore()))
                .cubicIds(IntStream.of(looks.cubicIds()).boxed().toList())
                .inPartyRoom(activity.seeksParty())
                .waterOrFlight(CharacterMappers.waterOrFlight(speed, looks))
                .recommendations(standing.recommendations())
                .classId(event.identity().playerClass().getId())
                .weaponEnchant(event.equipment().enchantEffect())
                .team(looks.team().getId())
                .largeClanCrestId(zeroIfNull(clan.largeCrestId()))
                .noblesse(standing.noblesse())
                .hero(standing.hero())
                .nameColor(looks.nameColor())
                .heading(event.place().heading())
                .socialClass(clan.pledgeClass())
                .pledgeType(clan.pledgeType())
                .titleColor(looks.titleColor())
                .cursedWeaponLevel(zeroIfNull(standing.cursedWeaponLevel()))
                .clanReputation(clan.reputation())
                .transformationId(zeroIfNull(looks.transformationId()))
                .agathionId(zeroIfNull(looks.agathionId()))
                .visualEffectIds(effects(event))
                .hairAccessoryShown(true)
                .x(event.place().x())
                .y(event.place().y())
                .z(event.place().z())
                .vehicleId(zeroIfNull(event.place().vehicle()))
                .name(looks.name())
                .dead(event.health().looksDead())
                .classLevel(event.identity().playerClass().level());
        if (activity.bait() != null) {
            packet.fishing(true)
                    .baitX(activity.bait().getX())
                    .baitY(activity.bait().getY())
                    .baitZ(activity.bait().getZ());
        }
        return packet.build();
    }

    private static int itemId(EquipmentView equipment, int slot) {
        return equipment.isWorn(slot) ? equipment.itemId(slot) : 0;
    }

    private static SExCharInfo.Augmentation augmentation(EquipmentView equipment, int slot) {
        final Integer options = equipment.isWorn(slot) ? equipment.augmentation(slot) : null;
        return options == null
                ? SExCharInfo.Augmentation.NONE
                // High Five packs both options of a life stone into one id.
                : new SExCharInfo.Augmentation(options & 0xFFFF, options >>> 16);
    }

    private static SExCharInfo.Speeds speeds(SpeedView speed) {
        final int run = (int) Math.round(speed.run());
        final int walk = (int) Math.round(speed.walk());
        return SExCharInfo.Speeds.builder()
                .run(run)
                .walk(walk)
                .swimRun((int) Math.round(speed.swimRun()))
                .swimWalk((int) Math.round(speed.swimWalk()))
                .flyRun(speed.flying() ? run : 0)
                .flyWalk(speed.flying() ? walk : 0)
                .build();
    }

    /** The sale of buffs is our own, this client has no such store. */
    private static int storeType(PrivateStoreType store) {
        return store == PrivateStoreType.SELL_BUFFS ? 0 : store.getId();
    }

    private static List<Integer> effects(PlayerShown event) {
        final int common = event.looks().visualEffects();
        return P557Effects.ids(
                event.invisible() ? common | AbnormalVisualEffect.STEALTH.getMask() : common,
                event.looks().specialVisualEffects(),
                event.looks().eventVisualEffects());
    }

    private static Object relation(RelationShown event) {
        return SRelationChanged.builder()
                .objectId(event.handle())
                .relation(bits(event.relations()))
                .attackable(event.attackable())
                .reputation(-event.karma())
                .pvpFlag(event.pvpFlag())
                .build();
    }

    private static int bits(Relations relations) {
        final Integer place = relations.partyPlace();
        int bits = place == null ? 0 : COMMON_PARTY | PARTY_PLACES[place];
        for (Map.Entry<Relation, Integer> bit : BITS.entrySet()) {
            if (relations.has(bit.getKey())) {
                bits |= bit.getValue();
            }
        }
        return bits;
    }
}
