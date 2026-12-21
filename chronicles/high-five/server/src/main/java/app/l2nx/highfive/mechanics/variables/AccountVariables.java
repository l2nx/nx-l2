/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.mechanics.variables;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.LoadedGameAccounts;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.account.model.AccountVariable;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The variables of a loaded game account, kept in memory and shared by its loaded characters; the account's
 * write-behind saves them.
 * @author UnAfraid, Mobius
 */
@SingleWriter
public class AccountVariables extends Variables {

    public static final String HWID = "HWID";
    public static final String HWIDSLIT_VAR = "	";

    private final UUID accountId;

    /** Through {@link LoadedGameAccounts} only: one instance per account. */
    public AccountVariables(UUID accountId, Map<String, String> stored) {
        WorldPartition.assertOwner();
        this.accountId = accountId;
        stored.forEach(this::load);
    }

    public List<AccountVariable> rows() {
        WorldPartition.assertOwner();
        return allValues().entrySet().stream()
                .map(variable -> AccountVariable.builder()
                        .id(new AccountVariable.Key(accountId, variable.getKey()))
                        .content(contentOf(variable.getValue()))
                        .build())
                // An empty value has no row: the column refuses an empty string.
                .filter(variable -> variable.content() != null)
                .toList();
    }
}
