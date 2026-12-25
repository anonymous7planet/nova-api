package com.nova.anonymousplanet.auth.member.sample;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.sample
 * fileName : SampleImages
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 샘플 사진. 실제 사람 사진 대신 색 배경에 사람 모양을 그린다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
final class SampleImages {

    private static final int WIDTH = 480;
    private static final int HEIGHT = 640;

    private SampleImages() {
    }

    /** 번호마다 색이 다른 JPEG */
    static byte[] jpeg(int number) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float hue = number * 0.137f % 1;
        g.setPaint(new GradientPaint(0, 0, Color.getHSBColor(hue, 0.35f, 0.95f), WIDTH, HEIGHT, Color.getHSBColor(hue + 0.12f, 0.55f, 0.75f)));
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.setColor(new Color(255, 255, 255, 190));
        g.fillOval(WIDTH / 2 - 80, 180, 160, 160);
        g.fillOval(WIDTH / 2 - 160, 370, 320, 400);
        g.dispose();
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "jpg", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
