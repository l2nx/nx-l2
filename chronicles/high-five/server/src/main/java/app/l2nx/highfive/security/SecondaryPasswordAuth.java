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
package app.l2nx.highfive.security;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.SecondaryAuthData;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Ex2ndPasswordAck;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Ex2ndPasswordCheck;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Ex2ndPasswordVerify;
import app.l2nx.highfive.network.protocol.p267.serverpackets.LeaveWorld;
import app.l2nx.highfive.security.SecondaryPasswords.SecondaryPasswordCheck;
import java.time.Duration;
import java.time.Instant;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DataAccessException;

/**
 * @author mrTJO
 */
@Slf4j
public class SecondaryPasswordAuth {
    private final GameClient activeClient;

    private boolean exists;

    @Getter
    private boolean authed;

    /** The connection may outlive its ban, since it closes only once the client read the last frame: no more attempts. */
    private boolean banned;

    public SecondaryPasswordAuth(GameClient activeClient) {
        this.activeClient = activeClient;
        exists = isStored(activeClient);
    }

    private static boolean isStored(GameClient client) {
        try {
            return SecondaryPasswords.getInstance().exists(client.getAccountId());
        } catch (DataAccessException e) {
            log.error("Error while reading password.", e);
            return false;
        }
    }

    /**
     * @param saved on the world loop once the password is stored
     */
    public void savePassword(String value, Runnable saved) {
        if (passwordExist()) {
            log.warn("[SecondaryPasswordAuth]{} forced savePassword", activeClient.getAccountName());
            Disconnection.of(activeClient).storeAndDeleteWith(LeaveWorld.STATIC_PACKET);
            return;
        }

        if (!validatePassword(value)) {
            activeClient.sendPacket(new Ex2ndPasswordAck(Ex2ndPasswordAck.WRONG_PATTERN));
            return;
        }

        activeClient.session().hold();
        SecondaryPasswords.getInstance().create(activeClient.getAccountId(), value, stored -> {
            activeClient.session().release();
            if (stored) {
                exists = true;
                saved.run();
            } else {
                openDialog();
            }
        });
    }

    /**
     * @param changed on the world loop once the new password is stored
     */
    public void changePassword(String oldPassword, String newPassword, Runnable changed) {
        if (banned) {
            return;
        }

        if (!passwordExist()) {
            log.warn("[SecondaryPasswordAuth]{} forced changePassword", activeClient.getAccountName());
            Disconnection.of(activeClient).storeAndDeleteWith(LeaveWorld.STATIC_PACKET);
            return;
        }

        if (!validatePassword(newPassword)) {
            activeClient.sendPacket(new Ex2ndPasswordAck(Ex2ndPasswordAck.WRONG_PATTERN));
            return;
        }

        activeClient.session().hold();
        SecondaryPasswords.getInstance()
                .replace(
                        activeClient.getAccountId(),
                        oldPassword,
                        newPassword,
                        SecondaryAuthData.getInstance().getMaxAttempts(),
                        check -> {
                            if (accepted(check)) {
                                authed = false;
                                changed.run();
                            }
                        });
    }

    public void checkPassword(String value) {
        if (banned) {
            return;
        }

        activeClient.session().hold();
        SecondaryPasswords.getInstance()
                .check(
                        activeClient.getAccountId(),
                        value,
                        SecondaryAuthData.getInstance().getMaxAttempts(),
                        check -> {
                            if (accepted(check)) {
                                authed = true;
                                activeClient.sendPacket(
                                        new Ex2ndPasswordVerify(Ex2ndPasswordVerify.PASSWORD_OK, check.attempts()));
                            }
                        });
    }

    /** Releases the session and answers the client whatever refused it. */
    private boolean accepted(SecondaryPasswordCheck check) {
        activeClient.session().release();
        switch (check.status()) {
            case ACCEPTED -> {
                return true;
            }
            case WRONG ->
                activeClient.sendPacket(new Ex2ndPasswordVerify(Ex2ndPasswordVerify.PASSWORD_WRONG, check.attempts()));
            case EXHAUSTED -> ban(check.attempts());
            // The protocol has no "try again" answer, so the dialog is shown again.
            case UNAVAILABLE -> openDialog();
        }
        return false;
    }

    private void ban(int attempts) {
        banned = true;
        authed = false;
        final Instant bannedUntil = Instant.ofEpochMilli(ClockBridge.wallMillis())
                .plus(Duration.ofMinutes(SecondaryAuthData.getInstance().getBanTime()));
        SecondaryPasswords.getInstance().ban(activeClient.getAccountId(), bannedUntil, activeClient.getIp());
        log.warn(
                "{} - ({}) has inputted the wrong password {} times in row.",
                activeClient.getAccountName(),
                activeClient.getIp(),
                attempts);
        activeClient.close(new Ex2ndPasswordVerify(
                Ex2ndPasswordVerify.PASSWORD_BAN,
                SecondaryAuthData.getInstance().getMaxAttempts()));
    }

    public boolean passwordExist() {
        return exists;
    }

    /**
     * Whether the client still owes the secondary password, and asks for it if so. Whatever a stolen password must not
     * reach calls it first, whichever protocol the client speaks.
     */
    public static boolean askIfMissing(GameClient client) {
        if (!SecondaryAuthData.getInstance().isEnabled()
                || client.getSecondaryAuth().isAuthed()) {
            return false;
        }
        client.getSecondaryAuth().openDialog();
        return true;
    }

    public void openDialog() {
        if (passwordExist()) {
            activeClient.sendPacket(new Ex2ndPasswordCheck(Ex2ndPasswordCheck.PASSWORD_PROMPT));
        } else {
            activeClient.sendPacket(new Ex2ndPasswordCheck(Ex2ndPasswordCheck.PASSWORD_NEW));
        }
    }

    private boolean validatePassword(String password) {
        if (!StringUtils.isNumeric(password)) {
            return false;
        }

        if ((password.length() < 6) || (password.length() > 8)) {
            return false;
        }

        return !SecondaryAuthData.getInstance().isForbiddenPassword(password);
    }
}
