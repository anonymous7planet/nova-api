package com.nova.anonymousplanet.auth.member.image;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.Metadata;
import com.drew.metadata.MetadataException;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.nova.anonymousplanet.auth.exception.user.InvalidProfileImageException;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.image
 * fileName : ProfileImageProcessor
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 프로필 사진 압축. JPEG·PNG만 받아 휴대폰 회전 정보(EXIF)대로 세우고, 긴 변을 줄여 JPEG로 저장한다. 위치 정보 등 메타데이터는 남기지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public class ProfileImageProcessor {

    /** 받는 형식 (ImageIO 형식 이름) */
    private static final Set<String> ALLOWED_FORMATS = Set.of("jpeg", "png");

    /** 너무 큰 그림(압축 폭탄)은 풀기 전에 거부한다. 약 8000 x 6000 */
    static final long MAX_PIXELS = 50_000_000L;

    private final int maxSide;
    private final float quality;

    public ProfileImageProcessor(int maxSide, float quality) {
        this.maxSide = maxSide;
        this.quality = quality;
    }

    /**
     * 사진 → 압축한 JPEG.
     * 1. 형식·크기 확인 (JPEG·PNG가 아니거나 깨졌으면 400)
     * 2. 긴 변을 maxSide 까지 줄이고, 투명한 부분은 흰색으로 채운다
     * 3. 회전 정보대로 세운다 (줄인 뒤에 돌려 계산을 줄인다)
     * 4. 품질 quality 의 JPEG로 저장한다
     */
    public byte[] toJpeg(byte[] source) {
        if (source == null || source.length == 0) {
            throw new InvalidProfileImageException();
        }
        BufferedImage image = read(source);
        BufferedImage resized = resizeToRgb(image, maxSide);
        BufferedImage upright = applyOrientation(resized, orientation(source));
        return writeJpeg(upright, quality);
    }

    private static BufferedImage read(byte[] source) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(source))) {
            Iterator<ImageReader> readers = input == null ? null : ImageIO.getImageReaders(input);
            if (readers == null || !readers.hasNext()) {
                throw new InvalidProfileImageException();
            }
            ImageReader reader = readers.next();
            try {
                if (!ALLOWED_FORMATS.contains(reader.getFormatName().toLowerCase(Locale.ROOT))) {
                    throw new InvalidProfileImageException();
                }
                reader.setInput(input, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new InvalidProfileImageException();
                }
                BufferedImage image = reader.read(0);
                if (image == null) {
                    throw new InvalidProfileImageException();
                }
                return image;
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof InvalidProfileImageException invalid) {
                throw invalid;
            }
            throw new InvalidProfileImageException(); // 깨진 파일, 지원하지 않는 색 공간(CMYK) 등
        }
    }

    /** EXIF 회전 값 (1~8). 없거나 읽을 수 없으면 1(그대로) */
    static int orientation(byte[] source) {
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(source));
            ExifIFD0Directory exif = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
            if (exif != null && exif.containsTag(ExifIFD0Directory.TAG_ORIENTATION)) {
                return exif.getInt(ExifIFD0Directory.TAG_ORIENTATION);
            }
        } catch (ImageProcessingException | IOException | MetadataException e) {
            // 회전 정보가 없는 사진으로 본다
        }
        return 1;
    }

    /**
     * 긴 변을 maxSide 까지 줄여 RGB(투명 없음)로 만든다. 작으면 크기는 그대로.
     * 한 번에 크게 줄이면 거칠어지므로 절반씩 줄인 뒤 마지막에 맞춘다.
     */
    static BufferedImage resizeToRgb(BufferedImage source, int maxSide) {
        int width = source.getWidth();
        int height = source.getHeight();
        double scale = Math.min(1.0, (double) maxSide / Math.max(width, height));
        int targetWidth = Math.max(1, (int) Math.round(width * scale));
        int targetHeight = Math.max(1, (int) Math.round(height * scale));

        BufferedImage current = source;
        while (current.getWidth() / 2 >= targetWidth && current.getHeight() / 2 >= targetHeight) {
            current = draw(current, current.getWidth() / 2, current.getHeight() / 2, BufferedImage.TYPE_INT_ARGB);
        }
        return draw(current, targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
    }

    private static BufferedImage draw(BufferedImage source, int width, int height, int type) {
        BufferedImage target = new BufferedImage(width, height, type);
        Graphics2D graphics = target.createGraphics();
        try {
            if (type == BufferedImage.TYPE_INT_RGB) {
                graphics.setColor(Color.WHITE);
                graphics.fillRect(0, 0, width, height);
            }
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return target;
    }

    /**
     * EXIF 회전 값대로 세운다. 화면의 (x, y) 점이 저장된 그림의 어느 점인지 계산해 옮긴다.
     * 2: 좌우 반전, 3: 180도, 4: 상하 반전, 5: 대각 반전, 6: 시계 90도, 7: 반대 대각 반전, 8: 반시계 90도
     */
    static BufferedImage applyOrientation(BufferedImage source, int orientation) {
        if (orientation < 2 || orientation > 8) {
            return source;
        }
        int w = source.getWidth();
        int h = source.getHeight();
        boolean swap = orientation >= 5;
        int outWidth = swap ? h : w;
        int outHeight = swap ? w : h;
        BufferedImage target = new BufferedImage(outWidth, outHeight, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < outHeight; y++) {
            for (int x = 0; x < outWidth; x++) {
                int sx;
                int sy;
                switch (orientation) {
                    case 2 -> { sx = w - 1 - x; sy = y; }
                    case 3 -> { sx = w - 1 - x; sy = h - 1 - y; }
                    case 4 -> { sx = x; sy = h - 1 - y; }
                    case 5 -> { sx = y; sy = x; }
                    case 6 -> { sx = y; sy = h - 1 - x; }
                    case 7 -> { sx = w - 1 - y; sy = h - 1 - x; }
                    default -> { sx = w - 1 - y; sy = x; } // 8
                }
                target.setRGB(x, y, source.getRGB(sx, sy));
            }
        }
        return target;
    }

    private static byte[] writeJpeg(BufferedImage image, float quality) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(output)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
            writer.setOutput(stream);
            writer.write(null, new IIOImage(image, null, null), param); // 메타데이터 없이 (위치 정보 등 제거)
        } catch (IOException e) {
            throw new IllegalStateException("JPEG 저장 실패", e);
        } finally {
            writer.dispose();
        }
        return output.toByteArray();
    }
}
