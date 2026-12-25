package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.entity.UserReportEntity;
import com.nova.anonymousplanet.auth.member.entity.UserReportMessageEntity;
import com.nova.anonymousplanet.auth.member.repository.UserReportMessageRepository;
import com.nova.anonymousplanet.auth.member.repository.UserReportRepository;
import com.nova.anonymousplanet.auth.storage.FileStorage;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : UserReportMessageServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 신고 증거 대화 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class UserReportMessageServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 10, 0);

    private final UserReportMessageRepository messages = mock(UserReportMessageRepository.class);
    private final UserReportRepository reports = mock(UserReportRepository.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);
    private final FileStorage storage = mock(FileStorage.class);
    private final UserReportMessageService service = new UserReportMessageService(messages, reports, encryption, storage);

    private static UserReportMessageEntity message(long id, long sender, String content, String imageKey) {
        UserReportMessageEntity message = mock(UserReportMessageEntity.class);
        when(message.getChatMessageId()).thenReturn(id);
        when(message.getSenderUserId()).thenReturn(sender);
        when(message.getContent()).thenReturn(content);
        when(message.getImageKey()).thenReturn(imageKey);
        when(message.getSentAt()).thenReturn(NOW);
        return message;
    }

    @Test
    @DisplayName("누가 신고해도 작은 번호가 앞인 채팅방에서 복사한다")
    void saveRecent() {
        service.saveRecent(7L, 5L, 2L);
        verify(messages).copyRecent(7L, 2L, 5L);
    }

    @Test
    @DisplayName("누가 보냈는지와 풀어낸 내용, 사진 주소를 준다. 없는 신고면 404")
    void getMessages() {
        UserReportEntity report = mock(UserReportEntity.class);
        when(report.getReportedUserId()).thenReturn(2L);
        when(reports.findById(7L)).thenReturn(Optional.of(report));
        List<UserReportMessageEntity> saved = List.of(message(1, 5, "enc", null), message(3, 2, null, "chats/1/a.jpg"));
        when(messages.findByReportIdOrderByChatMessageIdAsc(7L)).thenReturn(saved);
        when(encryption.decrypt("enc")).thenReturn("안녕");

        assertThat(service.getMessages(7L)).containsExactly(
                new ReportDto.ChatMessage(1L, false, "안녕", null, NOW),
                new ReportDto.ChatMessage(3L, true, null, "/api/auth/v1/admin/reports/7/messages/3/image", NOW));
        assertThatThrownBy(() -> service.getMessages(8L)).isInstanceOfSatisfying(NovaApplicationException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.REPORT_NOT_FOUND));
    }

    @Test
    @DisplayName("그 신고에 저장된 사진 대화만 볼 수 있다")
    void loadImage() {
        Optional<UserReportMessageEntity> image = Optional.of(message(3, 2, null, "chats/1/a.jpg"));
        Optional<UserReportMessageEntity> text = Optional.of(message(1, 5, "enc", null));
        when(messages.findByReportIdAndChatMessageId(7L, 3L)).thenReturn(image);
        when(messages.findByReportIdAndChatMessageId(7L, 1L)).thenReturn(text);
        when(storage.load("chats/1/a.jpg")).thenReturn(Optional.of(new byte[]{1}));
        assertThat(service.loadImage(7L, 3L)).containsExactly(1);
        for (long[] wrong : new long[][]{{7, 1}, {8, 3}}) {
            assertThatThrownBy(() -> service.loadImage(wrong[0], wrong[1])).isInstanceOfSatisfying(NovaApplicationException.class,
                    e -> assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.CHAT_IMAGE_NOT_FOUND));
        }
    }
}
