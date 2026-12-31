package com.makemytrip.demo.services;

import com.makemytrip.demo.services.WebPush.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class WebPushTests {

    private static final Base64.Decoder BASE64 = Base64.getUrlDecoder();

    // The example from the web push standard (RFC 8291, appendix A). The same input must give the same bytes.
    @Test
    void theMessageIsLockedLikeInTheStandard() {
        Keys sender = new Keys("BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8",
                "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw");
        byte[] locked = WebPush.lock("When I grow up, I want to be a watermelon".getBytes(StandardCharsets.UTF_8),
                "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4",
                "BTBZMqHH6r4Tts7J_aSIgg", sender, BASE64.decode("DGv6ra1nlYgDCS1FRnbzlw"));
        assertThat(Base64.getUrlEncoder().withoutPadding().encodeToString(locked)).isEqualTo(
                "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8w"
                        + "EqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN");
    }

    @Test
    void everyMessageUsesANewLock() {
        Keys browser = WebPush.newKeys();
        String secret = "BTBZMqHH6r4Tts7J_aSIgg";
        assertThat(WebPush.lock("hi".getBytes(StandardCharsets.UTF_8), browser.publicKey(), secret))
                .isNotEqualTo(WebPush.lock("hi".getBytes(StandardCharsets.UTF_8), browser.publicKey(), secret));
    }

    // The push service checks this signature to know that the message comes from our backend.
    @Test
    void theSignatureBelongsToOurPublicKey() throws Exception {
        Keys keys = WebPush.newKeys();
        assertThat(BASE64.decode(keys.publicKey())).hasSize(65);
        assertThat(BASE64.decode(keys.privateKey())).hasSize(32);

        String header = WebPush.signature("https://fcm.googleapis.com/fcm/send/abc", "https://my-site.example", keys,
                Instant.ofEpochSecond(1_800_000_000));
        assertThat(header).startsWith("vapid t=").endsWith(", k=" + keys.publicKey());
        String[] token = header.substring("vapid t=".length(), header.indexOf(',')).split("\\.");
        assertThat(new String(BASE64.decode(token[1]), StandardCharsets.UTF_8)).isEqualTo(
                "{\"aud\":\"https://fcm.googleapis.com\",\"exp\":1800043200,\"sub\":\"https://my-site.example\"}");

        Signature check = Signature.getInstance("SHA256withECDSAinP1363Format");
        check.initVerify(WebPush.publicKey(keys.publicKey()));
        check.update((token[0] + "." + token[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(check.verify(BASE64.decode(token[2]))).isTrue();
    }

    // The backend sends a request to this address, so it must never be an address someone made up.
    @Test
    void onlyRealPushServicesAreAllowed() {
        assertThat(WebPush.isPushService("https://fcm.googleapis.com/fcm/send/abc")).isTrue();
        assertThat(WebPush.isPushService("https://updates.push.services.mozilla.com/wpush/v2/abc")).isTrue();
        assertThat(WebPush.isPushService("https://wns2-by3p.notify.windows.com/w/?token=abc%2f")).isTrue();
        assertThat(WebPush.isPushService("https://web.push.apple.com/abc")).isTrue();
        for (String bad : new String[]{"http://fcm.googleapis.com/x", "https://localhost/x", "https://10.0.0.1/x",
                "https://fcm.googleapis.com.evil.example/x", "https://evilnotify.windows.com/x", "https://a@fcm.googleapis.com/x",
                "https://fcm.googleapis.com:8443/x", "https://evil.example/fcm.googleapis.com", "not an address", ""}) {
            assertThat(WebPush.isPushService(bad)).as(bad).isFalse();
        }
    }
}
