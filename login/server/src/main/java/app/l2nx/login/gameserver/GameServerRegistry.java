/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.login.gameserver;

import app.l2nx.login.config.LoginProperties;
import app.l2nx.login.gameserver.model.GameServerInfo;
import app.l2nx.login.gameserver.model.Registration;
import java.util.Arrays;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class GameServerRegistry {
    private final GameServerTable gameServerTable;
    private final GameServerRepository repository;
    private final LoginProperties properties;

    /**
     * A known hex id gets its server back whatever id it asks for; an unknown one takes the desired id, or the lowest
     * free id when alternatives are accepted, also when another server wins the desired id mid-registration.
     * Serialized: two registrations of one new hex id must not both miss it and take two ids.
     */
    public synchronized Registration register(int desiredId, byte[] hexId, boolean acceptAlternativeId) {
        for (GameServerInfo known : gameServerTable.getRegisteredGameServers().values()) {
            if (Arrays.equals(known.getHexId(), hexId)) {
                return new Registration.Accepted(known);
            }
        }
        final GameServerInfo registered = gameServerTable.getRegisteredGameServerById(desiredId);
        final boolean acceptNew = properties.gameServer().acceptNew();
        final GameServerInfo info = new GameServerInfo(desiredId, hexId);
        if (registered == null) {
            if (!acceptNew) {
                return refused(
                        Registration.Reason.NOT_ACCEPTED,
                        "server id " + desiredId + " is not registered and new game servers are not accepted");
            }
            if (gameServerTable.register(desiredId, info)) {
                return stored(info);
            }
            if (!acceptAlternativeId) {
                return refused(
                        Registration.Reason.ID_TAKEN, "server id " + desiredId + " was taken during the registration");
            }
        } else if (!acceptNew || !acceptAlternativeId) {
            return refused(
                    Registration.Reason.HEX_ID_MISMATCH,
                    "the hex id does not match server id " + desiredId + " and no other id may be given");
        }
        if (!gameServerTable.registerWithFirstAvailableId(info)) {
            return refused(Registration.Reason.NO_FREE_ID, "no free server id is left");
        }
        return stored(info);
    }

    /** Stores the chronicle a game server registered with: the server list shows the server before it next connects. */
    public void storeChronicle(int id, String chronicle) {
        try {
            repository.updateChronicle(id, chronicle);
        } catch (DataAccessException e) {
            log.error("Error while saving the chronicle of game server {}!", id, e);
        }
    }

    /** A failed insert keeps the server for this run: it registers again under the same hex id after a restart. */
    private Registration stored(GameServerInfo info) {
        try {
            repository.create(info.getId(), info.getHexId());
        } catch (DataAccessException e) {
            log.error("Error while saving game server {}!", info.getId(), e);
        }
        return new Registration.Accepted(info);
    }

    private static Registration refused(Registration.Reason reason, String detail) {
        return Registration.Refused.builder().reason(reason).detail(detail).build();
    }
}
