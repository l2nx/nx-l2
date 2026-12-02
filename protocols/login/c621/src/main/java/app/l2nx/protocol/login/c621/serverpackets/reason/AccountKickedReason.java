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
package app.l2nx.protocol.login.c621.serverpackets.reason;

import app.l2nx.codec.CodeTable;

public enum AccountKickedReason {
    REASON_FALSE_DATA_STEALER_REPORT(0x00),
    REASON_DATA_STEALER(0x01),
    REASON_SUSPICION_DATA_STEALER(0x03),
    REASON_NON_PAYMENT_CELL_PHONE(0x04),
    REASON_GENERIC_VIOLATION(0x08),
    REASON_7_DAYS_SUSPENDED(0x10),
    REASON_PERMANENTLY_BANNED(0x20),
    REASON_ACCOUNT_MUST_BE_VERIFIED(0x40);

    private static final CodeTable<AccountKickedReason> BY_CODE = new CodeTable<>(values(), AccountKickedReason::code);

    private final int code;

    AccountKickedReason(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    /**
     * @return {@code null} when the code is unknown
     */
    public static AccountKickedReason of(int code) {
        return BY_CODE.of(code);
    }
}
