package com.nova.anonymousplanet.auth.member.image;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.image
 * fileName : TestImages
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 테스트용 사진 만들기 (JPEG·PNG, EXIF 회전 정보 넣기)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public final class TestImages {

    private TestImages() {
    }

    /** 왼쪽 위는 빨강, 나머지는 파랑인 그림 */
    public static BufferedImage marked(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.BLUE);
        graphics.fillRect(0, 0, width, height);
        graphics.setColor(Color.RED);
        graphics.fillRect(0, 0, Math.max(1, width / 4), Math.max(1, height / 4));
        graphics.dispose();
        return image;
    }

    public static byte[] jpeg(int width, int height) {
        return write(marked(width, height), "jpeg");
    }

    public static byte[] png(int width, int height) {
        return write(marked(width, height), "png");
    }

    public static byte[] write(BufferedImage image, String format) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!ImageIO.write(image, format, out)) {
                throw new IllegalStateException("쓸 수 없는 형식: " + format);
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * JPEG 맨 앞(SOI 뒤)에 EXIF 회전 값만 담은 APP1 조각을 넣는다. 휴대폰이 찍은 사진과 같은 모양이다.
     */
    public static byte[] withOrientation(byte[] jpeg, int orientation) {
        byte[] tiff = {
                'M', 'M', 0, 42, 0, 0, 0, 8,          // 빅엔디안, IFD0 위치 8
                0, 1,                                 // 항목 1개
                0x01, 0x12, 0, 3, 0, 0, 0, 1,         // Orientation(0x0112), SHORT, 1개
                0, (byte) orientation, 0, 0,          // 값
                0, 0, 0, 0                            // 다음 IFD 없음
        };
        byte[] exifHeader = {'E', 'x', 'i', 'f', 0, 0};
        int length = 2 + exifHeader.length + tiff.length;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0xFF);
        out.write(0xD8);
        out.write(0xFF);
        out.write(0xE1);
        out.write(length >> 8);
        out.write(length & 0xFF);
        out.writeBytes(exifHeader);
        out.writeBytes(tiff);
        out.write(jpeg, 2, jpeg.length - 2); // 원래 SOI(FFD8) 뒤부터
        return out.toByteArray();
    }
}
