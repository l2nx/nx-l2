/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.character.CreateFailure;
import app.l2nx.protocol.game.p557.wire.SCharacterCreateFail;

final class CreateFailures {
    private CreateFailures() {}

    static int reason(CreateFailure failure) {
        return switch (failure) {
            case CREATION_FAILED -> SCharacterCreateFail.CREATION_FAILED;
            case TOO_MANY_CHARACTERS -> SCharacterCreateFail.TOO_MANY_CHARACTERS;
            case NAME_ALREADY_EXISTS -> SCharacterCreateFail.NAME_ALREADY_EXISTS;
            case NAME_TOO_LONG -> SCharacterCreateFail.NAME_TOO_LONG;
            case INCORRECT_NAME -> SCharacterCreateFail.INCORRECT_NAME;
        };
    }
}
