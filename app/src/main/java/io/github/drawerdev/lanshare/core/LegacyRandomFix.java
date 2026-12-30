// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

/**
 * Android 4.3 and below may start their random number generators with too little entropy, as the
 * Android developers announced in August 2013. Before any TLS there: seed OpenSSL's generator from
 * the kernel, and give our own key and TLS code a SecureRandom that reads the kernel. Tried once;
 * after a failure random() throws, so that nothing goes on with the default generator. The order of
 * the process's security providers is not touched.
 */
final class LegacyRandomFix {

    /** Seeds the native generator, or throws. */
    interface Seeder {
        void seed(byte[] material) throws Exception;
    }

    private static final File URANDOM = new File("/dev/urandom");
    private static final int SEED_BYTES = 64;
    private static final int LOAD_BYTES = 1024;

    static final LegacyRandomFix SHARED = new LegacyRandomFix(URANDOM, new Seeder() {
        @Override
        public void seed(byte[] material) throws Exception {
            seedOpenSsl(material);
        }
    });

    private final File device;
    private final Seeder seeder;
    private boolean tried;
    private boolean failed;
    private SecureRandom random;

    LegacyRandomFix(File device, Seeder seeder) {
        this.device = device;
        this.seeder = seeder;
    }

    /** Returns whether the fix is in place. Only the first call does anything. */
    synchronized boolean apply() {
        if (!tried) {
            tried = true;
            try {
                seeder.seed(seedMaterial(UrandomSecureRandom.read(device, SEED_BYTES)));
                random = new UrandomSecureRandom(device);
            } catch (Throwable t) {
                failed = true;
            }
        }
        return !failed;
    }

    /**
     * The generator to hand to key and TLS code, or null when apply() was never needed here.
     *
     * @throws GeneralSecurityException if the fix was needed and failed
     */
    synchronized SecureRandom random() throws GeneralSecurityException {
        if (failed) {
            throw new GeneralSecurityException("The random number generator could not be fixed");
        }
        return random;
    }

    /** Kernel bytes, with the time and the process id mixed in. */
    private static byte[] seedMaterial(byte[] kernel) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.write(kernel);
        out.writeLong(System.currentTimeMillis());
        out.writeLong(System.nanoTime());
        // /proc/self links to the directory named after this process's id
        out.writeUTF(new File("/proc/self").getCanonicalPath());
        out.writeInt(System.identityHashCode(out));
        out.flush();
        return bytes.toByteArray();
    }

    /** The class is Android's own binding to OpenSSL on these versions; there is no public API. */
    private static void seedOpenSsl(byte[] material) throws Exception {
        Class<?> crypto = Class.forName("org.apache.harmony.xnet.provider.jsse.NativeCrypto");
        Method seed = crypto.getDeclaredMethod("RAND_seed", byte[].class);
        seed.setAccessible(true);
        seed.invoke(null, (Object) material);
        Method load = crypto.getDeclaredMethod("RAND_load_file", String.class, long.class);
        load.setAccessible(true);
        int loaded = (Integer) load.invoke(null, URANDOM.getPath(), Long.valueOf(LOAD_BYTES));
        if (loaded != LOAD_BYTES) {
            throw new GeneralSecurityException("Seeded only " + loaded + " bytes");
        }
    }
}
