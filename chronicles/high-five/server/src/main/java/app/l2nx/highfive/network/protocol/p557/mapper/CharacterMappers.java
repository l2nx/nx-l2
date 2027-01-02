/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.character.view.CharacterInspected;
import app.l2nx.highfive.character.view.DiceRolled;
import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.character.view.OwnVitalsShown;
import app.l2nx.highfive.character.view.TitleChanged;
import app.l2nx.highfive.combat.view.StatusIconsShown;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.item.view.CalculatorShown;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import app.l2nx.highfive.mount.view.MountChanged;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.pet.view.ServitorTimeShown;
import app.l2nx.highfive.pet.view.SummonWindowShown;
import app.l2nx.highfive.petition.view.PetitionRatingAsked;
import app.l2nx.highfive.world.view.ClanView;
import app.l2nx.highfive.world.view.CombatStatsView;
import app.l2nx.highfive.world.view.EquipmentView;
import app.l2nx.highfive.world.view.IdentityView;
import app.l2nx.highfive.world.view.LooksView;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.highfive.world.view.ProgressView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.StandingView;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.protocol.game.p557.serverpackets.SExUserInfoInvenweight;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate.Attribute;
import app.l2nx.protocol.game.p557.wire.SDice;
import app.l2nx.protocol.game.p557.wire.SEtcStatusUpdate;
import app.l2nx.protocol.game.p557.wire.SExUserInfoAbnormalVisualEffect;
import app.l2nx.protocol.game.p557.wire.SExUserInfoCubic;
import app.l2nx.protocol.game.p557.wire.SExUserInfoEquipSlot;
import app.l2nx.protocol.game.p557.wire.SNicknameChanged;
import app.l2nx.protocol.game.p557.wire.SPetStatusShow;
import app.l2nx.protocol.game.p557.wire.SPetitionVote;
import app.l2nx.protocol.game.p557.wire.SRide;
import app.l2nx.protocol.game.p557.wire.SSetSummonRemainTime;
import app.l2nx.protocol.game.p557.wire.SShowCalc;
import app.l2nx.protocol.game.p557.wire.SUserInfo;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

@Component
final class CharacterMappers implements P557Table {
    private static final int NPC_ID_OFFSET = 1_000_000;
    private static final int CLAN_LEADER = 0x40;
    private static final int DEFENDER = 0x80;
    private static final int ATTACKER = 0x180;
    private static final int TERRITORY_ATTACKER = 0x1000;

    private static final int IN_WATER = 1;
    private static final int FLYING = 2;
    private static final int NONE = 0;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                // TODO: the layout of this window of the client is not known (#28).
                shared(CharacterInspected.class, _ -> null),
                shared(OwnStateShown.class, CharacterMappers::ownState).sizeHint(1_024),
                shared(SummonWindowShown.class, event -> new SPetStatusShow(event.handle(), event.pet())),
                shared(ServitorTimeShown.class, event -> new SSetSummonRemainTime(event.whole(), event.remaining())),
                shared(
                        DiceRolled.class,
                        event -> SDice.builder()
                                .objectId(event.handle())
                                .itemId(event.itemTemplateId())
                                .number(event.number())
                                .x(event.x())
                                .y(event.y())
                                .z(event.z())
                                .build()),
                shared(CalculatorShown.class, event -> new SShowCalc(event.itemTemplateId())),
                shared(PetitionRatingAsked.class, _ -> SPetitionVote.INSTANCE),
                shared(TitleChanged.class, event -> new SNicknameChanged(event.handle(), event.title())),
                shared(
                        MountChanged.class,
                        event -> SRide.builder()
                                .objectId(event.handle())
                                .mounted(event.mounted())
                                .mountType(event.mount().ordinal())
                                .mountNpcId(event.npcId() + NPC_ID_OFFSET)
                                .x(event.x())
                                .y(event.y())
                                .z(event.z())
                                .build()),
                shared(OwnVitalsShown.class, CharacterMappers::ownVitals),
                shared(StatusIconsShown.class, CharacterMappers::statusIcons));
    }

    private static Object ownState(OwnStateShown event) {
        return List.of(
                userInfo(event),
                SExUserInfoInvenweight.builder()
                        .objectId(event.handle())
                        .currentWeight(event.progress().load())
                        .maxWeight(event.progress().maxLoad())
                        .build(),
                equipment(event),
                SExUserInfoCubic.builder()
                        .objectId(event.handle())
                        .agathionId(orNone(event.looks().agathionId()))
                        .cubicIds(IntStream.of(event.looks().cubicIds()).boxed().toList())
                        .build(),
                SExUserInfoAbnormalVisualEffect.builder()
                        .objectId(event.handle())
                        .transformationId(orNone(event.looks().transformationId()))
                        .effectIds(effects(event))
                        .build());
    }

    private static Object ownVitals(OwnVitalsShown event) {
        final VitalsView vitals = event.vitals();
        return SStatusUpdate.builder()
                .objectId(event.handle())
                .attributes(List.of(
                        new Attribute(SStatusUpdate.MAX_HP, vitals.maxHp()),
                        new Attribute(SStatusUpdate.CUR_HP, (int) vitals.hp()),
                        new Attribute(SStatusUpdate.MAX_MP, vitals.maxMp()),
                        new Attribute(SStatusUpdate.CUR_MP, (int) vitals.mp()),
                        new Attribute(SStatusUpdate.MAX_CP, vitals.maxCp()),
                        new Attribute(SStatusUpdate.CUR_CP, (int) vitals.cp())))
                .build();
    }

    private static Object statusIcons(StatusIconsShown event) {
        return SEtcStatusUpdate.builder()
                .charges(event.charges())
                .weightPenalty(event.weightPenalty())
                .weaponPenalty(event.weaponPenalty())
                .armorPenalty(event.armorPenalty())
                .deathPenalty(event.deathPenalty())
                .souls(event.souls())
                .chatBlocked(event.chatBlocked())
                .dangerArea(event.dangerArea())
                .charmOfCourage(event.charmOfCourage())
                .build();
    }

    private static List<Integer> effects(OwnStateShown event) {
        final int common = event.looks().visualEffects();
        return P557Effects.ids(
                event.invisible() ? common | AbnormalVisualEffect.STEALTH.getMask() : common,
                event.looks().specialVisualEffects(),
                event.looks().eventVisualEffects());
    }

    private static SUserInfo userInfo(OwnStateShown event) {
        return SUserInfo.builder()
                .objectId(event.handle())
                .relation(relation(event.clan(), event.standing()))
                .identity(identity(event.identity(), event.looks()))
                .baseStats(baseStats(event.combatStats()))
                .points(points(event.vitals()))
                .progress(progress(event.progress()))
                .looks(looks(event))
                .combatStats(combatStats(event))
                .place(place(event.place(), event.speed(), event.looks()))
                .speeds(speeds(event.speed()))
                .clan(clan(event))
                .social(social(event))
                .build();
    }

    private static int relation(ClanView clan, StandingView standing) {
        final int leader = clan.leader() ? CLAN_LEADER : NONE;
        final SiegeSide side = standing.siegeSide();
        if (side == null) {
            return leader;
        }
        return leader
                | switch (side) {
                    case ATTACKER -> ATTACKER;
                    case DEFENDER -> DEFENDER;
                    case TERRITORY_ATTACKER -> TERRITORY_ATTACKER;
                };
    }

    private static SUserInfo.Identity identity(IdentityView identity, LooksView looks) {
        return SUserInfo.Identity.builder()
                .name(looks.name())
                .gameMaster(identity.gameMaster())
                .race(identity.race().ordinal())
                .sex(identity.sex().ordinal())
                .rootClassId(identity.baseClass().getRootClass().getId())
                .classId(identity.playerClass().getId())
                .level(identity.level())
                .build();
    }

    private static SUserInfo.BaseStats baseStats(CombatStatsView stats) {
        return SUserInfo.BaseStats.builder()
                .strength(stats.strength())
                .dexterity(stats.dexterity())
                .constitution(stats.constitution())
                .intelligence(stats.intelligence())
                .wit(stats.wit())
                .mentality(stats.mentality())
                .build();
    }

    private static SUserInfo.Points points(VitalsView vitals) {
        return SUserInfo.Points.builder()
                .hp((int) Math.round(vitals.hp()))
                .maxHp(vitals.maxHp())
                .mp((int) Math.round(vitals.mp()))
                .maxMp(vitals.maxMp())
                // Cut and not rounded, as in the status bar.
                .cp((int) vitals.cp())
                .maxCp(vitals.maxCp())
                .build();
    }

    private static SUserInfo.Progress progress(ProgressView progress) {
        return SUserInfo.Progress.builder()
                .sp(progress.sp())
                .exp(progress.exp())
                .levelShare(progress.levelShare())
                .vitality(progress.vitality())
                .fame(progress.fame())
                .crafts(progress.crafts())
                .inventoryLimit(progress.inventoryLimit())
                .build();
    }

    // TODO: the store and the party room come with the view of the activity (#28).
    private static SUserInfo.Looks looks(OwnStateShown event) {
        final LooksView looks = event.looks();
        final Integer cursedWeaponLevel = event.standing().cursedWeaponLevel();
        return SUserInfo.Looks.builder()
                .weaponEnchant(event.equipment().enchantEffect())
                .hairStyle(looks.hairStyle())
                .hairColor(looks.hairColor())
                .face(looks.face())
                .mountType(looks.mountType().ordinal())
                .collisionRadius(looks.collisionRadius())
                .collisionHeight(looks.collisionHeight())
                .talismanSlots(event.equipment().talismanSlots())
                .team(looks.team().getId())
                .nameColor(looks.nameColor())
                .titleColor(looks.titleColor())
                .cursedWeaponLevel(orNone(cursedWeaponLevel))
                .build();
    }

    private static SUserInfo.CombatStats combatStats(OwnStateShown event) {
        final CombatStatsView stats = event.combatStats();
        final Byte element = stats.attackElement();
        return SUserInfo.CombatStats.builder()
                .armed(event.equipment().weaponEquipped())
                .physicalAttack((int) stats.physicalAttack())
                .attackSpeed(event.speed().attackSpeed())
                .physicalDefence((int) stats.physicalDefence())
                .evasion(stats.evasion())
                .accuracy(stats.accuracy())
                .criticalRate(stats.criticalRate())
                .magicAttack((int) stats.magicAttack())
                .castSpeed(event.speed().castSpeed())
                .magicDefence((int) stats.magicDefence())
                .magicCriticalRate(stats.magicCriticalRate())
                .attackElement((element == null) ? null : element.intValue())
                .attackElementPower((element == null) ? NONE : stats.attackElementPower())
                .elementDefence(SUserInfo.ElementDefence.builder()
                        .fire(stats.elementDefence(Elementals.FIRE))
                        .water(stats.elementDefence(Elementals.WATER))
                        .wind(stats.elementDefence(Elementals.WIND))
                        .earth(stats.elementDefence(Elementals.EARTH))
                        .holy(stats.elementDefence(Elementals.HOLY))
                        .dark(stats.elementDefence(Elementals.DARK))
                        .build())
                .build();
    }

    private static SUserInfo.Place place(PlaceView place, SpeedView speed, LooksView looks) {
        return SUserInfo.Place.builder()
                .x(place.x())
                .y(place.y())
                .z(place.z())
                .vehicleId(orNone(place.vehicle()))
                .waterOrFlight(waterOrFlight(speed, looks))
                .running(speed.running())
                .build();
    }

    static int waterOrFlight(SpeedView speed, LooksView looks) {
        if (speed.inWater()) {
            return IN_WATER;
        }
        // A rider flies by its mount.
        return (speed.flying() && (looks.mountType() == MountType.NONE)) ? FLYING : NONE;
    }

    private static SUserInfo.Speeds speeds(SpeedView speed) {
        final int run = (int) Math.round(speed.run());
        final int walk = (int) Math.round(speed.walk());
        final boolean flying = speed.flying();
        return SUserInfo.Speeds.builder()
                .run(run)
                .walk(walk)
                .swimRun((int) Math.round(speed.swimRun()))
                .swimWalk((int) Math.round(speed.swimWalk()))
                .flyRun(flying ? run : NONE)
                .flyWalk(flying ? walk : NONE)
                .movementMultiplier(speed.movementMultiplier())
                .attackMultiplier(speed.attackMultiplier())
                .build();
    }

    private static String title(OwnStateShown event) {
        // A game master would not notice otherwise that nobody sees it.
        return (event.invisible() && event.identity().gameMaster())
                ? "[Invisible]"
                : event.looks().title();
    }

    private static SUserInfo.Clan clan(OwnStateShown event) {
        final ClanView clan = event.clan();
        return SUserInfo.Clan.builder()
                .title(title(event))
                .pledgeType(clan.pledgeType())
                .clanId(orNone(clan.clanId()))
                .largeCrestId(orNone(clan.largeCrestId()))
                .crestId(orNone(clan.crestId()))
                .privileges(event.progress().clanPrivileges())
                .leader(clan.leader())
                .allianceId(orNone(clan.allianceId()))
                .allianceCrestId(orNone(clan.allianceCrestId()))
                .build();
    }

    private static SUserInfo.Social social(OwnStateShown event) {
        final StandingView standing = event.standing();
        return SUserInfo.Social.builder()
                .pvpFlag(standing.pvpFlag())
                .reputation(-standing.karma())
                .noblesse(standing.noblesse())
                .hero(standing.hero())
                .socialClass(event.clan().pledgeClass())
                .pkKills(event.progress().pkKills())
                .pvpKills(event.progress().pvpKills())
                .recommendationsLeft(event.progress().recommendationsLeft())
                .recommendations(standing.recommendations())
                .build();
    }

    private static SExUserInfoEquipSlot equipment(OwnStateShown event) {
        final EquipmentView equipment = event.equipment();
        return new SExUserInfoEquipSlot(
                event.handle(),
                P557Paperdoll.SLOTS.stream().map(slot -> slot(equipment, slot)).toList());
    }

    private static SExUserInfoEquipSlot.Slot slot(EquipmentView equipment, P557Paperdoll.Slot slot) {
        final SExUserInfoEquipSlot.Slot.SlotBuilder shown =
                SExUserInfoEquipSlot.Slot.builder().slot(slot.client());
        if (equipment.isWorn(slot.worn())) {
            final int augmentation = orNone(equipment.augmentation(slot.worn()));
            shown.itemObjectId(equipment.itemHandle(slot.worn()))
                    .itemId(equipment.itemId(slot.worn()))
                    // High Five packs both options of a life stone into one id.
                    .augmentationOption1(augmentation & 0xFFFF)
                    .augmentationOption2(augmentation >>> 16);
        }
        return shown.build();
    }

    private static int orNone(Integer value) {
        return (value == null) ? NONE : value;
    }
}
