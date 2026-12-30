package com.makemytrip.demo.services;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PhotoCleanerTests {

    @Test
    void pngBecomesAJpeg() throws IOException {
        byte[] clean = PhotoCleaner.clean(picture("png", 40, 30));
        assertThat(clean[0]).isEqualTo((byte) 0xFF);
        assertThat(clean[1]).isEqualTo((byte) 0xD8);
        assertThat(read(clean).getWidth()).isEqualTo(40);
        assertThat(read(clean).getHeight()).isEqualTo(30);
    }

    @Test
    void largePictureIsMadeSmaller() throws IOException {
        BufferedImage clean = read(PhotoCleaner.clean(picture("jpg", 4000, 2000)));
        assertThat(clean.getWidth()).isLessThanOrEqualTo(1600);
        assertThat((double) clean.getWidth() / clean.getHeight()).isBetween(1.98, 2.02);
    }

    @Test
    void textRenamedToJpgIsRefused() {
        assertThatThrownBy(() -> PhotoCleaner.clean("<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(PhotoCleaner.BadPhotoException.class);
    }

    @Test
    void otherPictureTypesAreRefused() {
        assertThatThrownBy(() -> PhotoCleaner.clean(picture("gif", 20, 20)))
                .isInstanceOf(PhotoCleaner.BadPhotoException.class);
        assertThatThrownBy(() -> PhotoCleaner.clean(new byte[0]))
                .isInstanceOf(PhotoCleaner.BadPhotoException.class);
    }

    @Test
    void codeHiddenAfterThePictureIsDropped() throws IOException {
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        file.write(picture("png", 20, 20));
        file.write("<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        String clean = new String(PhotoCleaner.clean(file.toByteArray()), StandardCharsets.ISO_8859_1);
        assertThat(clean).doesNotContain("script");
    }

    @Test
    void tinyFileClaimingToBeHugeIsRefusedBeforeItFillsTheMemory() throws IOException {
        byte[] png = picture("png", 20, 20);
        // The width and height of a PNG are at bytes 16 to 23. This claims 65,535 x 65,535.
        png[16] = 0; png[17] = 0; png[18] = (byte) 0xFF; png[19] = (byte) 0xFF;
        png[20] = 0; png[21] = 0; png[22] = (byte) 0xFF; png[23] = (byte) 0xFF;
        assertThatThrownBy(() -> PhotoCleaner.clean(png)).isInstanceOf(PhotoCleaner.BadPhotoException.class);
    }

    private byte[] picture(String type, int width, int height) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), type, out);
        return out.toByteArray();
    }

    private BufferedImage read(byte[] file) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(file));
    }
}
