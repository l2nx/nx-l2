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
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.repository.account.model.AccountHardware;
import app.l2nx.highfive.repository.account.model.AccountPrimePoints;
import app.l2nx.highfive.repository.account.model.StoredAccount;
import app.l2nx.highfive.security.ClientHardware;
import java.util.List;
import java.util.UUID;

/** What a game account keeps, shared by its loaded characters; the account's write-behind saves it. */
@SingleWriter
public class AccountState {
    private final UUID accountId;
    private long primePoints;
    private ClientHardware hardware;

    /** Through {@link LoadedGameAccounts} only: one instance per account. */
    public AccountState(UUID accountId, StoredAccount stored) {
        WorldPartition.assertOwner();
        this.accountId = accountId;
        primePoints = stored.primePoints();
        hardware = stored.hardware();
    }

    public long getPrimePoints() {
        WorldPartition.assertOwner();
        return primePoints;
    }

    public void setPrimePoints(long points) {
        WorldPartition.assertOwner();
        primePoints = points;
    }

    /** @return {@code null} when no client of the account has reported any */
    public ClientHardware getHardware() {
        WorldPartition.assertOwner();
        return hardware;
    }

    public void setHardware(ClientHardware reported) {
        WorldPartition.assertOwner();
        hardware = reported;
    }

    public List<AccountPrimePoints> primePointsRows() {
        WorldPartition.assertOwner();
        return primePoints == 0 ? List.of() : List.of(new AccountPrimePoints(accountId, primePoints));
    }

    public List<AccountHardware> hardwareRows() {
        WorldPartition.assertOwner();
        return hardware == null ? List.of() : List.of(new AccountHardware(accountId, hardware));
    }
}
