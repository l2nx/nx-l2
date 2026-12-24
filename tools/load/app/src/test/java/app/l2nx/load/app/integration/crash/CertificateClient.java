/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.CertificateLaws.Certificate;
import app.l2nx.load.app.integration.crash.model.HeldCertificates;
import io.netty.channel.EventLoop;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;

/**
 * Has its subclasses certified, gives the books for skills of its main class, and pays to have all of it cancelled, again and
 * again.
 */
final class CertificateClient extends DialogClient<HeldCertificates> {
    static final String NAME = "crashadept";

    /** In the Ivory Tower, within reach of both. */
    static final String PLACE = "x = 85504, y = 15886, z = -2800";

    /** Teaches the mages among humans and elves. */
    private static final int MASTER = 30_176;

    private static final int AVANT_GARDE = 32_323;

    private static final int MAIN_CLASS = 0;
    private static final int CLASS_CHANGED = 1270;
    private static final int LEARN = 0x7C;
    private static final int SUBCLASS_SKILLS = 6;

    /** The server takes one change in 2 seconds. */
    private static final long REST_NANOS = TimeUnit.MILLISECONDS.toNanos(2_500);
    /** Enough for the first cancellation to end books and skills alike. */
    private static final int WORTH_A_CANCELLATION = 3;

    private static final int LATER_CANCELLATIONS_ONE_IN = 6;

    private static final String CERTIFICATION = "Script SubclassCertification";
    private static final String WIZARD = "Script AvantGarde ";

    private final SplittableRandom random;
    /** The index of the class it plays. */
    private int playing;

    private long changedAt = System.nanoTime();
    private boolean hasCancelled;
    private Deed deed;

    /**
     * @param last the link that has the server do it
     * @param packet sent after it, {@code null} for none
     * @param becomes the class it plays afterwards
     */
    private record Deed(
            int npc, List<String> links, String last, Runnable packet, HeldCertificates after, int becomes) {}

    /** @param playing the index of the class it was stored with */
    CertificateClient(EventLoop loop, SplittableRandom random, int playing) {
        super(loop, NAME);
        this.random = random;
        this.playing = playing;
    }

    @Override
    protected boolean hasMoreToDo() {
        return false;
    }

    @Override
    protected void beginTheNext() {
        deed = playing == MAIN_CLASS ? inTheMainClass() : inASubclass();
        if (deed.becomes() == playing || System.nanoTime() - changedAt > REST_NANOS) {
            talk(deed.npc(), deed.links());
        }
    }

    private Deed inASubclass() {
        final List<Certificate> missing = missing().stream()
                .filter(certificate -> certificate.subclass() == playing)
                .toList();
        return missing.isEmpty() || random.nextInt(4) == 0
                ? change(MAIN_CLASS)
                : certification(missing.get(random.nextInt(missing.size())));
    }

    private Deed inTheMainClass() {
        final Map<String, Integer> proofs = has().proofs();
        final List<Certificate> books = CertificateLaws.CERTIFICATES.stream()
                .filter(certificate -> CertificateLaws.SKILLS.containsKey(proofs.getOrDefault(certificate.name(), 0)))
                .toList();
        final boolean isMixed = !books.isEmpty() && books.size() < proofs.size();
        if (hasCancelled
                ? !proofs.isEmpty() && random.nextInt(LATER_CANCELLATIONS_ONE_IN) == 0
                : isMixed && proofs.size() >= WORTH_A_CANCELLATION) {
            return cancellation();
        }
        final List<Certificate> missing = missing();
        if (!books.isEmpty() && (missing.isEmpty() || random.nextInt(4) > 0)) {
            return exchange(proofs.get(books.get(random.nextInt(books.size())).name()));
        }
        return missing.isEmpty()
                ? cancellation()
                : change(missing.get(random.nextInt(missing.size())).subclass());
    }

    private List<Certificate> missing() {
        return CertificateLaws.CERTIFICATES.stream()
                .filter(certificate -> !has().proofs().containsKey(certificate.name()))
                .toList();
    }

    private Deed change(int classIndex) {
        return new Deed(
                MASTER, List.of("Subclass 0", "Subclass 2"), "Subclass 5 " + classIndex, null, has(), classIndex);
    }

    private Deed certification(Certificate certificate) {
        final int level = certificate.level();
        final int book =
                certificate.books().get(random.nextInt(certificate.books().size()));
        final String kind = switch (book) {
            case CertificateLaws.EMERGENT -> "Emergent";
            case CertificateLaws.MASTER -> "Master";
            default -> "Class";
        };
        return new Deed(
                MASTER,
                List.of(
                        "Subclass 0",
                        CERTIFICATION,
                        CERTIFICATION + " GetCertified",
                        CERTIFICATION + " Obtain" + level),
                CERTIFICATION + " lvl" + level + kind,
                null,
                with(certificate.name(), book),
                playing);
    }

    private Deed exchange(int book) {
        final Map<String, Integer> proofs = has().proofs();
        final List<Integer> skills = CertificateLaws.SKILLS.get(book);
        final int skill = skills.get(random.nextInt(skills.size()));
        final int level = 1 + Collections.frequency(proofs.values(), skill);
        final String paying = CertificateLaws.CERTIFICATES.stream()
                .map(Certificate::name)
                .filter(name -> proofs.getOrDefault(name, 0) == book)
                .findFirst()
                .orElseThrow();
        return new Deed(
                AVANT_GARDE,
                List.of(WIZARD + "32323-05a.html", WIZARD + "32323-05.html"),
                WIZARD + "LearnSubClassSkill",
                () -> write(out ->
                        out.writeByte(LEARN).writeIntLE(skill).writeIntLE(level).writeIntLE(SUBCLASS_SKILLS)),
                with(paying, skill),
                playing);
    }

    private Deed cancellation() {
        return new Deed(
                AVANT_GARDE,
                List.of(WIZARD + "32323-05a.html", WIZARD + "32323-05no.html"),
                WIZARD + "CancelCertification",
                null,
                new HeldCertificates(has().adena() - CertificateLaws.FEE, Map.of()),
                playing);
    }

    private HeldCertificates with(String certificate, int proof) {
        final Map<String, Integer> proofs = new HashMap<>(has().proofs());
        proofs.put(certificate, proof);
        return has().toBuilder().proofs(Map.copyOf(proofs)).build();
    }

    @Override
    protected void atTheLastPage() {
        if (isOffered(deed.last())) {
            ask(deed.last(), deed.after());
            if (deed.packet() != null) {
                deed.packet().run();
            }
        }
    }

    /** No message tells of the deed as such, but each changes the adena or the books in the bag. */
    @Override
    protected void waitsForAnAnswer() {
        if (deed.becomes() == playing && isInTheBag(deed.after())) {
            hasCancelled |= deed.after().adena() < has().adena();
            agreed();
        }
    }

    private boolean isInTheBag(HeldCertificates after) {
        return adena() == after.adena()
                && CertificateLaws.SKILLS.keySet().stream()
                        .allMatch(book -> count(book)
                                == Collections.frequency(after.proofs().values(), book));
    }

    @Override
    protected boolean isAnAnswer(int number) {
        return number == CLASS_CHANGED;
    }

    @Override
    protected void answered(int number) {
        playing = deed.becomes();
        changedAt = System.nanoTime();
        done();
    }

    @Override
    protected String deed() {
        return "%s in the class %d".formatted(deed, playing);
    }
}
