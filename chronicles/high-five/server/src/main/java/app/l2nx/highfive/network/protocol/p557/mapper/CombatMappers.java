/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.view.AttackSpeedShown;
import app.l2nx.highfive.combat.view.AttackStanceChanged;
import app.l2nx.highfive.combat.view.AttackStarted;
import app.l2nx.highfive.combat.view.DeathShown;
import app.l2nx.highfive.combat.view.Revived;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.serverpackets.SAttack;
import app.l2nx.protocol.game.p557.serverpackets.SDie;
import app.l2nx.protocol.game.p557.serverpackets.SRevive;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate.Attribute;
import app.l2nx.protocol.game.p557.wire.SAutoAttackStart;
import app.l2nx.protocol.game.p557.wire.SAutoAttackStop;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class CombatMappers implements P557Table {
    /** Of High Five, as are the numbers of HP and MP; no real client has confirmed these two. */
    private static final int ATTACK_SPEED = 18;

    private static final int CAST_SPEED = 24;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(AttackSpeedShown.class, CombatMappers::attackSpeed),
                shared(AttackStarted.class, CombatMappers::attack),
                shared(
                        AttackStanceChanged.class,
                        event -> event.fighting()
                                ? new SAutoAttackStart(event.handle())
                                : new SAutoAttackStop(event.handle())),
                shared(
                        DeathShown.class,
                        event -> SDie.builder()
                                .objectId(event.handle())
                                .restartPoints(event.restartPoints().stream()
                                        .mapToLong(CombatMappers::flagOf)
                                        .sum())
                                .sweepable(event.sweepable())
                                .build()),
                shared(Revived.class, event -> new SRevive(event.handle())));
    }

    private static SAttack attack(AttackStarted event) {
        return SAttack.builder()
                .attackerId(event.handle())
                .hits(hits(event.blows()))
                .x(event.place().x())
                .y(event.place().y())
                .z(event.place().z())
                .targetX(event.targetPlace().x())
                .targetY(event.targetPlace().y())
                .targetZ(event.targetPlace().z())
                .build();
    }

    // Every swing in the world comes through here, so no stream for the few blows it has.
    private static List<SAttack.Hit> hits(List<AttackStarted.Blow> blows) {
        final List<SAttack.Hit> hits = new ArrayList<>(blows.size());
        for (AttackStarted.Blow blow : blows) {
            hits.add(hit(blow));
        }
        return hits;
    }

    private static SAttack.Hit hit(AttackStarted.Blow blow) {
        return SAttack.Hit.builder()
                .targetId(blow.targetHandle())
                .damage(blow.damage())
                .flags((blow.shotGrade() == null ? 0 : SAttack.Hit.SHOT_USED)
                        | (blow.critical() ? SAttack.Hit.CRITICAL : 0)
                        | (blow.blocked() ? SAttack.Hit.BLOCKED : 0)
                        | (blow.missed() ? SAttack.Hit.MISSED : 0))
                .grade(blow.shotGrade() == null ? 0 : blow.shotGrade())
                .build();
    }

    private static long flagOf(RestartPoint point) {
        return switch (point) {
            case TOWN -> SDie.TOWN;
            case CLAN_HALL -> SDie.CLAN_HALL;
            case CASTLE -> SDie.CASTLE;
            case FORTRESS -> SDie.FORTRESS;
            case SIEGE_HQ -> SDie.SIEGE_HQ;
            case IN_PLACE -> SDie.IN_PLACE;
        };
    }

    private static SStatusUpdate attackSpeed(AttackSpeedShown event) {
        return SStatusUpdate.builder()
                .objectId(event.handle())
                .attributes(List.of(
                        new Attribute(ATTACK_SPEED, event.attackSpeed()), new Attribute(CAST_SPEED, event.castSpeed())))
                .build();
    }
}
