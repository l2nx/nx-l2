/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.character.view.WorldEntered;
import app.l2nx.protocol.game.p557.wire.SExEnterWorld;
import java.time.ZonedDateTime;
import java.time.zone.ZoneRules;
import org.springframework.stereotype.Component;

@Component
public final class WorldEnteredMapper implements OutboundMapper<WorldEntered> {
    @Override
    public Class<WorldEntered> eventType() {
        return WorldEntered.class;
    }

    @Override
    public Object map(WorldEntered event) {
        final ZonedDateTime time = event.serverTime();
        final ZoneRules rules = time.getZone().getRules();
        return SExEnterWorld.builder()
                .unixTime((int) time.toEpochSecond())
                .zoneOffsetSeconds(time.getOffset().getTotalSeconds())
                .daylightSeconds(
                        (int) rules.getDaylightSavings(time.toInstant()).toSeconds())
                .build();
    }
}
