/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.mail;

import app.l2nx.engine.mail.view.MailSummary;
import java.util.List;

/** A list of mails is one frame: when the subjects do not fit, all of them are cut to one length. */
public final class MailSubjects {
    private MailSubjects() {}

    /**
     * @param mailBytes of one mail without its strings
     * @param budget the bytes of the frame left for the mails
     */
    public static int chars(List<MailSummary> mails, int mailBytes, int budget) {
        if (mails.isEmpty()) {
            return 0;
        }
        long left = budget;
        for (MailSummary mail : mails) {
            final String name = mail.counterpartName();
            left -= mailBytes + stringBytes(0) + stringBytes((name == null) ? 0 : name.length());
        }
        return (int) Math.max(0, left / ((long) Character.BYTES * mails.size()));
    }

    /** @return {@code null} when nothing of the subject is left */
    public static String cut(String subject, int chars) {
        if ((subject == null) || (subject.length() <= chars)) {
            return subject;
        }
        final int end = ((chars > 0) && Character.isHighSurrogate(subject.charAt(chars - 1))) ? (chars - 1) : chars;
        return (end == 0) ? null : subject.substring(0, end);
    }

    public static int stringBytes(int chars) {
        return Character.BYTES * (chars + 1);
    }
}
