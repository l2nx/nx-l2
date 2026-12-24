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
package app.l2nx.highfive.vitality.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.vitality.Recommendations;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class RecommendHandlerTest {
    private static final int TARGET = 7;

    private final Player player = named("Alice");
    private final Player target = named("Bob");
    private MockedStatic<Recommendations> recommendations;

    @BeforeEach
    void setUp() {
        when(target.getObjectId()).thenReturn(TARGET);
        when(player.getTarget()).thenReturn(target);
        recommendations = mockStatic(Recommendations.class);
        recommendations.when(() -> Recommendations.leftToGive(player)).thenReturn(3);
    }

    @AfterEach
    void tearDown() {
        recommendations.close();
    }

    @Test
    void handle_shouldRecommendTheSelectedPlayer_andTellBoth() {
        recommend(TARGET);

        recommendations.verify(() -> Recommendations.recommend(player, target));
        verify(player)
                .tell(MessageShown.builder(MessageKey.YOU_HAVE_RECOMMENDED_C1_YOU_HAVE_S2_RECOMMENDATIONS_LEFT)
                        .player("Bob")
                        .number(3)
                        .build());
        verify(target)
                .tell(MessageShown.builder(MessageKey.YOU_HAVE_BEEN_RECOMMENDED_BY_C1)
                        .player("Alice")
                        .build());
        verify(target).broadcastUserInfo();
    }

    @Test
    void handle_shouldDoNothing_whenThePlayerHasSelectedSomebodyElseSince() {
        recommend(TARGET + 1);

        recommendations.verify(() -> Recommendations.recommend(any(), any()), never());
    }

    @Test
    void handle_shouldRefuse_withoutATarget() {
        when(player.getTarget()).thenReturn(null);

        verifyRefused(MessageKey.SELECT_TARGET);
    }

    @Test
    void handle_shouldRefuse_whatIsNoPlayer() {
        when(player.getTarget()).thenReturn(mock(WorldObject.class));

        verifyRefused(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
    }

    @Test
    void handle_shouldRefuseThePlayerItself() {
        when(player.getTarget()).thenReturn(player);

        verifyRefused(MessageKey.YOU_CANNOT_RECOMMEND_YOURSELF);
    }

    @Test
    void handle_shouldRefuse_whenThereIsNoneLeftToGive() {
        recommendations.when(() -> Recommendations.leftToGive(player)).thenReturn(0);

        verifyRefused(MessageKey.YOU_ARE_OUT_OF_RECOMMENDATIONS_TRY_AGAIN_LATER);
    }

    @Test
    void handle_shouldRefuse_whenTheTargetCanTakeNoMore() {
        recommendations.when(() -> Recommendations.receivedBy(target)).thenReturn(Recommendations.MAX_RECEIVED);

        verifyRefused(MessageKey.YOUR_SELECTED_TARGET_CAN_NO_LONGER_RECEIVE_A_RECOMMENDATION);
    }

    private void verifyRefused(MessageKey reason) {
        recommend(TARGET);

        verify(player).tell(reason);
        recommendations.verify(() -> Recommendations.recommend(any(), any()), never());
    }

    private void recommend(int handle) {
        new RecommendHandler().handle(player, new Recommend(handle));
    }

    private static Player named(String name) {
        final Player player = mock(Player.class);
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(player.getAppearance()).thenReturn(appearance);
        when(appearance.getVisibleName()).thenReturn(name);
        return player;
    }
}
