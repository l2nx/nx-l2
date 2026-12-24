/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import java.util.Arrays;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The buttons of a passenger, by the number of the action. */
@Getter
@RequiredArgsConstructor
public enum AirshipAction {
    TAKE_HELM(67),
    LEAVE_HELM(68),
    SHOW_DESTINATIONS(69),
    /** The captain only leaves the helm by it. */
    GET_OFF(70);

    private final int number;

    /** @return {@code null} for an action of another kind */
    public static AirshipAction byNumber(int number) {
        return Arrays.stream(values())
                .filter(action -> action.number == number)
                .findFirst()
                .orElse(null);
    }
}
