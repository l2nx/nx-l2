/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00189_ContractCompletion;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00186_ContractExecution.Q00186_ContractExecution;
import app.l2nx.highfive.scripts.quests.Q00189_ContractCompletion.CrumaReport.Report;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Contract Completion (189)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00189_ContractCompletion implements Script {
    private static final Report REPORT = Report.builder()
            .questId(189)
            .previous(Q00186_ContractExecution.class)
            .client(31437) // Blueprint Seller Luka
            .findings(10370) // Scroll of Decoding
            .adena(121527)
            .offerPage("31437-01.htm")
            .lowLevelPage("31437-02.htm")
            .pagesBeforeYes(List.of())
            .acceptedPage("31437-03.htm")
            .waitingPage("31437-04.html")
            .build();

    private final CrumaReport report;

    @Override
    public void register(ScriptRegistration on) {
        report.register(on, REPORT);
    }
}
