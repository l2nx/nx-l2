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
import app.l2nx.highfive.login.LoginService;
import app.l2nx.highfive.managers.AccountVariablesManager;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Ex2ndPasswordAck;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Ex2ndPasswordCheck;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Ex2ndPasswordVerify;
import app.l2nx.highfive.network.protocol.p267.serverpackets.LeaveWorld;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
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

    private String password;
    private int wrongAttempts;
    private int writesInFlight;

    @Getter
    private boolean authed;

    /** Its variables are written by database here, so account variables never load them. */
    public static final String VARIABLE_PREFIX = "secauth_";

    private static final String VAR_PWD = VARIABLE_PREFIX + "pwd";
    private static final String VAR_WTE = VARIABLE_PREFIX + "wte";

    public SecondaryPasswordAuth(GameClient activeClient) {
        this.activeClient = activeClient;
        password = null;
        wrongAttempts = 0;
        authed = false;
        loadPassword();
    }

    private void loadPassword() {
        try {
            final Map<String, String> variables =
                    AccountVariablesManager.getInstance().findVariables(activeClient.getAccountId(), VARIABLE_PREFIX);
            password = variables.get(VAR_PWD);
            final String attempts = variables.get(VAR_WTE);
            if (attempts != null) {
                wrongAttempts = Integer.parseInt(attempts);
            }
        } catch (DataAccessException | NumberFormatException e) {
            log.error("Error while reading password.", e);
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

        final String password = cryptPassword(value);
        beginWrite();
        AccountVariablesManager.getInstance()
                .insertVariable(activeClient.getAccountId(), VAR_PWD, password, inserted -> {
                    endWrite();
                    if (inserted) {
                        this.password = password;
                        saved.run();
                    }
                });
    }

    private void insertWrongAttempt(int attempts) {
        beginWrite();
        AccountVariablesManager.getInstance()
                .saveVariable(activeClient.getAccountId(), VAR_WTE, Integer.toString(attempts), this::endWrite);
    }

    /**
     * @param changed on the world loop once the new password is stored
     */
    public void changePassword(String oldPassword, String newPassword, Runnable changed) {
        if (!passwordExist()) {
            log.warn("[SecondaryPasswordAuth]{} forced changePassword", activeClient.getAccountName());
            Disconnection.of(activeClient).storeAndDeleteWith(LeaveWorld.STATIC_PACKET);
            return;
        }

        if (!checkPassword(oldPassword, true)) {
            return;
        }

        if (!validatePassword(newPassword)) {
            activeClient.sendPacket(new Ex2ndPasswordAck(Ex2ndPasswordAck.WRONG_PATTERN));
            return;
        }

        final String password = cryptPassword(newPassword);
        beginWrite();
        AccountVariablesManager.getInstance()
                .updateVariable(activeClient.getAccountId(), VAR_PWD, password, updated -> {
                    endWrite();
                    if (updated) {
                        this.password = password;
                        authed = false;
                        changed.run();
                    }
                });
    }

    private void beginWrite() {
        if (writesInFlight++ == 0) {
            activeClient.session().hold();
        }
    }

    private void endWrite() {
        if (--writesInFlight == 0) {
            activeClient.session().release();
        }
    }

    public boolean checkPassword(String value, boolean skipAuth) {
        final String password = cryptPassword(value);
        if (!password.equals(this.password)) {
            wrongAttempts++;
            if (wrongAttempts < SecondaryAuthData.getInstance().getMaxAttempts()) {
                activeClient.sendPacket(new Ex2ndPasswordVerify(Ex2ndPasswordVerify.PASSWORD_WRONG, wrongAttempts));
                insertWrongAttempt(wrongAttempts);
            } else {
                final Instant bannedUntil = Instant.ofEpochMilli(ClockBridge.wallMillis())
                        .plus(Duration.ofMinutes(SecondaryAuthData.getInstance().getBanTime()));
                final LoginService login = LoginService.getInstance();
                login.issueCommand(login.bannedUntil(activeClient.getAccountId(), bannedUntil, activeClient.getIp()));
                log.warn(
                        "{} - ({}) has inputted the wrong password {} times in row.",
                        activeClient.getAccountName(),
                        activeClient.getIp(),
                        wrongAttempts);
                insertWrongAttempt(0);
                activeClient.close(new Ex2ndPasswordVerify(
                        Ex2ndPasswordVerify.PASSWORD_BAN,
                        SecondaryAuthData.getInstance().getMaxAttempts()));
            }

            return false;
        }

        if (!skipAuth) {
            authed = true;
            activeClient.sendPacket(new Ex2ndPasswordVerify(Ex2ndPasswordVerify.PASSWORD_OK, wrongAttempts));
        }

        insertWrongAttempt(0);
        return true;
    }

    public boolean passwordExist() {
        return password != null;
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

    private String cryptPassword(String password) {
        try {
            final MessageDigest md = MessageDigest.getInstance("SHA");
            final byte[] raw = password.getBytes(StandardCharsets.UTF_8);
            final byte[] hash = md.digest(raw);
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            log.error("[SecondaryPasswordAuth]Unsupported Algorythm");
        }

        return null;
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
