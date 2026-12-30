// TODO(#227): AuthFlowIntegrationTest 에서 옮긴 샘플 데이터 시나리오. 샘플 데이터를 나눈 뒤 통합 테스트에 다시 넣는다 (지금은 컴파일 제외 폴더)
class SampleDataFlowFragment {

    @Test
    @DisplayName("샘플 데이터: 한 번만 만들고, 만든 값을 서비스가 읽을 수 있으며, 실패하면 데이터와 사진이 남지 않는다")
    void sampleData() throws IOException {
        var creator = beanFactory.createBean(com.nova.anonymousplanet.auth.member.sample.SampleDataCreator.class);
        long users = count("SELECT COUNT(*) FROM tb_user");
        long files = fileCount();
        String samples = "SELECT COUNT(*) FROM tb_user u JOIN tb_user_profile p ON p.user_id = u.user_id WHERE u.ci_hash IN (%s)"
                .formatted(java.util.stream.IntStream.rangeClosed(1, 60)
                        .mapToObj(i -> "'" + encryptionProvider.hashForSearch("sample-ci-%02d".formatted(i)) + "'")
                        .collect(java.util.stream.Collectors.joining(",")));

        // 다른 테스트에 섞이지 않게 확인한 뒤 되돌린다
        new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            status.setRollbackOnly();
            creator.create(PASSWORD);
            userRepository.flush();
            creator.create(PASSWORD); // 이미 있으므로 다시 만들지 않는다
            assertThat(count("SELECT COUNT(*) FROM tb_user")).isEqualTo(users + 64);
            assertThat(count(samples + " AND u.status_code = 'NORMAL'")).isEqualTo(48);
            assertThat(count(samples + " AND u.status_code = 'PENDING'")).isEqualTo(7);
            assertThat(count(samples + " AND u.status_code = 'SUSPENDED'")).isEqualTo(3);
            assertThat(count(samples + " AND u.status_code = 'WITHDRAWN'")).isEqualTo(2);
            assertThat(count(samples.replace("COUNT(*)", "COUNT(DISTINCT CAST(u.created_at AS DATE))"))).as("가입한 날짜 수").isGreaterThan(12);
            assertThat(count(samples + " AND u.created_at > ?", java.time.LocalDateTime.now())).as("앞날에 가입한 회원").isZero();
            assertThat(count("SELECT COUNT(*) FROM tb_chat_message WHERE sent_at > ?", java.time.LocalDateTime.now())).as("앞날에 보낸 대화").isZero();

            assertThat(count("SELECT COUNT(*) FROM tb_user_recommendation WHERE total_score > 100")).as("100점이 넘는 소개").isZero();

            for (int i = 1; i <= 4; i++) { // 직접 로그인해 볼 회원
                var member = userRepository.findByEmailHash(encryptionProvider.hashForSearch("member0" + i + "@example.com")).orElseThrow();
                assertThat(encryptionProvider.decrypt(member.getPrivacy().getEmail())).isEqualTo("member0" + i + "@example.com");
                var rooms = chatService.getRooms(member.getId(), com.nova.anonymousplanet.auth.member.constant.MemberModeCode.DATING);
                assertThat(rooms).hasSize(1);
                assertThat(rooms.getFirst().unreadCount()).isEqualTo(1);
                assertThat(rooms.getFirst().lastMessage().content()).isEqualTo("다음에 같이 가실래요?");
                assertThat(recommendationService.getToday(member.getId())).as("오늘 소개").isNotEmpty();
            }
        });

        assertThat(count("SELECT COUNT(*) FROM tb_user")).isEqualTo(users);
        assertThat(fileCount()).as("되돌리면 파일도 지운다").isEqualTo(files);
    }
}
