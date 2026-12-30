package com.makemytrip.demo.services;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;

// Opens an uploaded file as a real picture and saves a new, smaller JPEG.
// The file name is never trusted. Anything hidden in the file, such as code or the place
// where the photo was taken, is not copied.
final class PhotoCleaner {

    private static final int MAX_SIDE = 1600;
    private static final long MAX_PIXELS = 25_000_000;

    static class BadPhotoException extends RuntimeException {
        BadPhotoException(String message) {
            super(message);
        }
    }

    private PhotoCleaner() {
    }

    static byte[] clean(byte[] file) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new BadPhotoException("is not a JPEG or PNG picture");
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toUpperCase(Locale.ROOT);
                if (!format.equals("JPEG") && !format.equals("PNG")) {
                    throw new BadPhotoException("is not a JPEG or PNG picture");
                }
                reader.setInput(in, true, true);
                // Only the size is read first. A tiny file can claim a huge size to use up the memory.
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long) width * height > MAX_PIXELS) {
                    throw new BadPhotoException("is too large");
                }
                // Skipping pixels while reading keeps large photos cheap to open.
                int step = Math.max(1, (int) Math.ceil(Math.max(width, height) / (double) MAX_SIDE));
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                return toJpeg(reader.read(0, param));
            } finally {
                reader.dispose();
            }
        } catch (BadPhotoException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            // Broken pictures fail in many different ways
            throw new BadPhotoException("could not be opened");
        }
    }

    private static byte[] toJpeg(BufferedImage picture) throws IOException {
        BufferedImage copy = new BufferedImage(picture.getWidth(), picture.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = copy.createGraphics();
        // JPEG has no see-through parts, so they become white.
        graphics.drawImage(picture, 0, 0, Color.WHITE, null);
        graphics.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(copy, "jpg", out)) {
            throw new IOException("No JPEG writer");
        }
        return out.toByteArray();
    }
}
