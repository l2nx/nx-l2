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
package app.l2nx.login.protocol.c621.handler;

import app.l2nx.login.account.AccountAuthentication.Authenticated;
import app.l2nx.login.account.AccountAuthentication.Refused;
import app.l2nx.login.account.AccountInfo;
import app.l2nx.login.account.AccountService;
import app.l2nx.login.config.LoginProperties;
import app.l2nx.login.gameserver.model.GameServerInfo;
import app.l2nx.login.gslink.GameServerLink;
import app.l2nx.login.network.LoginClient;
import app.l2nx.login.protocol.c621.model.ConnectionState;
import app.l2nx.login.session.LoginBackoff;
import app.l2nx.login.session.LoginController;
import app.l2nx.login.session.model.LoginResult;
import app.l2nx.protocol.login.c621.clientpackets.RequestAuthLogin;
import app.l2nx.protocol.login.c621.crypt.Credentials;
import app.l2nx.protocol.login.c621.serverpackets.AccountKicked;
import app.l2nx.protocol.login.c621.serverpackets.LoginOk;
import app.l2nx.protocol.login.c621.serverpackets.reason.AccountKickedReason;
import app.l2nx.protocol.login.c621.serverpackets.reason.LoginFailReason;
import java.security.GeneralSecurityException;
import java.security.Key;
import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.IllegalBlockSizeException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public final class RequestAuthLoginHandler {
    private final LoginController loginController;
    private final AccountService accountService;
    private final LoginBackoff loginBackoff;
    private final LoginProperties properties;

    public static void warmUp(Key privateKey) throws GeneralSecurityException {
        Cipher.getInstance(Credentials.TRANSFORMATION).init(Cipher.DECRYPT_MODE, privateKey);
    }

    public void handle(LoginClient client, RequestAuthLogin packet) {
        final Credentials credentials;
        try {
            credentials = Credentials.decrypt(client.getRSAPrivateKey(), packet);
        } catch (IllegalBlockSizeException | BadPaddingException e) {
            // A block the key cannot decrypt (for example one larger than the modulus) is never sent by a real client.
            log.debug("Credentials block from {} cannot be decrypted: {}", client.getIp(), e.toString());
            client.close(LoginFailReason.REASON_ACCESS_FAILED);
            return;
        } catch (GeneralSecurityException e) {
            log.error("RSA cipher is unavailable, closing {}", client.getIp(), e);
            client.close(LoginFailReason.REASON_SYSTEM_ERROR);
            return;
        }

        if ((credentials.user() == null) || (credentials.password() == null)) {
            client.close(LoginFailReason.REASON_PASS_WRONG);
            return;
        }

        final String clientAddr = client.getIp();
        if (!loginBackoff.tryAttempt(clientAddr, credentials.user())) {
            client.close(LoginFailReason.REASON_ACCESS_FAILED_TRY_AGAIN_LATER);
            return;
        }
        final AccountInfo info;
        switch (accountService.authenticate(clientAddr, credentials.user(), credentials.password())) {
            case Authenticated authenticated -> info = authenticated.account();
            case Refused.WRONG_PASSWORD -> {
                loginBackoff.failed(credentials.user());
                client.close(LoginFailReason.REASON_PASS_WRONG);
                return;
            }
            case Refused.ACCOUNT_HELD -> {
                loginBackoff.released(clientAddr, credentials.user());
                client.close(LoginFailReason.REASON_ACCESS_FAILED_TRY_AGAIN_LATER);
                return;
            }
            case Refused.DATABASE_ERROR -> {
                loginBackoff.released(clientAddr, credentials.user());
                client.close(LoginFailReason.REASON_SYSTEM_ERROR_LOGIN_LATER);
                return;
            }
        }
        loginBackoff.succeeded(clientAddr, credentials.user());

        LoginResult result = loginController.tryCheckinAccount(client, clientAddr, info);
        GameServerInfo gameServer = null;
        if (result == LoginResult.ALREADY_ON_GS) {
            gameServer = loginController.getAccountOnGameServer(info.id());
            if (gameServer == null) {
                // The account left its game server between the two checks: the check-in may pass now.
                result = loginController.tryCheckinAccount(client, clientAddr, info);
                if (result == LoginResult.ALREADY_ON_GS) {
                    gameServer = loginController.getAccountOnGameServer(info.id());
                }
            }
        }

        switch (result) {
            case AUTH_SUCCESS: {
                client.setConnectionState(ConnectionState.AUTHED_LOGIN);
                client.authDone();
                client.setSessionKey(loginController.newSessionKey());
                loginController.requestCharacters(client);
                if (properties.showLicence()) {
                    client.sendPacket(LoginOk.builder()
                            .loginOk1(client.getSessionKey().loginOk1())
                            .loginOk2(client.getSessionKey().loginOk2())
                            .build());
                } else {
                    client.sendServerList();
                }
                break;
            }
            case INVALID_PASSWORD: {
                client.close(LoginFailReason.REASON_PASS_WRONG);
                break;
            }
            case SYSTEM_ERROR: {
                client.close(LoginFailReason.REASON_SYSTEM_ERROR_LOGIN_LATER);
                break;
            }
            case ACCOUNT_BANNED: {
                client.close(new AccountKicked(AccountKickedReason.REASON_PERMANENTLY_BANNED));
                return;
            }
            case ALREADY_ON_LS: {
                final LoginClient oldClient = loginController.getAuthedClient(info.id());
                if (oldClient != null) {
                    oldClient.close(LoginFailReason.REASON_ACCOUNT_IN_USE);
                    loginController.removeAuthedLoginClientIfCurrent(oldClient);
                }

                client.close(LoginFailReason.REASON_ACCOUNT_IN_USE);
                break;
            }
            case ALREADY_ON_GS: {
                client.close(LoginFailReason.REASON_ACCOUNT_IN_USE);
                final GameServerLink link = gameServer == null ? null : gameServer.getGameServerLink();
                if (link != null) {
                    link.kickPlayer(info.id());
                }
                break;
            }
        }
    }
}
