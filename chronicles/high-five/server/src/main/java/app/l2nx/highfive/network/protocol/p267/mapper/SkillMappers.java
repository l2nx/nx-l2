/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.clan.view.ClanSkillsShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AbnormalStatusUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AcquireSkillDone;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AcquireSkillInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AcquireSkillList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExOlympiadSpelledInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExRegenMax;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExSpawnEmitter;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GMViewSkillInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MagicSkillCanceled;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MagicSkillLaunched;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeSkillList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShortBuffStatusUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SkillCoolTime;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SkillList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.skill.CastPoint;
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
import app.l2nx.highfive.skill.view.SkillsToLearnShown;
import app.l2nx.highfive.skill.view.SoulTaken;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.protocol.game.p267.serverpackets.SMagicSkillUse;
import app.l2nx.protocol.game.p267.serverpackets.SMagicSkillUse.GroundLocation;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate.Attribute;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class SkillMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(SkillsInspected.class, GMViewSkillInfo::new),
                shared(SoulTaken.class, ExSpawnEmitter::new),
                shared(HpRecoveryShown.class, ExRegenMax::new),
                shared(CooldownsShown.class, SkillCoolTime::new),
                shared(AbnormalsShown.class, AbnormalStatusUpdate::new),
                shared(HealingPotionShown.class, ShortBuffStatusUpdate::new),
                shared(ParticipantAbnormalsShown.class, ExOlympiadSpelledInfo::new),
                shared(CastStarted.class, SkillMappers::started),
                shared(CastLaunched.class, MagicSkillLaunched::new),
                shared(CastPaid.class, SkillMappers::paid),
                shared(CastCancelled.class, MagicSkillCanceled::new),
                shared(SkillAnimationPlayed.class, SkillMappers::animation),
                shared(ClanSkillsShown.class, PledgeSkillList::new),
                shared(SkillLearned.class, _ -> new AcquireSkillDone()),
                shared(SkillToLearnShown.class, AcquireSkillInfo::new),
                shared(SkillsShown.class, SkillList::new),
                shared(SkillsToLearnShown.class, AcquireSkillList::new));
    }

    private static SMagicSkillUse started(CastStarted event) {
        final CastPoint point = event.point();
        return skillUse(event.place(), event.targetPlace())
                .objectId(event.handle())
                .targetObjectId(event.targetHandle())
                .skillId(event.skillId())
                .skillLevel(event.skillLevel())
                .hitTime((int) event.time().toMillis())
                .reuseDelay((int) event.cooldown().toMillis())
                .groundLocations(
                        point == null ? List.of() : List.of(new GroundLocation(point.x(), point.y(), point.z())))
                .build();
    }

    private static SMagicSkillUse animation(SkillAnimationPlayed event) {
        return skillUse(event.place(), event.targetPlace())
                .objectId(event.handle())
                .targetObjectId(event.targetHandle())
                .skillId(event.skillId())
                .skillLevel(event.skillLevel())
                .hitTime((int) event.time().toMillis())
                .groundLocations(List.of())
                .build();
    }

    private static SMagicSkillUse.SMagicSkillUseBuilder skillUse(PlaceView place, PlaceView target) {
        return SMagicSkillUse.builder()
                .x(place.x())
                .y(place.y())
                .z(place.z())
                .targetX(target.x())
                .targetY(target.y())
                .targetZ(target.z());
    }

    private static SStatusUpdate paid(CastPaid event) {
        final List<Attribute> left = new ArrayList<>(2);
        if (event.mp() != null) {
            left.add(Attribute.builder()
                    .id(StatusUpdate.CUR_MP)
                    .value(event.mp())
                    .build());
        }
        if (event.hp() != null) {
            left.add(Attribute.builder()
                    .id(StatusUpdate.CUR_HP)
                    .value(event.hp())
                    .build());
        }
        return SStatusUpdate.builder().objectId(event.handle()).attributes(left).build();
    }
}
