/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.character.CoupleAnswer;

/** The same numbers in both clients. */
public final class CoupleAnswers {
    private CoupleAnswers() {}

    public static CoupleAnswer of(int number) {
        return switch (number) {
            case 1 -> CoupleAnswer.ACCEPTED;
            case -1 -> CoupleAnswer.REFUSES_ALL;
            default -> CoupleAnswer.DECLINED;
        };
    }
}
