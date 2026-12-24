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
package app.l2nx.highfive.scripts.quests.specialbait;

import lombok.Builder;

/**
 * What makes the quest of one fisherman differ from the others: the course is the same, {@link SpecialBaitCourse}.
 *
 * @param collectPage while ingredients are missing
 * @param returnPage when all are there; it holds the {@code handOverLink}
 * @param notEnoughPage in answer to that link, when the player does not have them after all
 */
@Builder(toBuilder = true)
public record SpecialBait(
        int questId,
        int fisherman,
        int minLevel,
        int monster,
        int ingredient,
        int lure,
        String offerPage,
        String tooLowPage,
        String acceptPage,
        String collectPage,
        String returnPage,
        String handOverLink,
        String notEnoughPage,
        String rewardPage) {}
