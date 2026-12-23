/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Getter;

/** What a player does by the action window. The numbers are those of the datapack, which allows and forbids actions by them. */
public enum CharacterAction {
    SIT_OR_STAND(0),
    WALK_OR_RUN(1),
    SELL(10),
    BUY(28),
    DWARVEN_WORKSHOP(37),
    COMMON_WORKSHOP(51),
    SELL_AS_A_WHOLE(61),
    REPORT_BOT(65),
    GREETING(12, 2),
    VICTORY(13, 3),
    ADVANCE(14, 4),
    YES(24, 6),
    NO(25, 5),
    BOW(26, 7),
    UNAWARE(29, 8),
    WAITING(30, 9),
    LAUGH(31, 10),
    APPLAUD(33, 11),
    DANCE(34, 12),
    SORROW(35, 13),
    CHARM(62, 14),
    SHYNESS(66, 15),
    EXCHANGE_BOWS(71, 16),
    HIGH_FIVE(72, 17),
    COUPLE_DANCE(73, 18);

    private static final Map<Integer, CharacterAction> BY_NUMBER = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(CharacterAction::getNumber, Function.identity()));

    @Getter
    private final int number;

    /** What the body does, {@code null} for an action that is no gesture. */
    @Getter
    private final Integer gesture;

    CharacterAction(int number) {
        this(number, null);
    }

    CharacterAction(int number, Integer gesture) {
        this.number = number;
        this.gesture = gesture;
    }

    /** @return {@code null} for one that is not here: an order to a summon, a workshop, an airship */
    public static CharacterAction byNumber(int number) {
        return BY_NUMBER.get(number);
    }
}
