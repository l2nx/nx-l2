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
package app.l2nx.highfive.scripts.quests.baitchest;

import lombok.Builder;

/**
 * What makes one quest for a chest caught with a bait differ from the others: the course is the same,
 * {@link BaitChestCourse}.
 *
 * @param baitQuest the quest for the bait, which has to be completed first
 * @param delivery what is found in the chest and carried to the receiver
 * @param openLink the link by which the fisher takes the chest
 * @param noChestPage the talk with the fisher while the chest is not caught
 */
@Builder(toBuilder = true)
public record BaitChest(
        int questId,
        int fisher,
        int receiver,
        Class<?> baitQuest,
        int minLevel,
        int chest,
        int delivery,
        int reward,
        String refusalPage,
        String offerPage,
        String acceptPage,
        String chestPage,
        String noChestPage,
        String openLink,
        String openedPage,
        String deliveringPage,
        String receiverPage,
        String deliverLink,
        String deliveredPage) {}
