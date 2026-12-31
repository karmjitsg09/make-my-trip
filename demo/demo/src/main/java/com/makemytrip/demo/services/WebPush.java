package com.makemytrip.demo.services;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

// The two safety rules for browser notifications, made with what Java already has:
//   lock():      only the user's browser can read the message, not the service that passes it on (RFC 8291)
//   signature(): the service can check that the message comes from this website (RFC 8292)
public final class WebPush {

    // Written as text. A public key is 65 bytes and a private key 32 bytes.
    record Keys(String publicKey, String privateKey) {
    }

    private static final String CURVE = "secp256r1";
    private static final int RECORD_SIZE = 4096;
    private static final SecureRandom RANDOM = new SecureRandom();

    // The services behind Chrome, Firefox, Edge and Safari. A name that starts with a dot allows everything before it.
    private static final List<String> SERVICES = List.of("fcm.googleapis.com", ".push.services.mozilla.com",
            ".notify.windows.com", "web.push.apple.com", ".push.apple.com");

    private WebPush() {
    }

    // The backend sends requests to these addresses, so an address someone made up must never get through.
    public static boolean isPushService(String address) {
        try {
            URI uri = URI.create(address);
            String host = uri.getHost();
            return "https".equals(uri.getScheme()) && host != null && uri.getPort() == -1 && uri.getUserInfo() == null
                    && SERVICES.stream().anyMatch(s -> s.startsWith(".") ? host.endsWith(s) : host.equals(s));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    static Keys newKeys() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec(CURVE));
            KeyPair pair = generator.generateKeyPair();
            ECPoint point = ((ECPublicKey) pair.getPublic()).getW();
            byte[] publicKey = join(new byte[]{4}, bytes32(point.getAffineX()), bytes32(point.getAffineY()));
            return new Keys(text(publicKey), text(bytes32(((ECPrivateKey) pair.getPrivate()).getS())));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static byte[] lock(byte[] message, String browserKey, String browserSecret) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return lock(message, browserKey, browserSecret, newKeys(), salt);
    }

    // sender is a key pair for this one message. The browser gets its public half and works out the same secret.
    static byte[] lock(byte[] message, String browserKey, String browserSecret, Keys sender, byte[] salt) {
        try {
            KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
            agreement.init(privateKey(sender.privateKey()));
            agreement.doPhase(publicKey(browserKey), true);
            byte[] senderKey = bytes(sender.publicKey());

            byte[] shared = hmac(bytes(browserSecret), agreement.generateSecret());
            byte[] secret = hmac(shared, join(ascii("WebPush: info\0"), bytes(browserKey), senderKey, new byte[]{1}));
            byte[] mixed = hmac(salt, secret);
            byte[] key = Arrays.copyOf(hmac(mixed, ascii("Content-Encoding: aes128gcm\0\1")), 16);
            byte[] nonce = Arrays.copyOf(hmac(mixed, ascii("Content-Encoding: nonce\0\1")), 12);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            byte[] locked = cipher.doFinal(join(message, new byte[]{2})); // 2 means: this is the last part
            byte[] size = ByteBuffer.allocate(4).putInt(RECORD_SIZE).array();
            return join(salt, size, new byte[]{(byte) senderKey.length}, senderKey, locked);
        } catch (GeneralSecurityException ex) {
            throw new IllegalArgumentException("The browser sent a key that does not work", ex);
        }
    }

    // The Authorization header: a small signed note that says who we are. It is valid for 12 hours.
    static String signature(String address, String website, Keys keys, Instant now) {
        URI uri = URI.create(address);
        String note = "{\"aud\":\"" + uri.getScheme() + "://" + uri.getHost() + "\",\"exp\":"
                + now.plus(Duration.ofHours(12)).getEpochSecond() + ",\"sub\":\"" + website + "\"}";
        String unsigned = text(ascii("{\"typ\":\"JWT\",\"alg\":\"ES256\"}")) + "." + text(ascii(note));
        try {
            Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
            signature.initSign(privateKey(keys.privateKey()));
            signature.update(ascii(unsigned));
            return "vapid t=" + unsigned + "." + text(signature.sign()) + ", k=" + keys.publicKey();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static PublicKey publicKey(String key) throws GeneralSecurityException {
        byte[] point = bytes(key);
        if (point.length != 65 || point[0] != 4) {
            throw new GeneralSecurityException("Not a public key");
        }
        return KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(
                new BigInteger(1, Arrays.copyOfRange(point, 1, 33)),
                new BigInteger(1, Arrays.copyOfRange(point, 33, 65))), curve()));
    }

    private static PrivateKey privateKey(String key) throws GeneralSecurityException {
        return KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(new BigInteger(1, bytes(key)), curve()));
    }

    private static ECParameterSpec curve() throws GeneralSecurityException {
        AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
        parameters.init(new ECGenParameterSpec(CURVE));
        return parameters.getParameterSpec(ECParameterSpec.class);
    }

    private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    // Always 32 bytes: BigInteger may add a zero in front or leave zeros out.
    private static byte[] bytes32(BigInteger number) {
        byte[] raw = number.toByteArray();
        byte[] result = new byte[32];
        int length = Math.min(raw.length, 32);
        System.arraycopy(raw, raw.length - length, result, 32 - length, length);
        return result;
    }

    private static byte[] join(byte[]... parts) {
        ByteBuffer all = ByteBuffer.allocate(Arrays.stream(parts).mapToInt(p -> p.length).sum());
        Arrays.stream(parts).forEach(all::put);
        return all.array();
    }

    private static byte[] ascii(String text) {
        return text.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] bytes(String text) {
        return Base64.getUrlDecoder().decode(text);
    }

    private static String text(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
