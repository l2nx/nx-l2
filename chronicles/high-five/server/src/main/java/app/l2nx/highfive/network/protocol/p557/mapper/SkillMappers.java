/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.clan.view.ClanSkillsShown;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.enchant.view.SkillEnchantPriceShown;
import app.l2nx.highfive.enchant.view.SkillEnchantRoutesShown;
import app.l2nx.highfive.enchant.view.SkillEnchanted;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p557.P557SkillLevel;
import app.l2nx.highfive.network.protocol.p557.P557SkillTrees;
import app.l2nx.highfive.skill.CastPoint;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.view.AbnormalsShown;
import app.l2nx.highfive.skill.view.CastCancelled;
import app.l2nx.highfive.skill.view.CastLaunched;
import app.l2nx.highfive.skill.view.CastPaid;
import app.l2nx.highfive.skill.view.CastStarted;
import app.l2nx.highfive.skill.view.CooldownsShown;
import app.l2nx.highfive.skill.view.HealingPotionShown;
import app.l2nx.highfive.skill.view.HpRecoveryShown;
import app.l2nx.highfive.skill.view.ParticipantAbnormalsShown;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.skill.view.SkillLearned;
import app.l2nx.highfive.skill.view.SkillToLearnShown;
import app.l2nx.highfive.skill.view.SkillsInspected;
import app.l2nx.highfive.skill.view.SkillsShown;
import app.l2nx.highfive.skill.view.SkillsShown.ShownSkill;
import app.l2nx.highfive.skill.view.SkillsToLearnShown;
import app.l2nx.highfive.skill.view.SkillsToLearnShown.Offer;
import app.l2nx.highfive.skill.view.SoulTaken;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.protocol.game.p557.serverpackets.SMagicSkillCanceled;
import app.l2nx.protocol.game.p557.serverpackets.SMagicSkillLaunched;
import app.l2nx.protocol.game.p557.serverpackets.SMagicSkillUse;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate.Attribute;
import app.l2nx.protocol.game.p557.wire.SAbnormalStatusUpdate;
import app.l2nx.protocol.game.p557.wire.SAcquireSkillDone;
import app.l2nx.protocol.game.p557.wire.SAcquireSkillInfo;
import app.l2nx.protocol.game.p557.wire.SExAcquirableSkillListByClass;
import app.l2nx.protocol.game.p557.wire.SExEnchantSkillInfo;
import app.l2nx.protocol.game.p557.wire.SExEnchantSkillInfoDetail;
import app.l2nx.protocol.game.p557.wire.SExEnchantSkillResult;
import app.l2nx.protocol.game.p557.wire.SExOlympiadSpelledInfo;
import app.l2nx.protocol.game.p557.wire.SExPledgeSkillList;
import app.l2nx.protocol.game.p557.wire.SExRegenMax;
import app.l2nx.protocol.game.p557.wire.SExSpawnEmitter;
import app.l2nx.protocol.game.p557.wire.SGmViewSkillInfo;
import app.l2nx.protocol.game.p557.wire.SShortBuffStatusUpdate;
import app.l2nx.protocol.game.p557.wire.SSkillCoolTime;
import app.l2nx.protocol.game.p557.wire.SSkillList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class SkillMappers implements P557Table {
    private static final int NO_GROUP = -1;
    private static final int ON_THE_GROUND = 0xFFFF;

    private final SkillData skills;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        SkillsInspected.class,
                        event -> new SGmViewSkillInfo(
                                event.playerName(),
                                event.skills().stream().map(this::skill).toList())),
                shared(SoulTaken.class, event -> new SExSpawnEmitter(event.npcHandle(), event.handle())),
                shared(
                        HpRecoveryShown.class,
                        event -> SExRegenMax.builder()
                                .seconds(event.seconds())
                                .interval(event.interval())
                                .power(event.power())
                                .build()),
                shared(AbnormalsShown.class, event -> new SAbnormalStatusUpdate(EffectIcons.of(event.icons(), skills))),
                shared(
                        HealingPotionShown.class,
                        event -> new SShortBuffStatusUpdate(
                                event.icon() == null ? null : EffectIcons.of(event.icon(), skills))),
                shared(
                        ParticipantAbnormalsShown.class,
                        event -> new SExOlympiadSpelledInfo(event.handle(), EffectIcons.of(event.icons(), skills))),
                shared(CastStarted.class, this::started),
                shared(CastLaunched.class, this::launched),
                shared(CastPaid.class, SkillMappers::paid),
                shared(CastCancelled.class, event -> new SMagicSkillCanceled(event.handle())),
                shared(SkillAnimationPlayed.class, this::animation),
                shared(ClanSkillsShown.class, this::clanSkills),
                shared(SkillEnchanted.class, event -> new SExEnchantSkillResult(event.succeeded())),
                shared(SkillEnchantRoutesShown.class, this::enchantRoutes),
                shared(SkillEnchantPriceShown.class, this::enchantPrice),
                shared(SkillLearned.class, _ -> new SAcquireSkillDone()),
                shared(SkillToLearnShown.class, SkillMappers::toLearn),
                shared(SkillsToLearnShown.class, SkillMappers::offers),
                shared(
                        CooldownsShown.class,
                        event -> new SSkillCoolTime(
                                event.skills().stream().map(this::cooldown).toList())),
                shared(
                                SkillsShown.class,
                                event -> new SSkillList(
                                        event.skills().stream().map(this::skill).toList()))
                        .sizeHint(1_024));
    }

    private static SAcquireSkillInfo toLearn(SkillToLearnShown event) {
        return SAcquireSkillInfo.builder()
                .skillId(event.skillId())
                .level(event.level())
                .points(event.points())
                .kind(P557SkillTrees.numberOf(event.kind()))
                .items(event.items().stream()
                        .map(item -> new SAcquireSkillInfo.Item(item.itemTemplateId(), item.count()))
                        .toList())
                .build();
    }

    /** The reference server sends them by the level they are taught from. */
    private static SExAcquirableSkillListByClass offers(SkillsToLearnShown event) {
        return new SExAcquirableSkillListByClass(
                P557SkillTrees.numberOf(event.kind()),
                event.kind() == SkillTreeKind.SUBPLEDGE,
                event.offers().stream()
                        .sorted(Comparator.comparingInt(Offer::characterLevel))
                        .map(offer -> SExAcquirableSkillListByClass.Offer.builder()
                                .skillId(offer.skillId())
                                .level(offer.level())
                                .characterLevel(offer.characterLevel())
                                .points(offer.points())
                                .condition(offer.condition())
                                .build())
                        .toList());
    }

    private SExPledgeSkillList clanSkills(ClanSkillsShown event) {
        return new SExPledgeSkillList(
                event.skills().stream()
                        .map(skill -> clanSkill(skill.id(), skill.level()))
                        .toList(),
                event.squadSkills().stream()
                        .map(skill -> new SExPledgeSkillList.SubunitSkill(
                                skill.subunit(), clanSkill(skill.id(), skill.level())))
                        .toList());
    }

    private SExPledgeSkillList.Skill clanSkill(int id, int shownLevel) {
        final P557SkillLevel level = P557SkillLevel.of(id, shownLevel, skills);
        return new SExPledgeSkillList.Skill(id, level.level(), level.subLevel());
    }

    private SSkillList.Entry skill(ShownSkill skill) {
        final P557SkillLevel level = P557SkillLevel.of(skill.id(), skill.level(), skills);
        return SSkillList.Entry.builder()
                .id(skill.id())
                .level(level.level())
                .subLevel(level.subLevel())
                .passive(skill.passive())
                .disabled(skill.disabled())
                .enchantable(skill.enchantable())
                .build();
    }

    private SSkillCoolTime.Entry cooldown(CooldownsShown.Entry skill) {
        return SSkillCoolTime.Entry.builder()
                .id(skill.skillId())
                .level(P557SkillLevel.of(skill.skillId(), skill.skillLevel(), skills)
                        .level())
                .wholeSeconds((int) skill.whole().toSeconds())
                // As for High Five: zero would show the skill as ready.
                .leftSeconds((int) Math.max(1, skill.left().toSeconds()))
                .build();
    }

    private Object started(CastStarted event) {
        final CastPoint point = event.point();
        return SMagicSkillUse.builder()
                .objectId(event.handle())
                .targetId(event.targetHandle())
                .skillId(event.skillId())
                .skillLevel(P557SkillLevel.of(event.skillId(), event.skillLevel(), skills)
                        .level())
                .hitTime((int) event.time().toMillis())
                .reuseGroup(NO_GROUP)
                .reuseDelay((int) event.cooldown().toMillis())
                .position(point(event.place()))
                .groundTarget(point == null ? 0 : ON_THE_GROUND)
                .groundPoint(point == null ? null : new SMagicSkillUse.Point(point.x(), point.y(), point.z()))
                .targetPosition(point(event.targetPlace()))
                .build();
    }

    private Object launched(CastLaunched event) {
        return SMagicSkillLaunched.builder()
                .objectId(event.handle())
                .skillId(event.skillId())
                .skillLevel(P557SkillLevel.of(event.skillId(), event.skillLevel(), skills)
                        .packed())
                .targetIds(event.targetHandles())
                .build();
    }

    private Object animation(SkillAnimationPlayed event) {
        return SMagicSkillUse.builder()
                .objectId(event.handle())
                .targetId(event.targetHandle())
                .skillId(event.skillId())
                .skillLevel(P557SkillLevel.of(event.skillId(), event.skillLevel(), skills)
                        .level())
                .hitTime((int) event.time().toMillis())
                .reuseGroup(NO_GROUP)
                .position(point(event.place()))
                .targetPosition(point(event.targetPlace()))
                .build();
    }

    private static SMagicSkillUse.Point point(PlaceView place) {
        return new SMagicSkillUse.Point(place.x(), place.y(), place.z());
    }

    private static SStatusUpdate paid(CastPaid event) {
        final List<Attribute> left = new ArrayList<>(2);
        if (event.mp() != null) {
            left.add(new Attribute(SStatusUpdate.CUR_MP, event.mp()));
        }
        if (event.hp() != null) {
            left.add(new Attribute(SStatusUpdate.CUR_HP, event.hp()));
        }
        return SStatusUpdate.builder().objectId(event.handle()).attributes(left).build();
    }

    private SExEnchantSkillInfo enchantRoutes(SkillEnchantRoutesShown event) {
        return SExEnchantSkillInfo.builder()
                .skillId(event.skillId())
                .level(level(event.skillId(), event.level()))
                .last(event.last())
                .steps(event.steps().stream()
                        .map(step -> level(event.skillId(), step))
                        .toList())
                .build();
    }

    private SExEnchantSkillInfoDetail enchantPrice(SkillEnchantPriceShown event) {
        return SExEnchantSkillInfoDetail.builder()
                .kind(event.kind().ordinal())
                .skillId(event.skillId())
                .level(level(event.skillId(), event.level()))
                .sp(event.sp())
                .chance(event.chance())
                .adena(event.adena())
                .bookTemplateId(event.bookTemplateId())
                .books(event.books())
                .build();
    }

    private SExEnchantSkillInfo.Level level(int skillId, int level) {
        // The step before the first one: the route is named, and the skill is plain.
        if ((level > 0) && (level % 100 == 0)) {
            return new SExEnchantSkillInfo.Level(skills.getMaxLevel(skillId), level * 10);
        }
        final P557SkillLevel shown = P557SkillLevel.of(skillId, level, skills);
        return new SExEnchantSkillInfo.Level(shown.level(), shown.subLevel());
    }
}
