/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.view.AttackSpeedShown;
import app.l2nx.highfive.combat.view.AttackStanceChanged;
import app.l2nx.highfive.combat.view.AttackStarted;
import app.l2nx.highfive.combat.view.DeathShown;
import app.l2nx.highfive.combat.view.Revived;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.wire.SAutoAttackStart;
import app.l2nx.highfive.network.protocol.p267.wire.SAutoAttackStop;
import app.l2nx.protocol.game.p267.serverpackets.SAttack;
import app.l2nx.protocol.game.p267.serverpackets.SDie;
import app.l2nx.protocol.game.p267.serverpackets.SRevive;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate.Attribute;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class CombatMappers implements P267Table {
    private static final int SHOT_USED = 0x10;
    private static final int CRITICAL = 0x20;
    private static final int BLOCKED = 0x40;
    private static final int MISSED = 0x80;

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
                                .canTeleport(event.restartPoints().contains(RestartPoint.TOWN))
                                .toClanHall(event.restartPoints().contains(RestartPoint.CLAN_HALL))
                                .toCastle(event.restartPoints().contains(RestartPoint.CASTLE))
                                .toSiegeFlag(event.restartPoints().contains(RestartPoint.SIEGE_HQ))
                                .sweepable(event.sweepable())
                                .toFixed(event.restartPoints().contains(RestartPoint.IN_PLACE))
                                .toFortress(event.restartPoints().contains(RestartPoint.FORTRESS))
                                .build()),
                shared(Revived.class, event -> new SRevive(event.handle())));
    }

    private static SAttack attack(AttackStarted event) {
        final List<AttackStarted.Blow> blows = event.blows();
        return SAttack.builder()
                .attackerObjectId(event.handle())
                .hit(hit(blows.getFirst()))
                .extraHits(blows.size() == 1 ? List.of() : furtherHits(blows))
                .x(event.place().x())
                .y(event.place().y())
                .z(event.place().z())
                .targetX(event.targetPlace().x())
                .targetY(event.targetPlace().y())
                .targetZ(event.targetPlace().z())
                .build();
    }

    // Every swing in the world comes through here, so no stream for the few blows it has.
    private static List<SAttack.Hit> furtherHits(List<AttackStarted.Blow> blows) {
        final List<SAttack.Hit> hits = new ArrayList<>(blows.size() - 1);
        for (int i = 1; i < blows.size(); i++) {
            hits.add(hit(blows.get(i)));
        }
        return hits;
    }

    // The grade of the shot shares the byte with the flags.
    private static SAttack.Hit hit(AttackStarted.Blow blow) {
        return SAttack.Hit.builder()
                .targetObjectId(blow.targetHandle())
                .damage(blow.damage())
                .flags((blow.shotGrade() == null ? 0 : SHOT_USED | blow.shotGrade())
                        | (blow.critical() ? CRITICAL : 0)
                        | (blow.blocked() ? BLOCKED : 0)
                        | (blow.missed() ? MISSED : 0))
                .build();
    }

    private static SStatusUpdate attackSpeed(AttackSpeedShown event) {
        return SStatusUpdate.builder()
                .objectId(event.handle())
                .attributes(List.of(
                        new Attribute(SStatusUpdate.ATK_SPD, event.attackSpeed()),
                        new Attribute(SStatusUpdate.CAST_SPD, event.castSpeed())))
                .build();
    }
}
