/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;
import static app.l2nx.highfive.repository.LegacyValues.zeroIfNull;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.highfive.replication.view.DoorShown;
import app.l2nx.highfive.replication.view.EmitterSwitched;
import app.l2nx.highfive.replication.view.FenceShown;
import app.l2nx.highfive.replication.view.GroundItemFell;
import app.l2nx.highfive.replication.view.GroundItemShown;
import app.l2nx.highfive.replication.view.GroundItemTaken;
import app.l2nx.highfive.replication.view.HealthShown;
import app.l2nx.highfive.replication.view.NpcShown;
import app.l2nx.highfive.replication.view.NpcStateChanged;
import app.l2nx.highfive.replication.view.OwnSummonLeft;
import app.l2nx.highfive.replication.view.OwnSummonShown;
import app.l2nx.highfive.replication.view.StaticObjectShown;
import app.l2nx.highfive.replication.view.SummonShown;
import app.l2nx.highfive.world.view.ClanCrests;
import app.l2nx.highfive.world.view.NpcLooksView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate.Attribute;
import app.l2nx.protocol.game.p557.wire.SDeleteObject;
import app.l2nx.protocol.game.p557.wire.SDropItem;
import app.l2nx.protocol.game.p557.wire.SEventTrigger;
import app.l2nx.protocol.game.p557.wire.SExChangeNpcState;
import app.l2nx.protocol.game.p557.wire.SExColosseumFenceInfo;
import app.l2nx.protocol.game.p557.wire.SGetItem;
import app.l2nx.protocol.game.p557.wire.SNpcInfo;
import app.l2nx.protocol.game.p557.wire.SPetDelete;
import app.l2nx.protocol.game.p557.wire.SServerObjectInfo;
import app.l2nx.protocol.game.p557.wire.SSpawnItem;
import app.l2nx.protocol.game.p557.wire.SStaticObjectInfo;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ReplicationMappers implements P557Table {
    private static final int SIGN_OR_THRONE = 0;
    private static final int DOOR = 1;
    private static final int IN_WATER = 1;
    private static final int IN_FLIGHT = 2;
    private static final int NPC_FRAME = 160;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(NpcStateChanged.class, event -> new SExChangeNpcState(event.handle(), event.state())),
                shared(Despawned.class, event -> new SDeleteObject(event.handle())),
                shared(DoorShown.class, ReplicationMappers::door),
                shared(
                        StaticObjectShown.class,
                        event -> SStaticObjectInfo.builder()
                                .staticId(event.staticId())
                                .objectId(event.handle())
                                .type(SIGN_OR_THRONE)
                                .targetable(true)
                                .meshIndex(event.meshIndex())
                                .build()),
                shared(SummonShown.class, SummonPackets::foreign),
                shared(OwnSummonShown.class, SummonPackets::own),
                shared(OwnSummonLeft.class, event -> new SPetDelete(event.pet(), event.handle())),
                shared(GroundItemShown.class, ReplicationMappers::lyingItem),
                shared(GroundItemFell.class, ReplicationMappers::fallingItem),
                shared(
                        GroundItemTaken.class,
                        event -> SGetItem.builder()
                                .takerId(event.byHandle())
                                .objectId(event.handle())
                                .x(event.place().x())
                                .y(event.place().y())
                                .z(event.place().z())
                                .build()),
                shared(NpcShown.class, event -> event.looks().immobile() ? immobile(event) : npc(event))
                        .sizeHint(NPC_FRAME),
                shared(
                        HealthShown.class,
                        event -> SStatusUpdate.builder()
                                .objectId(event.handle())
                                .attributes(List.of(
                                        new Attribute(SStatusUpdate.MAX_HP, event.maxHp()),
                                        new Attribute(SStatusUpdate.CUR_HP, event.hp())))
                                .build()),
                shared(FenceShown.class, ReplicationMappers::fence),
                shared(EmitterSwitched.class, event -> new SEventTrigger(event.emitter(), event.on())));
    }

    private static Object door(DoorShown event) {
        return SStaticObjectInfo.builder()
                .staticId(event.doorId())
                .objectId(event.handle())
                .type(DOOR)
                .targetable(event.targetable())
                .meshIndex(event.meshIndex())
                .closed(!event.open())
                .enemy(event.enemy())
                .hp(event.hp())
                .maxHp(event.maxHp())
                .showHp(event.showHp())
                .damage(event.damage())
                .build();
    }

    private static Object lyingItem(GroundItemShown item) {
        return SSpawnItem.builder()
                .objectId(item.handle())
                .itemId(item.displayId())
                .x(item.place().x())
                .y(item.place().y())
                .z(item.place().z())
                .stackable(item.count() != null)
                .count(item.count() == null ? 1 : item.count())
                .enchant(item.enchant())
                .augmented(item.augmented())
                .build();
    }

    private static Object fallingItem(GroundItemFell event) {
        final GroundItemShown item = event.item();
        return SDropItem.builder()
                .dropperId(event.fromHandle())
                .objectId(item.handle())
                .itemId(item.displayId())
                .x(item.place().x())
                .y(item.place().y())
                .z(item.place().z())
                .stackable(item.count() != null)
                .count(item.count() == null ? 1 : item.count())
                .enchant(item.enchant())
                .augmented(item.augmented())
                .build();
    }

    private static Object npc(NpcShown event) {
        final NpcLooksView looks = event.looks();
        final SpeedView speed = event.speed();
        final VitalsView vitals = event.vitals();
        return SNpcInfo.builder()
                .objectId(event.handle())
                .summoned(looks.summoned())
                .attackable(event.attackable())
                .title(looks.title())
                .npcId(looks.displayId())
                .x(event.place().x())
                .y(event.place().y())
                .z(event.place().z())
                .heading(event.place().heading())
                .attackSpeed(speed.attackSpeed())
                .castSpeed(speed.castSpeed())
                .movementMultiplier(speed.movementMultiplier())
                .attackSpeedMultiplier(speed.attackMultiplier())
                .rightHandItemId(zeroIfNull(looks.rightHand()))
                .leftHandItemId(zeroIfNull(looks.leftHand()))
                .dead(vitals.looksDead())
                .running(speed.running())
                .waterOrFlight(speed.inWater() ? IN_WATER : speed.flying() ? IN_FLIGHT : 0)
                .team(looks.team().getId())
                .weaponEnchant(looks.enchantEffect())
                .displayEffect(looks.displayEffect())
                .hp((long) vitals.hp())
                .mp((int) vitals.mp())
                .maxHp(vitals.maxHp())
                .maxMp(vitals.maxMp())
                .name(looks.name())
                .pvpFlag(looks.pvpFlag())
                .reputation(-looks.karma())
                .clan(clan(looks.crests()))
                .inCombat(event.activity().inCombat())
                .targetable(looks.targetable())
                .nameShown(looks.nameShown())
                .visualEffectIds(P557Effects.ids(looks.visualEffects(), looks.specialVisualEffects(), 0))
                .build();
    }

    private static SNpcInfo.Clan clan(ClanCrests crests) {
        return crests == null
                ? null
                : SNpcInfo.Clan.builder()
                        .clanId(crests.clanId())
                        .crestId(zeroIfNull(crests.crestId()))
                        .largeCrestId(zeroIfNull(crests.largeCrestId()))
                        .allianceId(zeroIfNull(crests.allianceId()))
                        .allianceCrestId(zeroIfNull(crests.allianceCrestId()))
                        .build();
    }

    private static Object immobile(NpcShown event) {
        final NpcLooksView looks = event.looks();
        return SServerObjectInfo.builder()
                .objectId(event.handle())
                .npcId(looks.displayId())
                .name(looks.name())
                .attackable(event.attackable())
                .x(event.place().x())
                .y(event.place().y())
                .z(event.place().z())
                .heading(event.place().heading())
                .collisionRadius(looks.collisionRadius())
                .collisionHeight(looks.collisionHeight())
                .hp(event.attackable() ? (int) event.vitals().hp() : 0)
                .maxHp(event.attackable() ? event.vitals().maxHp() : 0)
                .build();
    }

    private static Object fence(FenceShown event) {
        return event.handles().stream()
                .map(handle -> SExColosseumFenceInfo.builder()
                        .objectId(handle)
                        .state(event.state().getClientId())
                        .x(event.x())
                        .y(event.y())
                        .z(event.z())
                        .width(event.width())
                        .length(event.length())
                        .build())
                .toList();
    }
}
