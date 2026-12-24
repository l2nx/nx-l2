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
package app.l2nx.highfive.scripts.quests.Q00191_VainConclusion;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00188_SealRemoval.Q00188_SealRemoval;
import app.l2nx.highfive.scripts.quests.Q00189_ContractCompletion.CrumaReport;
import app.l2nx.highfive.scripts.quests.Q00189_ContractCompletion.CrumaReport.Report;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Vain Conclusion (191)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00191_VainConclusion implements Script {
    private static final Report REPORT = Report.builder()
            .questId(191)
            .previous(Q00188_SealRemoval.class)
            .client(30970) // Locksmith Dorothy
            .findings(10371) // Repaired Metallograph
            .adena(117327)
            .offerPage("30970-01.htm")
            .lowLevelPage("30970-02.htm")
            .pagesBeforeYes(List.of("30970-03.htm"))
            .acceptedPage("30970-04.htm")
            .waitingPage("30970-05.html")
            .build();

    private final CrumaReport report;

    @Override
    public void register(ScriptRegistration on) {
        report.register(on, REPORT);
    }
}
