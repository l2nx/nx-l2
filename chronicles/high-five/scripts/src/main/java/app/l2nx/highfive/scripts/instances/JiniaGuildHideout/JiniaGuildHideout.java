/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.instances.JiniaGuildHideout;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10284_AcquisitionOfDivineSword.Q10284_AcquisitionOfDivineSword;
import app.l2nx.highfive.scripts.quests.Q10285_MeetingSirra.Q10285_MeetingSirra;
import app.l2nx.highfive.scripts.quests.Q10286_ReunionWithSirra.Q10286_ReunionWithSirra;
import app.l2nx.highfive.scripts.quests.Q10287_StoryOfThoseLeft.Q10287_StoryOfThoseLeft;
import java.util.List;
import java.util.stream.IntStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/** @author Adry_85 */
@RequiredArgsConstructor
public final class JiniaGuildHideout implements Script {
    private static final int RAFFORTY = 32020;
    private static final Location START = new Location(-23530, -8963, -5413);

    private static final int GO_TO_THE_HIDEOUT = 1;
    private static final int IN_THE_HIDEOUT = 2;

    private static final List<Hideout> HIDEOUTS = List.of(
            Hideout.builder()
                    .link("1")
                    .quest(Q10284_AcquisitionOfDivineSword.class)
                    .lastStep(2)
                    .template(140)
                    .build(),
            Hideout.builder()
                    .link("2")
                    .quest(Q10285_MeetingSirra.class)
                    .lastStep(6)
                    .template(141)
                    .build(),
            Hideout.builder()
                    .link("3")
                    .quest(Q10286_ReunionWithSirra.class)
                    .lastStep(4)
                    .template(145)
                    .build(),
            Hideout.builder()
                    .link("4")
                    .quest(Q10287_StoryOfThoseLeft.class)
                    .lastStep(4)
                    .template(146)
                    .build());

    private final Reflections reflections;
    private final Quests quests;

    /** @param lastStep of the quest before the talk with Jinia is over */
    @Builder(toBuilder = true)
    private record Hideout(String link, Class<? extends Script> quest, int lastStep, int template) {
        private boolean isOpenAt(QuestProgress progress) {
            return progress.isAtStep(
                    GO_TO_THE_HIDEOUT,
                    IntStream.rangeClosed(IN_THE_HIDEOUT, lastStep).toArray());
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final NpcHooks rafforty = on.npc(RAFFORTY);
        for (Hideout hideout : HIDEOUTS) {
            final ReflectionScope<Object> hall = reflections.of(hideout.template(), Object.class, Object::new);
            rafforty.link(hideout.link(), click -> enter(click.player(), hideout, hall));
        }
    }

    private void enter(Player player, Hideout hideout, ReflectionScope<Object> hall) {
        final QuestProgress progress = quests.of(player, hideout.quest());
        if (!hideout.isOpenAt(progress)) {
            return;
        }

        hall.enter(player, START);
        if (progress.isAtStep(GO_TO_THE_HIDEOUT)) {
            progress.advanceTo(IN_THE_HIDEOUT);
        }
    }
}
