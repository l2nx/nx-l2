/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.village_master.ClassTransfer;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.subclass.ClassTransfers;
import java.util.List;
import lombok.RequiredArgsConstructor;

/** The first and the second class transfer at the masters of the guilds. Who teaches what stands in {@link TransferTable}. */
@RequiredArgsConstructor
public final class ClassTransfer implements Script {
    private static final int COUPONS = 15;

    private final Items items;
    private final Quests quests;

    @Override
    public void register(ScriptRegistration on) {
        for (Masters masters : TransferTable.ALL) {
            for (int npcId : masters.npcIds()) {
                register(on, masters, npcId);
            }
        }
    }

    private void register(ScriptRegistration on, Masters masters, int npcId) {
        masters.pages(npcId).forEach(on::requirePage);
        final NpcHooks master = on.npc(npcId)
                .talk(talk -> talk.open(masters.greet(npcId, talk.player().getPlayerClass())))
                .pages(masters.linkedPages(npcId));
        for (Transfer transfer : masters.transfers()) {
            master.link(Integer.toString(transfer.to().getId()), click -> ask(click, masters, transfer));
        }
    }

    private void ask(Click click, Masters masters, Transfer transfer) {
        final Player player = click.player();
        final PlayerClass played = player.getPlayerClass();
        final int npcId = click.npc().getId();
        if (played != transfer.from()) {
            click.open(masters.refuse(npcId, played));
            return;
        }

        final boolean proven = isProven(player, transfer.proof());
        if (player.getLevel() < transfer.rank().getLevel()) {
            click.open(masters.page(npcId, proven ? transfer.tooLow() : transfer.tooLowWithoutProof()));
        } else if (!proven) {
            click.open(masters.page(npcId, transfer.withoutProof()));
        } else if (items.exchange(
                        player,
                        broughtBy(player, transfer.proof()),
                        List.of(Items.item(transfer.rank().getCoupon(), COUPONS)))
                .isDone()) {
            ClassTransfers.transfer(player, transfer.to().getId());
            click.open(masters.page(npcId, transfer.done()));
        }
    }

    private boolean isProven(Player player, Proof proof) {
        return proof.quest() == null
                ? proof.itemIds().stream().allMatch(itemId -> items.has(player, itemId))
                : quests.of(player, proof.quest()).isCompleted();
    }

    /** All of them, however many. Who has done the quest of a Kamael may have lost its item. */
    private List<ItemHolder> broughtBy(Player player, Proof proof) {
        return proof.itemIds().stream()
                .filter(itemId -> items.has(player, itemId))
                .map(itemId -> Items.item(itemId, items.count(player, itemId)))
                .toList();
    }
}
