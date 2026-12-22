package com.nova.anonymousplanet.auth.member.image;

import com.nova.anonymousplanet.auth.exception.user.InvalidProfileImageException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.image
 * fileName : ProfileImageProcessorTest
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 프로필 사진 압축 테스트 (크기 줄이기, 형식, 회전, 투명 배경, 잘못된 파일)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
class ProfileImageProcessorTest {

    private final ProfileImageProcessor processor = new ProfileImageProcessor(1280, 0.8f);

    private static BufferedImage decode(byte[] jpeg) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(jpeg));
    }

    private static boolean isJpeg(byte[] bytes) {
        return (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8;
    }

    private static boolean reddish(int rgb) {
        Color color = new Color(rgb);
        return color.getRed() > 200 && color.getBlue() < 80;
    }

    @Test
    @DisplayName("큰 사진은 긴 변을 1280px로 줄인 JPEG가 되고, 비율은 그대로다")
    void resizesLargePhoto() throws IOException {
        byte[] result = processor.toJpeg(TestImages.jpeg(4000, 3000));

        BufferedImage image = decode(result);
        assertThat(isJpeg(result)).isTrue();
        assertThat(image.getWidth()).isEqualTo(1280);
        assertThat(image.getHeight()).isEqualTo(960);
        assertThat(result.length).as("단순한 그림이라 아주 작다").isLessThan(400 * 1024);
    }

    @Test
    @DisplayName("작은 PNG는 크기를 그대로 두고 JPEG로 바꾸며, 투명한 부분은 흰색이 된다")
    void keepsSmallPngAndFillsTransparency() throws IOException {
        BufferedImage transparent = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB); // 전부 투명

        BufferedImage image = decode(processor.toJpeg(TestImages.write(transparent, "png")));

        assertThat(image.getWidth()).isEqualTo(300);
        assertThat(image.getHeight()).isEqualTo(200);
        Color center = new Color(image.getRGB(150, 100));
        assertThat(center.getRed()).isGreaterThan(240);
        assertThat(center.getGreen()).isGreaterThan(240);
        assertThat(center.getBlue()).isGreaterThan(240);
    }

    @ParameterizedTest(name = "회전 값 {0}: {1}x{2} 사진이 {3}x{4}로 서고, 빨간 표시는 ({5}, {6}) 근처")
    @CsvSource({
            "1, 400, 200, 400, 200, 10, 10",    // 그대로
            "3, 400, 200, 400, 200, 390, 190",  // 180도
            "6, 400, 200, 200, 400, 190, 10",   // 시계 90도: 왼쪽 위 → 오른쪽 위
            "8, 400, 200, 200, 400, 10, 390"    // 반시계 90도: 왼쪽 위 → 왼쪽 아래
    })
    @DisplayName("휴대폰 사진의 회전 정보(EXIF)대로 세워 저장하고, 회전 정보는 남기지 않는다")
    void appliesExifOrientation(int orientation, int width, int height, int outWidth, int outHeight, int markX, int markY) throws IOException {
        byte[] photo = TestImages.withOrientation(TestImages.jpeg(width, height), orientation);
        assertThat(ProfileImageProcessor.orientation(photo)).isEqualTo(orientation);

        byte[] result = processor.toJpeg(photo);

        BufferedImage image = decode(result);
        assertThat(image.getWidth()).isEqualTo(outWidth);
        assertThat(image.getHeight()).isEqualTo(outHeight);
        assertThat(reddish(image.getRGB(markX, markY))).isTrue();
        assertThat(ProfileImageProcessor.orientation(result)).as("다시 돌아가지 않도록 회전 정보를 지운다").isEqualTo(1);
    }

    @ParameterizedTest(name = "회전 값 {0}")
    @CsvSource({"2, 2, 0", "4, 0, 3", "5, 0, 0", "7, 3, 2"})
    @DisplayName("반전이 들어간 회전 값(2·4·5·7)도 화면 좌표로 맞게 옮긴다")
    void mirrorOrientations(int orientation, int expectX, int expectY) {
        BufferedImage source = new BufferedImage(3, 4, BufferedImage.TYPE_INT_RGB); // 가로 3, 세로 4
        source.setRGB(0, 0, Color.RED.getRGB());

        BufferedImage result = ProfileImageProcessor.applyOrientation(source, orientation);

        boolean swap = orientation >= 5;
        assertThat(result.getWidth()).isEqualTo(swap ? 4 : 3);
        assertThat(result.getRGB(expectX, expectY)).isEqualTo(Color.RED.getRGB());
    }

    @Test
    @DisplayName("사진이 아니거나 JPEG·PNG가 아니면 400 오류다")
    void rejectsNonImages() {
        BufferedImage small = TestImages.marked(10, 10);
        for (byte[] bytes : new byte[][]{
                "hello".getBytes(StandardCharsets.UTF_8),
                TestImages.write(small, "gif"),
                TestImages.write(small, "bmp"),
                new byte[0],
                null}) {
            assertThatThrownBy(() -> processor.toJpeg(bytes)).isInstanceOf(InvalidProfileImageException.class);
        }
    }

    @Test
    @DisplayName("깨진 JPEG(앞부분만 있는 파일)는 400 오류다")
    void rejectsBrokenJpeg() {
        byte[] jpeg = TestImages.jpeg(200, 200);
        byte[] broken = java.util.Arrays.copyOf(jpeg, 20);

        assertThatThrownBy(() -> processor.toJpeg(broken)).isInstanceOf(InvalidProfileImageException.class);
    }

    @Test
    @DisplayName("픽셀 수가 너무 큰 그림(압축 폭탄)은 풀기 전에 거부한다")
    void rejectsTooManyPixels() {
        BufferedImage huge = new BufferedImage(10_000, 6_000, BufferedImage.TYPE_BYTE_BINARY); // 6천만 픽셀, 파일은 작다
        byte[] png = TestImages.write(huge, "png");
        assertThat(10_000L * 6_000).isGreaterThan(ProfileImageProcessor.MAX_PIXELS);

        assertThatThrownBy(() -> processor.toJpeg(png)).isInstanceOf(InvalidProfileImageException.class);
    }
}
