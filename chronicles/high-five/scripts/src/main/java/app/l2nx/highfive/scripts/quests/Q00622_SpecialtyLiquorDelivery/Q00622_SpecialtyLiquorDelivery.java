/*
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
package app.l2nx.highfive.scripts.quests.Q00622_SpecialtyLiquorDelivery;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.hotsprings.HotSpringCourse;
import app.l2nx.highfive.scripts.quests.hotsprings.HotSpringRound;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Specialty Liquor Delivery (622)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00622_SpecialtyLiquorDelivery implements Script {
    // NPCs
    private static final int BOELIN = 31547;
    private static final int KUBER = 31546;
    private static final int CROCUS = 31545;
    private static final int NAFF = 31544;
    private static final int PULIN = 31543;
    private static final int LIETTA = 31267;

    // Items
    private static final int SPECIAL_DRINK = 7197;
    private static final int SPECIAL_DRINK_PRICE = 7198;

    private static final HotSpringRound ROUND = HotSpringRound.builder()
            .questId(622)
            .carriers(List.of(BOELIN, KUBER, CROCUS, NAFF, PULIN))
            .goods(SPECIAL_DRINK)
            .price(SPECIAL_DRINK_PRICE)
            .payer(LIETTA)
            .build();

    private final HotSpringCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, ROUND);
    }
}
